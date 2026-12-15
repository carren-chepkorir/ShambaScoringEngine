package com.kokodev.credit.shamba.scoring;

import com.kokodev.credit.shamba.dtos.LoanStats;
import com.kokodev.credit.shamba.dtos.MarketResult;
import com.kokodev.credit.shamba.dtos.SoilResult;
import com.kokodev.credit.shamba.dtos.WeatherResult;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Turns the data gathered by the tools into a credit score.
 *
 * Design rules:
 *  - Pure and deterministic: no AI calls, no database, no clock. Same inputs, same score.
 *  - Every point is traceable to a factor with a plain-English reason.
 *  - Missing data is scored as NEUTRAL (50), never as bad.
 *  - First-time borrowers are not penalised for having no history.
 *  - Drought or flood explains a weak harvest; it does not lower the score.
 *  - Nothing is declined automatically: REFER and NOT_NOW require a person.
 */
@Component
public class CreditScoringEngine {

    static final String REPAYMENT = "Repayment history";
    static final String AFFORDABILITY = "Affordability";
    static final String FARMING = "Farming performance";
    static final String CONDITIONS = "Growing conditions";

    static final String NO_BENCHMARK_REASON =
            "No harvest benchmark for this county yet, so farming performance is scored as neutral.";
    static final String WEATHER_EXCUSED_SUFFIX = "so it is not counted against the farmer.";

    /** Score given when we have no data for a factor. */
    static final int NEUTRAL = 50;
    /** Score for a first-time borrower's repayment factor: enough for a small starter loan. */
    static final int FIRST_TIME_BORROWER_SCORE = 60;
    /** Largest first loan we recommend, so first-time borrowers can build a record. */
    static final int FIRST_LOAN_CAP_KES = 10_000;
    /** Share of net seasonal income a loan may take, by band. */
    static final double FULL_APPROVAL_INCOME_SHARE = 0.6;
    static final double REDUCED_APPROVAL_INCOME_SHARE = 0.3;
    /** High soil acidity trims the loan size (not the decision) by this share. */
    static final double HIGH_ACIDITY_LOAN_REDUCTION = 0.15;

    private final ScoringWeights weights;

    public CreditScoringEngine() {
        this(ScoringWeights.DEFAULT);
    }

    public CreditScoringEngine(ScoringWeights weights) {
        this.weights = weights;
    }

    /**
     * Score one loan request.
     *
     * @param loans              farmer's repayment history (never null; use LoanStats.noHistory)
     * @param market             income and affordability estimate, or null if unavailable
     * @param soil               soil profile, or null if unavailable
     * @param weather            current weather, or null if unavailable
     * @param countyAverageBags  typical bags per season for this crop and county, or null if unknown
     */
    public CreditScore score(LoanStats loans,
                             MarketResult market,
                             SoilResult soil,
                             WeatherResult weather,
                             Integer countyAverageBags) {
        if (loans == null) {
            throw new IllegalArgumentException("LoanStats is required; use LoanStats.noHistory(phone) for new farmers");
        }

        List<FactorScore> factors = List.of(
                repaymentFactor(loans),
                affordabilityFactor(market),
                farmingFactor(market, weather, countyAverageBags),
                conditionsFactor(soil, weather));

        int score = (int) Math.round(factors.stream().mapToDouble(FactorScore::points).sum());
        ScoreBand band = ScoreBand.forScore(score);
        int requested = market != null ? market.getProposedLoanKes() : 0;
        LoanSizing sizing = recommendedMaxLoan(band, loans, market, soil);

        return new CreditScore(
                score,
                band,
                factors,
                topReasons(factors),
                requested,
                sizing.amountKes(),
                sizing.adjustments(),
                band.requiresHumanReview(),
                improvementSteps(band, factors, loans, market));
    }

    // ── Factors ──────────────────────────────────────────────

