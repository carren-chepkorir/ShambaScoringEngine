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
import com.kokodev.credit.shamba.scoring.CreditScoringEngine;
import com.kokodev.credit.shamba.scoring.ScoreBand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test for the orchestration: tools are mocked, the real scoring engine runs.
 */
class CreditAssessmentServiceTest {

    private LoanHistoryTool loanHistoryTool;
    private MarketPriceTool marketPriceTool;
    private SoilHealthTool soilHealthTool;
    private SeasonalWeatherTool seasonalWeatherTool;
    private ExplanationService explanationService;
    private YieldBenchmarkTool yieldBenchmarkTool;
    private CreditAssessmentService service;

    @BeforeEach
    void setUp() {
        loanHistoryTool = mock(LoanHistoryTool.class);
        marketPriceTool = mock(MarketPriceTool.class);
        soilHealthTool = mock(SoilHealthTool.class);
        seasonalWeatherTool = mock(SeasonalWeatherTool.class);
        explanationService = mock(ExplanationService.class);
        yieldBenchmarkTool = mock(YieldBenchmarkTool.class);
        service = new CreditAssessmentService(loanHistoryTool, marketPriceTool, soilHealthTool,
                seasonalWeatherTool, yieldBenchmarkTool, new CreditScoringEngine(), explanationService);

        when(soilHealthTool.getCountySoilProfile(anyString(), any(), any()))
                .thenReturn(SoilResult.builder().acidityRisk("LOW").dataSource("test").build());
        when(seasonalWeatherTool.getLastSeasonWeather(anyString()))
                .thenReturn(WeatherResult.builder().condition("NORMAL").dataSource("test")
                        .farmingImpact("Long rains 2026: normal").build());
        when(explanationService.explain(any(), any()))
                .thenReturn(new Explanation("officer text", "farmer text", "en", "template"));
        when(marketPriceTool.estimateFarmerIncome(anyString(), anyInt(), anyString(), anyInt()))
                .thenReturn(MarketResult.builder()
                        .bagsHarvested(30).pricePerBagKes(3100).estimatedNetIncomeKes(70_000)
                        .proposedLoanKes(20_000).loanToIncomeRatio(20_000 / 70_000.0)
                        .affordabilityAssessment("VERY_AFFORDABLE").priceContext("test").build());
    }

    private static ScoreRequest request(String market, Double acres) {
        return new ScoreRequest("+254700100002", "Uasin Gishu", "maize", 30, acres, market, 20_000, null, null, null);
    }

    @Test
    void combinesToolResultsIntoAScoreWithEvidence() {
        when(loanHistoryTool.getLoanHistory("+254700100002")).thenReturn(LoanStats.builder()
                .totalLoans(3).loansRepaid(3).repaymentRate(1.0).isFirstTimeBorrower(false)
                .totalRepaidAmountKes(75_000).creditImplication("AI prompt text").build());
        when(yieldBenchmarkTool.expectedBags("Uasin Gishu", "maize", 2.0)).thenReturn(Optional.of(32));

        ScoreResponse response = service.assess(request(null, 2.0));

        assertEquals(ScoreBand.APPROVE, response.result().band());
        assertEquals(32, response.evidence().expectedBags());
        assertEquals(3100, response.evidence().pricePerBagKes());
        assertEquals("3 previous loan(s): 3 repaid (KES 75,000), 0 defaulted (KES 0).",
                response.evidence().loanHistorySummary(), "neutral summary, not the AI prompt text");
        assertEquals("Long rains 2026: normal", response.evidence().lastSeasonRainfall());
        assertEquals("officer text", response.explanation().officerSummary());
    }

    @Test
    void usesCountyAsMarketWhenNoMarketGiven() {
        when(loanHistoryTool.getLoanHistory(anyString())).thenReturn(LoanStats.noHistory("+254700100002"));
        when(yieldBenchmarkTool.expectedBags(anyString(), anyString(), any())).thenReturn(Optional.empty());

        service.assess(request(" ", null));

        verify(marketPriceTool).estimateFarmerIncome(eq("maize"), eq(30), eq("Uasin Gishu"), eq(20_000));
    }

    @Test
    void unknownFarmSizeLeavesFarmingPerformanceNeutral() {
        when(loanHistoryTool.getLoanHistory(anyString())).thenReturn(LoanStats.noHistory("+254700100002"));
        when(yieldBenchmarkTool.expectedBags(anyString(), anyString(), any())).thenReturn(Optional.empty());

        ScoreResponse response = service.assess(request("Eldoret", null));

        assertNull(response.evidence().expectedBags());
        assertEquals(50, response.result().factors().get(2).rawScore());
    }
}
