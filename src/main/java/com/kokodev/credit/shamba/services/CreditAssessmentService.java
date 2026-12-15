package com.kokodev.credit.shamba.services;

import com.kokodev.credit.shamba.Tools.LoanHistoryTool;
import com.kokodev.credit.shamba.Tools.MarketPriceTool;
import com.kokodev.credit.shamba.Tools.SoilHealthTool;
import com.kokodev.credit.shamba.Tools.WeatherTool;
import com.kokodev.credit.shamba.Tools.YieldBenchmarkTool;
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
    private final WeatherTool weatherTool;
    private final YieldBenchmarkTool yieldBenchmarkTool;
    private final CreditScoringEngine scoringEngine;

    public ScoreResponse assess(ScoreRequest request) {
        String market = (request.market() == null || request.market().isBlank())
                ? request.county()
                : request.market();

        LoanStats loans = loanHistoryTool.getLoanHistory(request.phone());
        MarketResult income = marketPriceTool.estimateFarmerIncome(
                request.crop(), request.bagsHarvested(), market, request.loanAmountKes());
        SoilResult soil = soilHealthTool.getCountySoilProfile(
                request.county(), request.latitude(), request.longitude());
        WeatherResult weather = weatherTool.getCountyWeather(request.county());
        Integer expectedBags = yieldBenchmarkTool
                .expectedBags(request.county(), request.crop(), request.farmSizeAcres())
                .orElse(null);

        CreditScore result = scoringEngine.score(loans, income, soil, weather, expectedBags);

        log.info("[CreditAssessment] {} {} {} → score={} band={}",
                request.phone(), request.county(), request.crop(), result.score(), result.band());

        return new ScoreResponse(
                request.phone(),
                request.county(),
                request.crop(),
                result,
                new ScoreResponse.Evidence(
                        weather != null ? weather.getCondition() : null,
                        weather != null ? weather.getDataSource() : null,
                        soil != null ? soil.getAcidityRisk() : null,
                        soil != null ? soil.getDataSource() : null,
                        income != null ? income.getPricePerBagKes() : 0,
                        income != null ? income.getPriceContext() : null,
                        income != null ? income.getEstimatedNetIncomeKes() : 0,
                        expectedBags,
                        loans.getCreditImplication()));
    }
}
