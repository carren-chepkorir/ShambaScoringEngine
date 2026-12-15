package com.kokodev.credit.shamba.Tools;

import com.kokodev.credit.shamba.dtos.SoilResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;
@Slf4j
@Component
public class SoilHealthTool {
    private final WebClient webClient;
    private final JdbcTemplate jdbc;

    private static final String SOILGRIDS_BASE = "https://rest.isric.org";

    public SoilHealthTool(WebClient.Builder builder, JdbcTemplate jdbc) {
        this.webClient = builder.baseUrl(SOILGRIDS_BASE).build();
        this.jdbc      = jdbc;
    }

    /**
     * Get soil health profile for a farmer's location.
     *
     * @param county  always required — used for DB fallback
     * @param lat     optional — enables SoilGrids precise lookup
     * @param lon     optional — enables SoilGrids precise lookup
     * @return SoilResult with pH, acidity risk, scoring guidance
     */
    public SoilResult getCountySoilProfile(String county, Double lat, Double lon) {
        log.info("[SoilHealthTool] county={}, lat={}, lon={}", county, lat, lon);

        // Try SoilGrids ISRIC if coordinates are provided
        if (lat != null && lon != null) {
            try {
                SoilResult result = callSoilGrids(county, lat, lon);
                if (result != null) {
                    log.info("[SoilHealthTool] SoilGrids success: pH={}, county={}",
                            result.getPh(), county);
                    return result;
                }
            } catch (Exception e) {
                log.warn("[SoilHealthTool] SoilGrids failed: {}. Trying DB.", e.getMessage());
            }
        }

        // Fallback to DB county table
        return getFromDatabase(county);
    }

    // ── SoilGrids ISRIC API ───────────────────────────────────

    /**
     * Calls SoilGrids v2.0 API for soil properties at exact coordinates.
     *
     * RESPONSE STRUCTURE:
     * {
     *   "properties": {
     *     "layers": [
     *       {
     *         "name": "phh2o",                     ← the property
     *         "depths": [
     *           {
     *             "label": "0-5cm",
     *             "values": { "mean": 62 }         ← pH × 10
     *           }
     *         ]
     *       }
     *     ]
     *   }
     * }
     *
     * NOTE: phh2o is pH measured in water (H2O).
     * Value is pH × 10 — divide by 10 to get actual pH.
     * So value 62 → pH 6.2
     */
    @SuppressWarnings("unchecked")
    private SoilResult callSoilGrids(String county, double lat, double lon) {
        Map<String, Object> response = webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/soilgrids/v2.0/properties/query")
                        .queryParam("lon", lon)
                        .queryParam("lat", lat)
                        .queryParam("property", "phh2o")
                        .queryParam("property", "clay")
                        .queryParam("property", "nitrogen")
                        .queryParam("depth", "0-5cm")
                        .queryParam("value", "mean")
                        .build())
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        if (response == null) return null;

        // Navigate the nested response structure
        Map<String, Object> properties = (Map<String, Object>) response.get("properties");
        if (properties == null) return null;

        List<Map<String, Object>> layers =
                (List<Map<String, Object>>) properties.get("layers");
        if (layers == null || layers.isEmpty()) return null;

        // Extract pH value from layers
        Double phValue = null;
        Double nitrogenValue = null;

        for (Map<String, Object> layer : layers) {
            String name   = (String) layer.get("name");
            List<Map<String, Object>> depths =
                    (List<Map<String, Object>>) layer.get("depths");

            if (depths == null || depths.isEmpty()) continue;

            Map<String, Object> values =
                    (Map<String, Object>) depths.get(0).get("values");
            if (values == null) continue;

            Number mean = (Number) values.get("mean");
            if (mean == null) continue;

            if ("phh2o".equals(name)) {
                // SoilGrids returns pH × 10 — convert to actual pH
                phValue = mean.doubleValue() / 10.0;
                log.debug("[SoilHealthTool] SoilGrids raw phh2o={} → pH={}",
                        mean.doubleValue(), phValue);
            } else if ("nitrogen".equals(name)) {
                // Nitrogen in cg/kg — convert to g/kg for readability
                nitrogenValue = mean.doubleValue() / 100.0;
            }
        }

        if (phValue == null) {
            log.warn("[SoilHealthTool] Could not extract pH from SoilGrids response.");
            return null;
        }

