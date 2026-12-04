package com.flagkit.engine;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class EvaluationEngineTest {
    private final EvaluationEngine engine = new EvaluationEngine();

    @Test
    void identityBeatsSegmentAndEnvironment() {
        Eval.FeatureDefinition feature = feature(
                new Eval.Override(true, "identity"),
                List.of(segment(1, "segment", List.of(new Eval.Condition("plan", "EQUAL", "beta"))))
        );
        Eval.FlagResult result = engine.evaluate(List.of(feature), new Eval.Context("user", Map.of("plan", "beta"))).get(0);
        assertEquals("IDENTITY", result.reason());
        assertEquals("identity", result.value());
    }

    @Test
    void segmentBeatsEnvironmentWhenTraitsMatch() {
        Eval.FeatureDefinition feature = feature(
                null,
                List.of(segment(1, "segment", List.of(new Eval.Condition("plan", "EQUAL", "beta"))))
        );
        Eval.FlagResult result = engine.evaluate(List.of(feature), new Eval.Context("user", Map.of("plan", "beta"))).get(0);
        assertEquals("SEGMENT", result.reason());
        assertEquals("segment", result.value());
    }

    @Test
    void unmatchedSegmentFallsThroughToEnvironment() {
        Eval.FeatureDefinition feature = feature(
                null,
                List.of(segment(1, "segment", List.of(new Eval.Condition("plan", "EQUAL", "beta"))))
        );
        Eval.FlagResult result = engine.evaluate(List.of(feature), new Eval.Context("user", Map.of("plan", "free"))).get(0);
        assertEquals("ENVIRONMENT", result.reason());
        assertEquals("default", result.value());
    }

    @Test
    void lowerPriorityNumberWinsWhenTwoSegmentsMatch() {
        Eval.FeatureDefinition feature = feature(null, List.of(
                segment(5, "later", List.of(new Eval.Condition("plan", "EQUAL", "beta"))),
                segment(1, "first", List.of(new Eval.Condition("plan", "EQUAL", "beta")))
        ));
        Eval.FlagResult result = engine.evaluate(List.of(feature), new Eval.Context("user", Map.of("plan", "beta"))).get(0);
        assertEquals("first", result.value());
    }

    @Test
    void multivariateChoiceIsStableForAnIdentity() {
        Eval.FeatureDefinition feature = new Eval.FeatureDefinition(
                "color",
                true,
                "default",
                "salt",
                List.of(new Eval.Option("red", 50), new Eval.Option("blue", 50)),
                List.of(),
                null
        );
        Eval.FlagResult first = engine.evaluate(List.of(feature), new Eval.Context("user-7", Map.of())).get(0);
        Eval.FlagResult second = engine.evaluate(List.of(feature), new Eval.Context("user-7", Map.of())).get(0);
        assertEquals(first.value(), second.value());
        assertEquals("ENVIRONMENT", first.reason());
        assertEquals(first.value(), first.variation());
    }

    @Test
    void environmentFlagsDoNotPickAVariationWithoutIdentity() {
        Eval.FeatureDefinition feature = new Eval.FeatureDefinition(
                "color",
                true,
                "default",
                "salt",
                List.of(new Eval.Option("red", 50), new Eval.Option("blue", 50)),
                List.of(),
                null
        );
        Eval.FlagResult result = engine.evaluate(List.of(feature), new Eval.Context(null, Map.of())).get(0);
        assertEquals("default", result.value());
        assertNull(result.variation());
    }

    private static Eval.FeatureDefinition feature(Eval.Override override, List<Eval.SegmentRule> segments) {
        return new Eval.FeatureDefinition("flag", true, "default", "salt", List.of(), segments, override);
    }

    private static Eval.SegmentRule segment(int priority, String value, List<Eval.Condition> conditions) {
        return new Eval.SegmentRule(priority, true, value, conditions);
    }
}
