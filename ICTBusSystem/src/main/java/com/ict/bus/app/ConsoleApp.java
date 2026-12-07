package com.ict.bus.app;

import com.ict.bus.accounting.MonthlyRevenue;
import com.ict.bus.accounting.RevenueReport;
import com.ict.bus.accounting.RevenueReportService;
import com.ict.bus.model.StudentDirectory;
import com.ict.bus.payment.PaymentMethod;
import com.ict.bus.payment.PaymentService;
import com.ict.bus.payment.PaymentTransaction;
import com.ict.bus.payment.TransactionStatus;
import com.ict.bus.shared.BusConfig;
import com.ict.bus.shared.FinancialPeriod;
import com.ict.bus.shared.Money;
import com.ict.bus.shared.Validators;
import com.ict.bus.subscription.ActivationPlan;
import com.ict.bus.subscription.BusSubscription;
import com.ict.bus.subscription.SubscriptionService;

import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Scanner;

/**
 * The console menu. It only talks to the user and calls the services: every financial rule lives in the
 * services, so a graphical interface for the final examination can reuse them unchanged.
 */
public final class ConsoleApp {

    private final Prompt prompt;
    private final PrintStream out;
    private final Path dataDir;
    private final BusConfig config;
    private final Clock clock;
    private final StudentDirectory students;
    private final SubscriptionService subscriptions;
    private final PaymentService payments;
    private final RevenueReportService revenue;

    private String operator = "";

