package com.kokodev.credit.shamba.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SoilResult {
    private String county;           // e.g. "Kisumu"
    private double ph;               // e.g. 5.8
    private String acidityRisk;      // "HIGH" | "MODERATE" | "LOW"
    private String nitrogenLevel;    // "VERY_LOW" | "LOW" | "MEDIUM"
    private String phosphorusLevel;  // "LOW" | "MEDIUM" | "HIGH" (from DB only)
    private String recommendation;   // human-readable advice string
    private String dataSource;       // where data came from (SoilGrids / DB / fallback)
    private String scoringGuidance;
}
