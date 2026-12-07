package com.ict.bus.subscription;

import com.ict.bus.payment.PaymentRepository;
import com.ict.bus.payment.PaymentStatus;
import com.ict.bus.payment.PaymentTransaction;
import com.ict.bus.payment.TransactionStatus;
import com.ict.bus.shared.AuditLog;
import com.ict.bus.shared.BusConfig;
import com.ict.bus.shared.FinancialPeriod;
import com.ict.bus.shared.Validators;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Business rules for subscriptions: creating them, working out what has been paid, and
 * activating them with the right validity dates.
 *
 * <p>The rules, in short:
 * <ul>
 *   <li>Access starts only when the subscription is fully covered by <em>verified</em> money and an
 *       authorized officer activates it.</li>
 *   <li>By default the start date is the day the last needed payment was verified. It is never
 *       moved back to the bank payment date. If that day is before the bus starts running for the year
 *       ({@link BusConfig#getServiceStartDate()}), the subscription starts on the first bus day instead.</li>
 *   <li>The start date is included, the expiration date is excluded.</li>
 *   <li>A renewal bought before the current subscription ends starts when that one ends, so no paid
 *       day is lost. A renewal after expiry starts on the newly approved date and nothing is charged
 *       for the gap.</li>
 * </ul>
 * These are the team's proposed policy; the lecturer's assignment does not define them.
 */
public final class SubscriptionService {

    private final SubscriptionRepository subscriptions;
    private final PaymentRepository payments;
    private final BusConfig config;
    private final AuditLog audit;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param subscriptions where subscriptions are stored
     * @param payments      where the payments are read from (this service never changes them)
     * @param config        the monthly fee and calendar
     * @param audit         the audit trail
     * @param clock         the source of "today"
     */
    public SubscriptionService(SubscriptionRepository subscriptions, PaymentRepository payments, BusConfig config,
                               AuditLog audit, Clock clock) {
        this.subscriptions = subscriptions;
        this.payments = payments;
        this.config = config;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Records a request for a number of months. Nothing is owed as revenue and no access is given.
     * The monthly rate currently configured is copied into the subscription.
     *
     * @param matricule      the student
     * @param months         number of months, from 1 to {@link BusConfig#MAX_MONTHS}
     * @param requestedStart the start date the student asks for, or null for "as soon as possible"
     * @param operator       the operator recording the request
     * @return the new subscription
     * @throws IllegalArgumentException if an input is invalid
     */
    public BusSubscription create(String matricule, int months, LocalDate requestedStart, String operator) {
        String normalized = Validators.normalizeMatricule(matricule);
        String who = Validators.requireText(operator, "The operator name");
        if (months < 1 || months > BusConfig.MAX_MONTHS) {
            throw new IllegalArgumentException("The number of months must be between 1 and " + BusConfig.MAX_MONTHS + ".");
        }
        BigDecimal rate = config.getMonthlyFee();
        BigDecimal total = rate.multiply(BigDecimal.valueOf(months));
        BusSubscription sub = new BusSubscription(subscriptions.nextId(), normalized, months, rate, total,
                LocalDate.now(clock), who, requestedStart, null, null, null, 0, "", null, false, "");
        subscriptions.add(sub);
        audit.record(who, "SUBSCRIPTION_CREATED", sub.getId(),
                normalized + ", " + months + " month(s), total due " + total);
        return sub;
    }

    /**
     * Finds a subscription.
     *
     * @param id the identifier
     * @return the subscription, or empty
     */
    public Optional<BusSubscription> findById(String id) {
        return subscriptions.findById(id == null ? "" : id.trim().toUpperCase());
    }

    /**
     * Finds a subscription that must exist.
     *
     * @param id the identifier
     * @return the subscription
     * @throws IllegalArgumentException if there is no such subscription
     */
    public BusSubscription getRequired(String id) {
        return findById(id).orElseThrow(() -> new IllegalArgumentException("Unknown subscription: " + id));
    }

    /**
     * Lists a student's subscriptions.
     *
     * @param matricule the student's matricule
     * @return the subscriptions in creation order
     */
    public List<BusSubscription> findByMatricule(String matricule) {
        return subscriptions.findByMatricule(Validators.normalizeMatricule(matricule));
    }

    /**
     * Lists every subscription.
     *
     * @return all subscriptions
     */
    public List<BusSubscription> findAll() {
        return subscriptions.findAll();
    }

    private BigDecimal sum(BusSubscription sub, TransactionStatus status) {
        return payments.findBySubscription(sub.getId()).stream()
                .filter(t -> t.getStatus() == status)
                .map(PaymentTransaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Money on this subscription that has been verified.
     *
     * @param sub the subscription
     * @return the verified total
     */
    public BigDecimal verifiedTotal(BusSubscription sub) {
        return sum(sub, TransactionStatus.VERIFIED);
    }

    /**
     * Money recorded but still waiting for verification. It is not revenue.
     *
     * @param sub the subscription
     * @return the pending total
     */
    public BigDecimal pendingTotal(BusSubscription sub) {
        return sum(sub, TransactionStatus.PENDING_VERIFICATION);
    }

    /**
     * What is still missing: total due minus verified money, never below zero.
     *
     * @param sub the subscription
     * @return the outstanding balance
     */
    public BigDecimal outstanding(BusSubscription sub) {
        return sub.getTotalDue().subtract(verifiedTotal(sub)).max(BigDecimal.ZERO);
    }

    /**
     * Verified money above the total due. It stays unallocated until an authorized action decides
     * what to do with it.
     *
     * @param sub the subscription
     * @return the excess, zero when there is none
     */
    public BigDecimal excess(BusSubscription sub) {
        return verifiedTotal(sub).subtract(sub.getTotalDue()).max(BigDecimal.ZERO);
    }

    /**
     * Financial position of the subscription, from its verified transactions only.
     *
     * @param sub the subscription
     * @return PAID, PARTIAL, PENDING or FAILED
     */
    public PaymentStatus paymentStatus(BusSubscription sub) {
        BigDecimal verified = verifiedTotal(sub);
        if (verified.compareTo(sub.getTotalDue()) >= 0) {
            return PaymentStatus.PAID;
        }
        if (verified.signum() > 0) {
            return PaymentStatus.PARTIAL;
        }
        boolean waiting = pendingTotal(sub).signum() > 0;
        boolean allRefused = !payments.findBySubscription(sub.getId()).isEmpty();
        return (!waiting && allRefused) ? PaymentStatus.FAILED : PaymentStatus.PENDING;
    }

    /**
     * Access status today.
     *
     * @param sub the subscription
     * @return the access status according to the clock
     */
    public AccessStatus accessStatus(BusSubscription sub) {
        return accessStatus(sub, LocalDate.now(clock));
    }

    /**
     * Access status on a given day.
     *
     * @param sub   the subscription
     * @param today the day to evaluate
     * @return the access status that day
     */
    public AccessStatus accessStatus(BusSubscription sub, LocalDate today) {
        if (sub.isSuspended()) {
            return AccessStatus.SUSPENDED;
        }
        if (!sub.isActivated()) {
            return AccessStatus.NOT_ACTIVE;
        }
        if (today.isBefore(sub.getActivationDate())) {
            return AccessStatus.SCHEDULED;
        }
        return today.isBefore(sub.getExpirationDate()) ? AccessStatus.ACTIVE : AccessStatus.EXPIRED;
    }

    /**
     * The day the subscription became fully covered by verified money: the verification date of the
     * transaction that brought the verified total up to the amount due.
     *
     * @param sub the subscription
     * @return that day, or empty when the subscription is not fully paid
     */
    public Optional<LocalDate> completionDate(BusSubscription sub) {
        List<PaymentTransaction> verified = payments.findBySubscription(sub.getId()).stream()
                .filter(t -> t.getStatus() == TransactionStatus.VERIFIED)
                .sorted(Comparator.comparing(PaymentTransaction::getVerificationDate)
                        .thenComparing(PaymentTransaction::getPaymentDate)
                        .thenComparing(PaymentTransaction::getId))
                .toList();
        BigDecimal running = BigDecimal.ZERO;
        for (PaymentTransaction t : verified) {
            running = running.add(t.getAmount());
            if (running.compareTo(sub.getTotalDue()) >= 0) {
                return Optional.of(t.getVerificationDate());
            }
        }
        return Optional.empty();
    }

    /**
     * Calendar-month arithmetic from the anchor of a chain.
     *
     * @param anchor       first day of the chain
     * @param offsetMonths months between the anchor and the subscription's start
     * @param months       months bought
     * @return the expiration date (first day without access)
     */
    public static LocalDate expirationOf(LocalDate anchor, int offsetMonths, int months) {
        return anchor.plusMonths(offsetMonths + months);
    }

    /**
     * Works out the validity period an activation would give, without saving anything.
     *
     * @param subscriptionId the subscription to activate
     * @param requestedDate  an explicit activation date, or null for the default
     * @return the plan the officer can review
     * @throws IllegalStateException    if the subscription is suspended, already activated or not fully paid
     * @throws IllegalArgumentException if the requested date is before the payment was fully verified or before
     *                                  the first day the bus runs
     */
    public ActivationPlan planActivation(String subscriptionId, LocalDate requestedDate) {
        BusSubscription sub = getRequired(subscriptionId);
        if (sub.isSuspended()) {
            throw new IllegalStateException(sub.getId() + " is suspended and cannot be activated.");
        }
        if (sub.isActivated()) {
            throw new IllegalStateException(sub.getId() + " is already activated.");
        }
        if (paymentStatus(sub) != PaymentStatus.PAID) {
            throw new IllegalStateException(sub.getId() + " is not fully paid by verified payments (status "
                    + paymentStatus(sub) + "). Access cannot start.");
        }
        LocalDate completion = completionDate(sub).orElseThrow();
        LocalDate serviceStart = config.getServiceStartDate();
        if (requestedDate != null && serviceStart != null && requestedDate.isBefore(serviceStart)) {
            throw new IllegalArgumentException("The bus service only starts on " + serviceStart
                    + ". Choose that day or a later one.");
        }
        if (requestedDate != null && requestedDate.isBefore(completion)) {
            throw new IllegalArgumentException("Activation cannot be dated before the payment was verified ("
                    + completion + ").");
        }
        LocalDate wanted;
        if (requestedDate != null) {
            wanted = requestedDate;
        } else if (sub.getRequestedStart() != null && sub.getRequestedStart().isAfter(completion)) {
            wanted = sub.getRequestedStart();
        } else {
            wanted = completion;
        }
        // A student verified before the bus runs starts on the first bus day, so no paid day is wasted.
        final LocalDate proposed = (serviceStart != null && wanted.isBefore(serviceStart)) ? serviceStart : wanted;

        Optional<BusSubscription> previous = subscriptions.findByMatricule(sub.getMatricule()).stream()
                .filter(o -> !o.getId().equals(sub.getId()))
                .filter(o -> o.isActivated() && !o.isSuspended())
                .filter(o -> !o.getExpirationDate().isBefore(proposed))
                .max(Comparator.comparing(BusSubscription::getExpirationDate));

        if (previous.isPresent()) {
            BusSubscription p = previous.get();
            int offset = p.getStartOffsetMonths() + p.getMonths();
            LocalDate anchor = p.getAnchorDate();
            return new ActivationPlan(anchor.plusMonths(offset), expirationOf(anchor, offset, sub.getMonths()),
                    anchor, offset, true, p.getId());
        }
        return new ActivationPlan(proposed, expirationOf(proposed, 0, sub.getMonths()), proposed, 0, false, "");
    }

    /**
     * Records an authorized activation.
     *
     * @param subscriptionId the subscription to activate
     * @param requestedDate  an explicit activation date, or null for the default
     * @param officer        the authorized officer
     * @return the activated subscription
     * @throws IllegalStateException    if the subscription is not fully paid, suspended or already active
     * @throws IllegalArgumentException if the date or officer is invalid
     */
    public BusSubscription activate(String subscriptionId, LocalDate requestedDate, String officer) {
        String who = Validators.requireText(officer, "The officer name");
        ActivationPlan plan = planActivation(subscriptionId, requestedDate);
        BusSubscription sub = getRequired(subscriptionId);
        sub.activate(plan, who, LocalDate.now(clock));
        subscriptions.update(sub);
        audit.record(who, "SUBSCRIPTION_ACTIVATED", sub.getId(),
                "valid from " + plan.start() + " until " + plan.expiration() + " (excluded)"
                        + (plan.continuesPrevious() ? ", continues " + plan.previousId() : ""));
        return sub;
    }

    /**
     * Blocks access on an authorized decision.
     *
     * @param subscriptionId the subscription
     * @param officer        who decides
     * @param reason         why
     * @throws IllegalArgumentException if the subscription is unknown or the inputs are blank
     */
    public void suspend(String subscriptionId, String officer, String reason) {
        String who = Validators.requireText(officer, "The officer name");
        String why = Validators.requireText(reason, "The reason");
        BusSubscription sub = getRequired(subscriptionId);
        sub.suspend(Validators.cleanNote(why));
        subscriptions.update(sub);
        audit.record(who, "SUBSCRIPTION_SUSPENDED", sub.getId(), why);
    }

    /**
     * Lifts a suspension, allowed only when the subscription is fully paid again.
     *
     * @param subscriptionId the subscription
     * @param officer        who decides
     * @throws IllegalStateException if it is not suspended or not fully paid
     */
    public void reinstate(String subscriptionId, String officer) {
        String who = Validators.requireText(officer, "The officer name");
        BusSubscription sub = getRequired(subscriptionId);
        if (!sub.isSuspended()) {
            throw new IllegalStateException(sub.getId() + " is not suspended.");
        }
        if (paymentStatus(sub) != PaymentStatus.PAID) {
            throw new IllegalStateException(sub.getId() + " is not fully paid, so it cannot be reinstated.");
        }
        sub.reinstate("Reinstated by " + who + " on " + LocalDate.now(clock));
        subscriptions.update(sub);
        audit.record(who, "SUBSCRIPTION_REINSTATED", sub.getId(), "");
    }

    /**
     * Called by the payment service after a verified payment is reversed. An activated subscription
     * that is no longer fully paid is suspended so access does not rest on money that was cancelled.
     *
     * @param subscriptionId the subscription that received the reversed payment
     * @param transactionId  the reversed transaction
     * @param officer        the officer who reversed it
     */
    public void handlePaymentReversed(String subscriptionId, String transactionId, String officer) {
        BusSubscription sub = getRequired(subscriptionId);
        if (sub.isActivated() && !sub.isSuspended() && paymentStatus(sub) != PaymentStatus.PAID) {
            suspend(subscriptionId, officer, "Payment " + transactionId + " was reversed; subscription no longer fully paid.");
        }
    }

    /**
     * Subscriptions that are not fully paid yet: nothing verified (pending) or part of the amount verified.
     *
     * @return the pending and partially paid subscriptions
     */
    public List<BusSubscription> pendingOrPartial() {
        return subscriptions.findAll().stream()
                .filter(s -> {
                    PaymentStatus st = paymentStatus(s);
                    return st == PaymentStatus.PENDING || st == PaymentStatus.PARTIAL;
                })
                .toList();
    }

    /**
     * Activated subscriptions whose validity overlaps a period. This is a <em>service</em> view based
     * on coverage dates; it says nothing about when the money was received.
     *
     * @param period the period to look at
     * @return the subscriptions giving access during at least one day of the period
     */
    public List<BusSubscription> coveringPeriod(FinancialPeriod period) {
        return subscriptions.findAll().stream()
                .filter(BusSubscription::isActivated)
                .filter(s -> period.overlaps(s.getActivationDate(), s.getExpirationDate()))
                .toList();
    }
}