    private FactorScore repaymentFactor(LoanStats loans) {
        if (loans.isFirstTimeBorrower() || loans.getTotalLoans() == 0) {
            return FactorScore.of(REPAYMENT, FIRST_TIME_BORROWER_SCORE, weights.repayment(),
                    "First-time borrower: no loan history, scored as a fair start rather than a risk.");
        }
        int raw = (int) Math.round(loans.getRepaymentRate() * 100);
        String reason = loans.getLoansDefaulted() == 0
                ? String.format("Repaid all %d previous loan(s).", loans.getLoansRepaid())
                : String.format("Repaid %d of %d previous loans (%d defaulted).",
                        loans.getLoansRepaid(), loans.getTotalLoans(), loans.getLoansDefaulted());
        return FactorScore.of(REPAYMENT, raw, weights.repayment(), reason);
    }

    private FactorScore affordabilityFactor(MarketResult market) {
        if (!hasIncomeEstimate(market)) {
            return FactorScore.of(AFFORDABILITY, NEUTRAL, weights.affordability(),
                    "Income could not be estimated, so affordability is scored as neutral.");
        }
        double ratio = market.getLoanToIncomeRatio();
        int raw;
        if (ratio <= 0.3) raw = 100;
        else if (ratio <= 0.6) raw = 75;
        else if (ratio <= 1.0) raw = 45;
        else raw = 15;
        String reason = String.format("Loan is %.0f%% of estimated net seasonal income (KES %,.0f).",
                ratio * 100, market.getEstimatedNetIncomeKes());
        return FactorScore.of(AFFORDABILITY, raw, weights.affordability(), reason);
    }

    private FactorScore farmingFactor(MarketResult market, WeatherResult weather, Integer countyAverageBags) {
        int bags = market != null ? market.getBagsHarvested() : 0;
        if (countyAverageBags == null || countyAverageBags <= 0 || bags <= 0) {
            return FactorScore.of(FARMING, NEUTRAL, weights.farmingPerformance(), NO_BENCHMARK_REASON);
        }
        double relative = (double) bags / countyAverageBags;
        int raw;
        if (relative >= 1.2) raw = 100;
        else if (relative >= 1.0) raw = 85;
        else if (relative >= 0.8) raw = 70;
        else if (relative >= 0.6) raw = 50;
        else raw = 30;

        String reason = String.format("Harvested %d bags against a county average of %d (%.0f%%).",
                bags, countyAverageBags, relative * 100);

        if (raw < NEUTRAL && weather != null && weather.isMitigatingFactor()) {
            raw = NEUTRAL;
            reason += String.format(" Low harvest explained by %s last season, " + WEATHER_EXCUSED_SUFFIX,
                    weather.getCondition().toLowerCase());
        }
        return FactorScore.of(FARMING, raw, weights.farmingPerformance(), reason);
    }

    private FactorScore conditionsFactor(SoilResult soil, WeatherResult weather) {
        String acidity = soil != null ? soil.getAcidityRisk() : null;
        int raw;
        String reason;
        if ("LOW".equals(acidity)) {
            raw = 100;
            reason = "Soil acidity risk is low.";
        } else if ("MODERATE".equals(acidity)) {
            raw = 70;
            reason = "Soil acidity risk is moderate.";
        } else if ("HIGH".equals(acidity)) {
            raw = 40;
            reason = "Soil acidity risk is high; liming would improve yields.";
        } else {
            raw = 70;
            reason = "Soil data unavailable, so growing conditions are scored as typical.";
        }
        if (weather != null && weather.isMitigatingFactor()) {
            reason += " Last season's " + weather.getCondition().toLowerCase()
                    + " is noted as context but does not lower the score.";
        }
        return FactorScore.of(CONDITIONS, raw, weights.growingConditions(), reason);
    }

    // ── Loan sizing ──────────────────────────────────────────

    /** Recommended amount plus a plain-English note for every reduction applied. */
    record LoanSizing(int amountKes, List<String> adjustments) { }

