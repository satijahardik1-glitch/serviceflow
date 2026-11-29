package com.serviceflow.service;

import com.serviceflow.domain.DiagnosisRule;
import com.serviceflow.domain.ServiceCategory;
import com.serviceflow.engine.DiagnosisEngine;
import com.serviceflow.repo.DiagnosisRuleRepository;
import com.serviceflow.repo.ServiceCategoryRepository;
import com.serviceflow.web.Mapper;
import com.serviceflow.web.dto.Dto.CategoryOut;
import com.serviceflow.web.dto.Dto.DiagnosisOut;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Service categories, selectable symptoms, and the rule-based diagnosis/price estimate. */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    /** Thrown when the category or its rules do not exist; callers map it to 404 (API) or 400 (booking). */
    public static class LookupFailed extends RuntimeException {
        public LookupFailed(String message) {
            super(message);
        }
    }

    private final ServiceCategoryRepository categories;
    private final DiagnosisRuleRepository rules;
    private final Mapper mapper;

    public CatalogService(ServiceCategoryRepository categories, DiagnosisRuleRepository rules, Mapper mapper) {
        this.categories = categories;
        this.rules = rules;
        this.mapper = mapper;
    }

    public List<CategoryOut> categories() {
        return categories.findAllByOrderByIdAsc().stream().map(mapper::category).toList();
    }

    /** Common symptoms (selectable chips) for a category, most important first. */
    public List<String> symptoms(Long categoryId) {
        return rules.findByCategoryId(categoryId).stream()
                .filter(r -> !r.isDefault)
                .sorted(Comparator.comparingInt((DiagnosisRule r) -> -r.priority).thenComparing(r -> r.id))
                .map(r -> r.symptom)
                .toList();
    }

    public DiagnosisOut diagnose(Long categoryId, String description, List<String> symptoms) {
        ServiceCategory category = categories.findById(categoryId).orElseThrow(() -> new LookupFailed("Service category not found"));
        List<DiagnosisRule> categoryRules = rules.findByCategoryId(categoryId);
        if (categoryRules.isEmpty()) {
            throw new LookupFailed("No diagnosis rules configured for this category");
        }
        var engineRules = categoryRules.stream()
                .map(r -> new DiagnosisEngine.Rule(r.id, r.symptom, r.keywords, r.diagnosis, r.minPrice, r.maxPrice,
                        r.estimatedMinutes, r.priority, r.isDefault))
                .toList();
        var result = DiagnosisEngine.diagnose(engineRules, description, symptoms == null ? List.of() : symptoms);
        return new DiagnosisOut(category.id, category.name, result.diagnosis(), result.estimatedMinutes(), result.minPrice(),
                result.maxPrice(), result.matchedKeywords(), result.confidence(), result.fallback(), result.symptom());
    }
}
