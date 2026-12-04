package com.flagkit.apps.monolith;

import com.flagkit.domain.Domain;
import com.flagkit.worker.OutboxProcessor;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlatformTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    Domain.Delivery delivery;
    @Autowired
    OutboxProcessor processor;

    @Test
    void healthIsUp() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void platformCoversSpecScenarios() throws Exception {
        String email = "owner-" + System.nanoTime() + "@flagkit.test";
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest());
        String token = token(email);
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password1\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"wrong-pass\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
        mvc.perform(get("/api/v1/organisations")).andExpect(status().isUnauthorized());

        String orgId = id(mvc.perform(post("/api/v1/organisations").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Acme\"}"))
                .andExpect(status().isCreated()).andReturn());
        String projectId = id(mvc.perform(post("/api/v1/organisations/" + orgId + "/projects")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"App\"}"))
                .andExpect(status().isCreated()).andReturn());
        String otherProject = id(mvc.perform(post("/api/v1/organisations/" + orgId + "/projects")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Other\"}"))
                .andExpect(status().isCreated()).andReturn());

        String outsider = token("outsider-" + System.nanoTime() + "@flagkit.test");
        mvc.perform(get("/api/v1/organisations/" + orgId + "/projects").header("Authorization", "Bearer " + outsider))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/projects/" + projectId + "/features").header("Authorization", "Bearer " + outsider)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"nope\",\"valueType\":\"BOOLEAN\"}"))
                .andExpect(status().isForbidden());

        String memberEmail = "member-" + System.nanoTime() + "@flagkit.test";
        String member = token(memberEmail);
        mvc.perform(post("/api/v1/organisations/" + orgId + "/members").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + memberEmail + "\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/projects/" + projectId + "/features").header("Authorization", "Bearer " + member)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"blocked\",\"valueType\":\"BOOLEAN\"}"))
                .andExpect(status().isForbidden());

        String featureId = id(mvc.perform(post("/api/v1/projects/" + projectId + "/features")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"checkout\",\"valueType\":\"STRING\"}"))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(post("/api/v1/projects/" + projectId + "/features").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"checkout\",\"valueType\":\"STRING\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/projects/" + projectId + "/features").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"second\",\"valueType\":\"BOOLEAN\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/projects/" + projectId + "/features").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"third\",\"valueType\":\"NUMBER\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/projects/" + projectId + "/features?page=0&size=2").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.items.length()").value(2));

        String environmentId = id(mvc.perform(post("/api/v1/projects/" + projectId + "/environments")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Production\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apiKey").isNotEmpty())
                .andReturn());
        String apiKey = text(mvc.perform(get("/api/v1/projects/" + projectId + "/environments")
                .header("Authorization", "Bearer " + token)).andReturn(), "$[0].apiKey");
        mvc.perform(post("/api/v1/projects/" + otherProject + "/environments").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Staging\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/projects/" + projectId + "/environments").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(post("/api/v1/environments/" + environmentId + "/rotate-key").header("Authorization", "Bearer " + outsider))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/v1/environments/" + environmentId + "/features/" + featureId + "/state")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"value\":\"default\"}"))
                .andExpect(status().isOk());
        assertTrue(delivery.pendingOutbox().stream().anyMatch(job -> environmentId.equals(job.environmentId())));

        mvc.perform(get("/api/v1/flags")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/flags").header("X-Environment-Key", apiKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.key=='checkout')].value", hasItem("default")))
                .andExpect(jsonPath("$[?(@.key=='checkout')].enabled", hasItem(true)));

        mvc.perform(put("/api/v1/projects/" + projectId + "/features/" + featureId + "/multivariate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"options\":[{\"value\":\"a\",\"percentage\":40}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/projects/" + projectId + "/features/" + featureId + "/multivariate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"options\":[{\"value\":\"a\",\"percentage\":40},{\"value\":\"b\",\"percentage\":60}]}"))
                .andExpect(status().isOk());

        String segmentLow = id(mvc.perform(post("/api/v1/projects/" + projectId + "/segments")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"beta\",\"conditions\":[{\"traitKey\":\"plan\",\"operator\":\"EQUAL\",\"traitValue\":\"beta\"}]}"))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(post("/api/v1/projects/" + projectId + "/segments").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"empty\",\"conditions\":[]}"))
                .andExpect(status().isBadRequest());
        String segmentHigh = id(mvc.perform(post("/api/v1/projects/" + projectId + "/segments")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"also\",\"conditions\":[{\"traitKey\":\"plan\",\"operator\":\"EQUAL\",\"traitValue\":\"beta\"}]}"))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(post("/api/v1/environments/" + environmentId + "/features/" + featureId + "/segment-overrides")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"segmentId\":\"" + segmentHigh + "\",\"enabled\":true,\"value\":\"later\",\"priority\":5}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/environments/" + environmentId + "/features/" + featureId + "/segment-overrides")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"segmentId\":\"" + segmentLow + "\",\"enabled\":true,\"value\":\"first\",\"priority\":1}"))
                .andExpect(status().isCreated());

        MvcResult firstIdentity = mvc.perform(post("/api/v1/identities").header("X-Environment-Key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"user-1\",\"traits\":{\"plan\":\"beta\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flags[?(@.key=='checkout')].reason", hasItem("SEGMENT")))
                .andExpect(jsonPath("$.flags[?(@.key=='checkout')].value", hasItem("first")))
                .andReturn();
        String identityId = text(firstIdentity, "$.identityId");
        MvcResult secondIdentity = mvc.perform(post("/api/v1/identities").header("X-Environment-Key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"user-1\",\"traits\":{\"plan\":\"beta\"}}"))
                .andExpect(status().isOk()).andReturn();
        assertEquals(identityId, text(secondIdentity, "$.identityId"));

        mvc.perform(put("/api/v1/environments/" + environmentId + "/identities/" + identityId + "/traits")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"plan\",\"value\":\"beta\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("beta"));

        mvc.perform(put("/api/v1/environments/" + environmentId + "/features/" + featureId + "/identity-overrides")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identityId\":\"" + identityId + "\",\"enabled\":true,\"value\":\"from-identity\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/identities?identifier=user-1").header("X-Environment-Key", apiKey))
                .andExpect(jsonPath("$.flags[?(@.key=='checkout')].reason", hasItem("IDENTITY")))
                .andExpect(jsonPath("$.flags[?(@.key=='checkout')].value", hasItem("from-identity")));

        MvcResult variationA = mvc.perform(post("/api/v1/identities").header("X-Environment-Key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"mv-user\",\"traits\":{}}"))
                .andExpect(status().isOk()).andReturn();
        MvcResult variationB = mvc.perform(post("/api/v1/identities").header("X-Environment-Key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"mv-user\",\"traits\":{}}"))
                .andExpect(status().isOk()).andReturn();
        assertEquals(text(variationA, "$.flags[?(@.key=='checkout')].value"), text(variationB, "$.flags[?(@.key=='checkout')].value"));

        mvc.perform(get("/api/v1/environment-document").header("X-Environment-Key", apiKey))
                .andExpect(jsonPath("$.features").isArray())
                .andExpect(jsonPath("$.segments").isArray())
                .andExpect(jsonPath("$.states").isArray());
        mvc.perform(post("/api/v1/analytics/flags").header("X-Environment-Key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"flags\":{\"checkout\":2}}"))
                .andExpect(status().isAccepted());
        mvc.perform(post("/api/v1/analytics/flags").contentType(MediaType.APPLICATION_JSON).content("{\"flags\":{\"checkout\":2}}"))
                .andExpect(status().isUnauthorized());
        String sse = mvc.perform(get("/api/v1/sse/stream").header("X-Environment-Key", apiKey))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(sse.contains("event: environment_updated"));
        assertTrue(sse.contains("updated_at"));
        assertTrue(!sse.contains("\"enabled\""));

        mvc.perform(post("/api/v1/environments/" + environmentId + "/webhooks").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"url\":\"http://example.com/hook\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/environments/" + environmentId + "/webhooks").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"url\":\"https://example.com/hook\"}"))
                .andExpect(status().isCreated());

        processor.processOnce();
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hook", exchange -> {
            int n = calls.incrementAndGet();
            int code = n == 1 ? 500 : 200;
            exchange.sendResponseHeaders(code, -1);
            exchange.close();
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            String webhookId = id(mvc.perform(post("/api/v1/environments/" + environmentId + "/webhooks")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"url\":\"http://127.0.0.1:" + port + "/hook\"}"))
                    .andExpect(status().isCreated()).andReturn());
            int before = calls.get();
            mvc.perform(put("/api/v1/environments/" + environmentId + "/features/" + featureId + "/state")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":true,\"value\":\"after\"}"))
                    .andExpect(status().isOk());
            assertEquals(before, calls.get());
            processor.processOnce();
            assertEquals(2, calls.get() - before);
            assertTrue(delivery.listAttempts(webhookId).stream().anyMatch(attempt -> "FAILED".equals(attempt.status())));
            assertTrue(delivery.listAttempts(webhookId).stream().anyMatch(attempt -> "SUCCEEDED".equals(attempt.status())));
        } finally {
            server.stop(0);
        }

        String rotated = text(mvc.perform(post("/api/v1/environments/" + environmentId + "/rotate-key")
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk()).andReturn(), "$.apiKey");
        mvc.perform(get("/api/v1/flags").header("X-Environment-Key", apiKey)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/flags").header("X-Environment-Key", rotated)).andExpect(status().isOk());
    }

    private String token(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password1\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return text(result, "$.token");
    }

    private static String id(MvcResult result) throws Exception {
        return text(result, "$.id");
    }

    private static String text(MvcResult result, String path) throws Exception {
        String json = result.getResponse().getContentAsString();
        Object value = com.jayway.jsonpath.JsonPath.read(json, path);
        if (value instanceof java.util.List<?> list) {
            return String.valueOf(list.get(0));
        }
        return String.valueOf(value);
    }
}
