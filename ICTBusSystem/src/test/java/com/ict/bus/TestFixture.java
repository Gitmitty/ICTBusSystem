package com.ict.bus;

import com.ict.bus.accounting.RevenueReportService;
import com.ict.bus.payment.CsvPaymentRepository;
import com.ict.bus.payment.PaymentMethod;
import com.ict.bus.payment.PaymentService;
import com.ict.bus.payment.PaymentTransaction;
import com.ict.bus.payment.ReceiptStore;
import com.ict.bus.shared.AuditLog;
import com.ict.bus.shared.BusConfig;
import com.ict.bus.subscription.BusSubscription;
import com.ict.bus.subscription.CsvSubscriptionRepository;
import com.ict.bus.subscription.SubscriptionService;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;

/** Builds the real services on top of temporary CSV files, exactly as Main does. */
public final class TestFixture {

    public static final String OFFICER = "Test Officer";

    public final Path dir;
    public final MutableClock clock;
    public final BusConfig config;
    public final CsvPaymentRepository paymentRepository;
    public final CsvSubscriptionRepository subscriptionRepository;
    public final SubscriptionService subscriptions;
    public final PaymentService payments;
    public final RevenueReportService revenue;
    public final ReceiptStore receipts;

    public TestFixture(Path dir, LocalDate today) {
        this(dir, today, BusConfig.defaults());
    }

    public TestFixture(Path dir, LocalDate today, BusConfig config) {
        this.dir = dir;
        this.clock = new MutableClock(today);
        this.config = config;
        AuditLog audit = new AuditLog(dir.resolve("audit.csv"), clock);
        paymentRepository = new CsvPaymentRepository(dir.resolve("payments.csv"));
        subscriptionRepository = new CsvSubscriptionRepository(dir.resolve("subscriptions.csv"));
        subscriptions = new SubscriptionService(subscriptionRepository, paymentRepository, config, audit, clock);
        receipts = new ReceiptStore(dir);
        payments = new PaymentService(paymentRepository, subscriptions, receipts, audit, clock);
        revenue = new RevenueReportService(paymentRepository, subscriptions);
    }

    public static LocalDate d(String iso) {
        return LocalDate.parse(iso);
    }

    public BusSubscription sub(String matricule, int months) {
        return subscriptions.create(matricule, months, null, OFFICER);
    }

    /** Records a pending bank transfer. */
    public PaymentTransaction pay(BusSubscription sub, int amount, String bankDate, String reference) {
        return payments.register(sub.getMatricule(), sub.getId(), BigDecimal.valueOf(amount), d(bankDate),
                PaymentMethod.BANK_TRANSFER, reference, "", "", OFFICER);
    }

    /** Records a transfer and verifies it on the given day. */
    public PaymentTransaction payVerified(BusSubscription sub, int amount, String bankDate, String reference,
                                          String verificationDate) {
        PaymentTransaction tx = pay(sub, amount, bankDate, reference);
        payments.verify(tx.getId(), d(verificationDate), OFFICER);
        return tx;
    }
}
