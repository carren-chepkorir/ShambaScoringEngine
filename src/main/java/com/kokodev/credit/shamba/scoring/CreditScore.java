package com.kokodev.credit.shamba.scoring;

import java.util.List;

/**
 * Result of scoring one loan request. Fully deterministic: the same inputs
 * always give the same score. The AI layer may explain this result in words
 * but must never change the score, band or amounts.
 *
 * @param score                   final score 0–100
 * @param band                    decision band derived from the score
 * @param factors                 each factor's contribution, in a fixed order
 * @param topReasons              the three factors that influenced the score most
 * @param requestedLoanKes        amount the farmer asked for
 * @param recommendedMaxLoanKes   highest amount we recommend lending (0 = officer decides)
 * @param loanAdjustments         why the recommended amount differs from the requested amount
 * @param humanReviewRequired     true for REFER and NOT_NOW: a person must decide
 * @param improvementSteps        concrete steps the farmer can take to score higher
 */
public record CreditScore(int score,
                          ScoreBand band,
                          List<FactorScore> factors,
                          List<String> topReasons,
                          int requestedLoanKes,
                          int recommendedMaxLoanKes,
                          List<String> loanAdjustments,
                          boolean humanReviewRequired,
                          List<String> improvementSteps) {
}
