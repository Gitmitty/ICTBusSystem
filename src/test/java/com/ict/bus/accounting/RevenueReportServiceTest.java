package com.ict.bus.accounting;

import com.ict.bus.TestFixture;
import com.ict.bus.payment.PaymentTransaction;
import com.ict.bus.shared.FinancialPeriod;
import com.ict.bus.subscription.BusSubscription;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.function.BiFunction;

import static com.ict.bus.TestFixture.OFFICER;
import static com.ict.bus.TestFixture.d;
import static org.junit.jupiter.api.Assertions.*;

class RevenueReportServiceTest {

    @TempDir
    Path dir;
    TestFixture f;

    @BeforeEach
    void setUp() {
        f = new TestFixture(dir, d("2027-06-30"));
    }

    private BigDecimal november() {
        return f.revenue.confirmedRevenue(d("2026-11-01"), d("2026-12-01"));
    }

    @Test
    void verifiedPaymentIsRevenue() {
        BusSubscription s = f.sub("ICT001", 1);
        f.payVerified(s, 20000, "2026-11-05", "REF-2001", "2026-11-06");
        assertEquals(new BigDecimal("20000"), november());
    }

    @Test
    void pendingPaymentIsNotRevenue() {
        BusSubscription s = f.sub("ICT001", 1);
        f.pay(s, 20000, "2026-11-05", "REF-2002");
        assertEquals(BigDecimal.ZERO, november());
        RevenueReport r = f.revenue.report(f.config.getCalendar().month(YearMonth.of(2026, 11)));
        assertEquals(new BigDecimal("20000"), r.pendingTotal());
        assertEquals(1, r.pendingCount());
        assertEquals(BigDecimal.ZERO, r.confirmedTotal());
    }

    @Test
    void rejectedAndReversedPaymentsAreExcludedAndListedSeparately() {
        BusSubscription s = f.sub("ICT001", 2);
        PaymentTransaction rejected = f.pay(s, 20000, "2026-11-05", "REF-2003");
        f.payments.reject(rejected.getId(), d("2026-11-06"), "Not found", OFFICER);
        PaymentTransaction reversed = f.payVerified(s, 10000, "2026-11-07", "REF-2004", "2026-11-08");
        f.payments.reverse(reversed.getId(), d("2026-11-09"), "Mistake", OFFICER);
        f.payVerified(s, 5000, "2026-11-10", "REF-2005", "2026-11-11");
        RevenueReport r = f.revenue.report(f.config.getCalendar().month(YearMonth.of(2026, 11)));
        assertEquals(new BigDecimal("5000"), r.confirmedTotal());
        assertEquals(new BigDecimal("20000"), r.rejectedTotal());
        assertEquals(new BigDecimal("10000"), r.reversedTotal());
        assertEquals(new BigDecimal("5000"), november());
    }

    @Test
    void partialVerifiedPaymentCountsOnlyForTheAmountReallyReceived() {
        BusSubscription s = f.sub("ICT001", 2); // 40,000 due
        f.payVerified(s, 20000, "2026-11-05", "REF-2006", "2026-11-06");
        assertEquals(new BigDecimal("20000"), november());
        assertNotEquals(s.getTotalDue(), november());
    }

    @Test
    void revenueUsesTheBankDateNotTheVerificationDate() {
        BusSubscription s = f.sub("ICT001", 1);
        f.payVerified(s, 20000, "2026-10-31", "REF-2007", "2026-11-03");
        assertEquals(BigDecimal.ZERO, november());
        assertEquals(new BigDecimal("20000"), f.revenue.confirmedRevenue(d("2026-10-01"), d("2026-11-01")));
    }

    @Test
    void endDateIsExclusiveAndStartDateInclusive() {
        BusSubscription s = f.sub("ICT001", 3);
        f.payVerified(s, 20000, "2026-11-01", "REF-2008", "2026-11-02");
        f.payVerified(s, 20000, "2026-12-01", "REF-2009", "2026-12-02");
        assertEquals(new BigDecimal("20000"), november());
        assertEquals(new BigDecimal("20000"), f.revenue.confirmedRevenue(d("2026-12-01"), d("2027-01-01")));
    }

