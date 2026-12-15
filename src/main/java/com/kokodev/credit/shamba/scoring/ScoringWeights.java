package com.kokodev.credit.shamba.scoring;

/**
 * Factor weights for the credit score. They must add up to 1.0.
 * Change the weights here, in one place, and the tests will tell you
 * if they no longer add up.
 */
public record ScoringWeights(double repayment,
                             double affordability,
                             double farmingPerformance,
                             double growingConditions) {

    public static final ScoringWeights DEFAULT = new ScoringWeights(0.35, 0.30, 0.20, 0.15);

    public ScoringWeights {
        double total = repayment + affordability + farmingPerformance + growingConditions;
        if (Math.abs(total - 1.0) > 0.0001) {
            throw new IllegalArgumentException("Scoring weights must add up to 1.0 but were " + total);
        }
    }
}
