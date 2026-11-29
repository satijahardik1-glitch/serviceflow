package com.serviceflow.web;

import com.serviceflow.security.UserPrincipal;
import com.serviceflow.service.BookingService;
import com.serviceflow.web.dto.Dto.BookingCreate;
import com.serviceflow.web.dto.Dto.BookingOut;
import com.serviceflow.web.dto.Dto.ReviewCreate;
import com.serviceflow.web.dto.Dto.StatusUpdate;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookings;

    public BookingController(BookingService bookings) {
        this.bookings = bookings;
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingOut create(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody BookingCreate request) {
        return bookings.create(user.id(), request);
    }

    @GetMapping("/mine")
    @PreAuthorize("hasAnyRole('CUSTOMER','TECHNICIAN')")
    public ResponseEntity<List<BookingOut>> mine(@AuthenticationPrincipal UserPrincipal user,
                                                 @RequestParam(name = "status_filter", required = false) String statusFilter,
                                                 @RequestParam(defaultValue = "50") int limit,
                                                 @RequestParam(defaultValue = "0") int offset) {
        return Responses.paged(bookings.mine(user, statusFilter, limit, offset));
    }

    @GetMapping("/{id}")
    public BookingOut get(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return bookings.get(user, id);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('CUSTOMER','TECHNICIAN')")
    public BookingOut updateStatus(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                   @Valid @RequestBody StatusUpdate update) {
        return bookings.updateStatus(user, id, update.status());
    }

    @PostMapping("/{id}/review")
    @PreAuthorize("hasRole('CUSTOMER')")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingOut review(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id, @Valid @RequestBody ReviewCreate request) {
        return bookings.addReview(user.id(), id, request);
    }
}
