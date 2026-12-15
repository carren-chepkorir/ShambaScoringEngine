package com.kokodev.credit.shamba.scoring;

/**
 * Decision band for a credit score. Only APPROVE and APPROVE_REDUCED are
 * automatic; REFER and NOT_NOW always go to a loan officer.
 */
public enum ScoreBand {
    /** 75+ : approve the requested amount (within the affordability cap). */
    APPROVE,
    /** 60–74 : approve a smaller amount, with monitoring. */
    APPROVE_REDUCED,
    /** 45–59 : a loan officer reviews before any decision. */
    REFER,
    /** Below 45 : not now, with clear steps to qualify. Never an automatic decline. */
    NOT_NOW;

    public static ScoreBand forScore(int score) {
        if (score >= 75) return APPROVE;
        if (score >= 60) return APPROVE_REDUCED;
        if (score >= 45) return REFER;
        return NOT_NOW;
    }

    public boolean requiresHumanReview() {
        return this == REFER || this == NOT_NOW;
    }
}
