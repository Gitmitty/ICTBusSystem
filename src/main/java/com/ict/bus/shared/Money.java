package com.ict.bus.shared;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Small helper for amounts in XAF.
 *
 * <p>The CFA franc has no cents, so every amount handled by the application is a
 * whole number stored in a {@link BigDecimal}. Using {@code double} for money is
 * avoided on purpose because it cannot represent decimal values exactly.
 */
public final class Money {

    /** Currency code used everywhere in the application. */
    public static final String CURRENCY = "XAF";

    /** Zero, with scale 0 like every other amount. */
    public static final BigDecimal ZERO = BigDecimal.ZERO;

    private Money() {
    }

    /**
     * Converts text typed by an operator into an amount.
     * Spaces, commas and underscores are ignored so that "20 000" and "20,000" both work.
     *
     * @param text the typed amount
     * @return a strictly positive whole amount
     * @throws IllegalArgumentException if the text is empty, not a number, has decimals,
     *                                  or is not greater than zero
     */
    public static BigDecimal parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("The amount is required.");
        }
        String cleaned = text.replace(" ", "").replace(",", "").replace("_", "");
        BigDecimal value;
        try {
            value = new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + text.trim() + "' is not a valid amount.");
        }
        return requirePositiveWhole(value);
    }

    /**
     * Checks an amount that comes from code or from a file.
     *
     * @param amount the amount to check
     * @return the same amount with scale 0
     * @throws IllegalArgumentException if it is null, zero, negative or has a fractional part
     */
    public static BigDecimal requirePositiveWhole(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("The amount is required.");
        }
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("The amount must be greater than zero.");
        }
        try {
            return amount.setScale(0);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("XAF amounts must be whole numbers (no decimals).");
        }
    }

    /**
     * Formats an amount for display, for example {@code 20,000 XAF}.
     *
     * @param amount the amount to display
     * @return the formatted text
     */
    public static String format(BigDecimal amount) {
        DecimalFormat df = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.US));
        return df.format(amount) + " " + CURRENCY;
    }
}
