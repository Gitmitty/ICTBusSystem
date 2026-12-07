package com.ict.bus.accounting;

import com.ict.bus.shared.FinancialPeriod;

import java.math.BigDecimal;

/**
 * Totals for one period, with confirmed money kept apart from everything that is not revenue.
 *
 * @param period         the period reported on (bank payment dates)
 * @param confirmedTotal sum of VERIFIED transactions: the actual revenue
 * @param confirmedCount number of VERIFIED transactions
 * @param pendingTotal   sum of transactions still waiting for verification (not revenue)
 * @param pendingCount   number of pending transactions
 * @param rejectedTotal  sum of rejected transactions (not revenue)
 * @param rejectedCount  number of rejected transactions
 * @param reversedTotal  sum of reversed transactions (not revenue)
 * @param reversedCount  number of reversed transactions
 */
public record RevenueReport(FinancialPeriod period, BigDecimal confirmedTotal, int confirmedCount,
                            BigDecimal pendingTotal, int pendingCount, BigDecimal rejectedTotal, int rejectedCount,
                            BigDecimal reversedTotal, int reversedCount) {
}
