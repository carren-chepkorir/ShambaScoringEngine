package com.kokodev.credit.shamba.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanStats {
    private String farmerPhone;
    private int    totalLoans;
    private int    loansRepaid;
    private int    loansDefaulted;

    /**
     * Repayment rate as decimal 0.0 – 1.0.
     * Used directly by CreditScoringEngine: rate × 100 = repayment score.
     */
    private double repaymentRate;

    private boolean hasDefaultHistory;
    private boolean isFirstTimeBorrower;

    // ── Financial totals
    private int totalRepaidAmountKes;       // Sum of all repaid loan amounts
    private int totalDefaultedAmountKes;    // Sum of all defaulted loan amounts

    // ── Individual records
    private List<LoanRecord> loanHistory;

    /**
     * Pre-computed plain English implication for the AI prompt.
     * Tells the AI what the repayment history means for the credit decision.
     */
    private String creditImplication;


    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoanRecord {
        private String outcome;     // "LOAN_REPAID" or "LOAN_DEFAULTED"
        private int    amountKes;
        private String date;
        private String reason;
    }



    public static LoanStats noHistory(String phone) {
        return LoanStats.builder()
                .farmerPhone(phone)
                .totalLoans(0)
                .loansRepaid(0)
                .loansDefaulted(0)
                .repaymentRate(0.0)
                .hasDefaultHistory(false)
                .isFirstTimeBorrower(true)
                .totalRepaidAmountKes(0)
                .totalDefaultedAmountKes(0)
                .loanHistory(List.of())
                .creditImplication(
                        "FIRST-TIME BORROWER: No loan history found. " +
                                "Do NOT penalize — absence of history is not evidence of default risk. " +
                                "Assess entirely on farming behaviour (planting discipline, yield, inputs). " +
                                "Recommend starting with a small loan (KES 5,000–10,000) to build credit history.")
                .build();
    }
}
