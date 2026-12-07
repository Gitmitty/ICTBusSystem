package com.ict.bus.app;

import com.ict.bus.shared.Money;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Scanner;

/**
 * Reads and validates what the operator types. Every method keeps asking until the answer is valid,
 * so a typing mistake never crashes the program. Typing {@code cancel} abandons the current action.
 */
final class Prompt {

    /** Thrown when the operator types "cancel" to abandon the current action. */
    @SuppressWarnings("serial")
    static final class CancelledException extends RuntimeException {
        CancelledException() {
            super("Cancelled.");
        }
    }

    /** Thrown when the input stream ends, for example when input is piped from a file. */
    @SuppressWarnings("serial")
    static final class InputClosedException extends RuntimeException {
        InputClosedException() {
            super("Input closed.");
        }
    }

    /** Strict on purpose: with the default lenient style, 31/02/2026 would silently become 28/02/2026. */
    static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE;

    private final Scanner in;
    private final PrintStream out;

    Prompt(Scanner in, PrintStream out) {
        this.in = in;
        this.out = out;
    }

    /** Reads one trimmed line; "cancel" abandons the action. */
    String line(String label) {
        out.print(label + ": ");
        out.flush();
        if (!in.hasNextLine()) {
            throw new InputClosedException();
        }
        String text = in.nextLine().trim();
        if (text.equalsIgnoreCase("cancel")) {
            throw new CancelledException();
        }
        return text;
    }

    /** Reads a non-empty line. */
    String required(String label) {
        while (true) {
            String text = line(label);
            if (!text.isEmpty()) {
                return text;
            }
            out.println("  This field is required (or type 'cancel').");
        }
    }

    /** Reads an integer between min and max, inclusive. */
    int integer(String label, int min, int max) {
        while (true) {
            String text = line(label);
            try {
                int value = Integer.parseInt(text);
                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // fall through to the message below
            }
            out.println("  Enter a number between " + min + " and " + max + ".");
        }
    }

    /** Reads a positive whole XAF amount. */
    BigDecimal amount(String label) {
        while (true) {
            try {
                return Money.parse(line(label));
            } catch (IllegalArgumentException e) {
                out.println("  " + e.getMessage());
            }
        }
    }

    /** Reads a date as dd/MM/yyyy or yyyy-MM-dd; an empty answer returns {@code defaultValue} when it is not null. */
    LocalDate date(String label, LocalDate defaultValue) {
        String shown = defaultValue == null ? label : label + " [Enter = " + defaultValue.format(DISPLAY) + "]";
        while (true) {
            String text = line(shown + " (dd/MM/yyyy)");
            if (text.isEmpty() && defaultValue != null) {
                return defaultValue;
            }
            LocalDate parsed = parseDate(text);
            if (parsed != null) {
                return parsed;
            }
            out.println("  Invalid date. Example: 02/11/2026.");
        }
    }

    /** Reads an optional date; an empty answer returns null. */
    LocalDate optionalDate(String label) {
        while (true) {
            String text = line(label + " (dd/MM/yyyy, Enter to skip)");
            if (text.isEmpty()) {
                return null;
            }
            LocalDate parsed = parseDate(text);
            if (parsed != null) {
                return parsed;
            }
            out.println("  Invalid date. Example: 02/11/2026.");
        }
    }

    /** Asks a yes/no question. */
    boolean confirm(String label) {
        while (true) {
            String text = line(label + " (y/n)").toLowerCase();
            if (text.equals("y") || text.equals("yes")) {
                return true;
            }
            if (text.equals("n") || text.equals("no")) {
                return false;
            }
            out.println("  Please answer y or n.");
        }
    }

    static LocalDate parseDate(String text) {
        for (DateTimeFormatter f : new DateTimeFormatter[]{DISPLAY, ISO}) {
            try {
                return LocalDate.parse(text, f);
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        return null;
    }
}
