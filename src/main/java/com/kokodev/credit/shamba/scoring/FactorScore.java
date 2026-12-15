package com.kokodev.credit.shamba.scoring;

/**
 * One factor's contribution to the final score.
 *
 * @param factor    factor name, e.g. "Repayment history"
 * @param rawScore  the factor's own score, 0–100
 * @param weight    the factor's weight, e.g. 0.35
 * @param points    rawScore × weight: what this factor adds to the final 0–100 score
 * @param reason    plain-English explanation a loan officer or farmer can read
 */
public record FactorScore(String factor, int rawScore, double weight, double points, String reason) {

    static FactorScore of(String factor, int rawScore, double weight, String reason) {
        int clamped = Math.max(0, Math.min(100, rawScore));
        return new FactorScore(factor, clamped, weight, clamped * weight, reason);
    }

    /** How far this factor pulled the score away from neutral (50), weighted. */
    double influence() {
        return Math.abs(rawScore - 50) * weight;
    }
}
