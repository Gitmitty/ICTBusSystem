package com.ict.bus.app;

import com.ict.bus.payment.PaymentMethod;
import com.ict.bus.payment.PaymentService;
import com.ict.bus.payment.PaymentTransaction;
import com.ict.bus.subscription.BusSubscription;
import com.ict.bus.subscription.SubscriptionService;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Loads a small, clearly fake data set for the presentation. Every matricule starts with DEMO and every
 * reference starts with DEMO-, so the records cannot be mistaken for real money.
 *
 * <p>The scenario mirrors the rules of the module: a partial payment, a completed subscription, an
 * early renewal, a pending receipt and a rejected one.
 */
final class DemoDataLoader {

    private static final String OPERATOR = "DEMO loader";

    private final SubscriptionService subscriptions;
    private final PaymentService payments;

    DemoDataLoader(SubscriptionService subscriptions, PaymentService payments) {
        this.subscriptions = subscriptions;
        this.payments = payments;
    }

    /** Returns true when demonstration records already exist. */
    boolean alreadyLoaded() {
        return !subscriptions.findByMatricule("DEMO001").isEmpty();
    }

    /**
     * Creates the demonstration records. Dates are fixed in November and December 2026 so the report
     * examples are the same every time. The services reject dates in the future, so the loader only
     * works when the program clock is on or after 2026-12-01.
     */
    void load() {
        // DEMO001: one month, paid in two verified parts, then activated.
        BusSubscription s1 = subscriptions.create("DEMO001", 1, null, OPERATOR);
        PaymentTransaction a = pay("DEMO001", s1, 10000, "2026-11-01", "DEMO-REF-001");
        payments.verify(a.getId(), LocalDate.of(2026, 11, 3), "DEMO officer");
        PaymentTransaction b = pay("DEMO001", s1, 10000, "2026-11-02", "DEMO-REF-002");
        payments.verify(b.getId(), LocalDate.of(2026, 11, 3), "DEMO officer");
        subscriptions.activate(s1.getId(), null, "DEMO officer");

        // DEMO001 renews early: starts when the first subscription ends.
        BusSubscription s1b = subscriptions.create("DEMO001", 1, null, OPERATOR);
        PaymentTransaction c = pay("DEMO001", s1b, 20000, "2026-11-25", "DEMO-REF-003");
        payments.verify(c.getId(), LocalDate.of(2026, 11, 25), "DEMO officer");
        subscriptions.activate(s1b.getId(), null, "DEMO officer");

        // DEMO002: two months requested, only one receipt submitted and still pending.
        BusSubscription s2 = subscriptions.create("DEMO002", 2, null, OPERATOR);
        pay("DEMO002", s2, 20000, "2026-11-28", "DEMO-REF-004");

        // DEMO003: one month, half paid and verified: PARTIAL, no access.
        BusSubscription s3 = subscriptions.create("DEMO003", 1, null, OPERATOR);
        PaymentTransaction d = pay("DEMO003", s3, 10000, "2026-11-18", "DEMO-REF-005");
        payments.verify(d.getId(), LocalDate.of(2026, 11, 19), "DEMO officer");

        // DEMO004: a receipt that could not be confirmed.
        BusSubscription s4 = subscriptions.create("DEMO004", 1, null, OPERATOR);
        PaymentTransaction e = pay("DEMO004", s4, 20000, "2026-11-20", "DEMO-REF-006");
        payments.reject(e.getId(), LocalDate.of(2026, 11, 21), "DEMO: reference not found in bank statement", "DEMO officer");
    }

    private PaymentTransaction pay(String matricule, BusSubscription sub, int amount, String date, String reference) {
        return payments.register(matricule, sub.getId(), BigDecimal.valueOf(amount), LocalDate.parse(date),
                PaymentMethod.BANK_TRANSFER, reference, "", "DEMO data", OPERATOR);
    }
}
