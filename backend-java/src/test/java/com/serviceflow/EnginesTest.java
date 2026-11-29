package com.serviceflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.serviceflow.engine.DiagnosisEngine;
import com.serviceflow.engine.DiagnosisEngine.Rule;
import com.serviceflow.engine.MatchingEngine;
import com.serviceflow.security.SlidingWindowLimiter;
import java.util.List;
import org.junit.jupiter.api.Test;

class EnginesTest {

    static final List<Rule> ELECTRICAL = List.of(
            new Rule(1, "Tripping breaker / power cut", "trip,tripping,breaker,mcb,fuse,power cut,no power,blackout,overload",
                    "Overloaded circuit or faulty MCB/breaker", 400, 1200, 60, 3, false),
            new Rule(2, "Flickering lights", "flicker,flickering,dim,blinking,loose bulb,holder",
                    "Loose wiring or failing light fixture", 300, 900, 45, 1, false),
            new Rule(3, "Sparks or burning smell", "spark,sparking,burning smell,burnt,shock,hot socket,smoke",
                    "Damaged socket or overheated wiring (safety-critical)", 500, 1800, 90, 9, false),
            new Rule(6, "Other electrical issue", "", "General electrical fault - needs on-site inspection", 300, 1000, 60, 0, true));

    @Test
    void safetyRuleBeatsOtherMatchesWhenSeveralApply() {
        var r = DiagnosisEngine.diagnose(ELECTRICAL, "my lights flicker and there is a burning smell", List.of());
        assertEquals("Damaged socket or overheated wiring (safety-critical)", r.diagnosis());
        assertFalse(r.fallback());
        assertEquals(0.55, r.confidence());          // identical to the Python engine's output for this input
        assertEquals(List.of("burning smell"), r.matchedKeywords());
    }

    @Test
    void selectedSymptomChipBoostsConfidence() {
        var r = DiagnosisEngine.diagnose(ELECTRICAL, "", List.of("Flickering lights"));
        assertEquals("Flickering lights", r.symptom());
        assertEquals(0.95, r.confidence());          // parity vector from the Python engine
        assertEquals(List.of("flickering lights", "flicker", "flickering"), r.matchedKeywords());
    }

    @Test
    void multipleKeywordHitsMatchPythonEngineExactly() {
        var r = DiagnosisEngine.diagnose(ELECTRICAL, "The breaker keeps tripping, total blackout and no power", List.of());
        assertEquals("Overloaded circuit or faulty MCB/breaker", r.diagnosis());
        assertEquals(0.95, r.confidence());
        assertEquals(List.of("trip", "tripping", "breaker", "no power", "blackout"), r.matchedKeywords());
    }

    @Test
    void fallsBackWhenNothingMatches() {
        var r = DiagnosisEngine.diagnose(ELECTRICAL, "something odd", List.of());
        assertTrue(r.fallback());
        assertEquals(0.3, r.confidence());
        assertEquals(300, r.minPrice());
        assertThrows(IllegalArgumentException.class, () -> DiagnosisEngine.diagnose(List.of(), "x", List.of()));
    }

    @Test
    void matchingScoreMatchesDocumentedWeights() {
        var local = MatchingEngine.score(4.5, 3, "Jalandhar", "jalandhar", true, 12);
        assertEquals(36 + 30 + 20 + 10, local.score());
        assertTrue(local.reasons().contains("Based in Jalandhar"));
        var remote = MatchingEngine.score(0, 0, "Ludhiana", "Jalandhar", false, 0);
        assertEquals(20.0, remote.score());           // neutral rating, no city/availability/experience points
        assertEquals(List.of("New on ServiceFlow (no reviews yet)", "Located in Ludhiana, outside Jalandhar", "Currently unavailable"), remote.reasons());
        assertEquals(20 + 15 + 20 + 5, MatchingEngine.score(0, 0, "X", null, true, 5).score());
    }

    @Test
    void limiterEnforcesWindowAndLockoutCounters() {
        var l = new SlidingWindowLimiter();
        for (int i = 0; i < 3; i++) assertTrue(l.allow("ip", 3, 60));
        assertFalse(l.allow("ip", 3, 60));
        assertTrue(l.allow("other", 3, 60));
        l.add("fail"); l.add("fail");
        assertEquals(2, l.count("fail", 900));
        l.clear("fail");
        assertEquals(0, l.count("fail", 900));
        l.reset();
        assertTrue(l.allow("ip", 3, 60));
    }
}
