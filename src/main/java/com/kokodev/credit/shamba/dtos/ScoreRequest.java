package com.kokodev.credit.shamba.dtos;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/**
 * Body of POST /api/credit/score.
 *
 * @param phone          farmer's phone, +254XXXXXXXXX
 * @param county         farmer's county, e.g. "Trans-Nzoia"
 * @param crop           main crop, e.g. "maize"
 * @param bagsHarvested  90kg bags harvested last season
 * @param farmSizeAcres  optional: farm size, used to compare yield per acre
 * @param market         optional: nearest market; defaults to the county's main market
 * @param loanAmountKes  amount requested
 * @param latitude       optional: farm location for precise soil data
 * @param longitude      optional: farm location for precise soil data
 * @param language       optional: "en" (default) or "sw" for the farmer's message
 */
public record ScoreRequest(
        @NotBlank @Pattern(regexp = "^\\+254\\d{9}$", message = "must be in +254XXXXXXXXX format") String phone,
        @NotBlank String county,
        @NotBlank String crop,
        @Min(0) @Max(100_000) int bagsHarvested,
        @Positive Double farmSizeAcres,
        String market,
        @Min(1_000) @Max(5_000_000) int loanAmountKes,
        @DecimalMin("-5.0") @DecimalMax("5.5") Double latitude,
        @DecimalMin("33.5") @DecimalMax("42.0") Double longitude,
        @Pattern(regexp = "^(en|sw)$", message = "must be en or sw") String language) {
}
