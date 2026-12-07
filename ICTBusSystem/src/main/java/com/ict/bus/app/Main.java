package com.ict.bus.app;

import com.ict.bus.accounting.RevenueReportService;
import com.ict.bus.model.DemoStudentDirectory;
import com.ict.bus.payment.CsvPaymentRepository;
import com.ict.bus.payment.PaymentService;
import com.ict.bus.payment.ReceiptStore;
import com.ict.bus.shared.AuditLog;
import com.ict.bus.shared.BusConfig;
import com.ict.bus.subscription.CsvSubscriptionRepository;
import com.ict.bus.subscription.SubscriptionService;

import java.nio.file.Path;
import java.time.Clock;
import java.util.Scanner;

/**
 * The single entry point of the application. It builds the objects once, connects them and starts the
 * console menu.
 *
 * <p>Usage: {@code java -jar ict-bus-system-1.0.0-CA.jar [data-folder]}. The data folder defaults to
 * {@code data} next to where the program is started; use another folder (for example {@code demo-data})
 * to rehearse without touching real records.
 */
public final class Main {

    private Main() {
    }

    /**
     * Starts the program.
     *
     * @param args optional first argument: the data folder
     */
    public static void main(String[] args) {
        Path dataDir = Path.of(args.length > 0 ? args[0] : "data");
        Clock clock = Clock.systemDefaultZone();

        BusConfig config = BusConfig.load(dataDir.resolve("config.properties"));
        AuditLog audit = new AuditLog(dataDir.resolve("audit.csv"), clock);
        CsvPaymentRepository paymentRepository = new CsvPaymentRepository(dataDir.resolve("payments.csv"));
        CsvSubscriptionRepository subscriptionRepository = new CsvSubscriptionRepository(dataDir.resolve("subscriptions.csv"));

        SubscriptionService subscriptions = new SubscriptionService(subscriptionRepository, paymentRepository, config, audit, clock);
        ReceiptStore receipts = new ReceiptStore(dataDir);
        PaymentService payments = new PaymentService(paymentRepository, subscriptions, receipts, audit, clock);
        RevenueReportService revenue = new RevenueReportService(paymentRepository, subscriptions);

        ConsoleApp app = new ConsoleApp(new Scanner(System.in), System.out, dataDir, config, clock,
                new DemoStudentDirectory(), subscriptions, payments, revenue);
        app.run();
    }
}
