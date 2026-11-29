package com.serviceflow.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 120) public String name;
    @Column(nullable = false, length = 255) public String email;
    @Column(nullable = false, length = 255) public String hashedPassword;
    @Column(nullable = false, length = 20) public String role;     // customer | technician | admin
    @Column(length = 30) public String phone;
    @Column(length = 100) public String city;
    @Column(nullable = false) public boolean isActive = true;
    @Column(nullable = false) public OffsetDateTime createdAt;

    @PrePersist void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now(ZoneOffset.UTC);
    }
}
