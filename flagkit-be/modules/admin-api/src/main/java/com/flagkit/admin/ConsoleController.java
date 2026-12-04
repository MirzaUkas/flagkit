package com.flagkit.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.flagkit.application.CallbackDelivery;
import com.flagkit.application.Tokens;
import com.flagkit.domain.ApiException;
import com.flagkit.persistence.ConsoleDocRow;
import com.flagkit.persistence.ConsoleStore;
import com.flagkit.persistence.ConsoleUserRow;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@RestController
public class ConsoleController {
    private static final List<String> PERMISSIONS = List.of(
            "VIEW_PROJECT", "CREATE_ENVIRONMENT", "DELETE_FEATURE", "CREATE_FEATURE", "EDIT_FEATURE",
            "MANAGE_SEGMENTS", "VIEW_AUDIT_LOG", "CREATE_CHANGE_REQUEST", "APPROVE_CHANGE_REQUEST",
            "UPDATE_FEATURE_STATE", "MANAGE_IDENTITIES", "VIEW_IDENTITIES", "UPDATE_FEATURE_STATE_VALUE",
            "MANAGE_SEGMENT_OVERRIDES", "ADMIN");

    private final ConsoleStore store;
    private final Tokens tokens;
    private final CallbackDelivery callbacks;
    private final ObjectMapper json;
    private final PasswordEncoder passwords = new BCryptPasswordEncoder();

    public ConsoleController(ConsoleStore store, Tokens tokens, CallbackDelivery callbacks, ObjectMapper json) {
        this.store = store;
        this.tokens = tokens;
        this.callbacks = callbacks;
        this.json = json;
    }

    @GetMapping({"/version", "/version/"})
    public Map<String, Object> version() {
        return Map.of("backend", Map.of(
                "is_saas", false,
                "is_enterprise", true,
                "has_email_provider", true,
                "image_tag", "flagkit",
                "ci_commit_sha", "flagkit"));
    }

    @RequestMapping("/api/v1/**")
    public ResponseEntity<JsonNode> handle(HttpServletRequest request, @RequestBody(required = false) JsonNode body)
            throws Exception {
        String uri = request.getRequestURI();
        if (!uri.startsWith("/api/v1/")) {
            throw ApiException.missing("not found");
        }
        String rest = uri.substring("/api/v1/".length());
        if (rest.endsWith("/")) {
            rest = rest.substring(0, rest.length() - 1);
        }
        String[] path = rest.isEmpty() ? new String[0] : rest.split("/");
        String method = request.getMethod().toUpperCase(Locale.ROOT);
        JsonNode payload = body == null || body.isNull() ? json.createObjectNode() : body;
        if (path.length == 0) {
            throw ApiException.missing("not found");
        }
        return switch (path[0]) {
            case "auth" -> auth(method, path, payload, request);
            case "organisations" -> organisations(method, path, payload, request);
            case "projects" -> projects(method, path, payload, request);
            case "environments" -> environments(method, path, payload, request);
            case "features" -> features(method, path, payload, request);
            case "audit" -> ok(page(store.list("audit", null)));
            case "metadata" -> metadata(method, path, payload);
            case "admin" -> admin(path);
            case "onboarding" -> ok(json.createObjectNode());
            case "webhooks" -> ok(json.createObjectNode().put("detail", "accepted"));
            case "environment-feature-versions" -> featureVersionDocument(path);
            default -> generic(method, path, payload, null);
        };
    }

    private ResponseEntity<JsonNode> auth(String method, String[] path, JsonNode body, HttpServletRequest request) throws Exception {
        if (path.length >= 2 && "login".equals(path[1]) && "POST".equals(method)) {
            ConsoleUserRow user = store.userByEmail(text(body, "email"))
                    .orElseThrow(() -> ApiException.unauthorized("unauthorized"));
            if (!passwords.matches(text(body, "password"), user.passwordHash)) {
                throw ApiException.unauthorized("unauthorized");
            }
            return ok(json.createObjectNode().put("key", tokens.issue(Long.toString(user.id))));
        }
        if (path.length >= 2 && "users".equals(path[1]) && path.length == 2 && "POST".equals(method)) {
            if (text(body, "email").isBlank() || text(body, "password").length() < 8) {
                throw ApiException.bad("email and password of at least 8 characters are required");
            }
            if (store.userByEmail(text(body, "email")).isPresent()) {
                throw ApiException.bad("email already registered");
            }
            ConsoleUserRow user = store.insertUser(text(body, "email"), passwords.encode(text(body, "password")),
                    text(body, "first_name"), text(body, "last_name"));
            ObjectNode response = userNode(user);
            response.put("key", tokens.issue(Long.toString(user.id)));
            return created(response);
        }
        if (path.length >= 3 && "users".equals(path[1]) && "me".equals(path[2])) {
            ConsoleUserRow user = store.user(userId()).orElseThrow(() -> ApiException.unauthorized("unauthorized"));
            if (path.length >= 4 && "onboarding".equals(path[3])) {
                return ok(onboarding());
            }
            if ("PUT".equals(method) || "PATCH".equals(method)) {
                if (body.has("first_name")) {
                    user.firstName = text(body, "first_name");
                }
                if (body.has("last_name")) {
                    user.lastName = text(body, "last_name");
                }
                store.updateUser(user);
            }
            return ok(userNode(user));
        }
        if (path.length >= 3 && "mfa".equals(path[1])) {
            return ok(json.createArrayNode());
        }
        if (path.length >= 2 && "saml".equals(path[1])) {
            return saml(method, path, body, request);
        }
        if ("POST".equals(method) || "PUT".equals(method)) {
            return ok(json.createObjectNode().put("detail", "ok"));
        }
        return ok(json.createObjectNode());
    }

    private ResponseEntity<JsonNode> organisations(String method, String[] path, JsonNode body, HttpServletRequest request)
            throws Exception {
        long userId = userId();
        if (path.length == 1) {
            if ("POST".equals(method)) {
                return created(createOrganisation(userId, text(body, "name")));
            }
            ArrayNode results = json.createArrayNode();
            for (ConsoleDocRow row : store.list("organisation", null)) {
                if (store.member(userId, row.id)) {
                    results.add(read(row));
                }
            }
            return ok(page(results));
        }
        if ("permissions".equals(path[1])) {
            return ok(permissionCatalog());
        }
        long orgId = Long.parseLong(path[1]);
        if (!store.member(userId, orgId)) {
            throw ApiException.denied("denied");
        }
        if (path.length == 2) {
            ConsoleDocRow row = organisation(orgId);
            if ("DELETE".equals(method)) {
                store.delete(row);
                return noContent();
            }
            if ("PUT".equals(method) || "PATCH".equals(method)) {
                ObjectNode node = read(row);
                merge(node, body);
                node.put("id", orgId);
                store.update(row, node.toString(), null);
                return ok(node);
            }
            return ok(read(row));
        }
        if (path.length >= 3 && "my-permissions".equals(path[2])) {
            return ok(myPermissions());
        }
        if (path.length >= 3 && "users".equals(path[2]) && path.length == 3 && "GET".equals(method)) {
            return ok(organisationUsers(orgId));
        }
        if (path.length >= 3 && "invite-links".equals(path[2]) && path.length == 3) {
            return inviteLinks(method, orgId, body);
        }
        if (path.length >= 4 && "groups".equals(path[2]) && "summaries".equals(path[3]) && "GET".equals(method)) {
            return ok(groupSummaries(orgId));
        }
        if (path.length == 3 && "invite".equals(path[2]) && "POST".equals(method)) {
            return created(createInvites(orgId, userId, body));
        }
        if (path.length >= 3 && "scim".equals(path[2])) {
            return scim(method, orgId, path);
        }
        if (path.length >= 4 && "metadata-model-fields".equals(path[2])
                && "supported-content-types".equals(path[3]) && "GET".equals(method)) {
            return ok(contentTypes());
        }
        if (path.length >= 3 && "get-subscription-metadata".equals(path[2])) {
            return ok(subscriptionMeta());
        }
        if (path.length >= 3 && "usage-data".equals(path[2])) {
            return ok(json.createArrayNode());
        }
        if (path.length >= 3 && "licence".equals(path[2])) {
            return ok(json.createObjectNode().put("organisation", orgId));
        }
        if (path.length >= 3 && "integrations".equals(path[2])) {
            return integrations(method, "organisation:" + orgId, path, 2, body);
        }
        return nested(method, "organisation:" + orgId, path, 2, body, request);
    }

