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

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConsoleCompatTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    OutboxProcessor processor;
    @Autowired
    Domain.Delivery delivery;

    @Test
    void consoleScreensRoundTrip() throws Exception {
        String email = "console-" + System.nanoTime() + "@flagkit.test";
        String key = token(email);
        mvc.perform(get("/version/")).andExpect(status().isOk()).andExpect(jsonPath("$.backend.is_enterprise").value(true));
        mvc.perform(get("/api/v1/auth/users/me/").header("Authorization", "Token " + key))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
        mvc.perform(get("/api/v1/auth/mfa/user-active-methods/").header("Authorization", "Token " + key))
                .andExpect(status().isOk());

        MvcResult org = mvc.perform(post("/api/v1/organisations/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Acme\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.subscription.plan").value("enterprise"))
                .andReturn();
        long orgId = jsonId(org);
        mvc.perform(get("/api/v1/organisations/").header("Authorization", "Token " + key))
                .andExpect(status().isOk()).andExpect(jsonPath("$.results[0].name").value("Acme"));

        String outsider = token("outsider-" + System.nanoTime() + "@flagkit.test");
        mvc.perform(get("/api/v1/organisations/" + orgId + "/").header("Authorization", "Token " + outsider))
                .andExpect(status().isForbidden());

        MvcResult project = mvc.perform(post("/api/v1/projects/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Checkout\",\"organisation\":" + orgId + "}"))
                .andExpect(status().isCreated()).andReturn();
        long projectId = jsonId(project);
        mvc.perform(get("/api/v1/projects/?organisation=" + orgId).header("Authorization", "Token " + key))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Checkout"));
        mvc.perform(get("/api/v1/projects/" + projectId + "/my-permissions/").header("Authorization", "Token " + key))
                .andExpect(status().isOk()).andExpect(jsonPath("$.admin").value(true));

        MvcResult environment = mvc.perform(post("/api/v1/environments/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"dev\",\"project\":" + projectId + "}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.api_key").isNotEmpty()).andReturn();
        String apiKey = com.jayway.jsonpath.JsonPath.read(environment.getResponse().getContentAsString(), "$.api_key");
        mvc.perform(get("/api/v1/environments/?project=" + projectId).header("Authorization", "Token " + key))
                .andExpect(status().isOk()).andExpect(jsonPath("$.results[0].name").value("dev"));

        MvcResult feature = mvc.perform(post("/api/v1/projects/" + projectId + "/features/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"checkout\",\"default_enabled\":true,\"initial_value\":\"true\"}"))
                .andExpect(status().isCreated()).andReturn();
        long featureId = jsonId(feature);
        mvc.perform(get("/api/v1/projects/" + projectId + "/features/?environment=" + apiKey).header("Authorization", "Token " + key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].environment_feature_state.enabled").value(true));
        int stateId = com.jayway.jsonpath.JsonPath.read(mvc.perform(get("/api/v1/projects/" + projectId + "/features/?environment=" + apiKey)
                        .header("Authorization", "Token " + key)).andReturn().getResponse().getContentAsString(),
                "$.results[0].environment_feature_state.id");
        mvc.perform(put("/api/v1/environments/" + apiKey + "/featurestates/" + stateId + "/")
                        .header("Authorization", "Token " + key).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false,\"feature_state_value\":\"false\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));

        mvc.perform(post("/api/v1/projects/" + projectId + "/segments/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Beta\",\"project\":" + projectId + ",\"rules\":[]}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Beta"));
        mvc.perform(get("/api/v1/projects/" + projectId + "/segments/").header("Authorization", "Token " + key))
                .andExpect(status().isOk()).andExpect(jsonPath("$.results[0].name").value("Beta"));

        mvc.perform(post("/api/v1/environments/" + apiKey + "/identities/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"identifier\":\"user-1\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.identifier").value("user-1"));
        mvc.perform(post("/api/v1/environments/" + apiKey + "/webhooks/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"url\":\"https://example.com/hook\",\"secret\":\"s\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/environments/" + apiKey + "/webhooks/").header("Authorization", "Token " + key))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].url").value("https://example.com/hook"));

        mvc.perform(post("/api/v1/projects/" + projectId + "/change-requests/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"ship\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.title").value("ship"));
        MvcResult pipeline = mvc.perform(post("/api/v1/projects/" + projectId + "/release-pipelines/")
                        .header("Authorization", "Token " + key).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"prod\",\"project\":" + projectId + "}"))
                .andExpect(status().isCreated()).andReturn();
        mvc.perform(post("/api/v1/projects/" + projectId + "/release-pipelines/" + jsonId(pipeline) + "/publish-pipeline/")
                        .header("Authorization", "Token " + key).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/environments/" + apiKey + "/experiments/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"headline\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/organisations/" + orgId + "/groups/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Owners\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/organisations/" + orgId + "/invites/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"invite@flagkit.test\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/audit/").header("Authorization", "Token " + key))
                .andExpect(status().isOk()).andExpect(jsonPath("$.count").isNumber());
        mvc.perform(get("/api/v1/projects/" + projectId + "/feature-health/providers/").header("Authorization", "Token " + key))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/metadata/fields/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"owner\",\"organisation\":" + orgId + "}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/admin/dashboard/summary/").header("Authorization", "Token " + key))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/v1/projects/" + projectId + "/features/" + featureId + "/")
                        .header("Authorization", "Token " + key)).andExpect(status().isNoContent());
    }

    @Test
    void featureHistoryAndWebhookDelivery() throws Exception {
        String key = token("history-" + System.nanoTime() + "@flagkit.test");
        long orgId = jsonId(mvc.perform(post("/api/v1/organisations/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"History\"}"))
                .andExpect(status().isCreated()).andReturn());
        long projectId = jsonId(mvc.perform(post("/api/v1/projects/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"History\",\"organisation\":" + orgId + "}"))
                .andExpect(status().isCreated()).andReturn());
        MvcResult environment = mvc.perform(post("/api/v1/environments/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"dev\",\"project\":" + projectId + "}"))
                .andExpect(status().isCreated()).andReturn();
        String apiKey = com.jayway.jsonpath.JsonPath.read(environment.getResponse().getContentAsString(), "$.api_key");
        long featureId = jsonId(mvc.perform(post("/api/v1/projects/" + projectId + "/features/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"banner\",\"initial_value\":\"off\"}"))
                .andExpect(status().isCreated()).andReturn());

        MvcResult version = mvc.perform(post("/api/v1/environments/" + apiKey + "/features/" + featureId + "/versions/")
                        .header("Authorization", "Token " + key).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publish_immediately\":true,\"feature_states_to_update\":[{\"enabled\":true,\"feature_state_value\":\"on\"}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uuid").isNotEmpty())
                .andExpect(jsonPath("$.published").value(true))
                .andReturn();
        String uuid = com.jayway.jsonpath.JsonPath.read(version.getResponse().getContentAsString(), "$.uuid");
        mvc.perform(get("/api/v1/environments/" + apiKey + "/features/" + featureId + "/versions/?is_live=true")
                        .header("Authorization", "Token " + key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].uuid").value(uuid))
                .andExpect(jsonPath("$.results[0].live_from").isNotEmpty());
        mvc.perform(get("/api/v1/environment-feature-versions/" + uuid + "/")
                        .header("Authorization", "Token " + key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feature").value((int) featureId))
                .andExpect(jsonPath("$.feature_states[0].feature_state_value").value("on"));

        AtomicInteger calls = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hook", exchange -> {
            calls.incrementAndGet();
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            String url = "http://127.0.0.1:" + port + "/hook";
            mvc.perform(post("/api/v1/environments/" + apiKey + "/integrations/webhook/")
                            .header("Authorization", "Token " + key).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"url\":\"" + url + "\"}"))
                    .andExpect(status().isCreated());
            int stateId = com.jayway.jsonpath.JsonPath.read(mvc.perform(get("/api/v1/projects/" + projectId + "/features/?environment=" + apiKey)
                            .header("Authorization", "Token " + key)).andReturn().getResponse().getContentAsString(),
                    "$.results[0].environment_feature_state.id");
            mvc.perform(put("/api/v1/environments/" + apiKey + "/featurestates/" + stateId + "/")
                            .header("Authorization", "Token " + key).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":true,\"feature_state_value\":\"live\"}"))
                    .andExpect(status().isOk());
            processor.processOnce();
            assertTrue(calls.get() >= 1);
            assertTrue(delivery.listWebhooks(apiKey).stream().anyMatch(hook -> url.equals(hook.url())));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void consoleEnvironmentKeyReturnsFlags() throws Exception {
        String key = token("sdk-" + System.nanoTime() + "@flagkit.test");
        long orgId = jsonId(mvc.perform(post("/api/v1/organisations/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Mobile\"}"))
                .andExpect(status().isCreated()).andReturn());
        long projectId = jsonId(mvc.perform(post("/api/v1/projects/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Blu\",\"organisation\":" + orgId + "}"))
                .andExpect(status().isCreated()).andReturn());
        MvcResult environment = mvc.perform(post("/api/v1/environments/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"dev\",\"project\":" + projectId + "}"))
                .andExpect(status().isCreated()).andReturn();
        String apiKey = com.jayway.jsonpath.JsonPath.read(environment.getResponse().getContentAsString(), "$.api_key");
        mvc.perform(post("/api/v1/projects/" + projectId + "/features/").header("Authorization", "Token " + key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"checkout_banner\",\"default_enabled\":true,\"initial_value\":\"on\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/flags").header("X-Environment-Key", apiKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].key").value("checkout_banner"))
                .andExpect(jsonPath("$[0].enabled").value(true))
                .andExpect(jsonPath("$[0].value").value("on"))
                .andExpect(jsonPath("$[0].reason").value("environment"));
        mvc.perform(get("/api/v1/identities").header("X-Environment-Key", apiKey).param("identifier", "user-1"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/flags").header("X-Environment-Key", "ser.missing"))
                .andExpect(status().isUnauthorized());
    }

    private String token(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/users/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password1\",\"first_name\":\"A\",\"last_name\":\"B\"}"))
                .andExpect(status().isCreated()).andReturn();
        return com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.key");
    }

    private long jsonId(MvcResult result) throws Exception {
        Number id = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
