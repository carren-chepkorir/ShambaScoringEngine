package com.kokodev.credit.shamba.Tools;

import com.kokodev.credit.shamba.dtos.WeatherResult;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeasonalWeatherToolTest {

    private static final GrowingSeason SEASON = GrowingSeason.longRains(2026);

    /** Builds an archive-style response: daily rain for the season and the 5 years before it. */
    private static Map<String, Object> archive(double seasonDailyMm, double normalDailyMm) {
        List<Object> dates = new ArrayList<>();
        List<Object> rain = new ArrayList<>();
        for (int y = 5; y >= 0; y--) {
            GrowingSeason s = SEASON.yearsEarlier(y);
            for (LocalDate d = s.start(); !d.isAfter(s.end()); d = d.plusDays(1)) {
                dates.add(d.toString());
                rain.add(y == 0 ? seasonDailyMm : normalDailyMm);
            }
        }
        return Map.of("daily", Map.of("time", dates, "precipitation_sum", rain));
    }

    @Test
    void halfTheUsualRainIsDrought() {
        WeatherResult r = SeasonalWeatherTool.classify("Kitui", SEASON, archive(2.0, 4.0));
        assertEquals("DROUGHT", r.getCondition());
        assertTrue(r.isMitigatingFactor());
        assertTrue(r.getFarmingImpact().startsWith("Long rains 2026"));
    }

    @Test
    void usualRainIsNormal() {
        WeatherResult r = SeasonalWeatherTool.classify("Nakuru", SEASON, archive(4.0, 4.0));
        assertEquals("NORMAL", r.getCondition());
        assertFalse(r.isMitigatingFactor());
    }

    @Test
    void doubleTheUsualRainIsFlood() {
        assertEquals("FLOOD", SeasonalWeatherTool.classify("Busia", SEASON, archive(8.0, 4.0)).getCondition());
    }

    @Test
    void missingDataIsUnknownAndNotMitigating() {
        WeatherResult r = SeasonalWeatherTool.classify("Nyeri", SEASON, Map.of());
        assertEquals("UNKNOWN", r.getCondition());
        assertFalse(r.isMitigatingFactor());
    }
}