    private ResponseEntity<JsonNode> projects(String method, String[] path, JsonNode body, HttpServletRequest request)
            throws Exception {
        long userId = userId();
        if (path.length == 1) {
            if ("POST".equals(method)) {
                long orgId = body.path("organisation").asLong();
                if (!store.member(userId, orgId)) {
                    throw ApiException.denied("denied");
                }
                return created(createProject(userId, orgId, text(body, "name")));
            }
            String org = request.getParameter("organisation");
            if (org != null && !store.member(userId, Long.parseLong(org))) {
                throw ApiException.denied("denied");
            }
            ArrayNode results = json.createArrayNode();
            for (ConsoleDocRow row : store.list("project", org == null ? null : "org:" + org)) {
                results.add(projectSummary(read(row)));
            }
            return ok(results);
        }
        if ("permissions".equals(path[1])) {
            return ok(permissionCatalog());
        }
        long projectId = Long.parseLong(path[1]);
        ConsoleDocRow project = projectRow(projectId, userId);
        if (path.length == 2) {
            if ("DELETE".equals(method)) {
                store.delete(project);
                return noContent();
            }
            if ("PUT".equals(method) || "PATCH".equals(method)) {
                ObjectNode node = read(project);
                merge(node, body);
                node.put("id", projectId);
                store.update(project, node.toString(), null);
                return ok(withEnvironments(node));
            }
            return ok(withEnvironments(read(project)));
        }
        if ("my-permissions".equals(path[2])) {
            return ok(myPermissions());
        }
        if ("user-permissions".equals(path[2])) {
            return ok(page(json.createArrayNode()));
        }
        if ("features".equals(path[2])) {
            return projectFeatures(method, projectId, path, body, request);
        }
        if ("feature-health".equals(path[2])) {
            return ok(json.createArrayNode());
        }
        if ("integrations".equals(path[2])) {
            return integrations(method, "project:" + projectId, path, 2, body);
        }
        return nested(method, "project:" + projectId, path, 2, body, request);
    }

    private ResponseEntity<JsonNode> environments(String method, String[] path, JsonNode body, HttpServletRequest request)
            throws Exception {
        long userId = userId();
        if (path.length == 1) {
            if ("POST".equals(method)) {
                long projectId = body.path("project").asLong();
                projectRow(projectId, userId);
                return created(createEnvironment(userId, projectId, text(body, "name")));
            }
            String project = request.getParameter("project");
            if (project != null) {
                projectRow(Long.parseLong(project), userId);
            }
            return ok(page(nodes(store.list("environment", project == null ? null : "project:" + project))));
        }
        if ("permissions".equals(path[1])) {
            return ok(permissionCatalog());
        }
        ConsoleDocRow environment = environmentRow(path[1], userId);
        if (path.length == 2) {
            if ("DELETE".equals(method)) {
                store.delete(environment);
                return noContent();
            }
            if ("PUT".equals(method) || "PATCH".equals(method)) {
                ObjectNode node = read(environment);
                merge(node, body);
                keepIdentity(node, environment);
                store.update(environment, node.toString(), node.path("api_key").asText());
                return ok(node);
            }
            return ok(read(environment));
        }
        if ("my-permissions".equals(path[2]) || path[2].endsWith("permissions")) {
            return ok(myPermissions());
        }
        if ("metrics".equals(path[2])) {
            ObjectNode environmentNode = read(environment);
            String apiKey = environmentNode.path("api_key").asText();
            int enabled = 0;
            int segmentOverrides = 0;
            for (ConsoleDocRow row : store.list("feature-state", "env:" + apiKey)) {
                ObjectNode state = read(row);
                if (state.has("feature_segment") && !state.path("feature_segment").isNull()) {
                    segmentOverrides++;
                } else if (!state.hasNonNull("identity") && state.path("enabled").asBoolean(false)) {
                    enabled++;
                }
            }
            int identityOverrides = 0;
            for (ConsoleDocRow identity : store.list("identity", "env:" + apiKey)) {
                identityOverrides += store.list("feature-state", "identities:" + identity.id).size();
            }
            int openChangeRequests = 0;
            for (ConsoleDocRow row : store.list("change-request", null)) {
                ObjectNode requestNode = read(row);
                if (!requestNode.path("committed").asBoolean(false)) {
                    openChangeRequests++;
                }
            }
            ObjectNode metrics = json.createObjectNode();
            metrics.put("id", environmentNode.path("id").asLong());
            metrics.put("name", environmentNode.path("name").asText());
            metrics.put("api_calls_30d", 0);
            metrics.put("flag_evaluations_30d", 0);
            ArrayNode metricList = metrics.putArray("metrics");
            metric(metricList, "enabled_features", "Enabled features", enabled);
            metric(metricList, "identity_overrides", "Identity overrides", identityOverrides);
            metric(metricList, "open_change_requests", "Open change requests", openChangeRequests);
            metric(metricList, "segment_overrides", "Segment overrides", segmentOverrides);
            return ok(metrics);
        }
        if ("onboarding-status".equals(path[2])) {
            return ok(json.createObjectNode().put("tasks_completed", 0));
        }
        if ("feature-lifecycle-counts".equals(path[2])) {
            return ok(json.createObjectNode());
        }
        if ("featurestates".equals(path[2])) {
            return featureStates(method, environment, path, body, request);
        }
        if (path.length >= 5 && "features".equals(path[2]) && "create-segment-override".equals(path[4]) && "POST".equals(method)) {
            return created(createSegmentOverride(environment, Long.parseLong(path[3]), body));
        }
        if (path.length >= 5 && "features".equals(path[2]) && "versions".equals(path[4])) {
            return featureVersions(method, environment, Long.parseLong(path[3]), path, body, request);
        }
        String environmentKey = read(environment).path("api_key").asText();
        if ("webhooks".equals(path[2]) && path.length == 3 && "GET".equals(method)) {
            return ok(nodes(store.list("webhook", "env:" + environmentKey)));
        }
        if ("api-keys".equals(path[2])) {
            return apiKeys(method, environmentKey, path, body);
        }
        if ("warehouse-connections".equals(path[2]) && path.length == 3) {
            String parent = "env:" + environmentKey;
            if ("POST".equals(method)) {
                ObjectNode node = body != null && body.isObject() ? (ObjectNode) body.deepCopy() : json.createObjectNode();
                node.put("warehouse_type", node.path("warehouse_type").asText("flagsmith"));
                node.put("status", "connected");
                node.put("name", node.path("name").asText("Flagkit"));
                node.putNull("status_detail");
                if (!node.has("config") || node.get("config").isNull()) {
                    node.set("config", json.createObjectNode());
                }
                node.put("total_events_received", 0);
                node.put("unique_events_count", 0);
                return created(saveNew("warehouse-connection", parent, node));
            }
            return ok(nodes(store.list("warehouse-connection", parent)));
        }
        if ("create-change-request".equals(path[2]) && "POST".equals(method)) {
            return created(createChangeRequest(environmentKey, read(environment), body));
        }
        if ("list-change-requests".equals(path[2]) && "GET".equals(method)) {
            return ok(page(listChangeRequests(environmentKey, request)));
        }
        if ("integrations".equals(path[2])) {
            return integrations(method, "env:" + environmentKey, path, 2, body);
        }
        return nested(method, "env:" + environmentKey, path, 2, body, request);
    }

    private ResponseEntity<JsonNode> featureVersions(String method, ConsoleDocRow environment, long featureId,
                                                      String[] path, JsonNode body, HttpServletRequest request) throws Exception {
        ObjectNode env = read(environment);
        String apiKey = env.path("api_key").asText();
        if (path.length == 5 && "POST".equals(method)) {
            ObjectNode version = body != null && body.isObject() ? (ObjectNode) body.deepCopy() : json.createObjectNode();
            String uuid = UUID.randomUUID().toString();
            String previous = previousVersion(apiKey, featureId);
            version.put("uuid", uuid);
            version.put("feature", featureId);
            version.put("environment", env.path("id").asLong());
            version.put("published", version.path("publish_immediately").asBoolean(true));
            version.put("created_at", Instant.now().toString());
            if (!version.hasNonNull("live_from") || version.path("live_from").asText().isBlank()) {
                version.put("live_from", version.path("created_at").asText());
            }
            version.put("created_by", userId());
            if (version.path("published").asBoolean(false)) {
                version.put("published_by", userId());
            } else {
                version.putNull("published_by");
            }
            if (previous == null) {
                version.putNull("previous_version_uuid");
            } else {
                version.put("previous_version_uuid", previous);
            }
            ArrayNode states = json.createArrayNode();
            appendVersionStates(states, version.get("feature_states_to_create"));
            appendVersionStates(states, version.get("feature_states_to_update"));
            version.set("feature_states", states);
            if (version.path("published").asBoolean(false)) {
                publishVersionStates(env, featureId, states);
            }
            ObjectNode saved = saveNew("feature-version", "env:" + apiKey, version);
            saved.put("uuid", uuid);
            prepareVersion(saved);
            return created(saved);
        }
        if (path.length == 5 && "GET".equals(method)) {
            boolean liveOnly = request != null && "true".equals(request.getParameter("is_live"));
            ArrayNode results = json.createArrayNode();
            for (ConsoleDocRow row : store.list("feature-version", "env:" + apiKey)) {
                ObjectNode node = read(row);
                if (node.path("feature").asLong() != featureId) {
                    continue;
                }
                if (liveOnly && !node.path("published").asBoolean(false)) {
                    continue;
                }
                prepareVersion(node);
                results.add(node);
            }
            return ok(page(sortNewest(results)));
        }
        if (path.length >= 7 && "featurestates".equals(path[6]) && "GET".equals(method)) {
            return ok(versionFeatureStates(path[5]));
        }
        if (path.length >= 7 && "publish".equals(path[6]) && "POST".equals(method)) {
            ConsoleDocRow row = versionRow(path[5]);
            if (row == null) {
                throw ApiException.missing("feature version");
            }
            ObjectNode version = read(row);
            publishVersionStates(env, featureId, version.withArray("feature_states"));
            version.put("published", true);
            version.put("published_at", Instant.now().toString());
            version.put("published_by", userId());
            prepareVersion(version);
            store.update(row, version.toString(), null);
            return ok(version);
        }
        return ok(page(json.createArrayNode()));
    }

