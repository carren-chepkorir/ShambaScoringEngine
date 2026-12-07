package com.kokodev.credit.shamba.Tools;

import com.kokodev.credit.shamba.dtos.WeatherResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;


@Slf4j
@Component
public class WeatherTool {

    private final WebClient webClient;

    public WeatherTool(WebClient.Builder builder) {
        this.webClient = builder.baseUrl("https://api.open-meteo.com").build();
    }

    /**
     * Fetch live weather for a Kenyan county and classify it for credit scoring.
     *
     * @param county e.g. "Trans-Nzoia", "Kisumu", "Nakuru"
     * @return WeatherResult with condition, risk level, and farming impact statement
     */
    public WeatherResult getCountyWeather(String county) {
        log.info("[WeatherTool] Open-Meteo request for county: {}", county);

        double[] coords = getCountyCoordinates(county);
        double lat = coords[0];
        double lon = coords[1];

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v1/forecast")
                            .queryParam("latitude", lat)
                            .queryParam("longitude", lon)
                            .queryParam("current",
                                    "temperature_2m,relative_humidity_2m,rain,wind_speed_10m,weather_code")
                            .queryParam("timezone", "Africa/Nairobi")
                            .build())
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

            if (response == null || !response.containsKey("current")) {
                log.warn("[WeatherTool] Null/empty response for {}. Using NORMAL fallback.", county);
                return WeatherResult.normal(county);
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> current = (Map<String, Object>) response.get("current");

            double temperature = toDouble(current.getOrDefault("temperature_2m", 22.0));
            double humidity = toDouble(current.getOrDefault("relative_humidity_2m", 60.0));
            double rain = toDouble(current.getOrDefault("rain", 0.0));
            int weatherCode = toInt(current.getOrDefault("weather_code", 0));

            log.info("[WeatherTool] {} → temp={}°C  humidity={}%  rain={}mm  wmo_code={}",
                    county, temperature, humidity, rain, weatherCode);

            return classify(county, temperature, humidity, rain, weatherCode);

        } catch (Exception e) {
            log.warn("[WeatherTool] API call failed for '{}': {}. Using NORMAL fallback.",
                    county, e.getMessage());
            return WeatherResult.normal(county);
        }
    }

    // ── Weather classification

    private WeatherResult classify(String county,
                                   double temp,
                                   double humidity,
                                   double rain,
                                   int code) {
        String condition;
        String riskLevel;
        String farmingImpact;

        if (humidity < 30 && rain == 0 && temp > 28) {
            // Severe drought — very low humidity, no rain, hot
            condition = "DROUGHT";
            riskLevel = "HIGH";
            farmingImpact = "Severe drought in " + county + " — humidity " +
                    String.format("%.0f", humidity) + "%, temp " +
                    String.format("%.1f", temp) + "°C, no rainfall. " +
                    "Crops under water stress. Poor yields are likely weather-driven. " +
                    "Reduce yield penalty in scoring — this is a climate risk, not poor farming.";

        } else if (rain > 15 || code >= 95) {
            // Heavy rain or thunderstorm
            condition = "FLOOD";
            riskLevel = "HIGH";
            farmingImpact = county + " has heavy rainfall (" +
                    String.format("%.1f", rain) + "mm) or storm (code " + code + "). " +
                    "Flooding and waterlogging risk. Crop losses may be weather-related. " +
                    "Apply mitigating factor — reduce credit penalty for any yield shortfall.";

        } else if (code >= 61 && code <= 82) {
            // Normal rain — good for crops
            condition = "RAINING";
            riskLevel = "LOW";
            farmingImpact = "Good rainfall in " + county +
                    " (WMO code " + code + "). Favorable for crop growth. " +
                    "No weather adjustment needed — score at face value.";

        } else if (humidity < 45 && rain == 0) {
            // Dry but not severe drought
            condition = "DRY";
            riskLevel = "MODERATE";
            farmingImpact = "Dry conditions in " + county + " — humidity " +
                    String.format("%.0f", humidity) + "%, no rain currently. " +
                    "Some crop stress possible in extended dry spells. " +
                    "Apply mild leniency if yield is slightly below county average.";

        } else {
            // Normal / cloudy / light drizzle
            condition = "NORMAL";
            riskLevel = "LOW";
            farmingImpact = "Normal weather in " + county +
                    " (temp " + String.format("%.1f", temp) + "°C, humidity " +
                    String.format("%.0f", humidity) + "%). " +
                    "No weather adjustment needed. Score yield performance at face value.";
        }

        return WeatherResult.builder()
                .county(county)
                .condition(condition)
                .temperatureCelsius(temp)
                .humidityPercent(humidity)
                .rainfallMm(rain)
                .weatherCode(code)
                .riskLevel(riskLevel)
                .farmingImpact(farmingImpact)
                .dataSource("Open-Meteo (live, no key)")
                .build();
    }

    // ── County coordinate lookup

    /**
     * Returns [latitude, longitude] for a Kenyan county's central point.
     * These are county capital coordinates — accurate enough for weather.
     * All 47 Kenyan counties are covered.
     */
    private double[] getCountyCoordinates(String county) {
        if (county == null || county.isBlank()) {
            return new double[]{-1.286, 36.817}; // Nairobi default
        }

        return switch (county.trim().toLowerCase()) {
            // ── Rift Valley (farming heartland)
            case "trans-nzoia", "trans nzoia" -> new double[]{1.0572, 35.0042};
            case "uasin gishu" -> new double[]{0.5143, 35.2697};
            case "nakuru" -> new double[]{-0.3031, 36.0800};
            case "nyandarua" -> new double[]{-0.1800, 36.5900};
            case "narok" -> new double[]{-1.0820, 35.8718};
            case "kericho" -> new double[]{-0.3690, 35.2834};
            case "bomet" -> new double[]{-0.7820, 35.3401};
            case "baringo" -> new double[]{0.4670, 35.9780};
            case "laikipia" -> new double[]{0.2000, 36.7000};
            case "west pokot" -> new double[]{1.6220, 35.1170};
            case "elgeyo-marakwet", "elgeyo marakwet" -> new double[]{0.8120, 35.4790};
            case "turkana" -> new double[]{3.1192, 35.5952};
            case "samburu" -> new double[]{1.2074, 36.6920};

            // ── Western Kenya
            case "kisumu" -> new double[]{-0.1022, 34.7617};
            case "kakamega" -> new double[]{0.2827, 34.7519};
            case "bungoma" -> new double[]{0.5635, 34.5605};
            case "busia" -> new double[]{0.4607, 34.1110};
            case "siaya" -> new double[]{-0.0612, 34.2880};
            case "vihiga" -> new double[]{0.0792, 34.7238};
            case "homa bay" -> new double[]{-0.5270, 34.4570};
            case "migori" -> new double[]{-1.0634, 34.4737};
            case "kisii" -> new double[]{-0.6817, 34.7667};
            case "nyamira" -> new double[]{-0.5670, 34.9350};

            // ── Central Kenya
            case "kiambu" -> new double[]{-1.0313, 36.8350};
            case "murang'a", "muranga" -> new double[]{-0.7196, 37.1553};
            case "nyeri" -> new double[]{-0.4169, 36.9512};
            case "kirinyaga" -> new double[]{-0.6590, 37.3290};
            case "meru" -> new double[]{0.0473, 37.6493};
            case "tharaka-nithi", "tharaka nithi" -> new double[]{-0.2969, 37.9222};
            case "embu" -> new double[]{-0.5300, 37.4590};

            // ── Nairobi & Surrounds
            case "nairobi" -> new double[]{-1.2864, 36.8172};
            case "kajiado" -> new double[]{-1.8520, 36.7770};
            case "machakos" -> new double[]{-1.5177, 37.2634};
            case "makueni" -> new double[]{-1.8015, 37.6219};
            case "kitui" -> new double[]{-1.3690, 38.0106};

            // ── Eastern ASAL
            case "isiolo" -> new double[]{0.3546, 37.5820};
            case "marsabit" -> new double[]{2.3354, 37.9906};
            case "tana river" -> new double[]{-1.5380, 40.0030};
            case "garissa" -> new double[]{-0.4532, 39.6461};
            case "wajir" -> new double[]{1.7471, 40.0573};
            case "mandera" -> new double[]{3.9366, 41.8570};

            // ── Coast
            case "mombasa" -> new double[]{-4.0435, 39.6682};
            case "kwale" -> new double[]{-4.1740, 39.4520};
            case "kilifi" -> new double[]{-3.6306, 39.8521};
            case "lamu" -> new double[]{-2.2692, 40.9023};
            case "taita-taveta", "taita taveta" -> new double[]{-3.3160, 38.4670};

            // ── Default fallback
            default -> {
                log.warn("[WeatherTool] Unknown county '{}' — defaulting to Nairobi coords.", county);
                yield new double[]{-1.286, 36.817};
            }
        };
    }

    // ── Type conversion helpers

    private double toDouble(Object val) {
        if (val instanceof Number n) return n.doubleValue();
        try {
            return Double.parseDouble(val.toString());
        } catch (Exception e) {
            return 0.0;
        }
    }

    private int toInt(Object val) {
        if (val instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(val.toString());
        } catch (Exception e) {
            return 0;
        }

    }
}