    private LoanSizing recommendedMaxLoan(ScoreBand band, LoanStats loans, MarketResult market, SoilResult soil) {
        if (band.requiresHumanReview()) {
            return new LoanSizing(0, List.of("Amount to be decided by a loan officer after review."));
        }
        List<String> notes = new ArrayList<>();
        int requested = market != null ? market.getProposedLoanKes() : 0;
        double amount = requested;

        double incomeCap;
        if (hasIncomeEstimate(market)) {
            double share = band == ScoreBand.APPROVE ? FULL_APPROVAL_INCOME_SHARE : REDUCED_APPROVAL_INCOME_SHARE;
            incomeCap = market.getEstimatedNetIncomeKes() * share;
            if (requested <= 0 || incomeCap < amount) {
                amount = incomeCap;
                notes.add(String.format("Limited to %.0f%% of estimated net seasonal income (KES %,.0f).",
                        share * 100, market.getEstimatedNetIncomeKes()));
            }
        } else if (band == ScoreBand.APPROVE_REDUCED) {
            amount = requested / 2.0;
            notes.add("Halved because income could not be estimated.");
        }
        if (loans.isFirstTimeBorrower() && amount > FIRST_LOAN_CAP_KES) {
            amount = FIRST_LOAN_CAP_KES;
            notes.add(String.format("First loans are capped at KES %,d while a repayment record is built.",
                    FIRST_LOAN_CAP_KES));
        }
        if (soil != null && "HIGH".equals(soil.getAcidityRisk())) {
            amount = amount * (1 - HIGH_ACIDITY_LOAN_REDUCTION);
            notes.add(String.format("Reduced by %.0f%% because of high soil acidity in this county.",
                    HIGH_ACIDITY_LOAN_REDUCTION * 100));
        }
        return new LoanSizing(roundDownTo500(amount), List.copyOf(notes));
    }

    private static int roundDownTo500(double amount) {
        if (amount <= 0) return 0;
        return (int) (Math.floor(amount / 500.0) * 500);
    }

    private static boolean hasIncomeEstimate(MarketResult market) {
        return market != null
                && market.getEstimatedNetIncomeKes() > 0
                && !"UNKNOWN".equals(market.getAffordabilityAssessment());
    }

    // ── Explanations ─────────────────────────────────────────

    private static List<String> topReasons(List<FactorScore> factors) {
        return factors.stream()
                .sorted(Comparator.comparingDouble(FactorScore::influence).reversed())
                .limit(3)
                .map(FactorScore::reason)
                .toList();
    }

    private static List<String> improvementSteps(ScoreBand band, List<FactorScore> factors,
                                                 LoanStats loans, MarketResult market) {
        if (band == ScoreBand.APPROVE) {
            return List.of();
        }
        List<String> steps = new ArrayList<>();
        for (FactorScore f : factors) {
            if (f.rawScore() >= 60) continue;
            switch (f.factor()) {
                case REPAYMENT -> steps.add(loans.getLoansDefaulted() > 0
                        ? "Clear any outstanding loan and repay the next one on time to rebuild your record."
                        : "Repay a small loan on time to build your credit record.");
                case AFFORDABILITY -> {
                    if (hasIncomeEstimate(market)) {
                        steps.add(String.format("Apply for a smaller amount: up to KES %,d fits your estimated income.",
                                roundDownTo500(market.getEstimatedNetIncomeKes() * REDUCED_APPROVAL_INCOME_SHARE)));
                    } else {
                        steps.add("Share your harvest and sales records so your income can be estimated.");
                    }
                }
                case FARMING -> {
                    if (NO_BENCHMARK_REASON.equals(f.reason())) {
                        steps.add("Record your farm size and harvest with your SACCO so your yields can be compared fairly.");
                    } else if (!f.reason().endsWith(WEATHER_EXCUSED_SUFFIX)) {
                        steps.add("Talk to your extension officer about inputs and planting time to raise your yield.");
                    }
                }
                case CONDITIONS -> steps.add("Ask your extension officer about soil testing and liming to improve yields.");
                default -> { }
            }
        }
        if (loans.isFirstTimeBorrower()) {
            steps.add(String.format("Start with a loan of up to KES %,d to build a repayment record.", FIRST_LOAN_CAP_KES));
        }
        return List.copyOf(steps);
    }
}
