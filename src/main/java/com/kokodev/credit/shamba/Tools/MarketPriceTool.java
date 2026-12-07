package com.kokodev.credit.shamba.Tools;

import com.kokodev.credit.shamba.dtos.MarketResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class MarketPriceTool {
    private final JdbcTemplate jdbc;

    // Input cost ratio — 35% of gross goes to seeds, fertilizer, labour
    private static final double INPUT_COST_RATIO = 0.35;

    /**
     * Estimate farmer income and assess whether the proposed loan is affordable.
     *
     * @param crop        e.g. "maize", "beans", "potatoes"
     * @param bags        number of 90kg bags harvested
     * @param market      nearest market or county name
     * @param loanAmount  KES — how much the farmer wants to borrow
     * @return MarketResult with income estimate and affordability tier
     */
    public MarketResult estimateFarmerIncome(String crop, int bags,
                                             String market, int loanAmount) {
        log.info("[MarketPriceTool] crop={} bags={} market={} loan=KES {}",
                crop, bags, market, loanAmount);

        try {
            int pricePerBag = lookupPrice(crop, market);
            int nationalAvg = lookupPrice(crop, "National Average");

            // Income calculation
            double grossIncome = (double) bags * pricePerBag;
            double netIncome   = grossIncome * (1.0 - INPUT_COST_RATIO);

            // Loan affordability
            double ratio = loanAmount / Math.max(1.0, netIncome);

            String affordabilityTier = classifyAffordability(ratio);
            String affordabilityDesc = buildAffordabilityDescription(
                    ratio, loanAmount, netIncome, market);
            String priceContext = buildPriceContext(pricePerBag, nationalAvg, market);

            log.info("[MarketPriceTool] price=KES {} gross=KES {} net=KES {} ratio={}",
                    pricePerBag, Math.round(grossIncome), Math.round(netIncome),
                    String.format("%.2f", ratio));

            return MarketResult.builder()
                    .crop(crop)
                    .market(market)
                    .bagsHarvested(bags)
                    .pricePerBagKes(pricePerBag)
                    .nationalAveragePriceKes(nationalAvg)
                    .grossIncomeKes(grossIncome)
                    .estimatedNetIncomeKes(netIncome)
                    .proposedLoanKes(loanAmount)
                    .loanToIncomeRatio(ratio)
                    .affordabilityAssessment(affordabilityTier)
                    .affordabilityDescription(affordabilityDesc)
                    .priceContext(priceContext)
                    .build();

        } catch (Exception e) {
            log.error("[MarketPriceTool] Failed for {}/{}: {}", crop, market, e.getMessage());
            return MarketResult.unavailable(crop, market, loanAmount);
        }
    }



    private int lookupPrice(String crop, String market) {
        // 1. Exact match on (crop, market)
        Integer price = queryPrice(crop, market);
        if (price != null) return price;

        // 2. Resolve county capital and try again
        String capitalMarket = resolveCountyCapital(market);
        if (capitalMarket != null && !capitalMarket.equals(market)) {
            price = queryPrice(crop, capitalMarket);
            if (price != null) return price;
        }

        // 3. National average
        price = queryPrice(crop, "National Average");
        if (price != null) return price;

        // 4. Hardcoded last resort
        return hardcodedPrice(crop);
    }

    private Integer queryPrice(String crop, String market) {
        try {
            return jdbc.queryForObject(
                    """
                    SELECT price_kes
                    FROM market_prices
                    WHERE LOWER(crop) = LOWER(?)
                      AND LOWER(market) = LOWER(?)
                    ORDER BY updated_at DESC
                    LIMIT 1
                    """,
                    Integer.class,
                    crop.trim(), market.trim()
            );
        } catch (Exception e) {
            return null; // No row found — proceed to next fallback
        }
    }



    private String classifyAffordability(double ratio) {
        if (ratio <= 0.3)      return "VERY_AFFORDABLE";
        else if (ratio <= 0.6) return "AFFORDABLE";
        else if (ratio <= 1.0) return "STRETCHED";
        else                   return "HIGH_RISK";
    }

    private String buildAffordabilityDescription(double ratio, int loanAmount,
                                                 double netIncome, String market) {
        String pct = String.format("%.0f%%", ratio * 100);
        return switch (classifyAffordability(ratio)) {
            case "VERY_AFFORDABLE" ->
                    "Loan (KES " + String.format("%,d", loanAmount) + ") is only " + pct +
                            " of net seasonal income (KES " + String.format("%,.0f", netIncome) + "). " +
                            "Very low repayment risk. Farmer can comfortably service this loan.";
            case "AFFORDABLE" ->
                    "Loan (KES " + String.format("%,d", loanAmount) + ") is " + pct +
                            " of net income (KES " + String.format("%,.0f", netIncome) + "). " +
                            "Manageable repayment. Standard loan terms appropriate.";
            case "STRETCHED" ->
                    "Loan (KES " + String.format("%,d", loanAmount) + ") is " + pct +
                            " of net income (KES " + String.format("%,.0f", netIncome) + "). " +
                            "Farmer will be stretched to repay. Consider reducing loan amount or " +
                            "requiring partial collateral.";
            case "HIGH_RISK" ->
                    "Loan (KES " + String.format("%,d", loanAmount) + ") EXCEEDS net income " +
                            "(KES " + String.format("%,.0f", netIncome) + ") — ratio " + pct + ". " +
                            "High repayment risk. Recommend declining or offering max KES " +
                            String.format("%,d", Math.round(netIncome * 0.5)) + " instead.";
            default -> "Affordability data unavailable.";
        };
    }

    private String buildPriceContext(int price, int nationalAvg, String market) {
        if (nationalAvg == 0) return "National average price unavailable for comparison.";
        double diff = ((double)(price - nationalAvg) / nationalAvg) * 100;
        if (diff > 10) {
            return String.format("%s prices are %.0f%% ABOVE national average " +
                            "(KES %,d vs KES %,d national avg) — better income potential.",
                    market, diff, price, nationalAvg);
        } else if (diff < -10) {
            return String.format("%s prices are %.0f%% BELOW national average " +
                            "(KES %,d vs KES %,d national avg) — lower income than typical.",
                    market, Math.abs(diff), price, nationalAvg);
        }
        return String.format("%s prices (KES %,d/bag) are in line with national average (KES %,d).",
                market, price, nationalAvg);
    }



    /**
     * Maps a county name to its main market town.
     * Used when the exact market isn't in the DB but the county is known.
     */
    private String resolveCountyCapital(String county) {
        if (county == null) return null;
        return switch (county.trim().toLowerCase()) {
            case "trans-nzoia", "trans nzoia" -> "Kitale";
            case "uasin gishu"               -> "Eldoret";
            case "nakuru"                    -> "Nakuru";
            case "kisumu"                    -> "Kisumu";
            case "meru"                      -> "Meru";
            case "kiambu"                    -> "Nairobi";
            case "nairobi"                   -> "Nairobi";
            case "machakos"                  -> "Machakos";
            case "mombasa"                   -> "Mombasa";
            case "kakamega"                  -> "Kakamega";
            case "bungoma"                   -> "Bungoma";
            case "kericho"                   -> "Kericho";
            case "nyeri"                     -> "Nyeri";
            case "murang'a", "muranga"       -> "Muranga";
            case "narok"                     -> "Narok";
            default                          -> null;
        };
    }



    private int hardcodedPrice(String crop) {
        // Conservative mid-range prices (KES per 90kg bag, 2024 estimates)
        return switch (crop.toLowerCase().trim()) {
            case "maize"    -> 3400;
            case "beans"    -> 8600;
            case "potatoes" -> 2200;
            case "tomatoes" -> 2000;
            case "wheat"    -> 4100;
            case "tea"      -> 5500;  // Per 50kg bag processed tea
            case "coffee"   -> 7000;  // Per 50kg bag
            default         -> 2500;
        };
    }
}
