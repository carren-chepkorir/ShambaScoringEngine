package com.kokodev.credit.shamba.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "county_soil_profiles")
public class CountySoilProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String county;

    // DECIMAL(4,2) in V1 migration — BigDecimal so ddl-auto=validate passes
    @Column(name = "typical_ph_min", nullable = false, precision = 4, scale = 2)
    private BigDecimal typicalPhMin;

    @Column(name = "typical_ph_max", nullable = false, precision = 4, scale = 2)
    private BigDecimal typicalPhMax;

    @Column(name = "nitrogen_level", nullable = false)
    private String nitrogenLevel;

    @Column(name = "phosphorus_level", nullable = false)
    private String phosphorusLevel;

    @Column(name = "acidity_risk", nullable = false)
    private String acidityRisk;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String recommendation;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Auto-set timestamp before every save/update
    @PrePersist
    @PreUpdate
    public void touch() {
        this.updatedAt = LocalDateTime.now();
    }
}
