package com.kokodev.credit.shamba.Tools;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Looks up the typical harvest per acre for a crop in a county,
 * so a farmer's yield can be compared fairly regardless of farm size.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class YieldBenchmarkTool {

    private final JdbcTemplate jdbc;

    /**
     * Expected bags for this farm: county average per acre × farm size.
     *
     * @return empty when the farm size or the county benchmark is unknown
     */
    public Optional<Integer> expectedBags(String county, String crop, Double farmSizeAcres) {
        if (county == null || crop == null || farmSizeAcres == null || farmSizeAcres <= 0) {
            return Optional.empty();
        }
        try {
            List<Double> rows = jdbc.queryForList(
                    """
                    SELECT avg_bags_per_acre
                    FROM county_yield_benchmarks
                    WHERE LOWER(county) = LOWER(?)
                      AND LOWER(crop) = LOWER(?)
                    """,
                    Double.class,
                    county.trim(), crop.trim());
            if (rows.isEmpty()) {
                log.info("[YieldBenchmarkTool] No benchmark for {}/{}", crop, county);
                return Optional.empty();
            }
            int expected = (int) Math.round(rows.get(0) * farmSizeAcres);
            return expected > 0 ? Optional.of(expected) : Optional.empty();
        } catch (Exception e) {
            log.warn("[YieldBenchmarkTool] Lookup failed for {}/{}: {}", crop, county, e.getMessage());
            return Optional.empty();
        }
    }
}
