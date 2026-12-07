package com.ict.bus.subscription;

import com.ict.bus.TestFixture;
import com.ict.bus.payment.PaymentStatus;
import com.ict.bus.payment.PaymentTransaction;
import com.ict.bus.shared.AcademicCalendar;
import com.ict.bus.shared.BusConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;

import static com.ict.bus.TestFixture.OFFICER;
import static com.ict.bus.TestFixture.d;
import static org.junit.jupiter.api.Assertions.*;

class SubscriptionServiceTest {

    @TempDir
    Path dir;
    TestFixture f;

    @BeforeEach
    void setUp() {
        f = new TestFixture(dir, d("2027-06-30"));
    }

    /** Creates a subscription, pays it fully on one verified transaction and activates it on the given day. */
    private BusSubscription activated(String matricule, int months, String payAndVerifyDay, String ref) {
        BusSubscription s = f.sub(matricule, months);
        f.payVerified(s, 20000 * months, payAndVerifyDay, ref, payAndVerifyDay);
        f.subscriptions.activate(s.getId(), null, OFFICER);
        return s;
    }

    @Test
    void oneMonthSubscriptionCostsTheConfiguredFeeAndGivesNoAccessYet() {
        BusSubscription s = f.sub("ICT001", 1);
        assertEquals(new BigDecimal("20000"), s.getMonthlyRate());
        assertEquals(new BigDecimal("20000"), s.getTotalDue());
        assertEquals(AccessStatus.NOT_ACTIVE, f.subscriptions.accessStatus(s));
        assertEquals(PaymentStatus.PENDING, f.subscriptions.paymentStatus(s));
    }

    @Test
    void twoMonthSubscriptionDueIsForty() {
        BusSubscription s = f.sub("ICT001", 2);
        assertEquals(new BigDecimal("40000"), s.getTotalDue());
        assertEquals(new BigDecimal("60000"), f.sub("ICT002", 3).getTotalDue());
        assertEquals(new BigDecimal("80000"), f.sub("ICT003", 4).getTotalDue());
    }

