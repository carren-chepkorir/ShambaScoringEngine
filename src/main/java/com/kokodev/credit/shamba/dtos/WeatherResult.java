package com.kokodev.credit.shamba.dtos;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class WeatherResult {
    private String county;

    // ── Raw weather data from Open-Meteo
    private double temperatureCelsius;
    private double humidityPercent;
    private double rainfallMm;          // Rain in last hour (mm)
    private int    weatherCode;         // WMO weather code

    // ── Farming-relevant classification
    /** NORMAL | DRY | RAINING | DROUGHT | FLOOD */
    private String condition;

    /** LOW | MODERATE | HIGH */
    private String riskLevel;

    /**
     * Plain English impact statement for the AI prompt.
     * Tells the AI how to use weather context in credit scoring.
     */
    private String farmingImpact;

    private String dataSource;          // e.g. "Open-Meteo (live)"

    //  Convenience factories

    public static WeatherResult normal(String county) {
        return WeatherResult.builder()
                .county(county)
                .condition("NORMAL")
                .riskLevel("LOW")
                .temperatureCelsius(22.0)
                .humidityPercent(65.0)
                .rainfallMm(0.0)
                .farmingImpact("Normal conditions. No weather adjustment needed.")
                .dataSource("fallback")
                .build();
    }

    /** Returns true when weather is a mitigating factor for poor yields */
    public boolean isMitigatingFactor() {
        return "DROUGHT".equals(condition) || "FLOOD".equals(condition);
    }
}