    private ResponseEntity<JsonNode> featureVersionDocument(String[] path) throws Exception {
        if (path.length < 2) {
            return ok(page(json.createArrayNode()));
        }
        ConsoleDocRow row = versionRow(path[1]);
        if (row == null) {
            throw ApiException.missing("feature version");
        }
        ObjectNode version = read(row);
        prepareVersion(version);
        return ok(version);
    }

    private void prepareVersion(ObjectNode version) {
        if (!version.hasNonNull("live_from") || version.path("live_from").asText().isBlank()) {
            version.put("live_from", version.path("created_at").asText(Instant.now().toString()));
        }
        if (!version.has("published_by")) {
            version.putNull("published_by");
        }
        if (!version.has("created_by")) {
            version.putNull("created_by");
        }
        version.put("is_live", version.path("published").asBoolean(false));
    }

    private ArrayNode sortNewest(ArrayNode results) {
        java.util.List<JsonNode> nodes = new java.util.ArrayList<>();
        results.forEach(nodes::add);
        nodes.sort((left, right) -> right.path("created_at").asText("").compareTo(left.path("created_at").asText("")));
        ArrayNode sorted = json.createArrayNode();
        nodes.forEach(sorted::add);
        return sorted;
    }

    private String previousVersion(String apiKey, long featureId) throws Exception {
        String previous = null;
        String created = "";
        for (ConsoleDocRow row : store.list("feature-version", "env:" + apiKey)) {
            ObjectNode node = read(row);
            if (node.path("feature").asLong() != featureId) {
                continue;
            }
            String at = node.path("created_at").asText("");
            if (previous == null || at.compareTo(created) > 0) {
                previous = node.path("uuid").asText(null);
                created = at;
            }
        }
        return previous;
    }

    private void appendVersionStates(ArrayNode states, JsonNode incoming) {
        if (incoming == null || !incoming.isArray()) {
            return;
        }
        for (JsonNode state : incoming) {
            if (!(state instanceof ObjectNode object)) {
                continue;
            }
            if (!object.has("feature_state_value")) {
                object.put("feature_state_value", "");
            }
            if (!object.has("multivariate_feature_state_values")) {
                object.putArray("multivariate_feature_state_values");
            }
            states.add(object);
        }
    }

    private void publishVersionStates(ObjectNode environment, long featureId, ArrayNode states) throws Exception {
        for (JsonNode incoming : states) {
            if (incoming instanceof ObjectNode object) {
                if (object.path("feature").asLong() == 0) {
                    object.put("feature", featureId);
                }
                if (object.path("environment").asLong() == 0) {
                    object.put("environment", environment.path("id").asLong());
                }
            }
            applyCommittedFeatureState(incoming);
        }
    }

    private ObjectNode versionBySha(String sha) throws Exception {
        ConsoleDocRow row = versionRow(sha);
        return row == null ? null : read(row);
    }

    private ConsoleDocRow versionRow(String sha) throws Exception {
        for (ConsoleDocRow row : store.list("feature-version", null)) {
            ObjectNode node = read(row);
            if (sha.equals(node.path("uuid").asText())) {
                return row;
            }
        }
        return null;
    }

    private ArrayNode versionFeatureStates(String sha) throws Exception {
        ObjectNode version = versionBySha(sha);
        if (version == null || !version.has("feature_states")) {
            return json.createArrayNode();
        }
        return (ArrayNode) version.get("feature_states");
    }

    private ObjectNode createChangeRequest(String environmentKey, ObjectNode environment, JsonNode body) throws Exception {
        ObjectNode node = body != null && body.isObject() ? (ObjectNode) body.deepCopy() : json.createObjectNode();
        node.put("environment", environment.path("id").asLong());
        node.put("committed", false);
        node.putArray("environment_feature_versions");
        if (!node.has("title") || node.path("title").asText().isBlank()) {
            node.put("title", "Change request");
        }
        if (!node.has("feature_states") || !node.get("feature_states").isArray()) {
            node.putArray("feature_states");
        }
        for (JsonNode state : node.withArray("feature_states")) {
            if (state instanceof ObjectNode object && !object.has("multivariate_feature_state_values")) {
                object.putArray("multivariate_feature_state_values");
            }
        }
        node.putArray("approvals");
        if (body != null && body.has("approvals") && body.get("approvals").isArray()) {
            node.set("approvals", body.get("approvals"));
        }
        return saveNew("change-request", "env:" + environmentKey, node);
    }

    private ArrayNode listChangeRequests(String environmentKey, HttpServletRequest request) throws Exception {
        String committed = request == null ? null : request.getParameter("committed");
        ArrayNode results = json.createArrayNode();
        for (ConsoleDocRow row : store.list("change-request", "env:" + environmentKey)) {
            ObjectNode node = read(row);
            if (committed != null && node.path("committed").asBoolean(false) != Boolean.parseBoolean(committed)) {
                continue;
            }
            if (!node.has("feature_states")) {
                node.putArray("feature_states");
            }
            results.add(node);
        }
        return results;
    }

    private ResponseEntity<JsonNode> features(String method, String[] path, JsonNode body, HttpServletRequest request)
            throws Exception {
        userId();
        if (path.length >= 2 && "featurestates".equals(path[1]) && "GET".equals(method)) {
            String environmentKey = request == null ? null : request.getParameter("environment");
            String featureFilter = request == null ? null : request.getParameter("feature");
            if (environmentKey != null) {
                return ok(page(environmentFeatureStates(environmentKey, featureFilter)));
            }
            ArrayNode identityStates = json.createArrayNode();
            for (ConsoleDocRow row : store.list("feature-state", null)) {
                ObjectNode node = read(row);
                if (!node.hasNonNull("identity")) {
                    continue;
                }
                attachIdentity(node);
                identityStates.add(node);
            }
            return ok(page(identityStates));
        }
        if (path.length >= 2 && "feature-segments".equals(path[1])) {
            if (path.length == 2 && "GET".equals(method)) {
                return ok(page(featureSegments(request)));
            }
            if (path.length == 2 && "POST".equals(method)) {
                return created(saveNew("feature-segment", null, body));
            }
            if (path.length >= 3 && isId(path[2])) {
                return document(method, "feature-segment", Long.parseLong(path[2]), body);
            }
        }
        if (path.length >= 3 && "workflows".equals(path[1])) {
            return nested(method, "workflow", path, 2, body, null);
        }
        return generic(method, path, body, null);
    }

    private ResponseEntity<JsonNode> projectFeatures(String method, long projectId, String[] path, JsonNode body,
                                                     HttpServletRequest request) throws Exception {
        if (path.length == 3 && "GET".equals(method)) {
            String environmentKey = request.getParameter("environment");
            ArrayNode results = json.createArrayNode();
            for (ConsoleDocRow row : store.list("feature", "project:" + projectId)) {
                ObjectNode feature = read(row);
                if (environmentKey != null) {
                    long featureId = feature.path("id").asLong();
                    JsonNode state = featureState(environmentKey, featureId);
                    if (state == null || state.isNull()) {
                        ConsoleDocRow environment = environmentDocument(environmentKey);
                        if (environment != null) {
                            createFeatureState(read(environment), feature);
                            state = featureState(environmentKey, featureId);
                        }
                    }
                    feature.set("environment_feature_state", state == null ? json.nullNode() : state);
                }
                results.add(feature);
            }
            return ok(page(results));
        }
        if (path.length == 3 && "POST".equals(method)) {
            return created(createFeature(projectId, body));
        }
        if (path.length >= 5 && "mv-options".equals(path[4])) {
            return multivariate(method, Long.parseLong(path[3]), path, body);
        }
        if (path.length >= 4) {
            long featureId = Long.parseLong(path[3]);
            if (path.length == 4) {
                return document(method, "feature", featureId, body);
            }
            return nested(method, "feature:" + featureId, path, 4, body, request);
        }
        return ok(page(json.createArrayNode()));
    }

