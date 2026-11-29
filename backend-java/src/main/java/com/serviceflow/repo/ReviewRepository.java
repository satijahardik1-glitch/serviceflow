package com.serviceflow.repo;

import com.serviceflow.domain.Review;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    Optional<Review> findByBookingId(Long bookingId);
    List<Review> findByBookingIdIn(Collection<Long> bookingIds);
    List<Review> findByTechnicianIdOrderByCreatedAtDesc(Long technicianId);
    long countByTechnicianId(Long technicianId);

    @Query("select avg(r.rating) from Review r where r.technicianId = :technicianId")
    Double averageRating(@Param("technicianId") Long technicianId);
}
