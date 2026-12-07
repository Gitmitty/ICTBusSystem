package com.ict.bus.shared;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Builds month, semester and academic-year periods for ICT University.
 *
 * <p>The academic year has three terms:
 * <ul>
 *   <li><b>Fall</b>: starts in October (usually mid-October) and ends at the end of January.</li>
 *   <li><b>Spring</b>: starts in mid-February and ends in May.</li>
 *   <li><b>Summer</b>: June to the end of September.</li>
 * </ul>
 * The bus service runs during Fall and Spring, so semester reports exist for those two terms. Real
 * starting days move by a few weeks from one year to another, so the periods are cut on month
 * boundaries: Fall covers October to January including the short break and the marking period that
 * follows, Spring covers February to May, and Summer covers June to September. The first day of each
 * term is a month number read from {@code config.properties} (see {@link BusConfig}).
 */
public final class AcademicCalendar {

    /** The three terms of the academic year. */
    public enum Term {
        FALL("Fall"), SPRING("Spring"), SUMMER("Summer");

        private final String label;

        Term(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private final int fallStartMonth;
    private final int springStartMonth;
    private final int summerStartMonth;

    /**
     * Creates a calendar from the month in which each term begins.
     *
     * @param fallStartMonth   month (1-12) in which Fall begins and the academic year starts
     * @param springStartMonth month (1-12) in which Spring begins
     * @param summerStartMonth month (1-12) in which Summer begins
     * @throws IllegalArgumentException if a month is invalid or the terms are not in the order
     *                                  Fall, Spring, Summer when going round the year
     */
    public AcademicCalendar(int fallStartMonth, int springStartMonth, int summerStartMonth) {
        for (int m : new int[]{fallStartMonth, springStartMonth, summerStartMonth}) {
            if (m < 1 || m > 12) {
                throw new IllegalArgumentException("Months must be between 1 and 12.");
            }
        }
        int springOffset = Math.floorMod(springStartMonth - fallStartMonth, 12);
        int summerOffset = Math.floorMod(summerStartMonth - fallStartMonth, 12);
        if (!(0 < springOffset && springOffset < summerOffset)) {
            throw new IllegalArgumentException("The terms must follow the order Fall, Spring, Summer through the year.");
        }
        this.fallStartMonth = fallStartMonth;
        this.springStartMonth = springStartMonth;
        this.summerStartMonth = summerStartMonth;
    }

    /**
     * The calendar of ICT University: Fall from October, Spring from February, Summer from June.
     *
     * @return the standard calendar
     */
    public static AcademicCalendar standard() {
        return new AcademicCalendar(10, 2, 6);
    }

    /**
     * One calendar month.
     *
     * @param month the month
     * @return the period from the 1st of the month to the 1st of the next month
     */
    public FinancialPeriod month(YearMonth month) {
        return new FinancialPeriod(month.toString(), month.atDay(1), month.plusMonths(1).atDay(1));
    }

    private LocalDate termStart(int academicYearStart, int month) {
        int year = month >= fallStartMonth ? academicYearStart : academicYearStart + 1;
        return LocalDate.of(year, month, 1);
    }

    /**
     * One term of an academic year.
     *
     * @param academicYearStart the calendar year in which the academic year begins (2026 for 2026/2027)
     * @param term              the term
     * @return the period covered by that term
     */
    public FinancialPeriod term(int academicYearStart, Term term) {
        LocalDate fall = termStart(academicYearStart, fallStartMonth);
        LocalDate spring = termStart(academicYearStart, springStartMonth);
        LocalDate summer = termStart(academicYearStart, summerStartMonth);
        return switch (term) {
            case FALL -> new FinancialPeriod("Fall " + fall.getYear(), fall, spring);
            case SPRING -> new FinancialPeriod("Spring " + spring.getYear(), spring, summer);
            case SUMMER -> new FinancialPeriod("Summer " + summer.getYear(), summer, fall.plusYears(1));
        };
    }

    /**
     * Shortcut for the Fall semester.
     *
     * @param academicYearStart the calendar year in which the academic year begins
     * @return the Fall period
     */
    public FinancialPeriod fall(int academicYearStart) {
        return term(academicYearStart, Term.FALL);
    }

    /**
     * Shortcut for the Spring semester, which falls in the calendar year after Fall.
     *
     * @param academicYearStart the calendar year in which the academic year begins
     * @return the Spring period
     */
    public FinancialPeriod spring(int academicYearStart) {
        return term(academicYearStart, Term.SPRING);
    }

    /**
     * One whole academic year: Fall, Spring and Summer together.
     *
     * @param academicYearStart the calendar year in which the academic year begins (2026 for 2026/2027)
     * @return the whole academic year
     */
    public FinancialPeriod academicYear(int academicYearStart) {
        LocalDate start = LocalDate.of(academicYearStart, fallStartMonth, 1);
        return new FinancialPeriod("Academic year " + academicYearStart + "/" + (academicYearStart + 1),
                start, start.plusYears(1));
    }

    /**
     * Finds the academic year that contains a day.
     *
     * @param date any day
     * @return the calendar year in which that academic year began
     */
    public int academicYearOf(LocalDate date) {
        return date.getMonthValue() >= fallStartMonth ? date.getYear() : date.getYear() - 1;
    }

    /**
     * Finds the term that contains a day.
     *
     * @param date any day
     * @return Fall, Spring or Summer
     */
    public Term termOf(LocalDate date) {
        int year = academicYearOf(date);
        for (Term t : Term.values()) {
            if (term(year, t).contains(date)) {
                return t;
            }
        }
        throw new IllegalStateException("No term found for " + date);
    }

    public int getFallStartMonth() {
        return fallStartMonth;
    }

    public int getSpringStartMonth() {
        return springStartMonth;
    }

    public int getSummerStartMonth() {
        return summerStartMonth;
    }
}
