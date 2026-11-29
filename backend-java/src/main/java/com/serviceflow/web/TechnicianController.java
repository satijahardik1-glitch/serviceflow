package com.serviceflow.web;

import com.serviceflow.security.UserPrincipal;
import com.serviceflow.service.TechnicianService;
import com.serviceflow.web.dto.Dto.AvailabilityUpdate;
import com.serviceflow.web.dto.Dto.ProfileUpdate;
import com.serviceflow.web.dto.Dto.TechnicianOut;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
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

@RestController
@RequestMapping("/api/technicians")
public class TechnicianController {

    private final TechnicianService technicians;

    public TechnicianController(TechnicianService technicians) {
        this.technicians = technicians;
    }

    @GetMapping("/match")
    public List<TechnicianOut> match(@RequestParam(name = "category_id", required = false) Long categoryId,
                                     @RequestParam(required = false) String city,
                                     @RequestParam(name = "available_only", defaultValue = "false") boolean availableOnly,
                                     @RequestParam(defaultValue = "30") int limit) {
        return technicians.match(categoryId, city, availableOnly, limit);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public TechnicianOut me(@AuthenticationPrincipal UserPrincipal user) {
        return technicians.me(user.id());
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public TechnicianOut updateMe(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody ProfileUpdate update) {
        return technicians.updateMe(user.id(), update);
    }

    @PatchMapping("/me/availability")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public TechnicianOut availability(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody AvailabilityUpdate update) {
        return technicians.setAvailability(user.id(), update.isAvailable());
    }

    @GetMapping("/saved")
    @PreAuthorize("hasRole('CUSTOMER')")
    public List<TechnicianOut> saved(@AuthenticationPrincipal UserPrincipal user) {
        return technicians.savedBy(user.id());
    }

    @PostMapping("/{id}/save")
    @PreAuthorize("hasRole('CUSTOMER')")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Boolean> save(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        technicians.save(user.id(), id);
        return Map.of("saved", true);
    }

    @DeleteMapping("/{id}/save")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Map<String, Boolean> unsave(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        technicians.unsave(user.id(), id);
        return Map.of("saved", false);
    }

    /** Public profile; anonymous visitors see verified technicians only. */
    @GetMapping("/{id}")
    public TechnicianOut detail(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal viewer) {
        return technicians.detail(id, viewer);
    }
}
