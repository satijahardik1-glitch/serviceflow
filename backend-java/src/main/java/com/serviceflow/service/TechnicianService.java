package com.serviceflow.service;

import static com.serviceflow.service.Strings.blankToNull;

import com.serviceflow.crypto.FieldCrypto;
import com.serviceflow.domain.SavedTechnician;
import com.serviceflow.domain.ServiceCategory;
import com.serviceflow.domain.TechnicianProfile;
import com.serviceflow.engine.MatchingEngine;
import com.serviceflow.repo.ReviewRepository;
import com.serviceflow.repo.SavedTechnicianRepository;
import com.serviceflow.repo.ServiceCategoryRepository;
import com.serviceflow.repo.TechnicianProfileRepository;
import com.serviceflow.security.UserPrincipal;
import com.serviceflow.web.ApiException;
import com.serviceflow.web.Mapper;
import com.serviceflow.web.Mapper.IdView;
import com.serviceflow.web.dto.Dto.ProfileUpdate;
import com.serviceflow.web.dto.Dto.ReviewOut;
import com.serviceflow.web.dto.Dto.TechnicianOut;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TechnicianService {

    private final TechnicianProfileRepository profiles;
    private final ServiceCategoryRepository categories;
    private final ReviewRepository reviews;
    private final SavedTechnicianRepository saved;
    private final FieldCrypto crypto;
    private final Mapper mapper;

    public TechnicianService(TechnicianProfileRepository profiles, ServiceCategoryRepository categories, ReviewRepository reviews,
                             SavedTechnicianRepository saved, FieldCrypto crypto, Mapper mapper) {
        this.profiles = profiles;
        this.categories = categories;
        this.reviews = reviews;
        this.saved = saved;
        this.crypto = crypto;
        this.mapper = mapper;
    }

    private record Ranked(TechnicianProfile profile, MatchingEngine.Scored scored) {}

    /** Smart matching: verified technicians with the skill, ranked by a transparent score. */
    @Transactional(readOnly = true)
    public List<TechnicianOut> match(Long categoryId, String city, boolean availableOnly, int limit) {
        if (limit < 1 || limit > 100) {
            throw ApiException.unprocessable("limit must be between 1 and 100");
        }
        List<TechnicianProfile> pool = categoryId == null ? profiles.findVerified() : profiles.findVerifiedByCategory(categoryId);
        return pool.stream()
                .filter(t -> !availableOnly || t.isAvailable)
                .map(t -> new Ranked(t, MatchingEngine.score(t.avgRating, t.reviewCount, t.city, city, t.isAvailable, t.experienceYears)))
                .sorted(Comparator.comparingDouble((Ranked r) -> -r.scored().score())
                        .thenComparingDouble(r -> r.profile().baseRate)
                        .thenComparing(r -> r.profile().id))
                .limit(limit)
                .map(r -> mapper.technician(r.profile(), IdView.NONE, r.scored().score(), r.scored().reasons(), null, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public TechnicianOut detail(Long id, UserPrincipal viewer) {
        TechnicianProfile t = profiles.findById(id).orElseThrow(() -> ApiException.notFound("Technician not found"));
        boolean privileged = viewer != null && (viewer.role().equals("admin") || viewer.id() == t.user.id);
        if (!t.verificationStatus.equals("verified") && !privileged) {
            throw ApiException.notFound("Technician not found");
        }
        List<ReviewOut> reviewList = reviews.findByTechnicianIdOrderByCreatedAtDesc(t.id).stream().map(mapper::review).toList();
        boolean isSaved = viewer != null && viewer.role().equals("customer")
                && saved.existsByCustomerIdAndTechnicianId(viewer.id(), t.id);
        return mapper.technician(t, IdView.NONE, null, null, reviewList, isSaved);
    }

    private TechnicianProfile ownProfile(long userId) {
        return profiles.findByUser_Id(userId).orElseThrow(() -> ApiException.notFound("Technician profile not found"));
    }

    @Transactional(readOnly = true)
    public TechnicianOut me(long userId) {
        return mapper.technician(ownProfile(userId), IdView.MASKED, null, null, null, null);
    }

    @Transactional
    public TechnicianOut updateMe(long userId, ProfileUpdate d) {
        TechnicianProfile profile = ownProfile(userId);

        if (d.categoryIds() != null) {
            Set<Long> ids = new LinkedHashSet<>(d.categoryIds());
            if (ids.isEmpty()) {
                throw ApiException.unprocessable("Select at least one service category");
            }
            List<ServiceCategory> found = categories.findAllById(ids);
            if (found.size() != ids.size()) {
                throw ApiException.unprocessable("One or more service categories are invalid");
            }
            profile.categories = new HashSet<>(found);
        }
        if (d.phone() != null) profile.user.phone = blankToNull(d.phone());
        if (d.bio() != null) profile.bio = blankToNull(d.bio());
        if (d.city() != null) profile.city = d.city().strip();
        if (d.baseRate() != null) profile.baseRate = d.baseRate();
        if (d.experienceYears() != null) profile.experienceYears = d.experienceYears();

        boolean idChanged = false;
        if (d.idDocumentNumber() != null) {
            String raw = d.idDocumentNumber().strip();
            if (!raw.isEmpty() && !raw.startsWith("•")) { // a masked echo from the UI means "unchanged"
                if (raw.length() < 4) {
                    throw ApiException.unprocessable("ID number looks too short");
                }
                if (!raw.equals(crypto.decrypt(profile.idDocumentNumber))) {
                    profile.idDocumentNumber = crypto.encrypt(raw);
                    idChanged = true;
                }
            }
        }
        if (d.idDocumentType() != null && !d.idDocumentType().equals(profile.idDocumentType)) {
            profile.idDocumentType = d.idDocumentType();
            idChanged = true;
        }
        // (re)submitting ID details sends the profile back to the admin review queue
        if (idChanged && !profile.verificationStatus.equals("pending")) {
            profile.verificationStatus = "pending";
            profile.verificationNote = null;
        }
        return mapper.technician(profile, IdView.MASKED, null, null, null, null);
    }

    @Transactional
    public TechnicianOut setAvailability(long userId, boolean available) {
        TechnicianProfile profile = ownProfile(userId);
        profile.isAvailable = available;
        return mapper.technician(profile, IdView.MASKED, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<TechnicianOut> savedBy(long customerId) {
        return profiles.findSavedBy(customerId).stream().map(mapper::technicianPublic).toList();
    }

    @Transactional
    public void save(long customerId, Long technicianId) {
        TechnicianProfile t = profiles.findById(technicianId).orElse(null);
        if (t == null || !t.verificationStatus.equals("verified")) {
            throw ApiException.notFound("Technician not found");
        }
        if (!saved.existsByCustomerIdAndTechnicianId(customerId, technicianId)) {
            SavedTechnician row = new SavedTechnician();
            row.customerId = customerId;
            row.technicianId = technicianId;
            saved.save(row);
        }
    }

    @Transactional
    public void unsave(long customerId, Long technicianId) {
        saved.findByCustomerIdAndTechnicianId(customerId, technicianId).ifPresent(saved::delete);
    }
}
