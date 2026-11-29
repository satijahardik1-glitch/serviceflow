package com.serviceflow.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "diagnosis_rules")
public class DiagnosisRule {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false) public Long categoryId;
    @Column(nullable = false, length = 120) public String symptom;      // short label shown as a selectable chip
    @Column(nullable = false, columnDefinition = "TEXT") public String keywords = "";   // comma separated, lower case
    @Column(nullable = false, length = 255) public String diagnosis;
    @Column(nullable = false) public double minPrice;
    @Column(nullable = false) public double maxPrice;
    @Column(nullable = false) public int estimatedMinutes;
    @Column(nullable = false) public int priority;                      // tie-breaker (safety-critical rules rank higher)
    @Column(nullable = false) public boolean isDefault;                 // fallback when nothing matches
}
