package com.kokodev.credit.shamba.Tools;

import com.kokodev.credit.shamba.dtos.LoanStats;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;


import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoanHistoryTool {
    private final JdbcTemplate jdbc;

    /**
     * Get complete loan repayment history for a farmer.
     *
     * @param phone  farmer's phone number in +254XXXXXXXXX format
     * @return LoanStats with repayment rate, defaults, and credit implication
     */
    public LoanStats getLoanHistory(String phone) {
        log.info("[LoanHistoryTool] Querying loan history for: {}", phone);

        try {
            // Query all loan events — JOIN to farmers table to find by phone
            // event_data is JSONB: we use ->> operator to extract text fields
            List<LoanStats.LoanRecord> records = jdbc.query(
                    """
                    SELECT
                        fe.event_type                                          AS outcome,
                        COALESCE((fe.event_data->>'amount_kes')::int, 0)      AS amount_kes,
                        fe.recorded_at::date::text                            AS record_date,
                        COALESCE(fe.event_data->>'reason', 'not specified')   AS reason
                    FROM farming_events fe
                    INNER JOIN farmers f ON f.id = fe.farmer_id
                    WHERE f.phone_number = ?
                      AND fe.event_type IN ('LOAN_REPAID', 'LOAN_DEFAULTED')
                    ORDER BY fe.recorded_at DESC
                    """,
                    (rs, rowNum) -> LoanStats.LoanRecord.builder()
                            .outcome(rs.getString("outcome"))
                            .amountKes(rs.getInt("amount_kes"))
                            .date(rs.getString("record_date"))
                            .reason(rs.getString("reason"))
                            .build(),
                    phone
            );

            if (records.isEmpty()) {
                log.info("[LoanHistoryTool] No loan history for {} — first-time borrower.", phone);
                return LoanStats.noHistory(phone);
            }

            // Calculate metrics from records
            int totalLoans     = records.size();
            long repaidCount   = records.stream()
                    .filter(r -> "LOAN_REPAID".equals(r.getOutcome())).count();
            int loansRepaid    = (int) repaidCount;
            int loansDefaulted = totalLoans - loansRepaid;
            double repaymentRate = (double) loansRepaid / totalLoans;
            boolean hasDefault = loansDefaulted > 0;

            // Calculate total amount repaid vs defaulted (useful context for AI)
            int totalRepaidKes = records.stream()
                    .filter(r -> "LOAN_REPAID".equals(r.getOutcome()))
                    .mapToInt(LoanStats.LoanRecord::getAmountKes)
                    .sum();
            int totalDefaultedKes = records.stream()
                    .filter(r -> "LOAN_DEFAULTED".equals(r.getOutcome()))
                    .mapToInt(LoanStats.LoanRecord::getAmountKes)
                    .sum();

            String implication = buildCreditImplication(
                    totalLoans, loansRepaid, loansDefaulted,
                    repaymentRate, totalRepaidKes, totalDefaultedKes);

            log.info("[LoanHistoryTool] {} → {} loans, {}/{} repaid ({}%), has_default={}",
                    phone, totalLoans, loansRepaid, totalLoans,
                    Math.round(repaymentRate * 100), hasDefault);

            return LoanStats.builder()
                    .farmerPhone(phone)
                    .totalLoans(totalLoans)
                    .loansRepaid(loansRepaid)
                    .loansDefaulted(loansDefaulted)
                    .repaymentRate(repaymentRate)
                    .hasDefaultHistory(hasDefault)
                    .isFirstTimeBorrower(false)
                    .totalRepaidAmountKes(totalRepaidKes)
                    .totalDefaultedAmountKes(totalDefaultedKes)
                    .loanHistory(records)
                    .creditImplication(implication)
                    .build();

        } catch (Exception e) {
            log.error("[LoanHistoryTool] Query failed for {}: {}. Returning no-history.",
                    phone, e.getMessage());
            return LoanStats.noHistory(phone);
        }
    }

    // ── Credit implication builder ────────────────────────────

    /**
     * Builds a plain English assessment for the AI prompt.
     * The AI uses this text when writing the explanation for the SACCO officer.
     */
    private String buildCreditImplication(int total, int repaid, int defaulted,
                                          double rate, int repaidKes, int defaultedKes) {
        String ratePct = String.format("%.0f%%", rate * 100);

        if (defaulted == 0) {
            return String.format(
                    "EXCELLENT REPAYMENT HISTORY: %d loan(s) repaid, 0 defaults (%s). " +
                            "Total repaid: KES %,d. This is the STRONGEST positive credit signal — " +
                            "weight this heavily in the final score. " +
                            "A 100%% repayment rate demonstrates financial discipline and trustworthiness.",
                    repaid, ratePct, repaidKes);
        }

        if (rate >= 0.75) {
            return String.format(
                    "GOOD REPAYMENT HISTORY: %s repayment rate (%d repaid, %d defaulted). " +
                            "Repaid KES %,d, defaulted on KES %,d. " +
                            "Mostly reliable borrower with some defaults — manageable risk. " +
                            "Consider standard loan with normal monitoring.",
                    ratePct, repaid, defaulted, repaidKes, defaultedKes);
        }

        if (rate >= 0.5) {
            return String.format(
                    "MIXED REPAYMENT HISTORY: %s repayment rate (%d repaid, %d defaulted). " +
                            "Repaid KES %,d but defaulted on KES %,d. " +
                            "Moderate risk — consider smaller loan amount with shorter term. " +
                            "Require regular check-ins during repayment.",
                    ratePct, repaid, defaulted, repaidKes, defaultedKes);
        }

        return String.format(
                "POOR REPAYMENT HISTORY: %s repayment rate (%d repaid, %d defaulted). " +
                        "Defaulted on KES %,d vs KES %,d repaid. " +
                        "HIGH RISK — recommend declining unless there is strong mitigating evidence " +
                        "(drought, illness, first-time misfortune). " +
                        "If approving, offer maximum KES 5,000 with monthly monitoring.",
                ratePct, repaid, defaulted, defaultedKes, repaidKes);
    }
}
