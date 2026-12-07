package com.ict.bus.payment;

/**
 * How the money reached the university's bus-fee account.
 *
 * <p>The sample receipt we examined is a cash deposit slip, so cash deposits are as common as
 * transfers and both are supported.
 */
public enum PaymentMethod {
    /** Transfer from another bank account. */
    BANK_TRANSFER("Bank transfer"),
    /** Cash paid at a bank counter on a deposit slip. */
    CASH_DEPOSIT("Cash deposit slip"),
    /** Any other documented channel; the note field should explain it. */
    OTHER("Other");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
