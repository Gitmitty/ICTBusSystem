package com.ict.bus.subscription;

import java.time.LocalDate;

/**
 * The validity period an activation would produce, calculated before anything is saved so the
 * officer can read it and confirm.
 *
 * @param start              first valid day (included)
 * @param expiration         first day without access (excluded)
 * @param anchor             start of the chain of back-to-back subscriptions this one belongs to
 * @param startOffsetMonths  months between the anchor and {@code start}
 * @param continuesPrevious  true when the period begins exactly where an earlier subscription ends
 * @param previousId         identifier of that earlier subscription, or empty
 */
public record ActivationPlan(LocalDate start, LocalDate expiration, LocalDate anchor, int startOffsetMonths,
                             boolean continuesPrevious, String previousId) {
}