    @Test
    void invalidDateRangesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> f.revenue.confirmedRevenue(d("2026-12-01"), d("2026-11-01")));
        assertThrows(IllegalArgumentException.class, () -> f.revenue.confirmedRevenue(d("2026-11-01"), d("2026-11-01")));
        assertThrows(NullPointerException.class, () -> f.revenue.confirmedRevenue(null, d("2026-11-01")));
    }

    @Test
    void fallSpringAndAcademicYearReportsUseTheCalendar() {
        BusSubscription s = f.sub("ICT001", 12);
        f.payVerified(s, 10000, "2026-10-05", "REF-2010", "2026-10-06");   // Fall
        f.payVerified(s, 20000, "2026-11-03", "REF-2011", "2026-11-03");   // Fall
        f.payVerified(s, 20000, "2027-01-31", "REF-2012", "2027-02-01");   // Fall (last day)
        f.payVerified(s, 30000, "2027-02-01", "REF-2013", "2027-02-02");   // Spring (first day)
        f.payVerified(s, 40000, "2027-05-31", "REF-2014", "2027-06-01");   // Spring (last day)
        f.payVerified(s, 15000, "2027-06-01", "REF-2015", "2027-06-02");   // Summer, same academic year
        f.payVerified(s, 50000, "2026-09-30", "REF-2016", "2026-10-01");   // previous academic year
        FinancialPeriod fall = f.config.getCalendar().fall(2026);
        FinancialPeriod spring = f.config.getCalendar().spring(2026);
        FinancialPeriod year = f.config.getCalendar().academicYear(2026);
        assertEquals("Fall 2026", fall.getLabel());
        assertEquals("Spring 2027", spring.getLabel());
        assertEquals(new BigDecimal("50000"), f.revenue.report(fall).confirmedTotal());
        assertEquals(new BigDecimal("70000"), f.revenue.report(spring).confirmedTotal());
        assertEquals(new BigDecimal("135000"), f.revenue.report(year).confirmedTotal());
        assertEquals(new BigDecimal("50000"), f.revenue.confirmedRevenue(d("2025-10-01"), d("2026-10-01")));
    }

    @Test
    void monthlyBreakdownAddsUpToThePeriodTotalWithoutCountingAnythingTwice() {
        BusSubscription s = f.sub("ICT001", 12);
        f.payVerified(s, 10000, "2026-10-05", "REF-2017", "2026-10-06");
        f.payVerified(s, 20000, "2026-11-03", "REF-2018", "2026-11-03");
        f.payVerified(s, 20000, "2027-01-31", "REF-2019", "2027-02-01");
        FinancialPeriod fall = f.config.getCalendar().fall(2026);
        List<MonthlyRevenue> months = f.revenue.monthlyBreakdown(fall);
        assertEquals(4, months.size());
        BigDecimal sum = months.stream().map(MonthlyRevenue::confirmed).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(f.revenue.report(fall).confirmedTotal(), sum);
        assertEquals(new BigDecimal("50000"), sum);
        assertEquals(new BigDecimal("20000"), months.get(1).confirmed()); // November
        FinancialPeriod year = f.config.getCalendar().academicYear(2026);
        assertEquals(12, f.revenue.monthlyBreakdown(year).size());
    }

    @Test
    void totalRevenueEqualsTheSumOfVerifiedTransactionsOnly() {
        BusSubscription s = f.sub("ICT001", 12);
        PaymentTransaction a = f.payVerified(s, 20000, "2026-11-03", "REF-2019", "2026-11-03");
        f.pay(s, 15000, "2026-11-04", "REF-2020");
        BigDecimal expected = a.getAmount();
        assertEquals(expected, f.revenue.confirmedRevenue(d("2026-01-01"), d("2027-01-01")));
        // Verifying twice is refused, so a payment cannot be counted twice.
        assertThrows(IllegalStateException.class, () -> f.payments.verify(a.getId(), d("2026-11-05"), OFFICER));
        assertEquals(expected, f.revenue.confirmedRevenue(d("2026-01-01"), d("2027-01-01")));
    }

    @Test
    void outstandingBalanceCoversPendingAndPartialSubscriptionsOnly() {
        BusSubscription partial = f.sub("ICT001", 1);
        f.payVerified(partial, 10000, "2026-11-03", "REF-2021", "2026-11-03");
        f.sub("ICT002", 2);
        BusSubscription paid = f.sub("ICT003", 1);
        f.payVerified(paid, 20000, "2026-11-03", "REF-2022", "2026-11-03");
        assertEquals(new BigDecimal("50000"), f.revenue.totalOutstanding());
    }

    /** Stands in for Group 5's report: it only knows the RevenueProvider interface. */
    @Test
    void anotherModuleCanComputeTheNetBalanceFromTheRevenueProviderAlone() {
        BusSubscription s = f.sub("ICT001", 1);
        f.payVerified(s, 20000, "2026-11-03", "REF-2023", "2026-11-03");
        RevenueProvider provider = f.revenue;
        BiFunction<LocalDate, LocalDate, BigDecimal> expensesStub = (from, to) -> new BigDecimal("7500"); // TEST DATA only
        BigDecimal net = provider.confirmedRevenue(d("2026-11-01"), d("2026-12-01"))
                .subtract(expensesStub.apply(d("2026-11-01"), d("2026-12-01")));
        assertEquals(new BigDecimal("12500"), net);
    }

    @Test
    void aTestImplementationCanReplaceTheRealProviderBeforeIntegration() {
        RevenueProvider fake = (from, to) -> new BigDecimal("1000");
        assertEquals(new BigDecimal("1000"), fake.confirmedRevenue(d("2026-11-01"), d("2026-12-01")));
    }
}
