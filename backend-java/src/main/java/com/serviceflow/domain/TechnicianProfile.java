package com.serviceflow.domain;

import jakarta.persistence.*;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "technician_profiles")
public class TechnicianProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @OneToOne(fetch = FetchType.EAGER, optional = false) @JoinColumn(name = "user_id", nullable = false) public User user;
    @Column(columnDefinition = "TEXT") public String bio;
    @Column(nullable = false, length = 100) public String city;
    @Column(nullable = false) public double baseRate;
    @Column(nullable = false) public int experienceYears;
    @Column(nullable = false) public boolean isAvailable = true;
    @Column(nullable = false, length = 20) public String verificationStatus = "pending";   // pending | verified | rejected
    @Column(length = 50) public String idDocumentType;
    @Column(columnDefinition = "TEXT") public String idDocumentNumber;                      // Fernet-encrypted
    @Column(columnDefinition = "TEXT") public String verificationNote;
    @Column(nullable = false) public double avgRating;
    @Column(nullable = false) public int reviewCount;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "technician_categories",
            joinColumns = @JoinColumn(name = "technician_id"),
            inverseJoinColumns = @JoinColumn(name = "category_id"))
    public Set<ServiceCategory> categories = new HashSet<>();
}
