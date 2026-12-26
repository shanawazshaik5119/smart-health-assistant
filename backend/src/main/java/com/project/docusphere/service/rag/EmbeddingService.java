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

@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "are", "was", "were",
            "have", "has", "had", "not", "but", "you", "your", "can", "will", "what",
            "when", "where", "who", "how", "why", "into", "about", "does", "did", "been",
            "they", "their", "then", "than", "also", "very", "more", "some", "any", "all",
            "its", "may", "out", "over", "such", "use", "used", "using", "which", "would",
            "could", "should", "explain", "describe", "tell", "give", "show", "make", "take",
            "taking", "taken", "happens", "combined", "common", "include", "includes", "known",
            "custom", "schedule", "patient", "patients", "medicine", "medication", "drug", "drugs",
            "treats", "treat", "treatment", "unsafe", "cause", "causes", "affect", "report", "say"
    );

    private final ObjectMapper objectMapper;

    @Value("${rag.vector.dimension:384}")
    private int vectorDimension = 384;

    @Value("${rag.embedding.provider:lexical}")
    private String provider = "lexical";

    @Value("${rag.embedding.base-url:http://localhost:11434}")
    private String baseUrl = "http://localhost:11434";

    @Value("${rag.embedding.api-key:}")
    private String apiKey = "";

    @Value("${rag.embedding.model:nomic-embed-text}")
    private String model = "nomic-embed-text";

    @Value("${rag.embedding.timeout-ms:10000}")
    private int timeoutMs = 10000;

    public EmbeddingService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public record EmbeddingResult(float[] vector, String mode, String modelName, boolean fallbackUsed, String note) {}

    public String getConfiguredProvider() {
        return provider == null ? "lexical" : provider.trim().toLowerCase(Locale.ROOT);
    }

    public int getVectorDimension() {
        return vectorDimension;
    }

    public EmbeddingResult embed(String text) {
        String p = getConfiguredProvider();
        if ("ollama".equals(p)) {
            try {
                return new EmbeddingResult(callOllamaEmbeddings(text), "ollama_semantic", model, false, null);
            } catch (Exception e) {
                log.warn("Ollama embedding provider unavailable ({}); falling back to lexical vector", e.getClass().getSimpleName());
                return new EmbeddingResult(computeLexicalVector(text), "lexical_fallback", "hashed-lexical-v2", true,
                        "External Ollama embedding provider unavailable; used offline lexical fallback.");
            }
        }
        if ("openai".equals(p)) {
            if (apiKey == null || apiKey.isBlank()) {
                return new EmbeddingResult(computeLexicalVector(text), "lexical_fallback", "hashed-lexical-v2", true,
                        "OpenAI embedding API key not configured; used offline lexical fallback.");
            }
            try {
                return new EmbeddingResult(callOpenAiEmbeddings(text), "openai_semantic", model, false, null);
            } catch (Exception e) {
                log.warn("OpenAI-compatible embedding provider unavailable ({}); falling back to lexical vector", e.getClass().getSimpleName());
                return new EmbeddingResult(computeLexicalVector(text), "lexical_fallback", "hashed-lexical-v2", true,
                        "External embedding provider unavailable; used offline lexical fallback.");
            }
        }
        return new EmbeddingResult(computeLexicalVector(text), "lexical_fallback", "hashed-lexical-v2", false,
                "Using built-in offline lexical feature vector (configure RAG_EMBEDDING_PROVIDER=ollama or openai for neural semantic embeddings).");
    }

    public Set<String> extractContentTokens(String text) {
        if (text == null || text.isBlank()) return Set.of();
        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/\\s-]", " ");
        Set<String> tokens = new LinkedHashSet<>();
        for (String raw : normalized.split("\\s+")) {
            if (raw.length() < 3 || STOP_WORDS.contains(raw)) continue;
            tokens.add(lightStem(raw));
        }
        return tokens;
    }

    public float[] computeLexicalVector(String text) {
        int dim = Math.max(64, vectorDimension);
        float[] vector = new float[dim];
        if (text == null || text.isBlank()) return vector;

        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/\\s-]", " ");
        List<String> contentTokens = new ArrayList<>();

        for (String token : normalized.split("\\s+")) {
            if (token.isBlank() || token.length() < 3 || STOP_WORDS.contains(token)) continue;
            String stemmed = lightStem(token);
            contentTokens.add(stemmed);
            float weight = stemmed.length() >= 8 ? 2.2f : (stemmed.length() >= 5 ? 1.5f : 1.0f);
            addSignedHash(vector, "w:" + stemmed, weight, dim);
        }
        for (int i = 0; i < contentTokens.size() - 1; i++) {
            addSignedHash(vector, "b:" + contentTokens.get(i) + "_" + contentTokens.get(i + 1), 0.9f, dim);
        }
        VectorMath.l2Normalize(vector);
        return vector;
    }

    private void addSignedHash(float[] vector, String feature, float weight, int dim) {
        int h = feature.hashCode();
        int idx = (h & 0x7fffffff) % dim;
        float sign = ((h >>> 31) == 0) ? 1.0f : -1.0f;
        vector[idx] += sign * weight;
    }

    private String lightStem(String token) {
        if (token.length() > 6 && token.endsWith("ing")) return token.substring(0, token.length() - 3);
        if (token.length() > 5 && token.endsWith("ies")) return token.substring(0, token.length() - 3) + "y";
        if (token.length() > 5 && token.endsWith("ed")) return token.substring(0, token.length() - 2);
        if (token.length() > 4 && token.endsWith("es")) return token.substring(0, token.length() - 2);
        if (token.length() > 4 && token.endsWith("s") && !token.endsWith("ss")) return token.substring(0, token.length() - 1);
        return token;
    }

    private float[] callOllamaEmbeddings(String text) throws Exception {
        String endpoint = stripTrailingSlash(baseUrl) + "/api/embeddings";
        String body = objectMapper.writeValueAsString(Map.of("model", model, "prompt", text == null ? "" : text));
        HttpResponse<String> response = sendJsonPost(endpoint, body, null);
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Ollama embeddings returned HTTP " + response.statusCode());
        }
        JsonNode arr = objectMapper.readTree(response.body()).get("embedding");
        if (arr == null || !arr.isArray() || arr.isEmpty()) throw new IllegalStateException("Malformed Ollama embedding response");
        float[] vec = new float[arr.size()];
        for (int i = 0; i < arr.size(); i++) vec[i] = (float) arr.get(i).asDouble();
        VectorMath.l2Normalize(vec);
        return vec;
    }

    private float[] callOpenAiEmbeddings(String text) throws Exception {
        String rootUrl = stripTrailingSlash(baseUrl);
        String endpoint = rootUrl.endsWith("/v1") ? rootUrl + "/embeddings" : rootUrl + "/v1/embeddings";
        String body = objectMapper.writeValueAsString(Map.of("model", model, "input", text == null ? "" : text));
        HttpResponse<String> response = sendJsonPost(endpoint, body, apiKey);
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("OpenAI embeddings returned HTTP " + response.statusCode());
        }
        JsonNode arr = objectMapper.readTree(response.body()).path("data").path(0).path("embedding");
        if (!arr.isArray() || arr.isEmpty()) throw new IllegalStateException("Malformed OpenAI embedding response");
        float[] vec = new float[arr.size()];
        for (int i = 0; i < arr.size(); i++) vec[i] = (float) arr.get(i).asDouble();
        VectorMath.l2Normalize(vec);
        return vec;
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
