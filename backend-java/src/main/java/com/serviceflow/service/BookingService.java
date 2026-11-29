package com.serviceflow.service;

import static com.serviceflow.service.Strings.blankToNull;

import com.serviceflow.domain.Booking;
import com.serviceflow.domain.Review;
import com.serviceflow.domain.ServiceCategory;
import com.serviceflow.domain.TechnicianProfile;
import com.serviceflow.domain.User;
import com.serviceflow.repo.BookingRepository;
import com.serviceflow.repo.ReviewRepository;
import com.serviceflow.repo.ServiceCategoryRepository;
import com.serviceflow.repo.TechnicianProfileRepository;
import com.serviceflow.repo.UserRepository;
import com.serviceflow.security.UserPrincipal;
import com.serviceflow.web.ApiException;
import com.serviceflow.web.Mapper;
import com.serviceflow.web.OffsetPageRequest;
import com.serviceflow.web.dto.Dto.BookingCreate;
import com.serviceflow.web.dto.Dto.BookingOut;
import com.serviceflow.web.dto.Dto.DiagnosisOut;
import com.serviceflow.web.dto.Dto.ReviewCreate;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Booking lifecycle: pending -> accepted -> in_progress -> completed (or rejected / cancelled). */
@Service
public class BookingService {

    private static final Map<String, Set<String>> TECHNICIAN_TRANSITIONS = Map.of(
            "pending", Set.of("accepted", "rejected"),
            "accepted", Set.of("in_progress", "cancelled"),
            "in_progress", Set.of("completed", "cancelled"));
    private static final Map<String, Set<String>> CUSTOMER_TRANSITIONS = Map.of(
            "pending", Set.of("cancelled"),
            "accepted", Set.of("cancelled"));
    private static final List<String> ACTIVE_STATUSES = List.of("accepted", "in_progress");
    private static final Duration JOB_WINDOW = Duration.ofHours(2);

    @PersistenceContext
    private EntityManager em;

    private final BookingRepository bookings;
    private final ReviewRepository reviews;
    private final UserRepository users;
    private final TechnicianProfileRepository profiles;
    private final ServiceCategoryRepository categories;
    private final CatalogService catalog;
    private final RatingService ratings;
    private final Mapper mapper;

    public BookingService(BookingRepository bookings, ReviewRepository reviews, UserRepository users,
                          TechnicianProfileRepository profiles, ServiceCategoryRepository categories,
                          CatalogService catalog, RatingService ratings, Mapper mapper) {
        this.bookings = bookings;
        this.reviews = reviews;
        this.users = users;
        this.profiles = profiles;
        this.categories = categories;
        this.catalog = catalog;
        this.ratings = ratings;
        this.mapper = mapper;
    }

    private boolean hasConflict(Long technicianId, OffsetDateTime when, Long excludeId) {
        return bookings.countConflicts(technicianId, ACTIVE_STATUSES, when.minus(JOB_WINDOW), when.plus(JOB_WINDOW),
                excludeId == null ? -1L : excludeId) > 0;
    }

    private static OffsetDateTime utc(OffsetDateTime t) {
        return t.withOffsetSameInstant(ZoneOffset.UTC);
    }

    private static void ensureParticipant(Booking b, UserPrincipal viewer) {
        boolean allowed = viewer.role().equals("admin") || Objects.equals(b.customer.id, viewer.id())
                || Objects.equals(b.technician.user.id, viewer.id());
        if (!allowed) {
            throw ApiException.forbidden("You do not have access to this booking");
        }
    }

    private BookingOut out(Booking b) {
        return mapper.booking(b, reviews.findByBookingId(b.id).orElse(null));
    }

    /** Converts a page of bookings, loading their reviews in one query. */
    public List<BookingOut> toOut(List<Booking> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, Review> byBooking = reviews.findByBookingIdIn(list.stream().map(b -> b.id).toList()).stream()
                .collect(Collectors.toMap(r -> r.bookingId, Function.identity()));
        return list.stream().map(b -> mapper.booking(b, byBooking.get(b.id))).toList();
    }

