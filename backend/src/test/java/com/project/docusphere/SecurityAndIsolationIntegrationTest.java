package com.project.docusphere;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.docusphere.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAndIsolationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private String registerAndGetToken(String username, String email, String fullName, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username, "email", email, "fullName", fullName, "password", password))))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andReturn();
        assertFalse(res.getResponse().getContentAsString().contains("\"password\""));
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test void jwtProviderFailsSafelyWhenSecretMissingOrTooShort() {
        JwtTokenProvider missing = new JwtTokenProvider();
        ReflectionTestUtils.setField(missing, "jwtSecret", "");
        ReflectionTestUtils.setField(missing, "jwtExpirationMs", 3600000L);
        assertThrows(IllegalStateException.class, () -> ReflectionTestUtils.invokeMethod(missing, "init"));

        JwtTokenProvider shortKey = new JwtTokenProvider();
        ReflectionTestUtils.setField(shortKey, "jwtSecret", "too-short-secret");
        ReflectionTestUtils.setField(shortKey, "jwtExpirationMs", 3600000L);
        assertThrows(IllegalStateException.class, () -> ReflectionTestUtils.invokeMethod(shortKey, "init"));
    }

    @Test void rejectsUnauthenticatedRequestsAndDisablesPublicH2Console() throws Exception {
        mockMvc.perform(get("/api/medications")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/documents")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/h2-console/")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/health")).andExpect(status().isOk());
    }

    @Test void enforcesPasswordMinLengthOnRegister() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "shortpwuser", "email", "shortpw@example.test", "fullName", "Short PW", "password", "12345"))))
                .andExpect(status().isBadRequest());
    }

    @Test void enforcesStrictCrossUserIsolationAcrossAllPrivateResources() throws Exception {
        String aliceToken = registerAndGetToken("alice_iso", "alice_iso@example.test", "Alice Synthetic", "StrongPass123!");
        String bobToken = registerAndGetToken("bob_iso", "bob_iso@example.test", "Bob Synthetic", "StrongPass456!");

        MvcResult medRes = mockMvc.perform(post("/api/medications").header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"AliceMed\",\"dosage\":\"500mg\",\"frequency\":\"Once daily\",\"timeSchedule\":\"08:00\"}"))
                .andExpect(status().isCreated()).andReturn();
        assertFalse(medRes.getResponse().getContentAsString().contains("\"password\""));
        long aliceMedId = objectMapper.readTree(medRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/api/medications/" + aliceMedId).header("Authorization", "Bearer " + bobToken)).andExpect(status().isNotFound());
        mockMvc.perform(put("/api/medications/" + aliceMedId).header("Authorization", "Bearer " + bobToken).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Hacked\",\"dosage\":\"1mg\"}")).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/medications/" + aliceMedId + "/toggle-dose").header("Authorization", "Bearer " + bobToken)).andExpect(status().isNotFound());

        MvcResult apptRes = mockMvc.perform(post("/api/appointments").header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"doctorName\":\"Dr. Secret\",\"appointmentDate\":\"2026-11-01\",\"appointmentTime\":\"10:00\"}"))
                .andExpect(status().isCreated()).andReturn();
        long aliceApptId = objectMapper.readTree(apptRes.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(delete("/api/appointments/" + aliceApptId).header("Authorization", "Bearer " + bobToken)).andExpect(status().isNotFound());

        MvcResult recRes = mockMvc.perform(post("/api/records").header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Annual Checkup\",\"content\":\"Fasting Glucose: 149 mg/dL High. Confidential marker ZEBRA99.\"}"))
                .andExpect(status().isCreated()).andReturn();
        long aliceRecId = objectMapper.readTree(recRes.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(get("/api/records/search").param("q", "ZEBRA99").header("Authorization", "Bearer " + aliceToken)).andExpect(status().isOk()).andExpect(jsonPath("$.count").value(1));
        mockMvc.perform(get("/api/records/search").param("q", "ZEBRA99").header("Authorization", "Bearer " + bobToken)).andExpect(status().isOk()).andExpect(jsonPath("$.count").value(0));
        mockMvc.perform(delete("/api/records/" + aliceRecId).header("Authorization", "Bearer " + bobToken)).andExpect(status().isNotFound());

        MockMultipartFile docFile = new MockMultipartFile("file", "../../secret_alice.txt", "text/plain",
                "Alice private cardiology report: Troponin marker PHOENIX77 elevated.".getBytes(StandardCharsets.UTF_8));
        MvcResult docRes = mockMvc.perform(multipart("/api/documents/upload").file(docFile).param("title", "Alice Private Doc").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isCreated()).andReturn();
        long aliceDocId = objectMapper.readTree(docRes.getResponse().getContentAsString()).get("documentId").asLong();

        mockMvc.perform(get("/api/documents").header("Authorization", "Bearer " + bobToken)).andExpect(status().isOk()).andExpect(content().json("[]"));
        mockMvc.perform(delete("/api/documents/" + aliceDocId).header("Authorization", "Bearer " + bobToken)).andExpect(status().isNotFound());

        MvcResult ragAlice = mockMvc.perform(post("/api/rag/query").header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"What does the report say about PHOENIX77?\",\"topK\":3}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.insufficientEvidence").value(false)).andReturn();
        long aliceSessionId = objectMapper.readTree(ragAlice.getResponse().getContentAsString()).get("sessionId").asLong();

        mockMvc.perform(post("/api/rag/query").header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"What does the report say about PHOENIX77?\",\"topK\":3}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.insufficientEvidence").value(true)).andExpect(jsonPath("$.citations.length()").value(0));

        mockMvc.perform(post("/api/rag/query").header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"PHOENIX77\",\"documentId\":" + aliceDocId + "}")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/rag/sessions/" + aliceSessionId + "/messages").header("Authorization", "Bearer " + bobToken)).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/rag/sessions/" + aliceSessionId).header("Authorization", "Bearer " + bobToken)).andExpect(status().isNotFound());

        MvcResult msgRes = mockMvc.perform(get("/api/rag/sessions/" + aliceSessionId + "/messages").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk()).andReturn();
        JsonNode messages = objectMapper.readTree(msgRes.getResponse().getContentAsString());
        assertEquals(2, messages.size());
        JsonNode parsedCitations = objectMapper.readTree(messages.get(1).get("sourcesJson").asText());
        assertTrue(parsedCitations.isArray() && parsedCitations.size() >= 1);

        mockMvc.perform(delete("/api/documents/" + aliceDocId).header("Authorization", "Bearer " + aliceToken)).andExpect(status().isOk());
    }
}
