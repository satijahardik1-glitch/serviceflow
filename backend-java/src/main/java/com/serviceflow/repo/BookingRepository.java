package com.serviceflow.repo;

import com.serviceflow.domain.Booking;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Override @EntityGraph(attributePaths = {"customer", "technician", "technician.user", "category"})
    Page<Booking> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "technician", "technician.user", "category"})
    Page<Booking> findByStatus(String status, Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "technician", "technician.user", "category"})
    Page<Booking> findByCustomer_Id(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "technician", "technician.user", "category"})
    Page<Booking> findByCustomer_IdAndStatus(Long customerId, String status, Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "technician", "technician.user", "category"})
    Page<Booking> findByTechnician_Id(Long technicianId, Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "technician", "technician.user", "category"})
    Page<Booking> findByTechnician_IdAndStatus(Long technicianId, String status, Pageable pageable);

    @Query("select count(b) from Booking b where b.technician.id = :technicianId and b.status in :statuses "
            + "and b.scheduledAt > :windowStart and b.scheduledAt < :windowEnd and b.id <> :excludeId")
    long countConflicts(@Param("technicianId") Long technicianId, @Param("statuses") Collection<String> statuses,
                        @Param("windowStart") OffsetDateTime windowStart, @Param("windowEnd") OffsetDateTime windowEnd,
                        @Param("excludeId") Long excludeId);

    @Query("select b.status, count(b) from Booking b group by b.status")
    List<Object[]> countByStatus();

    @Query("select coalesce(sum((b.estimatedMinPrice + b.estimatedMaxPrice) / 2), 0.0) from Booking b where b.status = 'completed'")
    Double completedValue();

    long countByCategory_Id(Long categoryId);
}
