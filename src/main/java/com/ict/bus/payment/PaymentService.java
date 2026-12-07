package com.ict.bus.payment;

import com.ict.bus.shared.AuditLog;
import com.ict.bus.shared.Money;
import com.ict.bus.shared.Validators;
import com.ict.bus.subscription.BusSubscription;
import com.ict.bus.subscription.SubscriptionService;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Records incoming bank payments and moves them through verification.
 *
 * <p>Recording a payment only says "this receipt claims money arrived". It becomes revenue
 * only when an authorized officer verifies it against official bank information. Transactions are
 * never deleted: a wrong one is rejected (if still pending) or reversed (if already verified), and
 * every change is written to the audit log.
 */
public final class PaymentService {

    private final PaymentRepository payments;
    private final SubscriptionService subscriptions;
    private final ReceiptStore receipts;
    private final AuditLog audit;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param payments      where transactions are stored
     * @param subscriptions used to check that the target subscription exists and to react to reversals
     * @param receipts      where receipt copies are kept
     * @param audit         the audit trail
     * @param clock         the source of "today"
     */
    public PaymentService(PaymentRepository payments, SubscriptionService subscriptions, ReceiptStore receipts,
                          AuditLog audit, Clock clock) {
        this.payments = payments;
        this.subscriptions = subscriptions;
        this.receipts = receipts;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Records a transaction in {@link TransactionStatus#PENDING_VERIFICATION}.
     *
     * @param matricule      the paying student
     * @param subscriptionId the subscription the money is meant for (it must belong to the same student)
     * @param amount         amount in XAF, a positive whole number
     * @param paymentDate    the bank date shown on the receipt, not later than today
     * @param method         transfer, cash deposit or other
     * @param reference      the bank reference; each reference can be recorded only once
     * @param receiptPath    relative path of the stored receipt, or empty when none was provided
     * @param note           optional comment
     * @param operator       the operator who enters the transaction
     * @return the stored transaction
     * @throws IllegalArgumentException if an input is invalid or the reference already exists
     */
    public PaymentTransaction register(String matricule, String subscriptionId, BigDecimal amount,
                                       LocalDate paymentDate, PaymentMethod method, String reference,
                                       String receiptPath, String note, String operator) {
        String normalizedMatricule = Validators.normalizeMatricule(matricule);
        String who = Validators.requireText(operator, "The operator name");
        BigDecimal validAmount = Money.requirePositiveWhole(amount);
        String normalizedReference = Validators.normalizeReference(reference);
        String cleanReceipt = Validators.cleanRelativePath(receiptPath);
        if (method == null) {
            throw new IllegalArgumentException("The payment method is required.");
        }
        if (paymentDate == null) {
            throw new IllegalArgumentException("The payment date is required.");
        }
        if (paymentDate.isAfter(LocalDate.now(clock))) {
            throw new IllegalArgumentException("The payment date cannot be in the future.");
        }
        BusSubscription sub = subscriptions.getRequired(subscriptionId);
        if (!sub.getMatricule().equals(normalizedMatricule)) {
            throw new IllegalArgumentException("Subscription " + sub.getId() + " belongs to " + sub.getMatricule()
                    + ", not to " + normalizedMatricule + ".");
        }
        if (payments.findByReference(normalizedReference).isPresent()) {
            throw new IllegalArgumentException("Duplicate transaction reference: " + normalizedReference
                    + " is already recorded.");
        }
        PaymentTransaction tx = new PaymentTransaction(payments.nextId(), normalizedMatricule, sub.getId(),
                validAmount, Money.CURRENCY, paymentDate, method, normalizedReference, cleanReceipt,
                LocalDate.now(clock), who, TransactionStatus.PENDING_VERIFICATION, null, "",
                Validators.cleanNote(note));
        payments.add(tx);
        audit.record(who, "PAYMENT_RECORDED", tx.getId(), Money.format(validAmount) + ", ref " + normalizedReference
                + ", subscription " + sub.getId());
        return tx;
    }

    /**
     * Records a transaction and copies the receipt file into the data folder. The receipt file is checked
     * before anything is recorded, so a bad file never leaves a half-finished record.
     *
     * @param matricule      the paying student
     * @param subscriptionId the subscription the money is meant for
     * @param amount         amount in XAF
     * @param paymentDate    the bank date shown on the receipt
     * @param method         transfer, cash deposit or other
     * @param reference      the bank reference
     * @param receiptFile    the receipt photo or scan, or null when there is none
     * @param note           optional comment
     * @param operator       the operator who enters the transaction
     * @return the stored transaction, pending verification
     * @throws IllegalArgumentException if an input or the receipt file is invalid
     */
    public PaymentTransaction registerWithReceipt(String matricule, String subscriptionId, BigDecimal amount,
                                                  LocalDate paymentDate, PaymentMethod method, String reference,
                                                  Path receiptFile, String note, String operator) {
        if (receiptFile != null) {
            receipts.check(receiptFile);
        }
        PaymentTransaction tx = register(matricule, subscriptionId, amount, paymentDate, method, reference, "", note, operator);
        if (receiptFile != null) {
            tx.attachReceipt(receipts.importReceipt(receiptFile, tx.getId()));
            payments.update(tx);
            audit.record(operator, "RECEIPT_ATTACHED", tx.getId(), tx.getReceiptPath());
        }
        return tx;
    }

    /**
     * Finds earlier transactions that look like the one about to be entered: same student, same
     * amount and same bank date, but possibly a different reference. The console shows them as a warning.
     *
     * @param matricule the student
     * @param amount    the amount
     * @param date      the bank date
     * @return the similar transactions that were not rejected
     */
    public List<PaymentTransaction> possibleDuplicates(String matricule, BigDecimal amount, LocalDate date) {
        String m = Validators.normalizeMatricule(matricule);
        return payments.findByMatricule(m).stream()
                .filter(t -> t.getStatus() != TransactionStatus.REJECTED)
                .filter(t -> t.getAmount().compareTo(amount) == 0 && t.getPaymentDate().equals(date))
                .toList();
    }

    /**
     * Confirms a transaction after the officer has checked it against official bank information.
     *
     * @param paymentId        the transaction to verify
     * @param verificationDate the day of the check (not before the bank date, not in the future)
     * @param officer          the authorized officer
     * @return the verified transaction
     * @throws IllegalStateException    if the transaction is not pending
     * @throws IllegalArgumentException if the date or officer is invalid
     */
    public PaymentTransaction verify(String paymentId, LocalDate verificationDate, String officer) {
        String who = Validators.requireText(officer, "The officer name");
        PaymentTransaction tx = getRequired(paymentId);
        requireNotFuture(verificationDate);
        tx.markVerified(who, verificationDate);
        payments.update(tx);
        audit.record(who, "PAYMENT_VERIFIED", tx.getId(), Money.format(tx.getAmount()) + " on " + verificationDate);
        return tx;
    }

    /**
     * Refuses a pending transaction. It stays in the records but never counts as revenue.
     *
     * @param paymentId the transaction
     * @param date      the day of the decision
     * @param reason    why it is refused
     * @param officer   the authorized officer
     * @return the rejected transaction
     * @throws IllegalStateException    if the transaction is not pending
     * @throws IllegalArgumentException if the reason or officer is blank
     */
    public PaymentTransaction reject(String paymentId, LocalDate date, String reason, String officer) {
        String who = Validators.requireText(officer, "The officer name");
        String why = Validators.cleanNote(Validators.requireText(reason, "The reason"));
        PaymentTransaction tx = getRequired(paymentId);
        requireNotFuture(date);
        tx.markRejected(who, date, why);
        payments.update(tx);
        audit.record(who, "PAYMENT_REJECTED", tx.getId(), why);
        return tx;
    }

    /**
     * Cancels a transaction that was verified by mistake or later found invalid. The record stays,
     * and an activated subscription that is no longer fully paid is suspended.
     *
     * @param paymentId the transaction
     * @param date      the day of the correction
     * @param reason    why
     * @param officer   the authorized officer
     * @return the reversed transaction
     * @throws IllegalStateException    if the transaction is not verified
     * @throws IllegalArgumentException if the reason or officer is blank
     */
    public PaymentTransaction reverse(String paymentId, LocalDate date, String reason, String officer) {
        String who = Validators.requireText(officer, "The officer name");
        String why = Validators.cleanNote(Validators.requireText(reason, "The reason"));
        PaymentTransaction tx = getRequired(paymentId);
        requireNotFuture(date);
        tx.markReversed(who, date, why);
        payments.update(tx);
        audit.record(who, "PAYMENT_REVERSED", tx.getId(), why);
        subscriptions.handlePaymentReversed(tx.getSubscriptionId(), tx.getId(), who);
        return tx;
    }

    /**
     * Finds a transaction.
     *
     * @param paymentId the internal identifier such as PAY-0001
     * @return the transaction, or empty
     */
    public Optional<PaymentTransaction> findById(String paymentId) {
        return payments.findById(paymentId == null ? "" : paymentId.trim().toUpperCase());
    }

    /**
     * Transactions waiting for an officer's decision.
     *
     * @return the pending transactions in recording order
     */
    public List<PaymentTransaction> pendingVerification() {
        return payments.findAll().stream()
                .filter(t -> t.getStatus() == TransactionStatus.PENDING_VERIFICATION)
                .toList();
    }

    /**
     * Every transaction recorded, whatever its status.
     *
     * @return all transactions in recording order
     */
    public List<PaymentTransaction> all() {
        return payments.findAll();
    }

    /**
     * Every transaction of a student, whatever its status.
     *
     * @param matricule the student
     * @return the student's payment history
     */
    public List<PaymentTransaction> historyOf(String matricule) {
        return payments.findByMatricule(Validators.normalizeMatricule(matricule));
    }

    private PaymentTransaction getRequired(String paymentId) {
        return findById(paymentId).orElseThrow(() -> new IllegalArgumentException("Unknown payment: " + paymentId));
    }

    private void requireNotFuture(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("The date is required.");
        }
        if (date.isAfter(LocalDate.now(clock))) {
            throw new IllegalArgumentException("The date cannot be in the future.");
        }
    }
}
