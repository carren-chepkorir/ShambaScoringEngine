package com.kokodev.credit.shamba.Tools;

import java.time.LocalDate;
import java.time.Month;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Kenya's two main rainy seasons. The harvest a farmer reports comes from the
 * most recently completed season, so that is the season whose rainfall we judge.
 *
 * @param name   e.g. "Long rains 2026"
 * @param start  first day of the season
 * @param end    last day of the season
 */
public record GrowingSeason(String name, LocalDate start, LocalDate end) {

    /** The historical weather archive lags real time by about five days. */
    static final int ARCHIVE_DELAY_DAYS = 6;

    public static GrowingSeason longRains(int year) {
        return new GrowingSeason("Long rains " + year,
                LocalDate.of(year, Month.MARCH, 1), LocalDate.of(year, Month.MAY, 31));
    }

    public static GrowingSeason shortRains(int year) {
        return new GrowingSeason("Short rains " + year,
                LocalDate.of(year, Month.OCTOBER, 1), LocalDate.of(year, Month.DECEMBER, 31));
    }

    /** Most recent season that has ended and is available in the archive. */
    public static GrowingSeason lastCompleted(LocalDate today) {
        LocalDate availableUntil = today.minusDays(ARCHIVE_DELAY_DAYS);
        List<GrowingSeason> candidates = new ArrayList<>();
        for (int year = today.getYear(); year >= today.getYear() - 1; year--) {
            candidates.add(shortRains(year));
            candidates.add(longRains(year));
        }
        return candidates.stream()
                .filter(s -> !s.end().isAfter(availableUntil))
                .max(Comparator.comparing(GrowingSeason::end))
                .orElseThrow();
    }

    /** The same season in an earlier year, for building a "normal" baseline. */
    public GrowingSeason yearsEarlier(int years) {
        return new GrowingSeason(name.replaceAll("\\d{4}$", String.valueOf(start.getYear() - years)),
                start.minusYears(years), end.minusYears(years));
    }
}
