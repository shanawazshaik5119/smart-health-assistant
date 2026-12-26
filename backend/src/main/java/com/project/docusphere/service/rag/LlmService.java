package com.project.docusphere.service.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class LlmService {

    private static final Logger log = LoggerFactory.getLogger(LlmService.class);
    private static final Pattern SOURCE_TAG = Pattern.compile("\\[Source\\s+(\\d+)\\]", Pattern.CASE_INSENSITIVE);

    private static final String SYSTEM_PROMPT = """
            You are a medical information assistant inside Smart Health Companion.
            Answer ONLY using facts explicitly stated in the provided [Source N] context excerpts.
            Rules:
            1. Cite supporting sources inline as [Source 1], [Source 2], etc. Never invent source numbers.
            2. If the provided context does not contain enough evidence to answer the question, state clearly that the evidence is insufficient.
            3. Never invent drug dosages, interactions, diagnoses, lab values, or document contents.
            4. If sources conflict, explicitly point out the conflict.
            5. Include a brief reminder that this is informational only and not a substitute for professional medical advice.
            """;

    private final ObjectMapper objectMapper;

    @Value("${rag.llm.provider:none}")
    private String provider = "none";

    @Value("${rag.llm.base-url:http://localhost:11434}")
    private String baseUrl = "http://localhost:11434";

    @Value("${rag.llm.api-key:}")
    private String apiKey = "";

    @Value("${rag.llm.model:llama3.2}")
    private String model = "llama3.2";

    @Value("${rag.llm.timeout-ms:30000}")
    private int timeoutMs = 30000;

    public LlmService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public record GenerationResult(String answer, String generationMode, String modelName, boolean fallbackUsed,
                                   Set<Integer> referencedSourceNumbers, String statusNote) {}

    public String getConfiguredProvider() {
        return provider == null ? "none" : provider.trim().toLowerCase(Locale.ROOT);
    }

    public GenerationResult generateGroundedAnswer(String query, String boundedContext, int sourceCount) {
        if (sourceCount <= 0 || boundedContext == null || boundedContext.isBlank()) {
            return new GenerationResult(
                    "I could not find sufficiently relevant evidence in your authorized documents or the built-in medical knowledge base to answer this question. Please upload relevant medical documents, rephrase your question, or consult a qualified healthcare professional.",
                    "insufficient_evidence", "none", false, Set.of(),
                    "No retrieved source met the minimum relevance threshold."
            );
        }

        String p = getConfiguredProvider();
        if ("ollama".equals(p)) {
            try {
                return validateAndWrap(callOllamaChat(query, boundedContext), "ollama_llm", model, sourceCount, false, null);
            } catch (Exception e) {
                log.warn("Ollama LLM provider unavailable ({}); returning honest extractive fallback", e.getClass().getSimpleName());
                return new GenerationResult(null, "extractive_fallback", "extractive-evidence-only", true, Set.of(),
                        "Configured Ollama LLM was unavailable or timed out; returning retrieved source excerpts directly.");
            }
        }
        if ("openai".equals(p)) {
            if (apiKey == null || apiKey.isBlank()) {
                return new GenerationResult(null, "extractive_fallback", "extractive-evidence-only", true, Set.of(),
                        "OpenAI-compatible LLM API key is not configured; returning retrieved source excerpts directly.");
            }
            try {
                return validateAndWrap(callOpenAiChat(query, boundedContext), "openai_llm", model, sourceCount, false, null);
            } catch (Exception e) {
                log.warn("OpenAI-compatible LLM provider unavailable ({}); returning honest extractive fallback", e.getClass().getSimpleName());
                return new GenerationResult(null, "extractive_fallback", "extractive-evidence-only", true, Set.of(),
                        "Configured external LLM provider was unavailable or timed out; returning retrieved source excerpts directly.");
            }
        }

        return new GenerationResult(null, "extractive_fallback", "extractive-evidence-only", false, Set.of(),
                "No LLM provider configured (set RAG_LLM_PROVIDER=ollama or openai for synthesized answers). Displaying grounded excerpts only.");
    }

    public GenerationResult validateAndWrap(String rawAnswer, String mode, String modelName, int sourceCount,
                                            boolean fallbackUsed, String note) {
        if (rawAnswer == null || rawAnswer.isBlank()) {
            return new GenerationResult(null, "extractive_fallback", "extractive-evidence-only", true, Set.of(),
                    "LLM returned an empty response; falling back to retrieved source excerpts.");
        }

        Set<Integer> validRefs = new LinkedHashSet<>();
        Set<Integer> invalidRefs = new LinkedHashSet<>();
        Matcher matcher = SOURCE_TAG.matcher(rawAnswer);
        StringBuffer cleaned = new StringBuffer();
        while (matcher.find()) {
            int n = Integer.parseInt(matcher.group(1));
            if (n >= 1 && n <= sourceCount) {
                validRefs.add(n);
                matcher.appendReplacement(cleaned, "[Source " + n + "]");
            } else {
                invalidRefs.add(n);
                matcher.appendReplacement(cleaned, "");
            }
        }
        matcher.appendTail(cleaned);

        String finalAnswer = cleaned.toString().replaceAll(" {2,}", " ").trim();
        String finalNote = note;
        if (!invalidRefs.isEmpty()) {
            String warn = "Removed unverified source reference(s) from model output: " + invalidRefs;
            finalNote = finalNote == null ? warn : finalNote + " " + warn;
        }
        return new GenerationResult(finalAnswer, mode, modelName, fallbackUsed, validRefs, finalNote);
    }

    private String callOllamaChat(String query, String boundedContext) throws Exception {
        String endpoint = stripTrailingSlash(baseUrl) + "/api/chat";
        String userMessage = "Question: " + query + "\n\nRetrieved Context:\n" + boundedContext;
        Map<String, Object> payload = Map.of(
                "model", model, "stream", false, "options", Map.of("temperature", 0.1),
                "messages", List.of(Map.of("role", "system", "content", SYSTEM_PROMPT), Map.of("role", "user", "content", userMessage))
        );
        HttpResponse<String> response = sendJsonPost(endpoint, objectMapper.writeValueAsString(payload), null);
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IllegalStateException("Ollama chat HTTP " + response.statusCode());
        String content = objectMapper.readTree(response.body()).path("message").path("content").asText("");
        if (content.isBlank()) throw new IllegalStateException("Malformed Ollama chat response");
        return content;
    }

    private String callOpenAiChat(String query, String boundedContext) throws Exception {
        String rootUrl = stripTrailingSlash(baseUrl);
        String endpoint = rootUrl.endsWith("/v1") ? rootUrl + "/chat/completions" : rootUrl + "/v1/chat/completions";
        String userMessage = "Question: " + query + "\n\nRetrieved Context:\n" + boundedContext;
        Map<String, Object> payload = Map.of(
                "model", model, "temperature", 0.1,
                "messages", List.of(Map.of("role", "system", "content", SYSTEM_PROMPT), Map.of("role", "user", "content", userMessage))
        );
        HttpResponse<String> response = sendJsonPost(endpoint, objectMapper.writeValueAsString(payload), apiKey);
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IllegalStateException("OpenAI chat HTTP " + response.statusCode());
        String content = objectMapper.readTree(response.body()).path("choices").path(0).path("message").path("content").asText("");
        if (content.isBlank()) throw new IllegalStateException("Malformed OpenAI chat response");
        return content;
    }

    private HttpResponse<String> sendJsonPost(String url, String jsonBody, String bearerKey) throws Exception {
        Duration timeout = Duration.ofMillis(Math.max(1000, timeoutMs));
        HttpClient client = HttpClient.newBuilder().connectTimeout(timeout).build();
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url)).timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        if (bearerKey != null && !bearerKey.isBlank()) builder.header("Authorization", "Bearer " + bearerKey.trim());
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String stripTrailingSlash(String url) {
        if (url == null || url.isBlank()) return "http://localhost:11434";
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
