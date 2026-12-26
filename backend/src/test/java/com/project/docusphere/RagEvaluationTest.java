package com.project.docusphere;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.docusphere.dto.RagQueryResponse;
import com.project.docusphere.service.RagVectorService;
import com.project.docusphere.service.rag.EmbeddingService;
import com.project.docusphere.service.rag.LlmService;
import com.project.docusphere.service.rag.VectorMath;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RagEvaluationTest {
    @Test void evaluatesRetrievalCitationAndInsufficientEvidenceOnSyntheticDataset() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        EmbeddingService embeddingService = new EmbeddingService(mapper);
        LlmService llmService = new LlmService(mapper);
        RagVectorService ragService = new RagVectorService(null, null, null, null, null, null, null, embeddingService, llmService, mapper);
        JsonNode root;
        try (InputStream is = new ClassPathResource("rag_eval_dataset.json").getInputStream()) { root = mapper.readTree(is); }

        List<RagVectorService.CandidatePassage> corpus = new ArrayList<>();
        long id = 1L;
        for (JsonNode entry : root.get("corpus")) {
            String topic = entry.get("topic").asText(), content = entry.get("content").asText();
            corpus.add(new RagVectorService.CandidatePassage(id, id, topic, 0, 1, "MEDICAL_KNOWLEDGE", content, VectorMath.serialize(embeddingService.embed(topic + " " + content).vector())));
            id++;
        }

        int inScope = 0, hitAt1 = 0, hitAt3 = 0, outOfScope = 0, rejected = 0, validCits = 0, totalCits = 0;
        double mrrSum = 0.0; long totalMs = 0L;
        for (JsonNode qNode : root.get("queries")) {
            RagQueryResponse res = ragService.runRagOverPassages(qNode.get("query").asText(), corpus, 3, null);
            totalMs += res.getExecutionTimeMs();
            for (RagQueryResponse.Citation c : res.getCitations()) {
                totalCits++;
                if (corpus.stream().anyMatch(p -> p.title().equals(c.getDocumentTitle()))) validCits++;
            }
            if (qNode.get("expectInsufficient").asBoolean()) { outOfScope++; if (res.isInsufficientEvidence()) rejected++; }
            else {
                inScope++;
                String expected = qNode.get("expectedTopic").asText();
                for (int i = 0; i < res.getCitations().size(); i++) {
                    if (expected.equals(res.getCitations().get(i).getDocumentTitle())) { if (i == 0) hitAt1++; hitAt3++; mrrSum += 1.0 / (i + 1); break; }
                }
            }
        }
        System.out.printf("RAG_EVAL inScope=%d outOfScope=%d Hit@1=%.3f Hit@3=%.3f MRR=%.3f CitationValidity=%.3f RefusalRate=%.3f AvgLatencyMs=%.2f%n",
                inScope, outOfScope, (double) hitAt1 / inScope, (double) hitAt3 / inScope, mrrSum / inScope,
                totalCits > 0 ? (double) validCits / totalCits : 1.0, (double) rejected / outOfScope, (double) totalMs / (inScope + outOfScope));
        assertTrue((double) hitAt1 / inScope >= 0.85);
        assertEquals(1.0, (double) hitAt3 / inScope);
        assertEquals(1.0, totalCits > 0 ? (double) validCits / totalCits : 1.0);
        assertEquals(1.0, (double) rejected / outOfScope);
    }

    @Test void llmCitationValidatorStripsHallucinatedSourceReferences() {
        LlmService.GenerationResult res = new LlmService(new ObjectMapper()).validateAndWrap(
                "Metformin helps manage blood glucose [Source 1]. Unverified claim [Source 9].", "ollama_llm", "llama3.2", 2, false, null);
        assertFalse(res.answer().contains("[Source 9]"));
        assertTrue(res.answer().contains("[Source 1]"));
        assertNotNull(res.statusNote());
    }
}
