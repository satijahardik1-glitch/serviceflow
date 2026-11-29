package com.serviceflow.repo;

import com.serviceflow.domain.ServiceCategory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceCategoryRepository extends JpaRepository<ServiceCategory, Long> {
    List<ServiceCategory> findAllByOrderByIdAsc();
    boolean existsByNameOrSlug(String name, String slug);
}
