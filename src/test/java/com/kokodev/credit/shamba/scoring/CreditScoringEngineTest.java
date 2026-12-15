package com.kokodev.credit.shamba.scoring;

import com.kokodev.credit.shamba.dtos.LoanStats;
import com.kokodev.credit.shamba.dtos.MarketResult;
import com.kokodev.credit.shamba.dtos.SoilResult;
import com.kokodev.credit.shamba.dtos.WeatherResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Plain unit tests: no Spring context, no database, no AI.
 */
class CreditScoringEngineTest {

    private final CreditScoringEngine engine = new CreditScoringEngine();

    // ── Test data helpers ────────────────────────────────────

    private static LoanStats history(int repaid, int defaulted) {
        int total = repaid + defaulted;
        return LoanStats.builder()
                .farmerPhone("+254700000000")
                .totalLoans(total)
                .loansRepaid(repaid)
                .loansDefaulted(defaulted)
                .repaymentRate((double) repaid / total)
                .hasDefaultHistory(defaulted > 0)
                .isFirstTimeBorrower(false)
                .build();
    }

    private static LoanStats firstTimeBorrower() {
        return LoanStats.noHistory("+254700000001");
    }

    private static MarketResult market(int bags, double netIncome, int loan) {
        double ratio = loan / netIncome;
        return MarketResult.builder()
                .crop("maize")
                .market("Kitale")
                .bagsHarvested(bags)
                .estimatedNetIncomeKes(netIncome)
                .proposedLoanKes(loan)
                .loanToIncomeRatio(ratio)
                .affordabilityAssessment("AFFORDABLE")
                .build();
    }

    private static SoilResult soil(String acidityRisk) {
        return SoilResult.builder().county("Trans-Nzoia").acidityRisk(acidityRisk).build();
    }

    private static WeatherResult weather(String condition) {
        return WeatherResult.builder().county("Trans-Nzoia").condition(condition).build();
    }

    private static FactorScore factor(CreditScore result, String name) {
        return result.factors().stream()
                .filter(f -> f.factor().equals(name))
                .findFirst()
                .orElseThrow();
    }

    // ── Tests ────────────────────────────────────────────────

    @Test
    void strongFarmerIsApprovedForTheFullAmount() {
        CreditScore result = engine.score(history(4, 0), market(30, 70_000, 20_000),
                soil("LOW"), weather("NORMAL"), 25);

        assertEquals(100, result.score());
        assertEquals(ScoreBand.APPROVE, result.band());
        assertEquals(20_000, result.recommendedMaxLoanKes());
        assertFalse(result.humanReviewRequired());
        assertTrue(result.improvementSteps().isEmpty());
        assertTrue(result.loanAdjustments().isEmpty(), "nothing was reduced");
    }

    @Test
    void firstTimeBorrowerIsNotPenalisedButStartsWithASmallLoan() {
        CreditScore result = engine.score(firstTimeBorrower(), market(20, 60_000, 15_000),
                soil("LOW"), weather("NORMAL"), null);

        assertEquals(60, factor(result, CreditScoringEngine.REPAYMENT).rawScore());
        assertEquals(76, result.score());
        assertEquals(ScoreBand.APPROVE, result.band());
        assertEquals(10_000, result.recommendedMaxLoanKes(), "first loan is capped at KES 10,000");
        assertTrue(result.loanAdjustments().stream().anyMatch(a -> a.contains("First loans are capped")));
    }

    @Test
    void farmerWithDefaultsIsReferredToALoanOfficer() {
        CreditScore result = engine.score(history(1, 3), market(20, 40_000, 20_000),
                soil("MODERATE"), weather("NORMAL"), null);

        assertEquals(25, factor(result, CreditScoringEngine.REPAYMENT).rawScore());
        assertEquals(52, result.score());
        assertEquals(ScoreBand.REFER, result.band());
        assertTrue(result.humanReviewRequired());
        assertEquals(0, result.recommendedMaxLoanKes(), "officer decides the amount");
        assertTrue(result.improvementSteps().stream().anyMatch(s -> s.contains("outstanding loan")));
    }

