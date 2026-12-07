package com.kokodev.credit.shamba.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MarketResult {


    private String crop;
    private String market;
    private int bagsHarvested;
    private int pricePerBagKes;
    private int nationalAveragePriceKes;

    /**
     * bags × pricePerBag
     */
    private double grossIncomeKes;

    /**
     * gross × 0.65 (after ~35% input costs)
     */
    private double estimatedNetIncomeKes;

    private int proposedLoanKes;

    /**
     * loan / netIncome — lower is better
     */
    private double loanToIncomeRatio;

    /**
     * VERY_AFFORDABLE | AFFORDABLE | STRETCHED | HIGH_RISK
     */
    private String affordabilityAssessment;

    /**
     * Full plain-English description for the AI prompt
     */
    private String affordabilityDescription;

    /**
     * Price vs national average context
     */
    private String priceContext;


    public static MarketResult unavailable(String crop, String market, int loanAmount) {
        return MarketResult.builder()
                .crop(crop)
                .market(market)
                .grossIncomeKes(0)
                .estimatedNetIncomeKes(0)
                .proposedLoanKes(loanAmount)
                .loanToIncomeRatio(99)
                .affordabilityAssessment("UNKNOWN")
                .affordabilityDescription(
                        "Market price data unavailable. Assess income conservatively.")
                .priceContext("Price data not available.")
                .build();
    }
}