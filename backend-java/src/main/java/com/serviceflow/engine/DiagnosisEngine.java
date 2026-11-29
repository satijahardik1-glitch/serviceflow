package com.serviceflow.engine;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Deterministic, rule-based problem diagnosis and price estimation (framework-free).
 *
 * <p>Every non-fallback rule of the category is scored against the customer's text (description + chosen symptoms):
 * +5 when the rule's symptom chip was selected, +2 per matched multi-word keyword, +1 per matched single-word
 * keyword, plus priority/10 as a deterministic tie-breaker. The best rule wins; with no match the fallback rule is used.
 */
public final class DiagnosisEngine {

    private DiagnosisEngine() {}

    public record Rule(long id, String symptom, String keywords, String diagnosis, double minPrice, double maxPrice,
                       int estimatedMinutes, int priority, boolean isDefault) {}

    public record Result(String diagnosis, int estimatedMinutes, double minPrice, double maxPrice,
                         List<String> matchedKeywords, double confidence, boolean fallback, String symptom) {}

    public static Result diagnose(List<Rule> rules, String description, List<String> symptoms) {
        if (rules.isEmpty()) {
            throw new IllegalArgumentException("No diagnosis rules configured for this category");
        }
        Set<String> chips = new LinkedHashSet<>();
        List<String> parts = new ArrayList<>();
        parts.add(description == null ? "" : description);
        for (String s : symptoms) {
            parts.add(s);
            if (!s.isBlank()) {
                chips.add(s.strip().toLowerCase(Locale.ROOT));
            }
        }
        String text = String.join(" ", parts).toLowerCase(Locale.ROOT);

        Rule best = null;
        double bestScore = 0;
        List<String> bestHits = List.of();
        for (Rule rule : rules) {
            if (rule.isDefault()) {
                continue;
            }
            List<String> hits = new ArrayList<>();
            for (String raw : rule.keywords().split(",")) {
                String k = raw.strip().toLowerCase(Locale.ROOT);
                if (!k.isEmpty() && text.contains(k)) {
                    hits.add(k);
                }
            }
            double score = 0;
            for (String k : hits) {
                score += k.contains(" ") ? 2 : 1;
            }
            String symptomKey = rule.symptom().toLowerCase(Locale.ROOT);
            if (chips.contains(symptomKey)) {
                score += 5;
                List<String> reordered = new ArrayList<>();
                reordered.add(symptomKey);
                for (String h : hits) {
                    if (!h.equals(symptomKey)) {
                        reordered.add(h);
                    }
                }
                hits = reordered;
            }
            if (score == 0) {
                continue;
            }
            score += rule.priority() / 10.0;
            if (score > bestScore) {
                best = rule;
                bestScore = score;
                bestHits = hits;
            }
        }

        boolean fallback = best == null;
        double confidence;
        if (fallback) {
            best = rules.stream().filter(Rule::isDefault).findFirst().orElse(rules.get(0));
            confidence = 0.3;
        } else {
            boolean chipSelected = chips.contains(best.symptom().toLowerCase(Locale.ROOT));
            confidence = Math.round(Math.min(0.95, 0.45 + 0.1 * bestHits.size() + (chipSelected ? 0.2 : 0)) * 100) / 100.0;
        }
        return new Result(best.diagnosis(), best.estimatedMinutes(), best.minPrice(), best.maxPrice(),
                fallback ? List.of() : bestHits.subList(0, Math.min(6, bestHits.size())),
                confidence, fallback, fallback ? null : best.symptom());
    }
}
