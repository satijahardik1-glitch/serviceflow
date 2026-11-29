package com.serviceflow.repo;

import com.serviceflow.domain.SavedTechnician;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SavedTechnicianRepository extends JpaRepository<SavedTechnician, Long> {
    Optional<SavedTechnician> findByCustomerIdAndTechnicianId(Long customerId, Long technicianId);
    boolean existsByCustomerIdAndTechnicianId(Long customerId, Long technicianId);
}
