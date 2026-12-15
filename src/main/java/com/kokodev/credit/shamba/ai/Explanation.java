package com.kokodev.credit.shamba.ai;

/**
 * Plain-language explanation of a credit result.
 *
 * @param officerSummary  short summary for the SACCO loan officer
 * @param farmerMessage   short, respectful message for the farmer
 * @param language        "en" or "sw"
 * @param generatedBy     model name, or "template" when the AI was not used
 */
public record Explanation(String officerSummary, String farmerMessage, String language, String generatedBy) {
}
