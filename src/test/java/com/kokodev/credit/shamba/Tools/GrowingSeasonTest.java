package com.kokodev.credit.shamba.Tools;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GrowingSeasonTest {

    @Test
    void midDecemberUsesThisYearsLongRains() {
        assertEquals(GrowingSeason.longRains(2026), GrowingSeason.lastCompleted(LocalDate.of(2026, 12, 15)));
    }

    @Test
    void earlyJanuaryWaitsForTheArchiveDelay() {
        // Short rains end 31 Dec; the archive lags ~5 days, so on 3 Jan they are not available yet
        assertEquals(GrowingSeason.longRains(2026), GrowingSeason.lastCompleted(LocalDate.of(2027, 1, 3)));
        assertEquals(GrowingSeason.shortRains(2026), GrowingSeason.lastCompleted(LocalDate.of(2027, 1, 10)));
    }

    @Test
    void julyUsesTheLongRainsJustEnded() {
        assertEquals(GrowingSeason.longRains(2027), GrowingSeason.lastCompleted(LocalDate.of(2027, 7, 1)));
    }

    @Test
    void earlierYearKeepsTheSameWindow() {
        GrowingSeason earlier = GrowingSeason.longRains(2026).yearsEarlier(5);
        assertEquals(GrowingSeason.longRains(2021), earlier);
    }
}
