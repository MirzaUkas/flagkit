package com.flagkit.flags;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flagkit.application.CatalogService;
import com.flagkit.application.EvaluationService;
import com.flagkit.domain.ApiException;
import com.flagkit.domain.Domain;
import com.flagkit.engine.Eval;
import com.flagkit.persistence.ConsoleDocRow;
import com.flagkit.persistence.ConsoleStore;
import com.flagkit.security.EnvironmentKeyFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
public class FlagsController {
    private final EvaluationService evaluation;
    private final CatalogService catalog;
    private final ConsoleStore console;
    private final ObjectMapper json;

    public FlagsController(EvaluationService evaluation, CatalogService catalog, ConsoleStore console, ObjectMapper json) {
        this.evaluation = evaluation;
        this.catalog = catalog;
        this.console = console;
        this.json = json;
    }

    @GetMapping("/api/v1/flags")
    public List<Eval.FlagResult> flags(HttpServletRequest request) {
        String consoleKey = (String) request.getAttribute(EnvironmentKeyFilter.CONSOLE_API_KEY);
        if (consoleKey != null) {
            return consoleFlags(consoleKey);
        }
        return evaluation.flags(environmentId(request));
    }

    @GetMapping("/api/v1/identities")
    public IdentityFlags identity(HttpServletRequest request, @RequestParam String identifier) {
        String environmentId = environmentId(request);
        Domain.Identity identity = catalog.upsertIdentity(environmentId, identifier);
        return new IdentityFlags(identity.id(), identity.identifier(), evaluation.flagsForIdentity(environmentId, identity));
    }

    @PostMapping("/api/v1/identities")
    public IdentityFlags upsert(HttpServletRequest request, @RequestBody IdentityBody body) {
        String environmentId = environmentId(request);
        Domain.Identity identity = catalog.upsertIdentity(environmentId, body.identifier());
        if (body.traits() != null) {
            body.traits().forEach((key, value) -> catalog.setTraitDirect(identity.id(), key, value));
        }
        return new IdentityFlags(identity.id(), identity.identifier(), evaluation.flagsForIdentity(environmentId, identity));
    }

    @GetMapping("/api/v1/environment-document")
    public Map<String, Object> document(HttpServletRequest request) {
        return evaluation.document(environmentId(request));
    }

    @PostMapping("/api/v1/analytics/flags")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> analytics(HttpServletRequest request, @RequestBody AnalyticsBody body) {
        evaluation.analytics(environmentId(request), String.valueOf(body.flags()));
        return Map.of("status", "accepted");
    }

    @GetMapping(value = "/api/v1/sse/stream", produces = "text/event-stream")
    public String stream(HttpServletRequest request) {
        environmentId(request);
        return "event: environment_updated\ndata: {\"updated_at\":" + Instant.now().getEpochSecond() + "}\n\n";
    }

    private List<Eval.FlagResult> consoleFlags(String apiKey) {
        List<Eval.FlagResult> flags = new ArrayList<>();
        for (ConsoleDocRow row : console.list("feature-state", "env:" + apiKey)) {
            JsonNode state = read(row.body);
            if (state == null || state.hasNonNull("identity") || state.hasNonNull("feature_segment")) {
                continue;
            }
            long featureId = state.path("feature").asLong(0);
            if (featureId == 0) {
                continue;
            }
            ConsoleDocRow feature = console.doc(featureId).orElse(null);
            if (feature == null) {
                continue;
            }
            JsonNode featureNode = read(feature.body);
            if (featureNode == null) {
                continue;
            }
            String name = featureNode.path("name").asText("");
            if (name.isBlank()) {
                continue;
            }
            flags.add(new Eval.FlagResult(
                    name,
                    state.path("enabled").asBoolean(false),
                    text(state.get("feature_state_value")),
                    "environment",
                    null
            ));
        }
        return flags;
    }

    private JsonNode read(String body) {
        try {
            return json.readTree(body == null ? "{}" : body);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String text(JsonNode node) {
        if (node == null || node.isNull()) {
            return "";
        }
        return node.isValueNode() ? node.asText() : node.toString();
    }

    private static String environmentId(HttpServletRequest request) {
        String id = (String) request.getAttribute(EnvironmentKeyFilter.ENVIRONMENT_ID);
        if (id == null) {
            throw ApiException.unauthorized("unauthorized");
        }
        return id;
    }

    public record IdentityBody(String identifier, Map<String, String> traits) {
    }

    public record IdentityFlags(String identityId, String identifier, List<Eval.FlagResult> flags) {
    }

    public record AnalyticsBody(Map<String, Integer> flags) {
    }
}
