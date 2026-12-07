package com.ict.bus.accounting;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Confirmed revenue of one calendar month, used for the breakdown inside semester and year reports.
 *
 * @param month     the month
 * @param confirmed confirmed revenue received during the month
 */
public record MonthlyRevenue(YearMonth month, BigDecimal confirmed) {
}