    @Test
    void unaffordableLoanIsReducedToFitIncome() {
        CreditScore result = engine.score(history(4, 0), market(10, 20_000, 30_000),
                soil("LOW"), weather("NORMAL"), null);

        assertEquals(15, factor(result, CreditScoringEngine.AFFORDABILITY).rawScore());
        assertEquals(ScoreBand.APPROVE_REDUCED, result.band());
        assertEquals(6_000, result.recommendedMaxLoanKes(), "30% of KES 20,000 net income");
        assertTrue(result.loanAdjustments().get(0).contains("30% of estimated net seasonal income"));
        assertTrue(result.improvementSteps().stream().anyMatch(s -> s.contains("smaller amount")));
    }

    @Test
    void droughtExplainsAWeakHarvestInsteadOfLoweringTheScore() {
        MarketResult weakHarvest = market(10, 66_000, 15_000);

        CreditScore withDrought = engine.score(history(4, 0), weakHarvest, soil("LOW"), weather("DROUGHT"), 25);
        CreditScore withoutDrought = engine.score(history(4, 0), weakHarvest, soil("LOW"), weather("NORMAL"), 25);

        FactorScore farmingInDrought = factor(withDrought, CreditScoringEngine.FARMING);
        assertEquals(50, farmingInDrought.rawScore(), "drought lifts a weak harvest to neutral");
        assertTrue(farmingInDrought.reason().contains("drought"));
        assertEquals(30, factor(withoutDrought, CreditScoringEngine.FARMING).rawScore());
        assertTrue(withDrought.score() > withoutDrought.score());
        assertTrue(withDrought.improvementSteps().stream().noneMatch(st -> st.contains("yield")),
                "no yield advice when drought already explains the harvest");
    }

    @Test
    void missingDataIsScoredAsNeutralAndSentForReview() {
        CreditScore result = engine.score(firstTimeBorrower(), null, null, null, null);

        assertEquals(50, factor(result, CreditScoringEngine.AFFORDABILITY).rawScore());
        assertEquals(50, factor(result, CreditScoringEngine.FARMING).rawScore());
        assertEquals(ScoreBand.REFER, result.band());
        assertTrue(result.humanReviewRequired());
    }

    @Test
    void highSoilAcidityTrimsTheLoanAmount() {
        CreditScore result = engine.score(history(4, 0), market(30, 100_000, 50_000),
                soil("HIGH"), weather("NORMAL"), 25);

        assertEquals(ScoreBand.APPROVE, result.band());
        // request 50,000 is within the 60,000 cap; minus 15% for high acidity = 42,500
        assertEquals(42_500, result.recommendedMaxLoanKes());
        assertEquals(1, result.loanAdjustments().size());
        assertTrue(result.loanAdjustments().get(0).contains("high soil acidity"));
    }

    @Test
    void sameInputsAlwaysGiveTheSameResult() {
        CreditScore first = engine.score(history(3, 1), market(22, 50_000, 20_000), soil("MODERATE"), weather("NORMAL"), 25);
        CreditScore second = engine.score(history(3, 1), market(22, 50_000, 20_000), soil("MODERATE"), weather("NORMAL"), 25);

        assertEquals(first, second);
    }

    @Test
    void resultExplainsItselfWithFourFactorsAndThreeReasons() {
        CreditScore result = engine.score(history(3, 1), market(22, 50_000, 20_000), soil("MODERATE"), weather("NORMAL"), 25);

        assertEquals(4, result.factors().size());
        assertEquals(3, result.topReasons().size());
        double pointsTotal = result.factors().stream().mapToDouble(FactorScore::points).sum();
        assertEquals(result.score(), Math.round(pointsTotal));
    }

    @Test
    void weightsMustAddUpToOne() {
        assertThrows(IllegalArgumentException.class, () -> new ScoringWeights(0.5, 0.3, 0.2, 0.15));
    }

    @Test
    void loanStatsAreRequired() {
        assertThrows(IllegalArgumentException.class, () -> engine.score(null, null, null, null, null));
    }
}
