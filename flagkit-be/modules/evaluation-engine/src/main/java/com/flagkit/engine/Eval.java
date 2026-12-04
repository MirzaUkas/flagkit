package com.flagkit.engine;

import java.util.List;
import java.util.Map;

public final class Eval {
    private Eval() {
    }

    public record Option(String value, int percentage) {
    }

    public record Condition(String traitKey, String operator, String traitValue) {
    }

    public record SegmentRule(int priority, boolean enabled, String value, List<Condition> conditions) {
    }

    public record Override(boolean enabled, String value) {
    }

    public record FeatureDefinition(
            String key,
            boolean defaultEnabled,
            String defaultValue,
            String salt,
            List<Option> options,
            List<SegmentRule> segments,
            Override identityOverride
    ) {
    }

    public record Context(String identityKey, Map<String, String> traits) {
    }

    public record FlagResult(String key, boolean enabled, String value, String reason, String variation) {
    }
}