    private ResponseEntity<JsonNode> multivariate(String method, long featureId, String[] path, JsonNode body) throws Exception {
        ConsoleDocRow feature = store.doc(featureId).orElseThrow(() -> ApiException.missing("feature"));
        ObjectNode node = read(feature);
        ArrayNode options = node.withArray("multivariate_options");
        if (path.length == 5 && "POST".equals(method)) {
            ObjectNode option = body.isObject() ? (ObjectNode) body.deepCopy() : json.createObjectNode();
            option.put("id", options.size() + 1);
            option.put("uuid", UUID.randomUUID().toString());
            if (!option.has("default_percentage_allocation")) {
                option.put("default_percentage_allocation", 0);
            }
            options.add(option);
            store.update(feature, node.toString(), null);
            return created(option);
        }
        store.update(feature, node.toString(), null);
        return ok(node);
    }

    private ResponseEntity<JsonNode> featureStates(String method, ConsoleDocRow environment, String[] path, JsonNode body,
                                                   HttpServletRequest request) throws Exception {
        String apiKey = read(environment).path("api_key").asText();
        if (path.length == 3) {
            boolean anyIdentity = request != null && request.getParameter("anyIdentity") != null;
            String featureFilter = request == null ? null : request.getParameter("feature");
            ArrayNode results = json.createArrayNode();
            for (ConsoleDocRow row : store.list("feature-state", "env:" + apiKey)) {
                ObjectNode node = read(row);
                if (anyIdentity && !node.hasNonNull("identity")) {
                    continue;
                }
                if (featureFilter != null && node.path("feature").asLong() != Long.parseLong(featureFilter)) {
                    continue;
                }
                attachIdentity(node);
                results.add(node);
            }
            if (anyIdentity) {
                for (ConsoleDocRow identity : store.list("identity", "env:" + apiKey)) {
                    for (ConsoleDocRow row : store.list("feature-state", "identities:" + identity.id)) {
                        ObjectNode node = read(row);
                        if (featureFilter != null && node.path("feature").asLong() != Long.parseLong(featureFilter)) {
                            continue;
                        }
                        attachIdentity(node);
                        results.add(node);
                    }
                }
            }
            return ok(page(results));
        }
        long stateId = Long.parseLong(path[3]);
        ConsoleDocRow row = store.doc(stateId).orElseThrow(() -> ApiException.missing("feature state"));
        if ("PUT".equals(method) || "PATCH".equals(method)) {
            ObjectNode node = read(row);
            merge(node, body);
            node.put("id", stateId);
            node.put("updated_at", Instant.now().toString());
            store.update(row, node.toString(), null);
            recordAudit("Updated feature state " + stateId, node.path("project").asLong(0));
            callbacks.notifyChange(apiKey, "feature_state");
            return ok(node);
        }
        return ok(read(row));
    }

    private ResponseEntity<JsonNode> metadata(String method, String[] path, JsonNode body) throws Exception {
        userId();
        if (path.length >= 2 && "fields".equals(path[1])) {
            if (path.length == 2 && "POST".equals(method)) {
                return created(saveNew("metadata-field", null, body));
            }
            if (path.length == 2) {
                return ok(page(nodes(store.list("metadata-field", null))));
            }
            if (path.length >= 3 && !"GET".equals(method) && path[2].chars().allMatch(Character::isDigit)) {
                return document(method, "metadata-field", Long.parseLong(path[2]), body);
            }
        }
        return ok(page(json.createArrayNode()));
    }

    private ResponseEntity<JsonNode> integrations(String method, String parent, String[] path, int index, JsonNode body)
            throws Exception {
        if (index + 1 >= path.length) {
            return ok(json.createArrayNode());
        }
        String key = path[index + 1];
        if (index + 2 == path.length) {
            if ("POST".equals(method)) {
                ObjectNode node = body != null && body.isObject() ? (ObjectNode) body.deepCopy() : json.createObjectNode();
                node.put("integration", key);
                ObjectNode saved = saveNew(key, parent, node);
                mirrorWebhook(key, parent, saved);
                recordAudit("Created integration " + key, 0);
                return created(saved);
            }
            ArrayNode results = nodes(store.list(key, parent));
            if ("github".equals(key)) {
                return ok(page(results));
            }
            return ok(results);
        }
        if (index + 3 == path.length && isId(path[index + 2])) {
            ResponseEntity<JsonNode> response = document(method, key, Long.parseLong(path[index + 2]), body);
            mirrorWebhook(key, parent, response.getBody());
            return response;
        }
        return ok(page(json.createArrayNode()));
    }

    private void mirrorWebhook(String key, String parent, JsonNode saved) throws Exception {
        if (!"webhook".equals(key) || saved == null || saved.isNull()) {
            return;
        }
        String url = saved.path("url").asText("");
        if (url.isBlank()) {
            return;
        }
        for (ConsoleDocRow row : store.list("webhook", parent)) {
            if (url.equals(read(row).path("url").asText())) {
                registerCallback(parent, url);
                return;
            }
        }
        ObjectNode hook = json.createObjectNode();
        hook.put("url", url);
        hook.put("secret", saved.path("secret").asText(""));
        hook.put("enabled", true);
        saveNew("webhook", parent, hook);
        registerCallback(parent, url);
    }

    private void registerCallback(String parent, String url) {
        if (parent != null && parent.startsWith("env:") && url != null && !url.isBlank()) {
            callbacks.register(parent.substring("env:".length()), url);
        }
    }

