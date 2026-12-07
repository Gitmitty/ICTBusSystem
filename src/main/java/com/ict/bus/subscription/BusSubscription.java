package com.ict.bus.subscription;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A student's right to use the bus for a number of months, with its price.
 *
 * <p>A subscription is not a payment. Money arrives as separate
 * {@link com.ict.bus.payment.PaymentTransaction}s that point to the subscription by id, and the
 * subscription's financial position is calculated from them. What this class stores is the
 * <em>request</em> (months and the monthly rate applied on the day it was created) and, once an
 * authorized officer activates it, the validity period.
 *
 * <p>Validity is calculated from an <em>anchor date</em>: the start of a chain of back-to-back
 * subscriptions. Adding months to the anchor instead of to the previous expiration keeps
 * month-end dates correct. Starting on 31 January, one month ends on 28 February but two months
 * end on 31 March, not 28 March.
 */
public final class BusSubscription {

    private final String id;
    private final String matricule;
    private final int months;
    private final BigDecimal monthlyRate;
    private final BigDecimal totalDue;
    private final LocalDate createdOn;
    private final String createdBy;
    private final LocalDate requestedStart;

    private LocalDate activationDate;
    private LocalDate expirationDate;
    private LocalDate anchorDate;
    private int startOffsetMonths;
    private String activatedBy;
    private LocalDate activationRecordedOn;
    private boolean suspended;
    private String note;

    /**
     * Full constructor, used when a subscription is created or loaded from storage.
     * Callers outside this package use {@link SubscriptionService}.
     *
     * @param id                   identifier such as SUB-0001
     * @param matricule            the student
     * @param months               number of months purchased
     * @param monthlyRate          rate applied per month, copied from the configuration at creation
     * @param totalDue             months multiplied by the rate
     * @param createdOn            day the request was recorded
     * @param createdBy            operator who recorded it
     * @param requestedStart       start date asked for by the student, or null
     * @param activationDate       first valid day, or null while not activated
     * @param expirationDate       first day without access, or null while not activated
     * @param anchorDate           start of the renewal chain, or null while not activated
     * @param startOffsetMonths    months between the anchor and this subscription's start
     * @param activatedBy          officer who authorized the activation, or empty
     * @param activationRecordedOn day the activation was recorded, or null
     * @param suspended            true when access is blocked
     * @param note                 free comment
     */
    BusSubscription(String id, String matricule, int months, BigDecimal monthlyRate, BigDecimal totalDue,
                    LocalDate createdOn, String createdBy, LocalDate requestedStart, LocalDate activationDate,
                    LocalDate expirationDate, LocalDate anchorDate, int startOffsetMonths, String activatedBy,
                    LocalDate activationRecordedOn, boolean suspended, String note) {
        this.id = id;
        this.matricule = matricule;
        this.months = months;
        this.monthlyRate = monthlyRate;
        this.totalDue = totalDue;
        this.createdOn = createdOn;
        this.createdBy = createdBy;
        this.requestedStart = requestedStart;
        this.activationDate = activationDate;
        this.expirationDate = expirationDate;
        this.anchorDate = anchorDate;
        this.startOffsetMonths = startOffsetMonths;
        this.activatedBy = activatedBy == null ? "" : activatedBy;
        this.activationRecordedOn = activationRecordedOn;
        this.suspended = suspended;
        this.note = note == null ? "" : note;
    }

    void activate(ActivationPlan plan, String officer, LocalDate recordedOn) {
        this.activationDate = plan.start();
        this.expirationDate = plan.expiration();
        this.anchorDate = plan.anchor();
        this.startOffsetMonths = plan.startOffsetMonths();
        this.activatedBy = officer;
        this.activationRecordedOn = recordedOn;
    }

    void suspend(String reason) {
        this.suspended = true;
        this.note = reason;
    }

    void reinstate(String reason) {
        this.suspended = false;
        this.note = reason;
    }

    public String getId() {
        return id;
    }

    public String getMatricule() {
        return matricule;
    }

    public int getMonths() {
        return months;
    }

    public BigDecimal getMonthlyRate() {
        return monthlyRate;
    }

    public BigDecimal getTotalDue() {
        return totalDue;
    }

    public LocalDate getCreatedOn() {
        return createdOn;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public LocalDate getRequestedStart() {
        return requestedStart;
    }

    public LocalDate getActivationDate() {
        return activationDate;
    }

    public LocalDate getExpirationDate() {
        return expirationDate;
    }

    public LocalDate getAnchorDate() {
        return anchorDate;
    }

    public int getStartOffsetMonths() {
        return startOffsetMonths;
    }

    public String getActivatedBy() {
        return activatedBy;
    }

    public LocalDate getActivationRecordedOn() {
        return activationRecordedOn;
    }

    public boolean isSuspended() {
        return suspended;
    }

    public String getNote() {
        return note;
    }

    /**
     * Tells whether an authorized activation has been recorded.
     *
     * @return true once validity dates exist
     */
    public boolean isActivated() {
        return activationDate != null;
    }
}
