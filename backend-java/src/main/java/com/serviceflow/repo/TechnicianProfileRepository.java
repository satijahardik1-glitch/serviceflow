package com.serviceflow.repo;

import com.serviceflow.domain.TechnicianProfile;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TechnicianProfileRepository extends JpaRepository<TechnicianProfile, Long> {

    Optional<TechnicianProfile> findByUser_Id(Long userId);

    @Query("select t from TechnicianProfile t where t.verificationStatus = 'verified' and t.user.isActive = true")
    List<TechnicianProfile> findVerified();

    @Query("select distinct t from TechnicianProfile t join t.categories c "
            + "where t.verificationStatus = 'verified' and t.user.isActive = true and c.id = :categoryId")
    List<TechnicianProfile> findVerifiedByCategory(@Param("categoryId") Long categoryId);

    Page<TechnicianProfile> findByVerificationStatus(String status, Pageable pageable);

    /** Row lock (SELECT ... FOR UPDATE): serialises concurrent booking/accept requests for one technician. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TechnicianProfile t where t.id = :id")
    Optional<TechnicianProfile> lockById(@Param("id") Long id);

    @Query("select t.verificationStatus, count(t) from TechnicianProfile t group by t.verificationStatus")
    List<Object[]> countByStatus();

    @Query("select avg(t.avgRating) from TechnicianProfile t where t.reviewCount > 0")
    Double averageRating();

    @Query("select t from TechnicianProfile t join SavedTechnician s on s.technicianId = t.id "
            + "where s.customerId = :customerId order by s.createdAt desc")
    List<TechnicianProfile> findSavedBy(@Param("customerId") Long customerId);

    @Query("select count(t) from TechnicianProfile t join t.categories c where c.id = :categoryId")
    long countOfferingCategory(@Param("categoryId") Long categoryId);
}
