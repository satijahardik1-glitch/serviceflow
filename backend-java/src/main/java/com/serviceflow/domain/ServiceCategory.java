package com.serviceflow.domain;

import jakarta.persistence.*;
import java.util.Objects;

@Entity
@Table(name = "service_categories")
public class ServiceCategory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 80) public String name;
    @Column(nullable = false, length = 80) public String slug;
    @Column(nullable = false, columnDefinition = "TEXT") public String description = "";
    @Column(nullable = false, length = 16) public String icon = "🛠️";

    @Override public boolean equals(Object o) {
        return o instanceof ServiceCategory c && id != null && Objects.equals(id, c.id);
    }
    @Override public int hashCode() { return Objects.hashCode(id); }
}
