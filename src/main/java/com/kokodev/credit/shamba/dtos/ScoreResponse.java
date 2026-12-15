package com.kokodev.credit.shamba.dtos;

import com.kokodev.credit.shamba.ai.Explanation;
import com.kokodev.credit.shamba.scoring.CreditScore;

/**
 * Response of POST /api/credit/score: the score plus the data it was based on,
 * so a loan officer can see exactly what went into the decision.
 */
public record ScoreResponse(String phone,
                            String county,
                            String crop,
                            CreditScore result,
                            Explanation explanation,
                            Evidence evidence) {

    public record Evidence(String lastSeasonWeather,
                           String lastSeasonRainfall,
                           String weatherSource,
                           String soilAcidityRisk,
                           String soilSource,
                           int pricePerBagKes,
                           String priceContext,
                           double estimatedNetIncomeKes,
                           Integer expectedBags,
                           String loanHistorySummary) {
    }
}
