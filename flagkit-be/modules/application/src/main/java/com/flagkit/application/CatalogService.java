package com.flagkit.application;

import com.flagkit.domain.ApiException;
import com.flagkit.domain.Domain;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class CatalogService {
    private final Domain.Catalog catalog;
    private final Domain.Tenancy tenancy;
    private final Domain.Delivery delivery;
    private final Access access;

    public CatalogService(Domain.Catalog catalog, Domain.Tenancy tenancy, Domain.Delivery delivery, Access access) {
        this.catalog = catalog;
        this.tenancy = tenancy;
        this.delivery = delivery;
        this.access = access;
    }

    @Transactional
    public Domain.Feature createFeature(String userId, String projectId, String name, String valueType) {
        access.project(userId, projectId);
        if (name == null || name.isBlank()) {
            throw ApiException.bad("name is required");
        }
        TenancyService.blank(valueType);
        if (catalog.findFeatureByName(projectId, name).isPresent()) {
            throw ApiException.bad("feature name already exists");
        }
        Domain.Feature feature = catalog.saveFeature(new Domain.Feature(UUID.randomUUID().toString(), projectId, name, valueType));
        for (Domain.Environment environment : tenancy.listEnvironments(projectId)) {
            catalog.saveState(TenancyService.defaultState(feature, environment.id()));
        }
        return feature;
    }

    public Page listFeatures(String userId, String projectId, int page, int size) {
        access.project(userId, projectId);
        int safePage = Math.max(page, 0);
        int safeSize = size <= 0 ? 20 : Math.min(size, 100);
        return new Page(catalog.listFeatures(projectId, safePage, safeSize), safePage, safeSize, catalog.countFeatures(projectId));
    }

    @Transactional
    public Domain.FeatureState updateEnvironmentState(String userId, String environmentId, String featureId, boolean enabled, String value) {
        Domain.Environment environment = access.environment(userId, environmentId);
        Domain.Feature feature = requireFeature(featureId, environment.projectId());
        Domain.FeatureState existing = catalog.listStates(environmentId).stream()
                .filter(state -> featureId.equals(state.featureId()) && "ENVIRONMENT".equals(state.scope()))
                .findFirst()
                .orElseGet(() -> TenancyService.defaultState(feature, environmentId));
        Domain.FeatureState updated = new Domain.FeatureState(
                existing.id(), featureId, environmentId, "ENVIRONMENT", null, null, enabled, value, 0);
        catalog.saveState(updated);
        enqueue(environmentId, "feature_state");
        return updated;
    }

    @Transactional
    public List<Domain.Option> setMultivariate(String userId, String projectId, String featureId, List<Domain.Option> incoming) {
        access.project(userId, projectId);
        requireFeature(featureId, projectId);
        int sum = 0;
        List<Domain.Option> stored = new ArrayList<>();
        for (Domain.Option option : incoming) {
            sum += option.percentage();
            stored.add(new Domain.Option(UUID.randomUUID().toString(), featureId, option.value(), option.percentage()));
        }
        if (sum != 100) {
            throw ApiException.bad("percentages must sum to 100");
        }
        catalog.replaceOptions(featureId, stored);
        return stored;
    }

    @Transactional
    public Domain.Segment createSegment(String userId, String projectId, String name, List<Domain.Condition> conditions) {
        access.project(userId, projectId);
        if (name == null || name.isBlank()) {
            throw ApiException.bad("name is required");
        }
        if (conditions == null || conditions.isEmpty()) {
            throw ApiException.bad("at least one condition is required");
        }
        for (Domain.Condition condition : conditions) {
            if (!"EQUAL".equals(condition.operator()) && !"NOT_EQUAL".equals(condition.operator())) {
                throw ApiException.bad("operator must be EQUAL or NOT_EQUAL");
            }
        }
        Domain.Segment segment = catalog.saveSegment(new Domain.Segment(UUID.randomUUID().toString(), projectId, name));
        List<Domain.Condition> stored = new ArrayList<>();
        for (Domain.Condition condition : conditions) {
            stored.add(new Domain.Condition(
                    UUID.randomUUID().toString(), segment.id(), condition.traitKey(), condition.operator(), condition.traitValue()));
        }
        catalog.replaceConditions(segment.id(), stored);
        return segment;
    }

    public List<SegmentView> listSegments(String userId, String projectId) {
        access.project(userId, projectId);
        return catalog.listSegments(projectId).stream()
                .map(segment -> new SegmentView(segment, catalog.listConditions(segment.id())))
                .toList();
    }

    @Transactional
    public Domain.FeatureState addSegmentOverride(
            String userId, String environmentId, String featureId, String segmentId, boolean enabled, String value, int priority) {
        Domain.Environment environment = access.environment(userId, environmentId);
        requireFeature(featureId, environment.projectId());
        Domain.Segment segment = catalog.findSegment(segmentId).orElseThrow(() -> ApiException.missing("segment"));
        if (!segment.projectId().equals(environment.projectId())) {
            throw ApiException.bad("segment is not in this project");
        }
        Domain.FeatureState state = new Domain.FeatureState(
                UUID.randomUUID().toString(), featureId, environmentId, "SEGMENT", segmentId, null, enabled, value, priority);
        catalog.saveState(state);
        enqueue(environmentId, "segment_override");
        return state;
    }

    @Transactional
    public Domain.Identity upsertIdentity(String environmentId, String identifier) {
        return catalog.findIdentity(environmentId, identifier).orElseGet(() -> catalog.saveIdentity(
                new Domain.Identity(UUID.randomUUID().toString(), environmentId, identifier)));
    }

    @Transactional
    public Domain.Identity adminUpsertIdentity(String userId, String environmentId, String identifier) {
        access.environment(userId, environmentId);
        if (identifier == null || identifier.isBlank()) {
            throw ApiException.bad("identifier is required");
        }
        return upsertIdentity(environmentId, identifier);
    }

    @Transactional
    public void setTraitDirect(String identityId, String key, String value) {
        catalog.upsertTrait(identityId, key, value);
    }

    @Transactional
    public java.util.Map<String, String> setTrait(String userId, String environmentId, String identityId, String key, String value) {
        access.environment(userId, environmentId);
        Domain.Identity identity = catalog.findIdentityById(identityId).orElseThrow(() -> ApiException.missing("identity"));
        if (!identity.environmentId().equals(environmentId)) {
            throw ApiException.bad("identity is not in this environment");
        }
        catalog.upsertTrait(identityId, key, value);
        return catalog.traits(identityId);
    }

    @Transactional
    public Domain.FeatureState setIdentityOverride(
            String userId, String environmentId, String featureId, String identityId, boolean enabled, String value) {
        Domain.Environment environment = access.environment(userId, environmentId);
        requireFeature(featureId, environment.projectId());
        Domain.Identity identity = catalog.findIdentityById(identityId).orElseThrow(() -> ApiException.missing("identity"));
        if (!identity.environmentId().equals(environmentId)) {
            throw ApiException.bad("identity is not in this environment");
        }
        Domain.FeatureState existing = catalog.listStates(environmentId).stream()
                .filter(state -> "IDENTITY".equals(state.scope()) && featureId.equals(state.featureId()) && identityId.equals(state.identityId()))
                .findFirst()
                .orElse(null);
        String id = existing == null ? UUID.randomUUID().toString() : existing.id();
        Domain.FeatureState state = new Domain.FeatureState(id, featureId, environmentId, "IDENTITY", null, identityId, enabled, value, 0);
        catalog.saveState(state);
        enqueue(environmentId, "identity_override");
        return state;
    }

    public List<Domain.Condition> conditions(String segmentId) {
        return catalog.listConditions(segmentId);
    }

    private Domain.Feature requireFeature(String featureId, String projectId) {
        Domain.Feature feature = catalog.findFeature(featureId).orElseThrow(() -> ApiException.missing("feature"));
        if (!feature.projectId().equals(projectId)) {
            throw ApiException.bad("feature is not in this project");
        }
        return feature;
    }

    private void enqueue(String environmentId, String change) {
        delivery.saveOutbox(new Domain.OutboxJob(
                UUID.randomUUID().toString(),
                environmentId,
                "{\"change\":\"" + change + "\"}",
                "PENDING",
                0
        ));
    }

    public record Page(List<Domain.Feature> items, int page, int size, long total) {
    }

    public record SegmentView(Domain.Segment segment, List<Domain.Condition> conditions) {
    }
}
