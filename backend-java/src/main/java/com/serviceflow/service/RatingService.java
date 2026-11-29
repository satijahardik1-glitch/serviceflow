package com.serviceflow.service;

import com.serviceflow.domain.TechnicianProfile;
import com.serviceflow.repo.ReviewRepository;
import org.springframework.stereotype.Service;

/** Keeps a technician's cached average rating and review count in sync with the reviews table. */
@Service
public class RatingService {

    private final ReviewRepository reviews;

    public RatingService(ReviewRepository reviews) {
        this.reviews = reviews;
    }

    public void recompute(TechnicianProfile technician) {
        Double avg = reviews.averageRating(technician.id);
        technician.avgRating = avg == null ? 0 : Math.round(avg * 100) / 100.0;
        technician.reviewCount = (int) reviews.countByTechnicianId(technician.id);
    }
}
