package com.flagkit.domain;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class Domain {
    private Domain() {
    }

    public record UserAccount(String id, String email, String passwordHash) {
    }

    public record Organisation(String id, String name) {
    }

    public record Project(String id, String organisationId, String name) {
    }

    public record Environment(String id, String projectId, String name, String apiKey) {
    }

    public record Feature(String id, String projectId, String name, String valueType) {
    }

    public record Option(String id, String featureId, String value, int percentage) {
    }

    public record FeatureState(
            String id,
            String featureId,
            String environmentId,
            String scope,
            String segmentId,
            String identityId,
            boolean enabled,
            String value,
            int priority
    ) {
    }

    public record Segment(String id, String projectId, String name) {
    }

    public record Condition(String id, String segmentId, String traitKey, String operator, String traitValue) {
    }

    public record Identity(String id, String environmentId, String identifier) {
    }

    public record Webhook(String id, String environmentId, String url) {
    }

    public record OutboxJob(String id, String environmentId, String payload, String status, int attempts) {
    }

    public record Attempt(String id, String webhookId, String outboxId, String status, Integer httpStatus) {
    }

    public interface Users {
        boolean emailExists(String email);

        UserAccount saveUser(UserAccount user);

        Optional<UserAccount> findUserByEmail(String email);

        Optional<UserAccount> findUserById(String id);
    }

    public interface Tenancy {
        Organisation saveOrg(Organisation org);

        void addMembership(String userId, String orgId, String role);

        boolean isMember(String userId, String orgId);

        Optional<String> membershipRole(String userId, String orgId);

        List<Organisation> listOrgs(String userId);

        Project saveProject(Project project);

        Optional<Project> findProject(String id);

        List<Project> listProjects(String orgId);

        void grant(String userId, String projectId);

        boolean hasGrant(String userId, String projectId);

        Environment saveEnvironment(Environment env);

        Optional<Environment> findEnvironment(String id);

        Optional<Environment> findByApiKey(String apiKey);

        List<Environment> listEnvironments(String projectId);

        Environment rotateKey(String environmentId, String newKey);
    }

    public interface Catalog {
        Feature saveFeature(Feature feature);

        Optional<Feature> findFeature(String id);

        Optional<Feature> findFeatureByName(String projectId, String name);

        List<Feature> listFeatures(String projectId, int page, int size);

        List<Feature> allFeatures(String projectId);

        long countFeatures(String projectId);

        void saveState(FeatureState state);

        List<FeatureState> listStates(String environmentId);

        void replaceOptions(String featureId, List<Option> options);

        List<Option> listOptions(String featureId);

        Segment saveSegment(Segment segment);

        void replaceConditions(String segmentId, List<Condition> conditions);

        List<Segment> listSegments(String projectId);

        List<Condition> listConditions(String segmentId);

        Optional<Segment> findSegment(String id);

        Identity saveIdentity(Identity identity);

        Optional<Identity> findIdentity(String environmentId, String identifier);

        Optional<Identity> findIdentityById(String id);

        void upsertTrait(String identityId, String key, String value);

        Map<String, String> traits(String identityId);
    }

    public interface Delivery {
        Webhook saveWebhook(Webhook webhook);

        List<Webhook> listWebhooks(String environmentId);

        OutboxJob saveOutbox(OutboxJob job);

        List<OutboxJob> pendingOutbox();

        void markOutbox(String id, String status, int attempts);

        void saveAttempt(Attempt attempt);

        List<Attempt> listAttempts(String webhookId);

        void saveAnalytics(String environmentId, String payload);
    }
}
