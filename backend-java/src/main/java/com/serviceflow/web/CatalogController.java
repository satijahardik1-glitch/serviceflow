package com.serviceflow.web;

import com.serviceflow.service.CatalogService;
import com.serviceflow.web.dto.Dto.CategoryOut;
import com.serviceflow.web.dto.Dto.DiagnoseRequest;
import com.serviceflow.web.dto.Dto.DiagnosisOut;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/services")
public class CatalogController {

    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/categories")
    public List<CategoryOut> categories() {
        return catalog.categories();
    }

    @GetMapping("/symptoms")
    public List<String> symptoms(@RequestParam("category_id") Long categoryId) {
        return catalog.symptoms(categoryId);
    }

    @PostMapping("/diagnose")
    public DiagnosisOut diagnose(@Valid @RequestBody DiagnoseRequest request) {
        boolean noSymptoms = request.symptoms() == null || request.symptoms().isEmpty();
        if ((request.description() == null || request.description().isBlank()) && noSymptoms) {
            throw ApiException.unprocessable("Describe the problem or select at least one symptom");
        }
        try {
            return catalog.diagnose(request.categoryId(), request.description(), request.symptoms());
        } catch (CatalogService.LookupFailed e) {
            throw ApiException.notFound(e.getMessage());
        }
    }
}
