package com.ict.bus.accounting;

import com.ict.bus.payment.PaymentRepository;
import com.ict.bus.payment.PaymentTransaction;
import com.ict.bus.payment.TransactionStatus;
import com.ict.bus.shared.FinancialPeriod;
import com.ict.bus.subscription.BusSubscription;
import com.ict.bus.subscription.SubscriptionService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Calculates revenue from the recorded transactions, never from estimates or totals typed by hand.
 *
 * <p>Revenue means money that was actually received (bank payment date inside the period) and
 * verified by an officer. A 40,000 XAF subscription that has received 20,000 XAF of verified payments
 * produces 20,000 XAF of revenue, not 40,000. The balance of the CCA account itself is not known to
 * this module because no bank reconciliation is available.
 */
public final class RevenueReportService implements RevenueProvider {

    private final PaymentRepository payments;
    private final SubscriptionService subscriptions;

    /**
     * Creates the service.
     *
     * @param payments      where transactions are read from
     * @param subscriptions used for outstanding balances
     */
    public RevenueReportService(PaymentRepository payments, SubscriptionService subscriptions) {
        this.payments = payments;
        this.subscriptions = subscriptions;
    }

    @Override
    public BigDecimal confirmedRevenue(LocalDate startInclusive, LocalDate endExclusive) {
        Objects.requireNonNull(startInclusive, "startInclusive");
        Objects.requireNonNull(endExclusive, "endExclusive");
        if (!endExclusive.isAfter(startInclusive)) {
            throw new IllegalArgumentException("The end date must be after the start date.");
        }
        return total(t -> t.getStatus() == TransactionStatus.VERIFIED
                && !t.getPaymentDate().isBefore(startInclusive)
                && t.getPaymentDate().isBefore(endExclusive));
    }

    /**
     * Full report for a period: confirmed revenue, and pending, rejected and reversed amounts
     * listed separately.
     *
     * @param period the month, semester or academic year
     * @return the report
     */
    public RevenueReport report(FinancialPeriod period) {
        List<PaymentTransaction> inPeriod = payments.findAll().stream()
                .filter(t -> period.contains(t.getPaymentDate()))
                .toList();
        return new RevenueReport(period,
                sum(inPeriod, TransactionStatus.VERIFIED), count(inPeriod, TransactionStatus.VERIFIED),
                sum(inPeriod, TransactionStatus.PENDING_VERIFICATION), count(inPeriod, TransactionStatus.PENDING_VERIFICATION),
                sum(inPeriod, TransactionStatus.REJECTED), count(inPeriod, TransactionStatus.REJECTED),
                sum(inPeriod, TransactionStatus.REVERSED), count(inPeriod, TransactionStatus.REVERSED));
    }

    /**
     * Confirmed revenue month by month inside a period. The months add up to the period total.
     *
     * @param period a semester or academic year
     * @return one entry per calendar month of the period
     */
    public List<MonthlyRevenue> monthlyBreakdown(FinancialPeriod period) {
        List<MonthlyRevenue> result = new ArrayList<>();
        for (YearMonth month : period.months()) {
            LocalDate start = month.atDay(1).isBefore(period.getStartInclusive()) ? period.getStartInclusive() : month.atDay(1);
            LocalDate next = month.plusMonths(1).atDay(1);
            LocalDate end = next.isAfter(period.getEndExclusive()) ? period.getEndExclusive() : next;
            result.add(new MonthlyRevenue(month, confirmedRevenue(start, end)));
        }
        return result;
    }

    /**
     * Money still owed on subscriptions that are pending or partially paid, as of now.
     *
     * @return the total outstanding balance
     */
    public BigDecimal totalOutstanding() {
        BigDecimal total = BigDecimal.ZERO;
        for (BusSubscription s : subscriptions.pendingOrPartial()) {
            total = total.add(subscriptions.outstanding(s));
        }
        return total;
    }

    private BigDecimal total(Predicate<PaymentTransaction> filter) {
        return payments.findAll().stream().filter(filter)
                .map(PaymentTransaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal sum(List<PaymentTransaction> list, TransactionStatus status) {
        return list.stream().filter(t -> t.getStatus() == status)
                .map(PaymentTransaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static int count(List<PaymentTransaction> list, TransactionStatus status) {
        return (int) list.stream().filter(t -> t.getStatus() == status).count();
    }
}
