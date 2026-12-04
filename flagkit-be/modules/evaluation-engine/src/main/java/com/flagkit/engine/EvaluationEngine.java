package com.flagkit.engine;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class EvaluationEngine {
    public List<Eval.FlagResult> evaluate(List<Eval.FeatureDefinition> features, Eval.Context context) {
        List<Eval.FlagResult> results = new ArrayList<>();
        for (Eval.FeatureDefinition feature : features) {
            results.add(one(feature, context));
        }
        return results;
    }

    private Eval.FlagResult one(Eval.FeatureDefinition feature, Eval.Context context) {
        if (feature.identityOverride() != null) {
            Eval.Override override = feature.identityOverride();
            return new Eval.FlagResult(feature.key(), override.enabled(), override.value(), "IDENTITY", null);
        }
        Map<String, String> traits = context == null || context.traits() == null ? Map.of() : context.traits();
        List<Eval.SegmentRule> matched = new ArrayList<>();
        for (Eval.SegmentRule rule : feature.segments()) {
            if (matches(rule, traits)) {
                matched.add(rule);
            }
        }
        matched.sort(Comparator.comparingInt(Eval.SegmentRule::priority));
        if (!matched.isEmpty()) {
            Eval.SegmentRule win = matched.get(0);
            return new Eval.FlagResult(feature.key(), win.enabled(), win.value(), "SEGMENT", null);
        }
        String variation = null;
        String value = feature.defaultValue();
        if (context != null && context.identityKey() != null && feature.options() != null && !feature.options().isEmpty()) {
            variation = pick(feature, context.identityKey());
            value = variation;
        }
        return new Eval.FlagResult(feature.key(), feature.defaultEnabled(), value, "ENVIRONMENT", variation);
    }

    private boolean matches(Eval.SegmentRule rule, Map<String, String> traits) {
        if (rule.conditions() == null || rule.conditions().isEmpty()) {
            return false;
        }
        for (Eval.Condition condition : rule.conditions()) {
            String actual = traits.get(condition.traitKey());
            boolean equal = condition.traitValue().equals(actual);
            if ("EQUAL".equals(condition.operator()) && !equal) {
                return false;
            }
            if ("NOT_EQUAL".equals(condition.operator()) && equal) {
                return false;
            }
            if (!"EQUAL".equals(condition.operator()) && !"NOT_EQUAL".equals(condition.operator())) {
                return false;
            }
        }
        return true;
    }

    static String pick(Eval.FeatureDefinition feature, String identityKey) {
        int bucket = bucket(identityKey, feature.key(), feature.salt());
        int cursor = 0;
        for (Eval.Option option : feature.options()) {
            cursor += option.percentage();
            if (bucket < cursor) {
                return option.value();
            }
        }
        return feature.options().get(feature.options().size() - 1).value();
    }

    static int bucket(String identity, String feature, String salt) {
        String input = identity + ":" + feature + ":" + (salt == null ? "flagkit" : salt);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            int value = ((digest[0] & 0xff) << 8) | (digest[1] & 0xff);
            return value % 100;
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
