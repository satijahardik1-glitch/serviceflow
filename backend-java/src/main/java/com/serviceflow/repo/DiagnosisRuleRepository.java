package com.serviceflow.repo;

import com.serviceflow.domain.DiagnosisRule;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DiagnosisRuleRepository extends JpaRepository<DiagnosisRule, Long> {
    List<DiagnosisRule> findByCategoryId(Long categoryId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update DiagnosisRule r set r.isDefault = false where r.categoryId = :categoryId and r.id <> :keepId")
    int clearOtherDefaults(@Param("categoryId") Long categoryId, @Param("keepId") Long keepId);
}
