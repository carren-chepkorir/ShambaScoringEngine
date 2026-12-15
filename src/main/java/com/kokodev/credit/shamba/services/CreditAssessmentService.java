package com.kokodev.credit.shamba.services;

import com.kokodev.credit.shamba.Tools.LoanHistoryTool;
import com.kokodev.credit.shamba.Tools.MarketPriceTool;
import com.kokodev.credit.shamba.Tools.SoilHealthTool;
import com.kokodev.credit.shamba.Tools.SeasonalWeatherTool;
import com.kokodev.credit.shamba.Tools.YieldBenchmarkTool;
import com.kokodev.credit.shamba.ai.Explanation;
import com.kokodev.credit.shamba.ai.ExplanationService;
import com.kokodev.credit.shamba.dtos.LoanStats;
import com.kokodev.credit.shamba.dtos.MarketResult;
import com.kokodev.credit.shamba.dtos.ScoreRequest;
import com.kokodev.credit.shamba.dtos.ScoreResponse;
import com.kokodev.credit.shamba.dtos.SoilResult;
import com.kokodev.credit.shamba.dtos.WeatherResult;
import com.kokodev.credit.shamba.scoring.CreditScore;
import com.kokodev.credit.shamba.scoring.CreditScoringEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Gathers the evidence for one loan request from the tools, then hands it to
 * the deterministic CreditScoringEngine. Each tool already falls back safely
 * when its data source is unavailable, so a missing source lowers confidence
 * (neutral scores) rather than failing the request.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreditAssessmentService {

    private final LoanHistoryTool loanHistoryTool;
    private final MarketPriceTool marketPriceTool;
    private final SoilHealthTool soilHealthTool;
    private final SeasonalWeatherTool seasonalWeatherTool;
    private final YieldBenchmarkTool yieldBenchmarkTool;
    private final CreditScoringEngine scoringEngine;
    private final ExplanationService explanationService;

    public ScoreResponse assess(ScoreRequest request) {
        String market = (request.market() == null || request.market().isBlank())
                ? request.county()
                : request.market();

        LoanStats loans = loanHistoryTool.getLoanHistory(request.phone());
        MarketResult income = marketPriceTool.estimateFarmerIncome(
                request.crop(), request.bagsHarvested(), market, request.loanAmountKes());
        SoilResult soil = soilHealthTool.getCountySoilProfile(
                request.county(), request.latitude(), request.longitude());
        // Judge the harvest by the season it grew in, not by today's weather
        WeatherResult weather = seasonalWeatherTool.getLastSeasonWeather(request.county());
        Integer expectedBags = yieldBenchmarkTool
                .expectedBags(request.county(), request.crop(), request.farmSizeAcres())
                .orElse(null);

        CreditScore result = scoringEngine.score(loans, income, soil, weather, expectedBags);
        Explanation explanation = explanationService.explain(result, request.language());

        log.info("[CreditAssessment] {} {} {} → score={} band={}",
                request.phone(), request.county(), request.crop(), result.score(), result.band());

        return new ScoreResponse(
                request.phone(),
                request.county(),
                request.crop(),
                result,
                explanation,
                new ScoreResponse.Evidence(
                        weather != null ? weather.getCondition() : null,
                        weather != null ? weather.getFarmingImpact() : null,
                        weather != null ? weather.getDataSource() : null,
                        soil != null ? soil.getAcidityRisk() : null,
                        soil != null ? soil.getDataSource() : null,
                        income != null ? income.getPricePerBagKes() : 0,
                        income != null ? income.getPriceContext() : null,
                        income != null ? income.getEstimatedNetIncomeKes() : 0,
                        expectedBags,
                        loanHistorySummary(loans)));
    }

    /** Neutral, factual summary for the API (the tool's own text is written as AI instructions). */
    static String loanHistorySummary(LoanStats loans) {
        if (loans.isFirstTimeBorrower() || loans.getTotalLoans() == 0) {
            return "No previous loans on record.";
        }
        return String.format("%d previous loan(s): %d repaid (KES %,d), %d defaulted (KES %,d).",
                loans.getTotalLoans(), loans.getLoansRepaid(), loans.getTotalRepaidAmountKes(),
                loans.getLoansDefaulted(), loans.getTotalDefaultedAmountKes());
    }
}
