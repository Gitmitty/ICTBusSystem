package com.ict.bus.shared;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SharedClassesTest {

    @TempDir
    Path dir;

    @Test
    void monthPeriodRunsFromTheFirstToTheFirstOfNextMonth() {
        FinancialPeriod nov = AcademicCalendar.standard().month(YearMonth.of(2026, 11));
        assertEquals(LocalDate.of(2026, 11, 1), nov.getStartInclusive());
        assertEquals(LocalDate.of(2026, 12, 1), nov.getEndExclusive());
        assertTrue(nov.contains(LocalDate.of(2026, 11, 30)));
        assertFalse(nov.contains(LocalDate.of(2026, 12, 1)));
        assertFalse(nov.contains(LocalDate.of(2026, 10, 31)));
    }

    @Test
    void fallSpringSummerAndAcademicYearFollowTheCalendarOfIctUniversity() {
        AcademicCalendar c = AcademicCalendar.standard();
        FinancialPeriod fall = c.fall(2026);
        FinancialPeriod spring = c.spring(2026);
        FinancialPeriod summer = c.term(2026, AcademicCalendar.Term.SUMMER);
        assertEquals(LocalDate.of(2026, 10, 1), fall.getStartInclusive());
        assertEquals(LocalDate.of(2027, 2, 1), fall.getEndExclusive());
        assertEquals(fall.getEndExclusive(), spring.getStartInclusive());
        assertEquals(LocalDate.of(2027, 6, 1), spring.getEndExclusive());
        assertEquals(spring.getEndExclusive(), summer.getStartInclusive());
        assertEquals(LocalDate.of(2027, 10, 1), summer.getEndExclusive());
        assertEquals(c.academicYear(2026).getStartInclusive(), fall.getStartInclusive());
        assertEquals(c.academicYear(2026).getEndExclusive(), summer.getEndExclusive());
        assertEquals("Academic year 2026/2027", c.academicYear(2026).getLabel());
        assertEquals("Fall 2026", fall.getLabel());
        assertEquals("Spring 2027", spring.getLabel());
        assertEquals("Summer 2027", summer.getLabel());
    }

    @Test
    void anyDayBelongsToExactlyOneTermAndOneAcademicYear() {
        AcademicCalendar c = AcademicCalendar.standard();
        assertEquals(2026, c.academicYearOf(LocalDate.of(2027, 1, 15)));
        assertEquals(2027, c.academicYearOf(LocalDate.of(2027, 10, 1)));
        assertEquals(AcademicCalendar.Term.FALL, c.termOf(LocalDate.of(2026, 11, 2)));
        assertEquals(AcademicCalendar.Term.FALL, c.termOf(LocalDate.of(2027, 1, 31)));
        assertEquals(AcademicCalendar.Term.SPRING, c.termOf(LocalDate.of(2027, 2, 1)));
        assertEquals(AcademicCalendar.Term.SPRING, c.termOf(LocalDate.of(2027, 5, 31)));
        assertEquals(AcademicCalendar.Term.SUMMER, c.termOf(LocalDate.of(2027, 6, 1)));
        assertEquals(AcademicCalendar.Term.SUMMER, c.termOf(LocalDate.of(2027, 9, 30)));
    }

    @Test
    void invalidPeriodsAndCalendarsAreRefused() {
        LocalDate d = LocalDate.of(2026, 11, 1);
        assertThrows(IllegalArgumentException.class, () -> new FinancialPeriod("x", d, d));
        assertThrows(IllegalArgumentException.class, () -> new FinancialPeriod("x", d, d.minusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> new AcademicCalendar(13, 2, 6));
        assertThrows(IllegalArgumentException.class, () -> new AcademicCalendar(10, 10, 6));
        assertThrows(IllegalArgumentException.class, () -> new AcademicCalendar(10, 6, 2)); // wrong order
    }

    @Test
    void moneyParsingAcceptsSeparatorsAndRefusesNonsense() {
        assertEquals(new BigDecimal("20000"), Money.parse("20 000"));
        assertEquals(new BigDecimal("20000"), Money.parse("20,000"));
        assertEquals("20,000 XAF", Money.format(new BigDecimal("20000")));
        assertThrows(IllegalArgumentException.class, () -> Money.parse(""));
        assertThrows(IllegalArgumentException.class, () -> Money.parse("abc"));
        assertThrows(IllegalArgumentException.class, () -> Money.parse("-100"));
        assertThrows(IllegalArgumentException.class, () -> Money.parse("0"));
        assertThrows(IllegalArgumentException.class, () -> Money.parse("100.5"));
    }

    @Test
    void csvLinesRoundTripWithCommasQuotesAndEmptyFields() {
        List<String> fields = List.of("a", "b,c", "say \"hi\"", "", " padded ");
        assertEquals(fields, CsvUtil.parseLine(CsvUtil.toLine(fields)));
    }

    @Test
    void configIsCreatedWithFallTwentyTwentySixValuesAndThenReadBack() throws IOException {
        Path file = dir.resolve("config.properties");
        BusConfig created = BusConfig.load(file);
        assertEquals(new BigDecimal("20000"), created.getMonthlyFee());
        assertEquals(LocalDate.of(2026, 11, 2), created.getServiceStartDate());
        assertEquals(10, created.getCalendar().getFallStartMonth());
        assertTrue(Files.exists(file));
        Files.writeString(file, "monthly.fee=25000\nfall.start.month=9\nspring.start.month=1\nsummer.start.month=5\n");
        BusConfig changed = BusConfig.load(file);
        assertEquals(new BigDecimal("25000"), changed.getMonthlyFee());
        assertEquals(9, changed.getCalendar().getFallStartMonth());
        assertNull(changed.getServiceStartDate());
    }

    @Test
    void validatorsNormalizeAndRefuse() {
        assertEquals("ICT001", Validators.normalizeMatricule("  ict001 "));
        assertEquals("ICT/21-001", Validators.normalizeMatricule("ict/21-001"));
        assertThrows(IllegalArgumentException.class, () -> Validators.normalizeMatricule("A"));
        assertEquals("receipts/a.jpg", Validators.cleanRelativePath("receipts\\a.jpg"));
        assertEquals("", Validators.cleanRelativePath(null));
        assertThrows(IllegalArgumentException.class, () -> Validators.cleanRelativePath("../secret.jpg"));
        assertEquals("one two", Validators.cleanNote("one\ntwo"));
    }
}
