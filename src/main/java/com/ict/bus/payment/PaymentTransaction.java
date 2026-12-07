package com.ict.bus.payment;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One incoming payment as shown by a receipt: money that left a student's hands and reached
 * (or is claimed to have reached) the university bus-fee account.
 *
 * <p>The amount, bank date and reference never change after the transaction is recorded. Only the
 * verification fields move, through the three transition methods, and only in the allowed order:
 * {@code PENDING_VERIFICATION -> VERIFIED | REJECTED}, then {@code VERIFIED -> REVERSED}.
 */
public final class PaymentTransaction {

    private final String id;
    private final String matricule;
    private final String subscriptionId;
    private final BigDecimal amount;
    private final String currency;
    private final LocalDate paymentDate;
    private final PaymentMethod method;
    private final String reference;
    private String receiptPath;
    private final LocalDate recordedOn;
    private final String recordedBy;

    private TransactionStatus status;
    private LocalDate verificationDate;
    private String verifiedBy;
    private String note;

    /**
     * Full constructor, used when a transaction is created or loaded from storage.
     * Callers outside the payment package go through {@link PaymentService}.
     *
     * @param id               internal identifier such as PAY-0001
     * @param matricule        the paying student
     * @param subscriptionId   the subscription this money is meant for
     * @param amount           amount received according to the receipt
     * @param currency         currency code, XAF
     * @param paymentDate      the date shown by the bank, not the date it was typed in
     * @param method           transfer, cash deposit or other
     * @param reference        unique bank transaction reference
     * @param receiptPath      path of the receipt file relative to the data folder, or empty
     * @param recordedOn       the day the operator entered the transaction
     * @param recordedBy       the operator who entered it
     * @param status           current verification status
     * @param verificationDate day of verification, or null
     * @param verifiedBy       officer who verified, or empty
     * @param note             free comment, for example the reason for a rejection
     */
    PaymentTransaction(String id, String matricule, String subscriptionId, BigDecimal amount, String currency,
                       LocalDate paymentDate, PaymentMethod method, String reference, String receiptPath,
                       LocalDate recordedOn, String recordedBy, TransactionStatus status,
                       LocalDate verificationDate, String verifiedBy, String note) {
        this.id = id;
        this.matricule = matricule;
        this.subscriptionId = subscriptionId;
        this.amount = amount;
        this.currency = currency;
        this.paymentDate = paymentDate;
        this.method = method;
        this.reference = reference;
        this.receiptPath = receiptPath;
        this.recordedOn = recordedOn;
        this.recordedBy = recordedBy;
        this.status = status;
        this.verificationDate = verificationDate;
        this.verifiedBy = verifiedBy == null ? "" : verifiedBy;
        this.note = note == null ? "" : note;
    }

    /**
     * Marks the transaction as checked against official bank information.
     *
     * @param officer the authorized officer
     * @param date    the day of verification, not before the bank payment date
     * @throws IllegalStateException    if the transaction is not waiting for verification
     * @throws IllegalArgumentException if the date is before the payment date
     */
    void markVerified(String officer, LocalDate date) {
        requireStatus(TransactionStatus.PENDING_VERIFICATION, "verified");
        if (date.isBefore(paymentDate)) {
            throw new IllegalArgumentException("The verification date cannot be before the bank payment date.");
        }
        this.status = TransactionStatus.VERIFIED;
        this.verificationDate = date;
        this.verifiedBy = officer;
    }

    /**
     * Refuses a transaction that could not be confirmed.
     *
     * @param officer the authorized officer
     * @param date    the day of the decision
     * @param reason  why the transaction was refused
     * @throws IllegalStateException if the transaction is not waiting for verification
     */
    void markRejected(String officer, LocalDate date, String reason) {
        requireStatus(TransactionStatus.PENDING_VERIFICATION, "rejected");
        this.status = TransactionStatus.REJECTED;
        this.note = "Rejected by " + officer + " on " + date + ": " + reason;
    }

    /**
     * Cancels an already verified transaction through an authorized correction.
     * The original verification date and officer are kept.
     *
     * @param officer the authorized officer
     * @param date    the day of the correction, not before the verification date
     * @param reason  why the correction is needed
     * @throws IllegalStateException    if the transaction is not verified
     * @throws IllegalArgumentException if the date is before the verification date
     */
    void markReversed(String officer, LocalDate date, String reason) {
        requireStatus(TransactionStatus.VERIFIED, "reversed");
        if (date.isBefore(verificationDate)) {
            throw new IllegalArgumentException("The reversal date cannot be before the verification date.");
        }
        this.status = TransactionStatus.REVERSED;
        this.note = "Reversed by " + officer + " on " + date + ": " + reason;
    }

    /**
     * Links the stored receipt copy to a transaction that was recorded without one.
     * A receipt that is already attached is never replaced.
     *
     * @param path the receipt path relative to the data folder
     * @throws IllegalStateException if a receipt is already attached
     */
    void attachReceipt(String path) {
        if (!receiptPath.isEmpty()) {
            throw new IllegalStateException("Transaction " + id + " already has a receipt.");
        }
        this.receiptPath = path;
    }

    private void requireStatus(TransactionStatus expected, String action) {
        if (status != expected) {
            throw new IllegalStateException("Transaction " + id + " is " + status
                    + " and cannot be " + action + ".");
        }
    }

    public String getId() {
        return id;
    }

    public String getMatricule() {
        return matricule;
    }

    public String getSubscriptionId() {
        return subscriptionId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public LocalDate getPaymentDate() {
        return paymentDate;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public String getReference() {
        return reference;
    }

    public String getReceiptPath() {
        return receiptPath;
    }

    public LocalDate getRecordedOn() {
        return recordedOn;
    }

    public String getRecordedBy() {
        return recordedBy;
    }

    public TransactionStatus getStatus() {
        return status;
    }

    public LocalDate getVerificationDate() {
        return verificationDate;
    }

    public String getVerifiedBy() {
        return verifiedBy;
    }

    public String getNote() {
        return note;
    }
}
