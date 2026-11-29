package com.serviceflow.web;

import com.serviceflow.crypto.FieldCrypto;
import com.serviceflow.domain.Booking;
import com.serviceflow.domain.DiagnosisRule;
import com.serviceflow.domain.Review;
import com.serviceflow.domain.ServiceCategory;
import com.serviceflow.domain.TechnicianProfile;
import com.serviceflow.domain.User;
import com.serviceflow.web.dto.Dto.*;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/** Entity -> response DTO conversion. Sensitive-field policy (masking, phone sharing) lives here. */
@Component
public class Mapper {

    public enum IdView { NONE, MASKED, FULL }

    private final FieldCrypto crypto;

    public Mapper(FieldCrypto crypto) {
        this.crypto = crypto;
    }

    public UserOut user(User u) {
        return new UserOut(u.id, u.name, u.email, u.role, u.phone, u.city, u.isActive, u.createdAt);
    }

    public CategoryOut category(ServiceCategory c) {
        return new CategoryOut(c.id, c.name, c.slug, c.description, c.icon);
    }

    public RuleOut rule(DiagnosisRule r) {
        return new RuleOut(r.id, r.categoryId, r.symptom, r.keywords, r.diagnosis, r.minPrice, r.maxPrice,
                r.estimatedMinutes, r.priority, r.isDefault);
    }

    public ReviewOut review(Review r) {
        return new ReviewOut(r.id, r.rating, r.comment, r.customer.name, r.createdAt);
    }

    private List<CategoryOut> categories(TechnicianProfile p) {
        return p.categories.stream().sorted(Comparator.comparing(c -> c.id)).map(this::category).toList();
    }

    /** Public profile: no contact or ID data. */
    public TechnicianOut technicianPublic(TechnicianProfile p) {
        return technician(p, IdView.NONE, null, null, null, null);
    }

    public TechnicianOut technician(TechnicianProfile p, IdView idView, Double score, List<String> reasons,
                                    List<ReviewOut> reviews, Boolean saved) {
        boolean self = idView != IdView.NONE;
        String idNumber = switch (idView) {
            case NONE -> null;
            case MASKED -> crypto.mask(p.idDocumentNumber);
            case FULL -> crypto.decrypt(p.idDocumentNumber);
        };
        return new TechnicianOut(p.id, p.user.id, p.user.name, p.city, p.bio, categories(p), p.baseRate, p.experienceYears,
                p.isAvailable, p.verificationStatus, p.avgRating, p.reviewCount, score, reasons, reviews, saved,
                self ? p.user.email : null, self ? p.user.phone : null,
                self ? p.idDocumentType : null, idNumber, self ? p.verificationNote : null);
    }

    public BookingOut booking(Booking b, Review review) {
        // the customer's phone is shared only once the technician has accepted the job
        boolean sharePhone = b.status.equals("accepted") || b.status.equals("in_progress") || b.status.equals("completed");
        return new BookingOut(b.id, b.status, b.customer.id, b.customer.name, sharePhone ? b.customer.phone : null,
                b.technician.id, b.technician.user.name, b.category.id, b.category.name, b.problemDescription,
                b.diagnosis, b.estimatedMinPrice, b.estimatedMaxPrice, b.estimatedMinutes, b.address, b.city,
                b.scheduledAt, b.createdAt, review == null ? null : review(review));
    }
}
