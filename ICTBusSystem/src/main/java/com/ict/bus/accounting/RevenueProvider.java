package com.ict.bus.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * The integration contract between Group 4 (revenue) and Group 5 (expenses and financial reports).
 *
 * <p>Group 5's reports call this single method to obtain confirmed income, without touching Group 4's
 * storage or payment classes. The implementation is {@link RevenueReportService}. A test implementation
 * can stand in while the real one is being integrated.
 *
 * <p><b>Rules every implementation must follow:</b>
 * <ul>
 *   <li>Only transactions with status VERIFIED are included. Pending, rejected and reversed ones are not.</li>
 *   <li>The date used is the bank payment date, not the verification date and not the service period.</li>
 *   <li>The start date is inclusive and the end date is exclusive. November 2026 is
 *       {@code 2026-11-01} to {@code 2026-12-01}.</li>
 *   <li>Amounts are XAF in {@link BigDecimal}, whole numbers.</li>
 * </ul>
 */
public interface RevenueProvider {

    /**
     * Total confirmed income received in a date range.
     *
     * @param startInclusive first day to include
     * @param endExclusive   first day to leave out
     * @return the sum of verified payments with a bank date in the range, zero if there are none
     * @throws NullPointerException     if a date is null
     * @throws IllegalArgumentException if {@code endExclusive} is not after {@code startInclusive}
     */
    BigDecimal confirmedRevenue(LocalDate startInclusive, LocalDate endExclusive);
}
