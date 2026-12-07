package com.ict.bus.payment;

/**
 * Financial position of a whole subscription, calculated from its verified transactions.
 */
public enum PaymentStatus {
    /** Nothing verified yet; waiting for a payment or for its verification. */
    PENDING,
    /** Some money verified, but less than the total due. */
    PARTIAL,
    /** Verified money covers the total due. */
    PAID,
    /** Every transaction was rejected or reversed and nothing is waiting for verification. */
    FAILED
}