    /**
     * Creates the menu.
     *
     * @param in            where the operator types
     * @param out           where messages are printed
     * @param dataDir       the data folder, shown on screen
     * @param config        fee and calendar
     * @param clock         source of "today"
     * @param students      student names (demonstration directory)
     * @param subscriptions subscription rules
     * @param payments      payment rules
     * @param revenue       revenue reports
     */
    public ConsoleApp(Scanner in, PrintStream out, Path dataDir, BusConfig config, Clock clock,
                      StudentDirectory students, SubscriptionService subscriptions, PaymentService payments,
                      RevenueReportService revenue) {
        this.prompt = new Prompt(in, out);
        this.out = out;
        this.dataDir = dataDir;
        this.config = config;
        this.clock = clock;
        this.students = students;
        this.subscriptions = subscriptions;
        this.payments = payments;
        this.revenue = revenue;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Runs the menu until the operator exits or the input ends. */
    public void run() {
        out.println();
        out.println("==============================================================");
        out.println("  ICT UNIVERSITY BUS SERVICE - STUDENT PAYMENTS AND REVENUE");
        out.println("  Group 4 accounting module (console version)");
        out.println("==============================================================");
        out.println("Monthly fee in force: " + Money.format(config.getMonthlyFee()) + " | Data folder: " + dataDir);
        if (config.getServiceStartDate() != null) {
            out.println("Bus service available from " + config.getServiceStartDate().format(Prompt.DISPLAY));
        }
        try {
            operator = prompt.required("Your name (recorded on every action)");
            while (true) {
                printMenu();
                int choice;
                try {
                    choice = prompt.integer("Choice", 0, 11);
                } catch (Prompt.CancelledException e) {
                    continue;
                }
                if (choice == 0) {
                    out.println("Records are saved. Goodbye.");
                    return;
                }
                try {
                    dispatch(choice);
                } catch (Prompt.CancelledException e) {
                    out.println("Cancelled.");
                } catch (IllegalArgumentException | IllegalStateException e) {
                    out.println("Not done: " + e.getMessage());
                } catch (UncheckedIOException e) {
                    out.println("File problem: " + e.getMessage());
                }
            }
        } catch (Prompt.InputClosedException | Prompt.CancelledException e) {
            out.println();
            out.println("Input ended. Records are saved.");
        }
    }

    private void printMenu() {
        out.println();
        out.println("----------------------------- MENU -----------------------------");
        out.println(" 1. Search a student by matricule");
        out.println(" 2. Create a monthly subscription request");
        out.println(" 3. Record a payment (bank transfer or cash deposit slip)");
        out.println(" 4. Verify, reject or reverse a payment");
        out.println(" 5. Activate a fully paid subscription");
        out.println(" 6. Student payment history");
        out.println(" 7. Subscription validity and outstanding balance");
        out.println(" 8. Revenue reports (month, semester, academic year)");
        out.println(" 9. Pending and partially paid subscriptions");
        out.println("10. Subscriptions covering a period (service coverage)");
        out.println("11. Load DEMO data (rehearsal only, fake students and references)");
        out.println(" 0. Exit        (type 'cancel' at any prompt to abandon an action)");
    }

    private void dispatch(int choice) {
        switch (choice) {
            case 1 -> searchStudent();
            case 2 -> createSubscription();
            case 3 -> recordPayment();
            case 4 -> reviewPayment();
            case 5 -> activateSubscription();
            case 6 -> paymentHistory();
            case 7 -> validityAndBalance();
            case 8 -> revenueReports();
            case 9 -> pendingAndPartial();
            case 10 -> coverage();
            case 11 -> loadDemo();
            default -> out.println("Unknown choice.");
        }
    }

    // ---- 1 ----
    private void searchStudent() {
        String matricule = Validators.normalizeMatricule(prompt.required("Matricule"));
        students.findByMatricule(matricule).ifPresentOrElse(
                s -> out.println("Student: " + s),
                () -> out.println("Matricule " + matricule + " is not in the demonstration directory "
                        + "(no verified student register is connected). Payments can still be recorded by matricule."));
        printSubscriptions(subscriptions.findByMatricule(matricule));
    }

    // ---- 2 ----
    private void createSubscription() {
        String matricule = Validators.normalizeMatricule(prompt.required("Matricule"));
        int months = prompt.integer("Number of months (1-" + BusConfig.MAX_MONTHS + ")", 1, BusConfig.MAX_MONTHS);
        LocalDate requested = prompt.optionalDate("Start date requested by the student");
        BigDecimal total = config.getMonthlyFee().multiply(BigDecimal.valueOf(months));
        out.println("Total due: " + Money.format(total) + " (" + months + " x " + Money.format(config.getMonthlyFee()) + ")");
        out.println("This creates a request only: no revenue and no bus access until payments are verified and the subscription is activated.");
        if (prompt.confirm("Create this subscription request")) {
            BusSubscription sub = subscriptions.create(matricule, months, requested, operator);
            out.println("Created " + sub.getId() + " for " + matricule + ".");
        }
    }

    // ---- 3 ----
    private void recordPayment() {
        String matricule = Validators.normalizeMatricule(prompt.required("Student matricule"));
        List<BusSubscription> list = subscriptions.findByMatricule(matricule);
        if (list.isEmpty()) {
            out.println("This student has no subscription request yet. Use option 2 first.");
            return;
        }
        printSubscriptions(list);
        String subId = prompt.required("Subscription id to pay for (for example SUB-0001)");
        BigDecimal amount = prompt.amount("Amount shown on the receipt (XAF)");
        LocalDate date = prompt.date("Bank payment date shown on the receipt", null);
        out.println("Method: 1 = Bank transfer, 2 = Cash deposit slip, 3 = Other");
        PaymentMethod method = PaymentMethod.values()[prompt.integer("Method", 1, 3) - 1];
        String reference = prompt.required("Bank transaction reference (transfer number or slip number)");
        String receiptFile = prompt.line("Receipt file path (jpg, png or pdf, Enter to skip)");
        String note = prompt.line("Note (optional)");

        List<PaymentTransaction> similar = payments.possibleDuplicates(matricule, amount, date);
        if (!similar.isEmpty()) {
            out.println("Warning: " + similar.size() + " similar payment(s) already recorded for this student, amount and date:");
            similar.forEach(t -> out.println("  " + t.getId() + " ref " + t.getReference() + " " + t.getStatus()));
            if (!prompt.confirm("Record this one anyway")) {
                return;
            }
        }
        PaymentTransaction tx = payments.registerWithReceipt(matricule, subId, amount, date, method, reference,
                receiptFile.isEmpty() ? null : Path.of(receiptFile), note, operator);
        out.println("Recorded " + tx.getId() + " as PENDING_VERIFICATION. It is not revenue until an officer verifies it.");
        if (tx.getReceiptPath().isEmpty()) {
            out.println("No receipt file attached.");
        } else {
            out.println("Receipt copied to " + tx.getReceiptPath() + ". A receipt is not proof of payment.");
        }
    }

    // ---- 4 ----
    private void reviewPayment() {
        List<PaymentTransaction> pending = payments.pendingVerification();
        if (pending.isEmpty()) {
            out.println("No transaction is waiting for verification.");
        } else {
            out.println("Waiting for verification:");
            pending.forEach(this::printTransaction);
        }
        String id = prompt.required("Payment id to review (for example PAY-0001)");
        PaymentTransaction tx = payments.findById(id).orElseThrow(() -> new IllegalArgumentException("Unknown payment: " + id));
        printTransaction(tx);
        out.println("1 = Verify (official bank information checked), 2 = Reject, 3 = Reverse a verified payment");
        int action = prompt.integer("Action", 1, 3);
        switch (action) {
            case 1 -> {
                if (!prompt.confirm("I have checked this transfer against official bank information")) {
                    return;
                }
                LocalDate date = prompt.date("Verification date", today());
                payments.verify(tx.getId(), date, operator);
                out.println(tx.getId() + " is now VERIFIED and counts as confirmed revenue.");
            }
            case 2 -> {
                String reason = prompt.required("Reason for rejection");
                payments.reject(tx.getId(), today(), reason, operator);
                out.println(tx.getId() + " is now REJECTED. It stays in the records and is not revenue.");
            }
            default -> {
                String reason = prompt.required("Reason for reversal");
                payments.reverse(tx.getId(), today(), reason, operator);
                out.println(tx.getId() + " is now REVERSED. Check the subscription status (option 7).");
            }
        }
    }

    // ---- 5 ----
    private void activateSubscription() {
        String id = prompt.required("Subscription id to activate");
        BusSubscription sub = subscriptions.getRequired(id);
        out.println("Payment status: " + subscriptions.paymentStatus(sub) + ", verified "
                + Money.format(subscriptions.verifiedTotal(sub)) + " of " + Money.format(sub.getTotalDue()));
        LocalDate requested = prompt.optionalDate("Activation date (Enter = default: day the payment was fully verified, or the end of the current subscription)");
        ActivationPlan plan = subscriptions.planActivation(sub.getId(), requested);
        out.println("Access would run from " + plan.start().format(Prompt.DISPLAY) + " (included) to "
                + plan.expiration().format(Prompt.DISPLAY) + " (excluded)"
                + (plan.continuesPrevious() ? ", continuing " + plan.previousId() : "") + ".");
        if (prompt.confirm("Authorize this activation")) {
            subscriptions.activate(sub.getId(), requested, operator);
            out.println("Activated " + sub.getId() + ".");
        }
    }

    // ---- 6 ----
    private void paymentHistory() {
        String matricule = Validators.normalizeMatricule(prompt.required("Matricule"));
        List<PaymentTransaction> history = payments.historyOf(matricule);
        if (history.isEmpty()) {
            out.println("No payment recorded for " + matricule + ".");
            return;
        }
        history.forEach(this::printTransaction);
        BigDecimal verified = history.stream().filter(t -> t.getStatus() == TransactionStatus.VERIFIED)
                .map(PaymentTransaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        out.println("Verified money received from " + matricule + ": " + Money.format(verified));
    }

    // ---- 7 ----
    private void validityAndBalance() {
        String matricule = Validators.normalizeMatricule(prompt.required("Matricule"));
        List<BusSubscription> list = subscriptions.findByMatricule(matricule);
        if (list.isEmpty()) {
            out.println("No subscription for " + matricule + ".");
            return;
        }
        printSubscriptions(list);
    }

    private void printSubscriptions(List<BusSubscription> list) {
        if (list.isEmpty()) {
            out.println("  (no subscription)");
            return;
        }
        for (BusSubscription s : list) {
            out.println("  " + s.getId() + " | " + s.getMatricule() + " | " + s.getMonths() + " month(s) x "
                    + Money.format(s.getMonthlyRate()) + " = " + Money.format(s.getTotalDue()));
            out.println("      Payment: " + subscriptions.paymentStatus(s) + " | verified "
                    + Money.format(subscriptions.verifiedTotal(s)) + " | pending (not revenue) "
                    + Money.format(subscriptions.pendingTotal(s)) + " | outstanding "
                    + Money.format(subscriptions.outstanding(s)));
            String validity = s.isActivated()
                    ? "valid from " + s.getActivationDate().format(Prompt.DISPLAY) + " until "
                    + s.getExpirationDate().format(Prompt.DISPLAY) + " (excluded)"
                    : "not activated";
            out.println("      Access today: " + subscriptions.accessStatus(s) + " | " + validity);
            if (subscriptions.excess(s).signum() > 0) {
                out.println("      Verified money above the amount due: " + Money.format(subscriptions.excess(s))
                        + " (unallocated; needs an authorized decision)");
            }
        }
    }

    // ---- 8 ----
    private void revenueReports() {
        out.println("1 = Month, 2 = Semester (Fall or Spring), 3 = Academic year (Fall, Spring and Summer)");
        int kind = prompt.integer("Report type", 1, 3);
        FinancialPeriod period;
        if (kind == 1) {
            int year = prompt.integer("Year (for example 2026)", 2000, 2100);
            int month = prompt.integer("Month (1-12)", 1, 12);
            period = config.getCalendar().month(YearMonth.of(year, month));
        } else if (kind == 2) {
            int year = prompt.integer("Academic year starts in calendar year (2026 for 2026/2027)", 2000, 2100);
            int semester = prompt.integer("Semester: 1 = Fall, 2 = Spring", 1, 2);
            period = semester == 1 ? config.getCalendar().fall(year) : config.getCalendar().spring(year);
        } else {
            int year = prompt.integer("Academic year starts in calendar year (2026 for 2026/2027)", 2000, 2100);
            period = config.getCalendar().academicYear(year);
        }
        printReport(period, kind != 1);
    }

    private void printReport(FinancialPeriod period, boolean withMonths) {
        RevenueReport r = revenue.report(period);
        out.println();
        out.println("REVENUE REPORT: " + period.getLabel());
        out.println("Bank payment dates from " + period.getStartInclusive().format(Prompt.DISPLAY) + " (included) to "
                + period.getEndExclusive().format(Prompt.DISPLAY) + " (excluded)");
        out.println("  Confirmed revenue (verified)   : " + Money.format(r.confirmedTotal()) + "  [" + r.confirmedCount() + " transaction(s)]");
        out.println("  Pending verification (not revenue): " + Money.format(r.pendingTotal()) + "  [" + r.pendingCount() + "]");
        out.println("  Rejected (not revenue)         : " + Money.format(r.rejectedTotal()) + "  [" + r.rejectedCount() + "]");
        out.println("  Reversed (not revenue)         : " + Money.format(r.reversedTotal()) + "  [" + r.reversedCount() + "]");
        out.println("  Outstanding balances (all subscriptions, as of today): " + Money.format(revenue.totalOutstanding()));
        if (withMonths) {
            out.println("  Confirmed revenue by month:");
            for (MonthlyRevenue m : revenue.monthlyBreakdown(period)) {
                out.println("    " + m.month() + " : " + Money.format(m.confirmed()));
            }
        }
        out.println("Note: this is income recorded by this module. It is not the bank balance of the CCA account.");
    }

    // ---- 9 ----
    private void pendingAndPartial() {
        List<BusSubscription> list = subscriptions.pendingOrPartial();
        if (list.isEmpty()) {
            out.println("No pending or partially paid subscription.");
            return;
        }
        printSubscriptions(list);
        out.println("Total outstanding: " + Money.format(revenue.totalOutstanding()));
    }

    // ---- 10 ----
    private void coverage() {
        int year = prompt.integer("Year", 2000, 2100);
        int month = prompt.integer("Month (1-12)", 1, 12);
        FinancialPeriod period = config.getCalendar().month(YearMonth.of(year, month));
        List<BusSubscription> list = subscriptions.coveringPeriod(period);
        out.println("Subscriptions giving access during " + period.getLabel() + " (service view, based on validity dates, not on payment dates):");
        if (list.isEmpty()) {
            out.println("  none");
        }
        printSubscriptions(list);
    }

    // ---- 11 ----
    private void loadDemo() {
        DemoDataLoader loader = new DemoDataLoader(subscriptions, payments);
        if (loader.alreadyLoaded()) {
            out.println("Demonstration data is already loaded in this data folder.");
            return;
        }
        out.println("This adds fake students DEMO001 to DEMO004 and fake references DEMO-REF-xxx to the current data folder.");
        out.println("Use a separate folder (java -jar app.jar demo-data) so real records stay clean.");
        if (prompt.confirm("Load the demonstration data")) {
            loader.load();
            out.println("Demonstration data loaded. Try option 9, then option 8 for November 2026.");
        }
    }

    private void printTransaction(PaymentTransaction t) {
        out.println("  " + t.getId() + " | " + t.getMatricule() + " | " + t.getSubscriptionId() + " | "
                + Money.format(t.getAmount()) + " | bank date " + t.getPaymentDate().format(Prompt.DISPLAY) + " | "
                + t.getMethod().getLabel() + " | ref " + t.getReference() + " | " + t.getStatus()
                + (t.getVerificationDate() != null ? " on " + t.getVerificationDate().format(Prompt.DISPLAY) + " by " + t.getVerifiedBy() : "")
                + (t.getReceiptPath().isEmpty() ? " | no receipt file" : " | receipt " + t.getReceiptPath()));
        if (!t.getNote().isEmpty()) {
            out.println("      Note: " + t.getNote());
        }
    }
}