        return buildFromPh(county, phValue, nitrogenValue, "SoilGrids ISRIC (live, no key)");
    }

    // ── DB county table fallback ──────────────────────────────

    private SoilResult getFromDatabase(String county) {
        log.info("[SoilHealthTool] Querying DB for county soil profile: {}", county);

        try {
            return jdbc.queryForObject(
                    """
                    SELECT county,
                           (typical_ph_min + typical_ph_max) / 2.0 AS ph,
                           nitrogen_level,
                           phosphorus_level,
                           acidity_risk,
                           recommendation
                    FROM county_soil_profiles
                    WHERE LOWER(county) = LOWER(?)
                    """,
                    (rs, rowNum) -> {
                        String acidityRisk = rs.getString("acidity_risk");
                        double ph          = rs.getDouble("ph");
                        String countyName  = rs.getString("county");
                        return SoilResult.builder()
                                .county(countyName)
                                .ph(ph)
                                .nitrogenLevel(rs.getString("nitrogen_level"))
                                .phosphorusLevel(rs.getString("phosphorus_level"))
                                .acidityRisk(acidityRisk)
                                .recommendation(rs.getString("recommendation"))
                                .dataSource("County soil profile (illustrative seed data)")
                                .scoringGuidance(buildScoringGuidance(countyName, acidityRisk, ph))
                                .build();
                    },
                    county
            );

        } catch (Exception e) {
            log.warn("[SoilHealthTool] County '{}' not in DB ({}). Using hardcoded fallback.",
                    county, e.getMessage());
            return hardcodedFallback(county);
        }
    }

    // ── Build SoilResult from a pH value ─────────────────────

    private SoilResult buildFromPh(String county, double ph,
                                   Double nitrogenGperKg, String source) {
        String acidityRisk;
        String nitrogenLevel;
        String recommendation;

        // Classify acidity risk
        if (ph < 5.0) {
            acidityRisk    = "HIGH";
            nitrogenLevel  = "VERY_LOW";
            recommendation = "CRITICAL: Lime application required (2t/acre). " +
                    "Without lime, yields are 40-60% below potential. " +
                    "Apply lime at least 3 weeks before planting. " +
                    "Use Minjingu Mazao phosphate fertilizer.";
        } else if (ph < 5.5) {
            acidityRisk    = "HIGH";
            nitrogenLevel  = "LOW";
            recommendation = "Lime strongly recommended (1.5t/acre). " +
                    "Phosphorus uptake is limited at this pH. " +
                    "DAP + CAN program after liming.";
        } else if (ph < 6.0) {
            acidityRisk    = "MODERATE";
            nitrogenLevel  = "MEDIUM";
            recommendation = "Some acidity — lime 0.5-1t/acre advisable. " +
                    "Standard DAP + CAN program will work but yields may be 15-20% below optimal.";
        } else if (ph <= 7.5) {
            acidityRisk    = "LOW";
            nitrogenLevel  = nitrogenGperKg != null && nitrogenGperKg < 1.5 ? "LOW" : "MEDIUM";
            recommendation = "Good soil pH for crop production. " +
                    "Standard fertilizer program (DAP at planting + CAN top-dress). " +
                    "Annual soil tests recommended to monitor fertility.";
        } else {
            acidityRisk    = "LOW";
            nitrogenLevel  = "MEDIUM";
            recommendation = "Slightly alkaline soil. Avoid urea — use CAN instead. " +
                    "Monitor for micronutrient deficiencies (iron, manganese, zinc).";
        }

        return SoilResult.builder()
                .county(county)
                .ph(ph)
                .acidityRisk(acidityRisk)
                .nitrogenLevel(nitrogenLevel)
                .recommendation(recommendation)
                .dataSource(source)
                .scoringGuidance(buildScoringGuidance(county, acidityRisk, ph))
                .build();
    }

    // ── Scoring guidance for AI prompt ───────────────────────

    private String buildScoringGuidance(String county, String acidityRisk, double ph) {
        return switch (acidityRisk) {
            case "HIGH" ->
                    county + " has HIGH soil acidity (pH " + String.format("%.1f", ph) + "). " +
                            "A farmer who has done a soil test and applied lime is in the TOP 5% nationally — " +
                            "award MAXIMUM soil_care points. " +
                            "A farmer who has NOT tested or limed is farming BELOW STANDARD for this area — " +
                            "reduced points appropriate.";
            case "MODERATE" ->
                    county + " has MODERATE acidity (pH " + String.format("%.1f", ph) + "). " +
                            "Soil testing is advisable. Award full soil_care points if tested, " +
                            "partial if not. Do not penalize heavily — moderate acidity is common.";
            default ->
                    county + " has LOW acidity risk (pH " + String.format("%.1f", ph) + "). " +
                            "Good soil conditions — acidity is not a major constraint here. " +
                            "Score soil_care based on whether the farmer uses proper fertilizer and crop rotation.";
        };
    }

    // ── Hardcoded last-resort fallback ────────────────────────

    private SoilResult hardcodedFallback(String county) {
        boolean highAcidity = java.util.List.of(
                "kisumu", "kakamega", "bungoma", "nyandarua", "siaya",
                "vihiga", "migori", "kisii", "nyamira", "homa bay"
        ).contains(county.toLowerCase().trim());

        double ph = highAcidity ? 5.0 : 6.2;
        return buildFromPh(county, ph, null, "hardcoded fallback (add county to DB)");
    }
}
