package com.flagkit.application;

import com.flagkit.domain.ApiException;
import com.flagkit.domain.Domain;
import com.flagkit.engine.Eval;
import com.flagkit.engine.EvaluationEngine;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class EvaluationService {
    private final Domain.Tenancy tenancy;
    private final Domain.Catalog catalog;
    private final Domain.Delivery delivery;
    private final EvaluationEngine engine = new EvaluationEngine();

    public EvaluationService(Domain.Tenancy tenancy, Domain.Catalog catalog, Domain.Delivery delivery) {
        this.tenancy = tenancy;
        this.catalog = catalog;
        this.delivery = delivery;
    }

    public Domain.Environment requireEnvironment(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw ApiException.unauthorized("unauthorized");
        }
        return tenancy.findByApiKey(apiKey).orElseThrow(() -> ApiException.unauthorized("unauthorized"));
    }

    public List<Eval.FlagResult> flags(String environmentId) {
        return evaluate(environmentId, null, null, Map.of());
    }

    public List<Eval.FlagResult> flagsForIdentity(String environmentId, Domain.Identity identity) {
        return evaluate(environmentId, identity.id(), identity.identifier(), catalog.traits(identity.id()));
    }

    public Map<String, Object> document(String environmentId) {
        Domain.Environment environment = tenancy.findEnvironment(environmentId).orElseThrow(() -> ApiException.missing("environment"));
        List<Map<String, Object>> features = new ArrayList<>();
        for (Domain.Feature feature : catalog.allFeatures(environment.projectId())) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", feature.name());
            item.put("valueType", feature.valueType());
            item.put("options", catalog.listOptions(feature.id()).stream().map(option -> Map.of(
                    "value", option.value(),
                    "percentage", option.percentage()
            )).toList());
            features.add(item);
        }
        List<Map<String, Object>> segments = new ArrayList<>();
        for (Domain.Segment segment : catalog.listSegments(environment.projectId())) {
            segments.add(Map.of(
                    "id", segment.id(),
                    "name", segment.name(),
                    "conditions", catalog.listConditions(segment.id())
            ));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("features", features);
        body.put("segments", segments);
        body.put("states", catalog.listStates(environmentId));
        return body;
    }

    public void analytics(String environmentId, String payload) {
        delivery.saveAnalytics(environmentId, payload);
    }

    private List<Eval.FlagResult> evaluate(String environmentId, String identityId, String identityKey, Map<String, String> traits) {
        Domain.Environment environment = tenancy.findEnvironment(environmentId).orElseThrow(() -> ApiException.missing("environment"));
        List<Domain.FeatureState> states = catalog.listStates(environmentId);
        List<Eval.FeatureDefinition> definitions = new ArrayList<>();
        for (Domain.Feature feature : catalog.allFeatures(environment.projectId())) {
            Domain.FeatureState fallback = states.stream()
                    .filter(state -> feature.id().equals(state.featureId()) && "ENVIRONMENT".equals(state.scope()))
                    .findFirst()
                    .orElse(TenancyService.defaultState(feature, environmentId));
            List<Eval.SegmentRule> rules = new ArrayList<>();
            for (Domain.FeatureState state : states) {
                if (!feature.id().equals(state.featureId()) || !"SEGMENT".equals(state.scope())) {
                    continue;
                }
                List<Eval.Condition> conditions = catalog.listConditions(state.segmentId()).stream()
                        .map(condition -> new Eval.Condition(condition.traitKey(), condition.operator(), condition.traitValue()))
                        .toList();
                rules.add(new Eval.SegmentRule(state.priority(), state.enabled(), state.value(), conditions));
            }
            Eval.Override override = null;
            if (identityId != null) {
                override = states.stream()
                        .filter(state -> feature.id().equals(state.featureId())
                                && "IDENTITY".equals(state.scope())
                                && identityId.equals(state.identityId()))
                        .findFirst()
                        .map(state -> new Eval.Override(state.enabled(), state.value()))
                        .orElse(null);
            }
            List<Eval.Option> options = catalog.listOptions(feature.id()).stream()
                    .map(option -> new Eval.Option(option.value(), option.percentage()))
                    .toList();
            definitions.add(new Eval.FeatureDefinition(
                    feature.name(),
                    fallback.enabled(),
                    fallback.value(),
                    "flagkit",
                    options,
                    rules,
                    override
            ));
        }
        return engine.evaluate(definitions, new Eval.Context(identityKey, traits));
    }
}
