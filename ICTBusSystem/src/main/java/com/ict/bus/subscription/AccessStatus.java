package com.ict.bus.subscription;

/**
 * Whether a student may use the bus on a given day. Access is a separate question from payment:
 * a fully paid subscription still has no access until an authorized activation is recorded.
 */
public enum AccessStatus {
    /** No activation has been recorded. */
    NOT_ACTIVE,
    /** Activation is recorded but its start date is still in the future. */
    SCHEDULED,
    /** Today is inside the validity period: start date included, expiration date excluded. */
    ACTIVE,
    /** The expiration date has been reached. */
    EXPIRED,
    /** Blocked by an authorized decision, for example after a reversed payment. */
    SUSPENDED
}
