package com.kokodev.credit.shamba.Tools;
import org.springframework.beans.factory.annotation.Autowired;

import com.kokodev.credit.shamba.dtos.WeatherResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Judges a farmer's harvest against the weather of the season it grew in,
 * not today's weather. Compares last season's total rainfall in the county
 * with the average for the same season over the previous five years
 * (Open-Meteo historical archive: free, no key).
 */
@Slf4j
@Component
public class SeasonalWeatherTool {

    static final int BASELINE_YEARS = 5;
    static final String SOURCE = "Open-Meteo historical archive (season vs 5-year average)";

    private final WebClient webClient;
    private final Clock clock;
    @Autowired
    public SeasonalWeatherTool(WebClient.Builder builder) {
        this(builder.baseUrl("https://archive-api.open-meteo.com").build(), Clock.systemDefaultZone());
    }

    SeasonalWeatherTool(WebClient webClient, Clock clock) {
        this.webClient = webClient;
        this.clock = clock;
    }
    public WeatherResult getLastSeasonWeather(String county) {
        GrowingSeason season = GrowingSeason.lastCompleted(LocalDate.now(clock));
        GrowingSeason earliest = season.yearsEarlier(BASELINE_YEARS);
        double[] coords = WeatherTool.getCountyCoordinates(county);

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = webClient.get()
                    .uri(uri -> uri.path("/v1/archive")
                            .queryParam("latitude", coords[0])
                            .queryParam("longitude", coords[1])
                            .queryParam("start_date", earliest.start())
                            .queryParam("end_date", season.end())
                            .queryParam("daily", "precipitation_sum")
                            .queryParam("timezone", "Africa/Nairobi")
                            .build())
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
            return classify(county, season, response);
        } catch (Exception e) {
            log.warn("[SeasonalWeatherTool] Archive lookup failed for '{}': {}", county, e.getMessage());
            return unknown(county, season);
        }
    }

    /** Pure function: turns the archive response into a seasonal classification. */
    static WeatherResult classify(String county, GrowingSeason season, Map<String, Object> response) {
        if (response == null || !(response.get("daily") instanceof Map<?, ?> daily)) {
            return unknown(county, season);
        }
        List<?> dates = (List<?>) daily.get("time");
        List<?> rain = (List<?>) daily.get("precipitation_sum");
        if (dates == null || rain == null || dates.size() != rain.size()) {
            return unknown(county, season);
        }

        double seasonTotal = total(dates, rain, season);
        double baselineSum = 0;
        int baselineCount = 0;
        for (int y = 1; y <= BASELINE_YEARS; y++) {
            double t = total(dates, rain, season.yearsEarlier(y));
            if (t > 0) {
                baselineSum += t;
                baselineCount++;
            }
        }
        if (baselineCount == 0) {
            return unknown(county, season);
        }
        double normal = baselineSum / baselineCount;
        double ratio = seasonTotal / normal;

        String condition;
        String risk;
        if (ratio < 0.6) {
            condition = "DROUGHT";
            risk = "HIGH";
        } else if (ratio < 0.8) {
            condition = "DRY";
            risk = "MODERATE";
        } else if (ratio <= 1.5) {
            condition = "NORMAL";
            risk = "LOW";
        } else {
            condition = "FLOOD";
            risk = "HIGH";
        }

        return WeatherResult.builder()
                .county(county)
                .condition(condition)
                .riskLevel(risk)
                .rainfallMm(Math.round(seasonTotal * 10) / 10.0)
                .farmingImpact(String.format("%s: %.0f mm of rain vs a %d-year average of %.0f mm (%.0f%%).",
                        season.name(), seasonTotal, baselineCount, normal, ratio * 100))
                .dataSource(SOURCE)
                .build();
    }

    private static double total(List<?> dates, List<?> rain, GrowingSeason season) {
        String from = season.start().toString();
        String to = season.end().toString();
        double sum = 0;
        for (int i = 0; i < dates.size(); i++) {
            String d = String.valueOf(dates.get(i));
            if (d.compareTo(from) >= 0 && d.compareTo(to) <= 0 && rain.get(i) instanceof Number n) {
                sum += n.doubleValue();
            }
        }
        return sum;
    }

    /** Unknown weather is not a mitigating factor and does not lower the score. */
    static WeatherResult unknown(String county, GrowingSeason season) {
        return WeatherResult.builder()
                .county(county)
                .condition("UNKNOWN")
                .riskLevel("UNKNOWN")
                .farmingImpact(season.name() + ": rainfall data unavailable.")
                .dataSource("unavailable")
                .build();
    }
}
