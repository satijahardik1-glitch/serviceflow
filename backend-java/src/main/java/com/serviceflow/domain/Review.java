package com.serviceflow.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "reviews")
public class Review {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false) public Long bookingId;                 // unique: one review per booking
    @ManyToOne(fetch = FetchType.EAGER, optional = false) @JoinColumn(name = "customer_id") public User customer;
    @Column(nullable = false) public Long technicianId;
    @Column(nullable = false) public int rating;
    @Column(columnDefinition = "TEXT") public String comment;
    @Column(nullable = false) public OffsetDateTime createdAt;

    @PrePersist void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now(ZoneOffset.UTC);
    }
}