    @Transactional
    public BookingOut create(long customerId, BookingCreate d) {
        User customer = users.findById(customerId).orElseThrow(() -> ApiException.unauthorized("Could not validate credentials"));
        // row lock: concurrent requests for the same technician are serialised from here to commit
        TechnicianProfile tech = profiles.lockById(d.technicianId()).orElse(null);
        if (tech == null || !tech.verificationStatus.equals("verified") || !tech.user.isActive) {
            throw ApiException.notFound("Technician not found or not verified");
        }
        if (!tech.isAvailable) {
            throw ApiException.conflict("This technician is currently unavailable");
        }
        if (tech.categories.stream().noneMatch(c -> c.id.equals(d.categoryId()))) {
            throw ApiException.badRequest("This technician does not offer the selected service");
        }

        OffsetDateTime when = utc(d.scheduledAt());
        if (!when.isAfter(OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(30))) {
            throw ApiException.unprocessable("Please choose a time at least 30 minutes from now");
        }
        if (hasConflict(tech.id, when, null)) {
            throw ApiException.conflict("The technician already has a confirmed job around that time. Pick another slot.");
        }

        DiagnosisOut estimate;
        try {
            estimate = catalog.diagnose(d.categoryId(), d.problemDescription(), d.symptoms());
        } catch (CatalogService.LookupFailed e) {
            throw ApiException.badRequest(e.getMessage());
        }
        ServiceCategory category = categories.findById(d.categoryId()).orElseThrow(() -> ApiException.badRequest("Service category not found"));

        Booking b = new Booking();
        b.customer = customer;
        b.technician = tech;
        b.category = category;
        b.problemDescription = d.problemDescription().strip();
        b.diagnosis = estimate.diagnosis(); // estimates are always computed server-side
        b.estimatedMinPrice = estimate.minPrice();
        b.estimatedMaxPrice = estimate.maxPrice();
        b.estimatedMinutes = estimate.estimatedMinutes();
        b.address = d.address().strip();
        b.city = d.city().strip();
        b.scheduledAt = when;
        b.status = "pending";
        bookings.save(b);
        return mapper.booking(b, null);
    }

    @Transactional(readOnly = true)
    public PageResult<BookingOut> mine(UserPrincipal user, String statusFilter, int limit, int offset) {
        Pageable page = OffsetPageRequest.of(limit, offset, Sort.by(Sort.Order.desc("scheduledAt"), Sort.Order.desc("id")));
        String status = blankToNull(statusFilter);
        Page<Booking> result;
        if (user.role().equals("customer")) {
            result = status == null ? bookings.findByCustomer_Id(user.id(), page) : bookings.findByCustomer_IdAndStatus(user.id(), status, page);
        } else {
            TechnicianProfile profile = profiles.findByUser_Id(user.id()).orElse(null);
            if (profile == null) {
                return new PageResult<>(List.of(), 0);
            }
            result = status == null ? bookings.findByTechnician_Id(profile.id, page) : bookings.findByTechnician_IdAndStatus(profile.id, status, page);
        }
        return new PageResult<>(toOut(result.getContent()), result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public BookingOut get(UserPrincipal viewer, long id) {
        Booking b = bookings.findById(id).orElseThrow(() -> ApiException.notFound("Booking not found"));
        ensureParticipant(b, viewer);
        return out(b);
    }

    @Transactional
    public BookingOut updateStatus(UserPrincipal user, long id, String newStatus) {
        Booking b = bookings.findById(id).orElseThrow(() -> ApiException.notFound("Booking not found"));
        ensureParticipant(b, user);
        profiles.lockById(b.technician.id); // serialise status changes per technician
        em.refresh(b);                      // re-read the booking after acquiring the lock

        Map<String, Set<String>> transitions = user.role().equals("customer") ? CUSTOMER_TRANSITIONS : TECHNICIAN_TRANSITIONS;
        if (!transitions.getOrDefault(b.status, Set.of()).contains(newStatus)) {
            throw ApiException.conflict("Cannot change a booking from '" + b.status + "' to '" + newStatus + "'");
        }
        if (newStatus.equals("accepted") && hasConflict(b.technician.id, utc(b.scheduledAt), b.id)) {
            throw ApiException.conflict("You already have a confirmed job around that time. Reject or reschedule one of them.");
        }
        b.status = newStatus;
        return out(b);
    }

    @Transactional
    public BookingOut addReview(long customerId, long bookingId, ReviewCreate d) {
        Booking b = bookings.findById(bookingId).orElseThrow(() -> ApiException.notFound("Booking not found"));
        if (!Objects.equals(b.customer.id, customerId)) {
            throw ApiException.forbidden("You can only review your own bookings");
        }
        if (!b.status.equals("completed")) {
            throw ApiException.conflict("You can review a booking only after it is completed");
        }
        if (reviews.findByBookingId(b.id).isPresent()) {
            throw ApiException.conflict("You have already reviewed this booking");
        }
        Review r = new Review();
        r.bookingId = b.id;
        r.customer = b.customer;
        r.technicianId = b.technician.id;
        r.rating = d.rating();
        r.comment = blankToNull(d.comment());
        try {
            reviews.saveAndFlush(r);
        } catch (DataIntegrityViolationException e) { // concurrent duplicate (unique booking_id)
            throw ApiException.conflict("You have already reviewed this booking");
        }
        ratings.recompute(b.technician);
        return mapper.booking(b, r);
    }
}
