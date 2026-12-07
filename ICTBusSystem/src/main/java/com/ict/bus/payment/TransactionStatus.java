package com.ict.bus.payment;

/**
 * Verification state of one incoming bank transaction. This is about a single payment and is
 * independent of {@link PaymentStatus}, which describes a whole subscription.
 */
public enum TransactionStatus {
    /** Recorded from a receipt but not yet checked against official bank information. */
    PENDING_VERIFICATION,
    /** Checked by an authorized officer. Only these count as revenue. */
    VERIFIED,
    /** Checked and refused; kept for audit, never counted. */
    REJECTED,
    /** Was verified, then cancelled by an authorized correction; kept for audit, never counted. */
    REVERSED
}
