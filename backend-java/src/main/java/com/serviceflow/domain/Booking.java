package com.serviceflow.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "bookings")
public class Booking {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.EAGER, optional = false) @JoinColumn(name = "customer_id") public User customer;
    @ManyToOne(fetch = FetchType.EAGER, optional = false) @JoinColumn(name = "technician_id") public TechnicianProfile technician;
    @ManyToOne(fetch = FetchType.EAGER, optional = false) @JoinColumn(name = "category_id") public ServiceCategory category;
    @Column(nullable = false, columnDefinition = "TEXT") public String problemDescription;
    @Column(nullable = false, length = 255) public String diagnosis;
    @Column(nullable = false) public double estimatedMinPrice;
    @Column(nullable = false) public double estimatedMaxPrice;
    @Column(nullable = false) public int estimatedMinutes;
    @Column(nullable = false, columnDefinition = "TEXT") public String address;
    @Column(nullable = false, length = 100) public String city;
    @Column(nullable = false) public OffsetDateTime scheduledAt;
    @Column(nullable = false, length = 20) public String status = "pending";
    @Column(nullable = false) public OffsetDateTime createdAt;
    @Column(nullable = false) public OffsetDateTime updatedAt;

    @PrePersist void onCreate() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }
    @PreUpdate void onUpdate() { updatedAt = OffsetDateTime.now(ZoneOffset.UTC); }
}