    private ResponseEntity<JsonNode> nested(String method, String parent, String[] path, int index, JsonNode body,
                                            HttpServletRequest request) throws Exception {
        if (index >= path.length) {
            return ok(json.createObjectNode());
        }
        String head = path[index];
        if ("featurestates".equals(head) && index + 1 < path.length && "all".equals(path[index + 1]) && "GET".equals(method)) {
            return ok(identityFlags(path));
        }
        if (index == path.length - 1) {
            if ("GET".equals(method)) {
                if ("webhooks".equals(head)) {
                    return ok(nodes(store.list(kind(head), parent)));
                }
                return ok(page(nodes(store.list(kind(head), parent))));
            }
            if ("POST".equals(method)) {
                ObjectNode saved = saveNew(kind(head), parent, body);
                if ("webhook".equals(kind(head))) {
                    registerCallback(parent, saved.path("url").asText(""));
                }
                recordAudit("Created " + head, 0);
                return created(saved);
            }
        }
        if (index + 1 < path.length && isId(path[index + 1])) {
            long id = Long.parseLong(path[index + 1]);
            if (index + 2 < path.length) {
                String child = path[index + 2];
                boolean terminalAction = index + 3 == path.length && !isCollection(child);
                if (terminalAction && ("POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method))) {
                    return applyAction(kind(head), id, child, body);
                }
                return nested(method, head + ":" + id, path, index + 2, body, request);
            }
            return document(method, kind(head), id, body);
        }
        return generic(method, path, body, parent);
    }

    private ResponseEntity<JsonNode> generic(String method, String[] path, JsonNode body, String parent) throws Exception {
        userId();
        String kind = kind(path[0]);
        if (path.length == 1) {
            if ("POST".equals(method)) {
                return created(saveNew(kind, parent, body));
            }
            return ok(page(nodes(store.list(kind, parent))));
        }
        if (isId(path[path.length - 1])) {
            return document(method, kind(path[path.length - 2]), Long.parseLong(path[path.length - 1]), body);
        }
        if ("POST".equals(method)) {
            return created(saveNew(kind(path[path.length - 1]), parent, body));
        }
        return ok(page(json.createArrayNode()));
    }

    private ResponseEntity<JsonNode> document(String method, String kind, long id, JsonNode body) throws Exception {
        ConsoleDocRow row = store.doc(id).orElseThrow(() -> ApiException.missing(kind));
        if ("DELETE".equals(method)) {
            store.delete(row);
            return noContent();
        }
        if ("PUT".equals(method) || "PATCH".equals(method)) {
            ObjectNode node = read(row);
            merge(node, body);
            node.put("id", id);
            store.update(row, node.toString(), null);
            return ok(node);
        }
        return ok(read(row));
    }

    private ObjectNode createOrganisation(long userId, String name) throws Exception {
        ObjectNode node = json.createObjectNode();
        node.put("name", name.isBlank() ? "Organisation" : name);
        node.put("created_date", Instant.now().toString());
        node.putNull("webhook_notification_email");
        node.put("num_seats", 1);
        node.set("subscription", subscription());
        node.put("role", "ADMIN");
        node.put("persist_trait_data", true);
        node.put("block_access_to_admin", false);
        node.put("restrict_project_create_to_admin", false);
        ConsoleDocRow row = store.insert("organisation", null, userId, null, node.toString());
        node.put("id", row.id);
        store.update(row, node.toString(), "org:" + row.id);
        ObjectNode membership = json.createObjectNode();
        membership.put("organisation", row.id);
        membership.put("role", "ADMIN");
        membership.put("user", userId);
        store.insert("membership", "user:" + userId, userId, "org:" + row.id, membership.toString());
        return node;
    }

    private ObjectNode createProject(long userId, long orgId, String name) throws Exception {
        ObjectNode node = json.createObjectNode();
        node.put("name", name.isBlank() ? "Project" : name);
        node.put("uuid", UUID.randomUUID().toString());
        node.put("organisation", orgId);
        node.put("hide_disabled_flags", false);
        node.put("enable_dynamo_db", false);
        node.put("migration_status", "NOT_APPLICABLE");
        node.putNull("minimum_change_request_approvals");
        node.put("use_edge_identities", false);
        node.put("show_edge_identity_overrides_for_feature", false);
        node.put("prevent_flag_defaults", false);
        node.put("enforce_feature_owners", false);
        node.put("enable_realtime_updates", false);
        node.put("max_segments_allowed", 1000);
        node.put("max_features_allowed", 1000);
        node.put("max_segment_overrides_allowed", 1000);
        node.put("only_allow_lower_case_feature_names", false);
        node.putNull("feature_name_regex");
        node.putArray("environments");
        ConsoleDocRow row = store.insert("project", "org:" + orgId, userId, null, node.toString());
        node.put("id", row.id);
        store.update(row, node.toString(), null);
        return node;
    }

    private ObjectNode createEnvironment(long userId, long projectId, String name) throws Exception {
        ObjectNode node = json.createObjectNode();
        node.put("name", name.isBlank() ? "Development" : name);
        node.put("is_creating", false);
        node.put("api_key", "ser." + HexFormat.of().formatHex(UUID.randomUUID().toString().getBytes()).substring(0, 20));
        node.put("project", projectId);
        node.putNull("minimum_change_request_approvals");
        node.put("allow_client_traits", true);
        node.put("hide_sensitive_data", false);
        node.put("use_v2_feature_versioning", false);
        node.putArray("metadata");
        node.put("use_identity_overrides_in_local_eval", false);
        node.put("use_identity_composite_key_for_hashing", false);
        node.put("hide_disabled_flags", false);
        node.put("use_mv_v2_evaluation", true);
        node.put("show_disabled_flags", false);
        ConsoleDocRow row = store.insert("environment", "project:" + projectId, userId, null, node.toString());
        node.put("id", row.id);
        store.update(row, node.toString(), node.path("api_key").asText());
        for (ConsoleDocRow feature : store.list("feature", "project:" + projectId)) {
            createFeatureState(node, read(feature));
        }
        return node;
    }

    private ObjectNode createFeature(long projectId, JsonNode body) throws Exception {
        ObjectNode node = body.isObject() ? (ObjectNode) body.deepCopy() : json.createObjectNode();
        node.put("project", projectId);
        node.put("uuid", UUID.randomUUID().toString());
        node.put("created_date", Instant.now().toString());
        if (!node.has("type")) {
            node.put("type", "STANDARD");
        }
        node.put("is_archived", false);
        node.put("is_num_identity_overrides_complete", true);
        node.put("num_identity_overrides", 0);
        node.put("num_segment_overrides", 0);
        if (!node.has("multivariate_options")) {
            node.putArray("multivariate_options");
        }
        if (!node.has("owners")) {
            node.putArray("owners");
        }
        if (!node.has("group_owners")) {
            node.putArray("group_owners");
        }
        if (!node.has("metadata")) {
            node.putArray("metadata");
        }
        if (!node.has("tags")) {
            node.putArray("tags");
        }
        if (!node.has("code_references_counts")) {
            node.putArray("code_references_counts");
        }
        if (!node.has("default_enabled")) {
            node.put("default_enabled", false);
        }
        if (!node.has("is_server_key_only")) {
            node.put("is_server_key_only", false);
        }
        ConsoleDocRow row = store.insert("feature", "project:" + projectId, userId(), null, node.toString());
        node.put("id", row.id);
        store.update(row, node.toString(), null);
        for (ConsoleDocRow environment : store.list("environment", "project:" + projectId)) {
            createFeatureState(read(environment), node);
        }
        recordAudit("Created feature " + node.path("name").asText(""), projectId);
        return node;
    }

    private void createFeatureState(ObjectNode environment, ObjectNode feature) throws Exception {
        ObjectNode state = json.createObjectNode();
        state.put("enabled", feature.path("default_enabled").asBoolean(false));
        state.put("environment", environment.path("id").asLong());
        state.put("feature", feature.path("id").asLong());
        state.put("created_at", Instant.now().toString());
        state.put("updated_at", Instant.now().toString());
        state.put("uuid", UUID.randomUUID().toString());
        state.put("environment_feature_version", "");
        state.putNull("feature_segment");
        state.putArray("multivariate_feature_state_values");
        if (feature.has("initial_value")) {
            state.set("feature_state_value", feature.get("initial_value"));
        } else {
            state.put("feature_state_value", "");
        }
        ConsoleDocRow row = store.insert("feature-state", "env:" + environment.path("api_key").asText(), userId(),
                "feature:" + feature.path("id").asLong(), state.toString());
        state.put("id", row.id);
        store.update(row, state.toString(), "feature:" + feature.path("id").asLong());
    }

    private ObjectNode saveNew(String kind, String parent, JsonNode body) throws Exception {
        ObjectNode node = body.isObject() ? (ObjectNode) body.deepCopy() : json.createObjectNode();
        node.put("uuid", node.path("uuid").asText(UUID.randomUUID().toString()));
        node.put("created_date", Instant.now().toString());
        node.put("created_at", Instant.now().toString());
        node.put("updated_at", Instant.now().toString());
        if (!node.has("enabled")) {
            node.put("enabled", true);
        }
        String lookup = node.has("identifier") ? node.path("identifier").asText() : null;
        ConsoleDocRow row = store.insert(kind, parent, userId(), lookup, node.toString());
        node.put("id", row.id);
        if ("identity".equals(kind)) {
            node.put("identity_uuid", node.path("uuid").asText());
        }
        if ("feature-state".equals(kind) && parent != null && parent.startsWith("identities:")) {
            node.put("identity", Long.parseLong(parent.substring("identities:".length())));
        }
        if ("segment".equals(kind) && !node.has("rules")) {
            node.putArray("rules");
        }
        if ("segment".equals(kind) && !node.has("metadata")) {
            node.putArray("metadata");
        }
        if (!node.has("description")) {
            node.put("description", "");
        }
        store.update(row, node.toString(), lookup);
        return node;
    }

    private ConsoleDocRow environmentDocument(String key) {
        ConsoleDocRow row = store.byLookup(key).orElse(null);
        if (row != null && "environment".equals(row.kind)) {
            return row;
        }
        if (isId(key)) {
            ConsoleDocRow byId = store.doc(Long.parseLong(key)).orElse(null);
            if (byId != null && "environment".equals(byId.kind)) {
                return byId;
            }
        }
        return null;
    }

    private ArrayNode environmentFeatureStates(String environmentKey, String featureFilter) throws Exception {
        ConsoleDocRow environment = environmentDocument(environmentKey);
        String parent = environment == null
                ? "env:" + environmentKey
                : "env:" + read(environment).path("api_key").asText();
        ArrayNode results = json.createArrayNode();
        for (ConsoleDocRow row : store.list("feature-state", parent)) {
            ObjectNode node = read(row);
            if (featureFilter != null && node.path("feature").asLong() != Long.parseLong(featureFilter)) {
                continue;
            }
            attachIdentity(node);
            results.add(node);
        }
        return results;
    }

    private ArrayNode featureSegments(HttpServletRequest request) throws Exception {
        String environment = request == null ? null : request.getParameter("environment");
        String feature = request == null ? null : request.getParameter("feature");
        ArrayNode results = json.createArrayNode();
        for (ConsoleDocRow row : store.list("feature-segment", null)) {
            ObjectNode node = read(row);
            if (environment != null && node.path("environment").asLong() != Long.parseLong(environment)) {
                continue;
            }
            if (feature != null && node.path("feature").asLong() != Long.parseLong(feature)) {
                continue;
            }
            if (!node.has("priority")) {
                node.put("priority", 0);
            }
            results.add(node);
        }
        return results;
    }

    private ObjectNode createSegmentOverride(ConsoleDocRow environment, long featureId, JsonNode body) throws Exception {
        ObjectNode env = read(environment);
        ObjectNode link = json.createObjectNode();
        link.put("segment", body.path("feature_segment").path("segment").asLong());
        link.put("feature", featureId);
        link.put("environment", env.path("id").asLong());
        link.put("priority", store.list("feature-segment", null).size());
        ConsoleDocRow segment = store.doc(link.path("segment").asLong()).orElse(null);
        if (segment != null && "segment".equals(segment.kind)) {
            link.put("segment_name", read(segment).path("name").asText(""));
        }
        ObjectNode savedLink = saveNew("feature-segment", "feature:" + featureId, link);
        ObjectNode state = json.createObjectNode();
        state.put("enabled", body.path("enabled").asBoolean(false));
        state.put("environment", env.path("id").asLong());
        state.put("feature", featureId);
        state.put("feature_segment", savedLink.path("id").asLong());
        state.put("uuid", UUID.randomUUID().toString());
        state.put("created_at", Instant.now().toString());
        state.put("updated_at", Instant.now().toString());
        if (body.has("feature_state_value")) {
            state.set("feature_state_value", body.get("feature_state_value"));
        } else {
            state.put("feature_state_value", "");
        }
        if (body.has("multivariate_feature_state_values") && body.get("multivariate_feature_state_values").isArray()) {
            state.set("multivariate_feature_state_values", body.get("multivariate_feature_state_values"));
        } else {
            state.putArray("multivariate_feature_state_values");
        }
        ConsoleDocRow row = store.insert("feature-state", "env:" + env.path("api_key").asText(), userId(),
                "feature-segment:" + savedLink.path("id").asLong(), state.toString());
        state.put("id", row.id);
        store.update(row, state.toString(), "feature-segment:" + savedLink.path("id").asLong());
        return state;
    }

    private void attachIdentity(ObjectNode node) throws Exception {
        JsonNode identity = node.get("identity");
        if (identity == null || !identity.isNumber()) {
            return;
        }
        long identityId = identity.asLong();
        ConsoleDocRow identityRow = store.doc(identityId).orElse(null);
        ObjectNode compact = json.createObjectNode();
        compact.put("id", identityId);
        if (identityRow != null) {
            ObjectNode stored = read(identityRow);
            compact.put("identifier", stored.path("identifier").asText(""));
            compact.put("uuid", stored.path("uuid").asText(""));
        } else {
            compact.put("identifier", "");
        }
        node.set("identity", compact);
    }

    private ArrayNode identityFlags(String[] path) throws Exception {
        String envKey = path.length > 1 ? path[1] : "";
        ConsoleDocRow environment = environmentDocument(envKey);
        String parent = environment == null
                ? "env:" + envKey
                : "env:" + read(environment).path("api_key").asText();
        long identityId = 0;
        for (int i = 0; i < path.length - 1; i++) {
            if ("identities".equals(path[i]) && isId(path[i + 1])) {
                identityId = Long.parseLong(path[i + 1]);
            }
        }
        java.util.HashMap<Long, ObjectNode> overrides = new java.util.HashMap<>();
        if (identityId != 0) {
            for (ConsoleDocRow row : store.list("feature-state", "identities:" + identityId)) {
                ObjectNode node = read(row);
                long featureId = node.path("feature").asLong();
                if (featureId != 0) {
                    overrides.put(featureId, node);
                }
            }
        }
        ArrayNode result = json.createArrayNode();
        for (ConsoleDocRow row : store.list("feature-state", parent)) {
            ObjectNode state = read(row);
            if (state.hasNonNull("identity")) {
                continue;
            }
            if (state.has("feature_segment") && !state.path("feature_segment").isNull()) {
                continue;
            }
            long featureId = state.path("feature").asLong();
            ObjectNode item = state.deepCopy();
            ConsoleDocRow feature = store.doc(featureId).orElse(null);
            if (feature != null) {
                item.set("feature", read(feature));
            } else {
                item.set("feature", json.createObjectNode().put("id", featureId).put("name", "feature"));
            }
            ObjectNode override = overrides.get(featureId);
            if (override != null) {
                item.put("enabled", override.path("enabled").asBoolean(item.path("enabled").asBoolean()));
                if (override.has("feature_state_value")) {
                    item.set("feature_state_value", override.get("feature_state_value"));
                }
            }
            result.add(item);
        }
        return result;
    }

    private JsonNode featureState(String environmentKey, long featureId) throws Exception {
        ConsoleDocRow environment = environmentDocument(environmentKey);
        String parent = environment == null ? "env:" + environmentKey : "env:" + read(environment).path("api_key").asText();
        for (ConsoleDocRow row : store.list("feature-state", parent)) {
            if (read(row).path("feature").asLong() == featureId && read(row).path("feature_segment").isNull()) {
                return read(row);
            }
        }
        return json.nullNode();
    }

    private ObjectNode withEnvironments(ObjectNode project) throws Exception {
        ArrayNode environments = json.createArrayNode();
        for (ConsoleDocRow row : store.list("environment", "project:" + project.path("id").asLong())) {
            environments.add(read(row));
        }
        project.set("environments", environments);
        return project;
    }

    private ObjectNode projectSummary(ObjectNode project) {
        project.remove("environments");
        return project;
    }

    private ObjectNode subscription() {
        ObjectNode node = json.createObjectNode();
        node.put("id", 1);
        node.put("uuid", UUID.randomUUID().toString());
        node.putNull("subscription_id");
        node.put("subscription_date", Instant.now().toString());
        node.put("plan", "enterprise");
        node.put("max_seats", 100);
        node.put("max_api_calls", 100000000);
        node.putNull("cancellation_date");
        node.put("customer_id", "local");
        node.putNull("payment_method");
        node.putNull("notes");
        node.put("has_active_billing_periods", false);
        return node;
    }

    private ObjectNode onboarding() {
        ObjectNode tools = json.createObjectNode();
        tools.put("completed", true);
        tools.putArray("integrations");
        ObjectNode node = json.createObjectNode();
        node.putArray("hosting_preferences").add("self_hosted");
        node.set("tools", tools);
        node.putArray("tasks");
        return node;
    }

    private ObjectNode userNode(ConsoleUserRow user) {
        ObjectNode node = json.createObjectNode();
        node.put("id", user.id);
        node.put("uuid", UUID.nameUUIDFromBytes(("user-" + user.id).getBytes()).toString());
        node.put("email", user.email);
        node.put("first_name", user.firstName);
        node.put("last_name", user.lastName);
        node.put("last_login", Instant.now().toString());
        node.put("date_joined", Instant.now().toString());
        node.put("role", "ADMIN");
        node.put("auth_type", "EMAIL");
        node.put("sign_up_type", "NO_INVITE");
        node.put("is_superuser", false);
        node.put("pylon_email_signature", "");
        node.set("onboarding", onboarding());
        return node;
    }

    private ArrayNode organisationUsers(long orgId) throws Exception {
        ArrayNode users = json.createArrayNode();
        for (ConsoleDocRow membership : store.list("membership", null)) {
            if (!("org:" + orgId).equals(membership.lookupKey)) {
                continue;
            }
            long memberId = read(membership).path("user").asLong();
            store.user(memberId).ifPresent(user -> users.add(userNode(user)));
        }
        return users;
    }

    private ResponseEntity<JsonNode> inviteLinks(String method, long orgId, JsonNode body) throws Exception {
        String parent = "org:" + orgId;
        if ("POST".equals(method)) {
            ObjectNode node = json.createObjectNode();
            node.put("hash", UUID.randomUUID().toString().replace("-", ""));
            node.put("date_created", Instant.now().toString());
            node.put("role", text(body, "role").isBlank() ? "USER" : text(body, "role"));
            node.putNull("expires_at");
            ConsoleDocRow row = store.insert("invite-link", parent, userId(), null, node.toString());
            node.put("id", row.id);
            store.update(row, node.toString(), null);
            return created(node);
        }
        return ok(nodes(store.list("invite-link", parent)));
    }

    private ResponseEntity<JsonNode> apiKeys(String method, String environmentKey, String[] path, JsonNode body)
            throws Exception {
        String parent = "env:" + environmentKey;
        if (path.length == 3 && "GET".equals(method)) {
            return ok(nodes(store.list("api-key", parent)));
        }
        if (path.length == 3 && "POST".equals(method)) {
            ObjectNode node = body.isObject() ? (ObjectNode) body.deepCopy() : json.createObjectNode();
            if (!node.hasNonNull("key") || node.path("key").asText().isBlank()) {
                node.put("key", "ser." + UUID.randomUUID().toString().replace("-", ""));
            }
            if (!node.has("name")) {
                node.put("name", "Server key");
            }
            return created(saveNew("api-key", parent, node));
        }
        if (path.length >= 4 && isId(path[3])) {
            return document(method, "api-key", Long.parseLong(path[3]), body);
        }
        return ok(json.createArrayNode());
    }

    private ArrayNode contentTypes() {
        ArrayNode types = json.createArrayNode();
        String[] models = {"feature", "segment", "environment", "project"};
        for (int i = 0; i < models.length; i++) {
            ObjectNode type = json.createObjectNode();
            type.put("id", i + 1);
            type.put("app_label", "flagkit");
            type.put("model", models[i]);
            types.add(type);
        }
        return types;
    }

    private void metric(ArrayNode list, String name, String description, long value) {
        ObjectNode item = json.createObjectNode();
        item.put("name", name);
        item.put("description", description);
        item.put("value", value);
        list.add(item);
    }

    private ObjectNode subscriptionMeta() {
        ObjectNode node = json.createObjectNode();
        node.put("id", 1);
        node.put("max_seats", 1000);
        node.putNull("audit_log_visibility_days");
        node.putNull("feature_history_visibility_days");
        node.put("max_api_calls", 100000000);
        node.putNull("max_projects");
        node.putNull("payment_source");
        node.putNull("chargebee_email");
        return node;
    }

    private ObjectNode myPermissions() {
        ObjectNode node = json.createObjectNode();
        node.put("admin", true);
        ArrayNode permissions = node.putArray("permissions");
        PERMISSIONS.forEach(permissions::add);
        node.putArray("tag_based_permissions");
        return node;
    }

    private ArrayNode permissionCatalog() {
        ArrayNode catalog = json.createArrayNode();
        for (String permission : PERMISSIONS) {
            ObjectNode item = json.createObjectNode();
            item.put("key", permission);
            item.put("description", permission);
            item.put("supports_tag", false);
            catalog.add(item);
        }
        return catalog;
    }

    private ResponseEntity<JsonNode> admin(String[] path) throws Exception {
        if (path.length >= 3 && "dashboard".equals(path[1])) {
            return switch (path[2]) {
                case "summary" -> ok(adminSummary());
                case "organisations" -> ok(adminOrganisations());
                case "usage-trends" -> ok(adminUsageTrends());
                case "stale-flags" -> ok(adminStaleFlags());
                case "integrations" -> ok(json.createArrayNode());
                case "release-pipelines" -> ok(adminPipelines());
                default -> ok(adminDashboard());
            };
        }
        return ok(adminDashboard());
    }

    private ObjectNode adminSummary() {
        ObjectNode node = json.createObjectNode();
        int organisations = store.list("organisation", null).size();
        int projects = store.list("project", null).size();
        int environments = store.list("environment", null).size();
        node.put("total_organisations", organisations);
        node.put("active_organisations", organisations);
        node.put("total_flags", store.list("feature", null).size());
        node.put("total_users", store.list("membership", null).size());
        node.put("active_users", store.list("membership", null).size());
        node.put("total_api_calls_30d", 0);
        node.put("total_projects", projects);
        node.put("total_environments", environments);
        node.put("total_integrations", store.list("integration", null).size());
        return node;
    }

    private ArrayNode adminOrganisations() throws Exception {
        ArrayNode list = json.createArrayNode();
        for (ConsoleDocRow org : store.list("organisation", null)) {
            ObjectNode node = json.createObjectNode();
            node.put("id", org.id);
            node.put("name", read(org).path("name").asText("Organisation"));
            node.put("created_date", read(org).path("created_date").asText(Instant.now().toString()));
            ArrayNode projects = node.putArray("projects");
            int flags = 0;
            int environments = 0;
            for (ConsoleDocRow project : store.list("project", "org:" + org.id)) {
                ObjectNode projectNode = json.createObjectNode();
                projectNode.put("id", project.id);
                projectNode.put("name", read(project).path("name").asText("Project"));
                projectNode.put("api_calls_30d", 0);
                projectNode.put("flag_evaluations_30d", 0);
                int projectFlags = store.list("feature", "project:" + project.id).size();
                projectNode.put("flags", projectFlags);
                flags += projectFlags;
                ArrayNode envs = projectNode.putArray("environments");
                for (ConsoleDocRow environment : store.list("environment", "project:" + project.id)) {
                    ObjectNode env = json.createObjectNode();
                    env.put("id", environment.id);
                    env.put("name", read(environment).path("name").asText("Environment"));
                    env.put("api_calls_30d", 0);
                    env.put("flag_evaluations_30d", 0);
                    envs.add(env);
                    environments++;
                }
                projects.add(projectNode);
            }
            node.put("total_flags", flags);
            node.put("active_flags", flags);
            node.put("stale_flags", 0);
            node.put("total_users", 1);
            node.put("active_users_30d", 1);
            node.put("admin_users", 1);
            node.put("api_calls_30d", 0);
            node.put("api_calls_60d", 0);
            node.put("api_calls_90d", 0);
            node.put("api_calls_allowed", 100000000);
            node.put("flag_evaluations_30d", 0);
            node.put("identity_requests_30d", 0);
            node.put("overage_30d", 0);
            node.put("overage_60d", 0);
            node.put("overage_90d", 0);
            node.put("project_count", projects.size());
            node.put("environment_count", environments);
            node.put("integration_count", 0);
            list.add(node);
        }
        return list;
    }

    private ArrayNode adminUsageTrends() {
        ArrayNode list = json.createArrayNode();
        ObjectNode point = json.createObjectNode();
        point.put("date", Instant.now().toString().substring(0, 10));
        point.put("api_calls", 0);
        point.put("flag_evaluations", 0);
        point.put("identity_requests", 0);
        list.add(point);
        return list;
    }

    private ArrayNode adminStaleFlags() throws Exception {
        ArrayNode list = json.createArrayNode();
        for (ConsoleDocRow project : store.list("project", null)) {
            ObjectNode projectNode = read(project);
            long orgId = projectNode.path("organisation").asLong();
            ObjectNode row = json.createObjectNode();
            row.put("organisation_id", orgId);
            row.put("organisation_name", organisationName(orgId));
            row.put("project_id", project.id);
            row.put("project_name", projectNode.path("name").asText("Project"));
            row.put("stale_flags", 0);
            row.put("total_flags", store.list("feature", "project:" + project.id).size());
            list.add(row);
        }
        return list;
    }

    private ArrayNode adminPipelines() throws Exception {
        ArrayNode list = json.createArrayNode();
        for (ConsoleDocRow row : store.list("release-pipeline", null)) {
            ObjectNode doc = read(row);
            long projectId = doc.path("project").asLong();
            if (projectId == 0 && row.parentKey != null && row.parentKey.startsWith("project:")) {
                projectId = Long.parseLong(row.parentKey.substring("project:".length()));
            }
            ConsoleDocRow project = projectId == 0 ? null : store.doc(projectId).orElse(null);
            long orgId = project == null ? 0 : read(project).path("organisation").asLong();
            ObjectNode item = json.createObjectNode();
            item.put("organisation_id", orgId);
            item.put("organisation_name", organisationName(orgId));
            item.put("project_id", projectId);
            item.put("project_name", project == null ? "Project" : read(project).path("name").asText("Project"));
            item.put("pipeline_id", row.id);
            item.put("pipeline_name", doc.path("name").asText("Pipeline"));
            item.put("is_published", doc.path("published").asBoolean(false));
            item.put("total_features", 0);
            item.put("completed_features", 0);
            item.set("stages", doc.path("stages").isArray() ? doc.get("stages") : json.createArrayNode());
            list.add(item);
        }
        return list;
    }

    private String organisationName(long orgId) throws Exception {
        if (orgId == 0) {
            return "Organisation";
        }
        return store.doc(orgId).map(row -> {
            try {
                return read(row).path("name").asText("Organisation");
            } catch (Exception exception) {
                return "Organisation";
            }
        }).orElse("Organisation");
    }

    private ArrayNode groupSummaries(long orgId) throws Exception {
        ArrayNode results = json.createArrayNode();
        for (ConsoleDocRow row : store.list("group", "organisation:" + orgId)) {
            ObjectNode node = read(row);
            ObjectNode summary = json.createObjectNode();
            summary.put("id", row.id);
            summary.put("name", node.path("name").asText());
            summary.put("is_default", node.path("is_default").asBoolean(false));
            if (node.path("external_id").isNull() || node.path("external_id").asText().isBlank()) {
                summary.putNull("external_id");
            } else {
                summary.put("external_id", node.path("external_id").asText());
            }
            results.add(summary);
        }
        return results;
    }

    private ArrayNode createInvites(long orgId, long userId, JsonNode body) throws Exception {
        ConsoleUserRow user = store.user(userId).orElseThrow(() -> ApiException.unauthorized("unauthorized"));
        ArrayNode created = json.createArrayNode();
        JsonNode invites = body.path("invites");
        if (!invites.isArray()) {
            return created;
        }
        for (JsonNode invite : invites) {
            ObjectNode item = json.createObjectNode();
            item.put("email", invite.path("email").asText());
            item.put("role", invite.path("role").asText("USER"));
            item.set("permission_groups", invite.path("permission_groups").isArray()
                    ? invite.get("permission_groups") : json.createArrayNode());
            item.put("link", "http://127.0.0.1:3000/email-invite/" + UUID.randomUUID());
            item.put("date_created", Instant.now().toString());
            ObjectNode inviter = json.createObjectNode();
            inviter.put("id", userId);
            inviter.put("email", user.email);
            inviter.put("first_name", user.firstName);
            inviter.put("last_name", user.lastName);
            item.set("invited_by", inviter);
            created.add(saveNew("invite", "organisation:" + orgId, item));
        }
        return created;
    }

    private ResponseEntity<JsonNode> scim(String method, long orgId, String[] path) throws Exception {
        String parent = "organisation:" + orgId;
        ConsoleDocRow existing = store.list("scim", parent).stream().findFirst().orElse(null);
        if (path.length >= 4 && "regenerate-token".equals(path[3]) && "POST".equals(method)) {
            if (existing == null) {
                throw ApiException.missing("scim");
            }
            ObjectNode node = read(existing);
            node.put("token", UUID.randomUUID().toString());
            node.put("token_rotated_at", Instant.now().toString());
            store.update(existing, node.toString(), null);
            return ok(node);
        }
        if ("DELETE".equals(method)) {
            if (existing != null) {
                store.delete(existing);
            }
            return noContent();
        }
        if ("POST".equals(method)) {
            if (existing != null) {
                ObjectNode node = read(existing);
                node.put("token", node.path("token").asText(UUID.randomUUID().toString()));
                return ok(node);
            }
            ObjectNode node = json.createObjectNode();
            node.put("token", UUID.randomUUID().toString());
            node.put("token_rotated_at", Instant.now().toString());
            node.put("base_url", "http://localhost:8080/api/v1/organisations/" + orgId + "/scim");
            return created(saveNew("scim", parent, node));
        }
        if (existing == null) {
            throw ApiException.missing("scim");
        }
        ObjectNode node = read(existing);
        node.remove("token");
        return ok(node);
    }

    private ResponseEntity<JsonNode> saml(String method, String[] path, JsonNode body, HttpServletRequest request)
            throws Exception {
        if (path.length >= 3 && "attribute-mapping".equals(path[2])) {
            if (path.length == 3 && "POST".equals(method)) {
                return created(saveNew("saml-attribute", null, body));
            }
            if (path.length == 3) {
                return ok(page(store.list("saml-attribute", null)));
            }
            if (isId(path[3])) {
                return document(method, "saml-attribute", Long.parseLong(path[3]), body);
            }
        }
        if (path.length >= 3 && "configuration".equals(path[2])) {
            if (path.length == 3 && "POST".equals(method)) {
                String parent = body.has("organisation") ? "organisation:" + body.path("organisation").asLong() : null;
                return created(saveNew("saml-configuration", parent, body));
            }
            if (path.length == 3) {
                String organisation = request.getParameter("organisation");
                String parent = organisation == null ? null : "organisation:" + organisation;
                return ok(page(store.list("saml-configuration", parent)));
            }
            ConsoleDocRow match = samlByName(path[3]);
            if ("DELETE".equals(method)) {
                store.delete(match);
                return noContent();
            }
            if ("PUT".equals(method) || "PATCH".equals(method)) {
                ObjectNode node = read(match);
                merge(node, body);
                node.put("id", match.id);
                store.update(match, node.toString(), null);
                return ok(node);
            }
            return ok(read(match));
        }
        return ok(json.createObjectNode());
    }

    private ConsoleDocRow samlByName(String name) throws Exception {
        for (ConsoleDocRow row : store.list("saml-configuration", null)) {
            if (name.equals(read(row).path("name").asText())) {
                return row;
            }
        }
        throw ApiException.missing("saml configuration");
    }

    private ObjectNode adminDashboard() {
        ObjectNode node = json.createObjectNode();
        node.put("organisations", store.list("organisation", null).size());
        node.put("projects", store.list("project", null).size());
        node.put("features", store.list("feature", null).size());
        node.putArray("usage");
        node.putArray("stale_flags");
        node.putArray("integrations");
        node.putArray("release_pipelines");
        return node;
    }

    private void recordAudit(String message, long projectId) throws Exception {
        ObjectNode node = json.createObjectNode();
        node.put("created_date", Instant.now().toString());
        node.put("log", message);
        node.put("project", projectId);
        node.put("related_object_type", "FEATURE");
        node.put("is_system_event", false);
        ConsoleDocRow row = store.insert("audit", projectId == 0 ? null : "project:" + projectId, userId(), null, node.toString());
        node.put("id", row.id);
        store.update(row, node.toString(), null);
    }

    private ConsoleDocRow organisation(long id) {
        ConsoleDocRow row = store.doc(id).orElseThrow(() -> ApiException.missing("organisation"));
        if (!"organisation".equals(row.kind)) {
            throw ApiException.missing("organisation");
        }
        return row;
    }

    private ConsoleDocRow projectRow(long id, long userId) throws Exception {
        ConsoleDocRow row = store.doc(id).orElseThrow(() -> ApiException.missing("project"));
        long orgId = read(row).path("organisation").asLong();
        if (!store.member(userId, orgId)) {
            throw ApiException.denied("denied");
        }
        return row;
    }

    private ConsoleDocRow environmentRow(String key, long userId) throws Exception {
        ConsoleDocRow row = store.byLookup(key).orElseGet(() -> isId(key) ? store.doc(Long.parseLong(key)).orElse(null) : null);
        if (row == null || !"environment".equals(row.kind)) {
            throw ApiException.missing("environment");
        }
        projectRow(read(row).path("project").asLong(), userId);
        return row;
    }

    private void keepIdentity(ObjectNode node, ConsoleDocRow row) throws Exception {
        ObjectNode previous = read(row);
        node.put("id", row.id);
        if (!node.has("api_key")) {
            node.put("api_key", previous.path("api_key").asText());
        }
    }

    private ObjectNode read(ConsoleDocRow row) throws Exception {
        return (ObjectNode) json.readTree(row.body);
    }

    private ArrayNode nodes(List<ConsoleDocRow> rows) throws Exception {
        ArrayNode array = json.createArrayNode();
        for (ConsoleDocRow row : rows) {
            array.add(read(row));
        }
        return array;
    }

    private ObjectNode page(List<ConsoleDocRow> rows) throws Exception {
        return page(nodes(rows));
    }

    private ObjectNode page(ArrayNode results) {
        ObjectNode node = json.createObjectNode();
        node.put("count", results.size());
        node.putNull("next");
        node.putNull("previous");
        node.set("results", results);
        return node;
    }

    private void merge(ObjectNode target, JsonNode body) {
        if (body != null && body.isObject()) {
            body.fields().forEachRemaining(field -> target.set(field.getKey(), field.getValue()));
        }
    }

    private String text(JsonNode body, String field) {
        JsonNode value = body.get(field);
        return value == null || value.isNull() ? "" : value.asText();
    }

    private String kind(String segment) {
        if (segment.endsWith("ies")) {
            return segment.substring(0, segment.length() - 3) + "y";
        }
        if (segment.endsWith("s") && !segment.endsWith("ss") && segment.length() > 1) {
            return segment.substring(0, segment.length() - 1);
        }
        return segment;
    }

    private boolean isCollection(String segment) {
        return segment.endsWith("s") || "metadata".equals(segment);
    }

    private ResponseEntity<JsonNode> applyAction(String kind, long id, String action, JsonNode body) throws Exception {
        ConsoleDocRow row = store.doc(id).orElseThrow(() -> ApiException.missing(kind));
        ObjectNode node = read(row);
        node.put(action.replace('-', '_') + "_at", Instant.now().toString());
        if ("approve".equals(action)) {
            ObjectNode approval = json.createObjectNode();
            approval.put("user", userId());
            approval.put("approved_at", Instant.now().toString());
            node.withArray("approvals").add(approval);
        }
        if ("commit".equals(action)) {
            node.put("committed", true);
            node.put("live_from", Instant.now().toString());
            JsonNode states = node.get("feature_states");
            if (states != null && states.isArray()) {
                for (JsonNode state : states) {
                    applyCommittedFeatureState(state);
                }
            }
        }
        if (body != null && body.isObject()) {
            merge(node, body);
        }
        node.put("id", id);
        store.update(row, node.toString(), null);
        recordAudit(action + " " + kind + " " + id, node.path("project").asLong(0));
        return ok(node);
    }

    private void applyCommittedFeatureState(JsonNode incoming) throws Exception {
        JsonNode feature = incoming.get("feature");
        long featureId = feature != null && feature.isObject() ? feature.path("id").asLong() : incoming.path("feature").asLong();
        JsonNode environmentNode = incoming.get("environment");
        long environmentId = environmentNode != null && environmentNode.isObject()
                ? environmentNode.path("id").asLong()
                : incoming.path("environment").asLong();
        if (featureId == 0 || environmentId == 0) {
            return;
        }
        ConsoleDocRow environment = store.doc(environmentId).orElse(null);
        if (environment == null || !"environment".equals(environment.kind)) {
            return;
        }
        String apiKey = read(environment).path("api_key").asText();
        for (ConsoleDocRow row : store.list("feature-state", "env:" + apiKey)) {
            ObjectNode state = read(row);
            boolean segmentOverride = state.has("feature_segment") && !state.path("feature_segment").isNull();
            if (state.path("feature").asLong() != featureId || state.hasNonNull("identity") || segmentOverride) {
                continue;
            }
            if (incoming.has("enabled")) {
                state.put("enabled", incoming.path("enabled").asBoolean());
            }
            if (incoming.has("feature_state_value")) {
                state.set("feature_state_value", incoming.get("feature_state_value"));
            }
            state.put("updated_at", Instant.now().toString());
            store.update(row, state.toString(), null);
            callbacks.notifyChange(apiKey, "feature_state");
            return;
        }
    }

    private boolean isId(String value) {
        return value != null && !value.isEmpty() && value.chars().allMatch(Character::isDigit);
    }

    private long userId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getName() == null || !isId(authentication.getName())) {
            throw ApiException.unauthorized("unauthorized");
        }
        return Long.parseLong(authentication.getName());
    }

    private ResponseEntity<JsonNode> ok(JsonNode body) {
        return ResponseEntity.ok(body);
    }

    private ResponseEntity<JsonNode> created(JsonNode body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    private ResponseEntity<JsonNode> noContent() {
        return ResponseEntity.noContent().build();
    }
}
