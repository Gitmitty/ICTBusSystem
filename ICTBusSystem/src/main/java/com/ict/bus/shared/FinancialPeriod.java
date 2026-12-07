package com.ict.bus.shared;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * A span of calendar days used by every financial query.
 *
 * <p>The start date is <b>inclusive</b> and the end date is <b>exclusive</b>. A report for
 * November 2026 therefore runs from 2026-11-01 to 2026-12-01, and a payment made on
 * 2026-12-01 belongs to December. Group 5 uses the same convention.
 */
public final class FinancialPeriod {

    private final String label;
    private final LocalDate startInclusive;
    private final LocalDate endExclusive;

    /**
     * Creates a period.
     *
     * @param label          a short name shown on reports
     * @param startInclusive first day of the period
     * @param endExclusive   first day after the period
     * @throws IllegalArgumentException if the end is not after the start
     */
    public FinancialPeriod(String label, LocalDate startInclusive, LocalDate endExclusive) {
        if (startInclusive == null || endExclusive == null) {
            throw new IllegalArgumentException("A period needs a start and an end date.");
        }
        if (!endExclusive.isAfter(startInclusive)) {
            throw new IllegalArgumentException("The end date must be after the start date.");
        }
        this.label = label;
        this.startInclusive = startInclusive;
        this.endExclusive = endExclusive;
    }

    public String getLabel() {
        return label;
    }

    public LocalDate getStartInclusive() {
        return startInclusive;
    }

    public LocalDate getEndExclusive() {
        return endExclusive;
    }

    /**
     * Tells whether a day falls inside the period.
     *
     * @param date the day to test
     * @return true when {@code start <= date < end}
     */
    public boolean contains(LocalDate date) {
        return !date.isBefore(startInclusive) && date.isBefore(endExclusive);
    }

    /**
     * Tells whether the half-open range {@code [start, end)} shares at least one day with this period.
     *
     * @param start first day of the other range
     * @param end   first day after the other range
     * @return true when the two ranges overlap
     */
    public boolean overlaps(LocalDate start, LocalDate end) {
        return start.isBefore(endExclusive) && end.isAfter(startInclusive);
    }

    /**
     * Lists the calendar months that start inside this period, used for monthly breakdowns.
     *
     * @return the months in chronological order
     */
    public List<YearMonth> months() {
        List<YearMonth> months = new ArrayList<>();
        YearMonth current = YearMonth.from(startInclusive);
        while (current.atDay(1).isBefore(endExclusive)) {
            months.add(current);
            current = current.plusMonths(1);
        }
        return months;
    }

    @Override
    public String toString() {
        return label + " [" + startInclusive + " to " + endExclusive + ")";
    }
}
