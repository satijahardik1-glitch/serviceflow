package com.serviceflow.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Technician ranking score (0-100): rating 40 + same city 30 + available 20 + experience 10 (framework-free).
 * Unrated technicians receive a neutral 20 rating points; no requested city gives a neutral 15 location points.
 */
public final class MatchingEngine {

    private MatchingEngine() {}

    public record Scored(double score, List<String> reasons) {}

    public static Scored score(double avgRating, int reviewCount, String techCity, String wantedCity,
                               boolean available, int experienceYears) {
        List<String> reasons = new ArrayList<>();
        double ratingPts;
        if (reviewCount > 0) {
            ratingPts = avgRating / 5 * 40;
            reasons.add(String.format(Locale.ROOT, "Rated %.1f/5 from %d reviews", avgRating, reviewCount));
        } else {
            ratingPts = 20;
            reasons.add("New on ServiceFlow (no reviews yet)");
        }
        String wanted = wantedCity == null ? "" : wantedCity.strip();
        double cityPts;
        if (wanted.isEmpty()) {
            cityPts = 15;
        } else if (techCity.strip().equalsIgnoreCase(wanted)) {
            cityPts = 30;
            reasons.add("Based in " + techCity);
        } else {
            cityPts = 0;
            reasons.add("Located in " + techCity + ", outside " + wanted);
        }
        double availPts = available ? 20 : 0;
        reasons.add(available ? "Available now" : "Currently unavailable");
        double expPts = Math.min(experienceYears, 10);
        if (experienceYears > 0) {
            reasons.add(experienceYears + " yrs experience");
        }
        double total = Math.round((ratingPts + cityPts + availPts + expPts) * 10) / 10.0;
        return new Scored(total, reasons);
    }
}