    @Test
    void invalidNumberOfMonthsIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> f.sub("ICT001", 0));
        assertThrows(IllegalArgumentException.class, () -> f.sub("ICT001", 13));
        assertThrows(IllegalArgumentException.class, () -> f.sub("ICT001", -1));
    }

    @Test
    void startDateIsIncludedAndExpirationIsExcluded() {
        BusSubscription s = activated("ICT001", 1, "2026-11-02", "REF-1001");
        assertEquals(d("2026-11-02"), s.getActivationDate());
        assertEquals(d("2026-12-02"), s.getExpirationDate());
        assertEquals(AccessStatus.SCHEDULED, f.subscriptions.accessStatus(s, d("2026-11-01")));
        assertEquals(AccessStatus.ACTIVE, f.subscriptions.accessStatus(s, d("2026-11-02")));
        assertEquals(AccessStatus.ACTIVE, f.subscriptions.accessStatus(s, d("2026-12-01")));
        assertEquals(AccessStatus.EXPIRED, f.subscriptions.accessStatus(s, d("2026-12-02")));
    }

    @Test
    void twoMonthsFromNovember2EndOnJanuary2() {
        BusSubscription s = activated("ICT001", 2, "2026-11-02", "REF-1002");
        assertEquals(d("2027-01-02"), s.getExpirationDate());
    }

    @Test
    void everyStudentHasAnIndividualStartDate() {
        BusSubscription a = activated("ICT001", 1, "2026-11-18", "REF-1003");
        BusSubscription b = activated("ICT002", 1, "2026-12-15", "REF-1004");
        assertEquals(d("2026-12-18"), a.getExpirationDate());
        assertEquals(d("2027-01-15"), b.getExpirationDate());
    }

    @Test
    void studentStartingInTheLastMonthOfTheSemesterOwesOnlyWhatTheyBuy() {
        // Fall ends at the end of January; this student starts on 20 January and buys one month only.
        BusSubscription s = activated("ICT001", 1, "2027-01-20", "REF-1005");
        assertEquals(1, f.subscriptions.findByMatricule("ICT001").size());
        assertEquals(new BigDecimal("20000"), s.getTotalDue());
        assertEquals(d("2027-02-20"), s.getExpirationDate());
        assertEquals(BigDecimal.ZERO, f.subscriptions.outstanding(s));
    }

    @Test
    void receiptSubmittedOnNovember1ButVerifiedOnNovember3StartsOnNovember3() {
        BusSubscription s = f.sub("ICT001", 1);
        f.payVerified(s, 20000, "2026-11-01", "REF-1006", "2026-11-03");
        ActivationPlan plan = f.subscriptions.planActivation(s.getId(), null);
        assertEquals(d("2026-11-03"), plan.start());
        assertEquals(d("2026-12-03"), plan.expiration());
    }

    @Test
    void activationCannotBeBackdatedToTheBankPaymentDate() {
        BusSubscription s = f.sub("ICT001", 1);
        f.payVerified(s, 20000, "2026-11-01", "REF-1007", "2026-11-03");
        assertThrows(IllegalArgumentException.class, () -> f.subscriptions.activate(s.getId(), d("2026-11-01"), OFFICER));
        assertFalse(f.subscriptions.getRequired(s.getId()).isActivated());
    }

    @Test
    void activationCanBeScheduledForALaterDate() {
        BusSubscription s = f.sub("ICT001", 1);
        f.payVerified(s, 20000, "2026-11-01", "REF-1008", "2026-11-03");
        f.subscriptions.activate(s.getId(), d("2026-12-15"), OFFICER);
        assertEquals(AccessStatus.SCHEDULED, f.subscriptions.accessStatus(s, d("2026-11-20")));
        assertEquals(AccessStatus.ACTIVE, f.subscriptions.accessStatus(s, d("2026-12-15")));
        assertEquals(d("2027-01-15"), s.getExpirationDate());
    }

    @Test
    void partiallyPaidSubscriptionHasNoAccess() {
        BusSubscription s = f.sub("ICT001", 1);
        f.payVerified(s, 10000, "2026-11-01", "REF-1009", "2026-11-03");
        assertEquals(PaymentStatus.PARTIAL, f.subscriptions.paymentStatus(s));
        assertEquals(new BigDecimal("10000"), f.subscriptions.verifiedTotal(s));
        assertEquals(new BigDecimal("10000"), f.subscriptions.outstanding(s));
        assertEquals(AccessStatus.NOT_ACTIVE, f.subscriptions.accessStatus(s));
        assertThrows(IllegalStateException.class, () -> f.subscriptions.activate(s.getId(), null, OFFICER));
    }

    @Test
    void twoVerifiedPartialPaymentsCompleteTheSubscription() {
        BusSubscription s = f.sub("ICT001", 1);
        PaymentTransaction first = f.payVerified(s, 10000, "2026-11-01", "REF-1010", "2026-11-03");
        PaymentTransaction second = f.payVerified(s, 10000, "2026-11-05", "REF-1011", "2026-11-06");
        assertNotEquals(first.getId(), second.getId());
        assertEquals(2, f.paymentRepository.findBySubscription(s.getId()).size());
        assertEquals(PaymentStatus.PAID, f.subscriptions.paymentStatus(s));
        assertEquals(BigDecimal.ZERO, f.subscriptions.outstanding(s));
        assertEquals(d("2026-11-06"), f.subscriptions.completionDate(s).orElseThrow());
        f.subscriptions.activate(s.getId(), null, OFFICER);
        assertEquals(d("2026-11-06"), s.getActivationDate());
        assertEquals(d("2026-12-06"), s.getExpirationDate());
    }

    @Test
    void receiptWithoutBankVerificationGivesNoAccess() {
        BusSubscription s = f.sub("ICT001", 1);
        f.pay(s, 20000, "2026-11-01", "REF-1012");
        assertEquals(PaymentStatus.PENDING, f.subscriptions.paymentStatus(s));
        assertEquals(new BigDecimal("20000"), f.subscriptions.pendingTotal(s));
        assertEquals(BigDecimal.ZERO, f.subscriptions.verifiedTotal(s));
        assertThrows(IllegalStateException.class, () -> f.subscriptions.activate(s.getId(), null, OFFICER));
    }

    @Test
    void rejectedPaymentsLeaveTheSubscriptionFailed() {
        BusSubscription s = f.sub("ICT001", 1);
        PaymentTransaction tx = f.pay(s, 20000, "2026-11-01", "REF-1013");
        f.payments.reject(tx.getId(), d("2026-11-02"), "Not found", OFFICER);
        assertEquals(PaymentStatus.FAILED, f.subscriptions.paymentStatus(s));
    }

    @Test
    void earlyRenewalStartsWhereTheCurrentSubscriptionEnds() {
        BusSubscription first = activated("ICT001", 1, "2026-11-02", "REF-1014");
        assertEquals(d("2026-12-02"), first.getExpirationDate());
        BusSubscription renewal = f.sub("ICT001", 1);
        f.payVerified(renewal, 20000, "2026-11-25", "REF-1015", "2026-11-25");
        ActivationPlan plan = f.subscriptions.planActivation(renewal.getId(), null);
        assertTrue(plan.continuesPrevious());
        assertEquals(first.getId(), plan.previousId());
        f.subscriptions.activate(renewal.getId(), null, OFFICER);
        assertEquals(d("2026-12-02"), renewal.getActivationDate());
        assertEquals(d("2027-01-02"), renewal.getExpirationDate());
    }

    @Test
    void renewalAfterExpirationStartsOnTheNewDateAndChargesNothingForTheGap() {
        BusSubscription first = activated("ICT001", 1, "2026-11-02", "REF-1016");
        BusSubscription renewal = f.sub("ICT001", 1);
        f.payVerified(renewal, 20000, "2026-12-20", "REF-1017", "2026-12-20");
        f.subscriptions.activate(renewal.getId(), null, OFFICER);
        assertEquals(d("2026-12-20"), renewal.getActivationDate());
        assertEquals(d("2027-01-20"), renewal.getExpirationDate());
        assertEquals(new BigDecimal("20000"), renewal.getTotalDue());
        assertEquals(2, f.subscriptions.findByMatricule("ICT001").size());
        assertEquals(d("2026-12-02"), first.getExpirationDate());
    }

    @Test
    void renewalAfterMultipleMonthsKeepsContinuity() {
        BusSubscription first = activated("ICT001", 2, "2026-11-02", "REF-1018");
        BusSubscription renewal = f.sub("ICT001", 1);
        f.payVerified(renewal, 20000, "2026-12-30", "REF-1019", "2026-12-30");
        f.subscriptions.activate(renewal.getId(), null, OFFICER);
        assertEquals(first.getExpirationDate(), renewal.getActivationDate());
        assertEquals(d("2027-02-02"), renewal.getExpirationDate());
    }

    @Test
    void monthEndDatesUseCalendarMonthsNotThirtyDays() {
        BusSubscription s = activated("ICT001", 1, "2027-01-31", "REF-1020");
        assertEquals(d("2027-02-28"), s.getExpirationDate());
    }

    @Test
    void successiveRenewalsKeepTheOriginalMonthEnd() {
        BusSubscription first = activated("ICT001", 1, "2027-01-31", "REF-1021");
        assertEquals(d("2027-02-28"), first.getExpirationDate());
        BusSubscription second = f.sub("ICT001", 1);
        f.payVerified(second, 20000, "2027-02-10", "REF-1022", "2027-02-10");
        f.subscriptions.activate(second.getId(), null, OFFICER);
        assertEquals(d("2027-02-28"), second.getActivationDate());
        // 31 January + 2 months is 31 March; adding a month to 28 February would wrongly give 28 March.
        assertEquals(d("2027-03-31"), second.getExpirationDate());
        BusSubscription third = f.sub("ICT001", 1);
        f.payVerified(third, 20000, "2027-03-05", "REF-1023", "2027-03-05");
        f.subscriptions.activate(third.getId(), null, OFFICER);
        assertEquals(d("2027-03-31"), third.getActivationDate());
        assertEquals(d("2027-04-30"), third.getExpirationDate());
    }

    @Test
    void februaryAndLeapYearsAreHandled() {
        assertEquals(d("2027-02-28"), SubscriptionService.expirationOf(d("2027-01-31"), 0, 1));
        assertEquals(d("2028-02-29"), SubscriptionService.expirationOf(d("2028-01-31"), 0, 1));
        assertEquals(d("2028-02-29"), SubscriptionService.expirationOf(d("2028-01-29"), 0, 1));
        assertEquals(d("2027-02-28"), SubscriptionService.expirationOf(d("2027-01-29"), 0, 1));
        assertEquals(d("2028-02-29"), SubscriptionService.expirationOf(d("2027-12-31"), 0, 2));
        assertEquals(d("2027-03-28"), SubscriptionService.expirationOf(d("2027-02-28"), 0, 1));
        assertEquals(d("2029-02-28"), SubscriptionService.expirationOf(d("2028-02-29"), 0, 12));
    }

    @Test
    void leapYearSubscriptionIsActiveOnFebruary28AndExpiresOnTheTwentyNinth() {
        f.clock.setDate(d("2028-06-30"));
        BusSubscription s = activated("ICT001", 1, "2028-01-31", "REF-1024");
        assertEquals(d("2028-02-29"), s.getExpirationDate());
        assertEquals(AccessStatus.ACTIVE, f.subscriptions.accessStatus(s, d("2028-02-28")));
        assertEquals(AccessStatus.EXPIRED, f.subscriptions.accessStatus(s, d("2028-02-29")));
    }

    @Test
    void anActivatedSubscriptionCannotBeActivatedTwice() {
        BusSubscription s = activated("ICT001", 1, "2026-11-02", "REF-1025");
        assertThrows(IllegalStateException.class, () -> f.subscriptions.activate(s.getId(), null, OFFICER));
    }

    @Test
    void reversingAPaymentSuspendsAnActivatedSubscriptionUntilItIsPaidAgain() {
        BusSubscription s = f.sub("ICT001", 1);
        PaymentTransaction tx = f.payVerified(s, 20000, "2026-11-02", "REF-1026", "2026-11-02");
        f.subscriptions.activate(s.getId(), null, OFFICER);
        f.payments.reverse(tx.getId(), d("2026-11-10"), "Slip was forged", OFFICER);
        assertEquals(AccessStatus.SUSPENDED, f.subscriptions.accessStatus(s, d("2026-11-11")));
        assertThrows(IllegalStateException.class, () -> f.subscriptions.reinstate(s.getId(), OFFICER));
        f.payVerified(s, 20000, "2026-11-12", "REF-1027", "2026-11-12");
        f.subscriptions.reinstate(s.getId(), OFFICER);
        assertEquals(AccessStatus.ACTIVE, f.subscriptions.accessStatus(s, d("2026-11-13")));
    }

    @Test
    void monthlyRateIsStoredSoALaterTariffChangeDoesNotRewriteHistory() {
        BusSubscription old = f.sub("ICT001", 1);
        TestFixture later = new TestFixture(dir, d("2027-06-30"),
                new BusConfig(new BigDecimal("25000"), AcademicCalendar.standard()));
        BusSubscription fresh = later.sub("ICT002", 1);
        assertEquals(new BigDecimal("20000"), later.subscriptions.getRequired(old.getId()).getTotalDue());
        assertEquals(new BigDecimal("25000"), fresh.getTotalDue());
    }

    @Test
    void overpaymentIsReportedAsExcessAndNotAllocatedAutomatically() {
        BusSubscription s = f.sub("ICT001", 1);
        f.payVerified(s, 25000, "2026-11-02", "REF-1028", "2026-11-02");
        assertEquals(PaymentStatus.PAID, f.subscriptions.paymentStatus(s));
        assertEquals(new BigDecimal("5000"), f.subscriptions.excess(s));
        assertEquals(BigDecimal.ZERO, f.subscriptions.outstanding(s));
    }

    @Test
    void pendingAndPartialListExcludesPaidSubscriptions() {
        BusSubscription paid = f.sub("ICT001", 1);
        f.payVerified(paid, 20000, "2026-11-02", "REF-1029", "2026-11-02");
        BusSubscription partial = f.sub("ICT002", 1);
        f.payVerified(partial, 10000, "2026-11-02", "REF-1030", "2026-11-02");
        BusSubscription pending = f.sub("ICT003", 1);
        var ids = f.subscriptions.pendingOrPartial().stream().map(BusSubscription::getId).toList();
        assertEquals(java.util.List.of(partial.getId(), pending.getId()), ids);
    }

    @Test
    void coverageListUsesValidityDatesNotPaymentDates() {
        BusSubscription s = f.sub("ICT001", 1);
        f.payVerified(s, 20000, "2026-10-30", "REF-1031", "2026-11-03");
        f.subscriptions.activate(s.getId(), null, OFFICER); // valid 3 Nov to 3 Dec
        var december = f.config.getCalendar().month(java.time.YearMonth.of(2026, 12));
        var january = f.config.getCalendar().month(java.time.YearMonth.of(2027, 1));
        assertEquals(1, f.subscriptions.coveringPeriod(december).size());
        assertEquals(0, f.subscriptions.coveringPeriod(january).size());
    }

    @Test
    void activationDateMustNotBeBeforeVerificationEvenWhenTheStudentAskedForAnEarlierStart() {
        BusSubscription s = f.subscriptions.create("ICT001", 1, d("2026-11-01"), OFFICER);
        f.payVerified(s, 20000, "2026-11-01", "REF-1032", "2026-11-03");
        assertEquals(d("2026-11-03"), f.subscriptions.planActivation(s.getId(), null).start());
    }

    private TestFixture withServiceStart(String date) {
        return new TestFixture(dir, d("2027-06-30"),
                new BusConfig(new BigDecimal("20000"), AcademicCalendar.standard(), d(date)));
    }

    @Test
    void paymentVerifiedBeforeTheBusRunsStartsOnTheFirstBusDay() {
        TestFixture g = withServiceStart("2026-11-02");
        BusSubscription s = g.sub("ICT001", 1);
        g.payVerified(s, 20000, "2026-10-20", "REF-1040", "2026-10-25");
        ActivationPlan plan = g.subscriptions.planActivation(s.getId(), null);
        assertEquals(d("2026-11-02"), plan.start());
        assertEquals(d("2026-12-02"), plan.expiration());
    }

    @Test
    void anExplicitDateBeforeTheBusRunsIsRefused() {
        TestFixture g = withServiceStart("2026-11-02");
        BusSubscription s = g.sub("ICT001", 1);
        g.payVerified(s, 20000, "2026-10-20", "REF-1041", "2026-10-25");
        assertThrows(IllegalArgumentException.class, () -> g.subscriptions.activate(s.getId(), d("2026-10-30"), OFFICER));
        g.subscriptions.activate(s.getId(), d("2026-11-02"), OFFICER);
        assertEquals(d("2026-11-02"), s.getActivationDate());
    }

    @Test
    void aStudentWhoPaysAfterTheBusStartedIsNotAffectedByTheServiceStartDate() {
        TestFixture g = withServiceStart("2026-11-02");
        BusSubscription s = g.sub("ICT001", 1);
        g.payVerified(s, 20000, "2026-11-17", "REF-1042", "2026-11-18");
        assertEquals(d("2026-11-18"), g.subscriptions.planActivation(s.getId(), null).start());
    }
}
