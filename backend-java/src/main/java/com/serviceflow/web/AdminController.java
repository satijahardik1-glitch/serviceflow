package com.serviceflow.web;

import com.serviceflow.security.UserPrincipal;
import com.serviceflow.service.AdminService;
import com.serviceflow.web.dto.Dto.AdminMetrics;
import com.serviceflow.web.dto.Dto.BookingOut;
import com.serviceflow.web.dto.Dto.CategoryCreate;
import com.serviceflow.web.dto.Dto.CategoryOut;
import com.serviceflow.web.dto.Dto.RuleOut;
import com.serviceflow.web.dto.Dto.RuleRequest;
import com.serviceflow.web.dto.Dto.TechnicianOut;
import com.serviceflow.web.dto.Dto.UserOut;
import com.serviceflow.web.dto.Dto.UserStatusUpdate;
import com.serviceflow.web.dto.Dto.VerificationUpdate;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin-only endpoints (also enforced by SecurityConfig's /api/admin/** rule). */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/metrics")
    public AdminMetrics metrics() {
        return admin.metrics();
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserOut>> users(@RequestParam(required = false) String role,
                                               @RequestParam(defaultValue = "50") int limit,
                                               @RequestParam(defaultValue = "0") int offset) {
        return Responses.paged(admin.users(role, limit, offset));
    }

    @PatchMapping("/users/{id}/status")
    public UserOut setUserStatus(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id, @Valid @RequestBody UserStatusUpdate update) {
        return admin.setUserActive(me.id(), id, update.isActive());
    }

    @GetMapping("/technicians")
    public ResponseEntity<List<TechnicianOut>> technicians(@AuthenticationPrincipal UserPrincipal me,
                                                           @RequestParam(required = false) String status,
                                                           @RequestParam(defaultValue = "50") int limit,
                                                           @RequestParam(defaultValue = "0") int offset) {
        return Responses.paged(admin.technicians(me.id(), status, limit, offset));
    }

    @PatchMapping("/technicians/{id}/verification")
    public TechnicianOut verification(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                                      @Valid @RequestBody VerificationUpdate update) {
        return admin.reviewVerification(me.id(), id, update);
    }

    @GetMapping("/bookings")
    public ResponseEntity<List<BookingOut>> bookings(@RequestParam(required = false) String status,
                                                     @RequestParam(defaultValue = "50") int limit,
                                                     @RequestParam(defaultValue = "0") int offset) {
        return Responses.paged(admin.bookings(status, limit, offset));
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryOut createCategory(@Valid @RequestBody CategoryCreate request) {
        return admin.createCategory(request);
    }

    @DeleteMapping("/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(@PathVariable Long id) {
        admin.deleteCategory(id);
    }

    @GetMapping("/rules")
    public List<RuleOut> rules(@RequestParam("category_id") Long categoryId) {
        return admin.listRules(categoryId);
    }

    @PostMapping("/rules")
    @ResponseStatus(HttpStatus.CREATED)
    public RuleOut createRule(@Valid @RequestBody RuleRequest request) {
        return admin.createRule(request);
    }

    @PutMapping("/rules/{id}")
    public RuleOut updateRule(@PathVariable Long id, @Valid @RequestBody RuleRequest request) {
        return admin.updateRule(id, request);
    }

    @DeleteMapping("/rules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRule(@PathVariable Long id) {
        admin.deleteRule(id);
    }
}
