package com.ict.bus.shared;

import java.util.regex.Pattern;

/**
 * Input checks shared by the services, so that the same rules apply whether data
 * comes from the console, from a test or from a future graphical interface.
 */
public final class Validators {

    private static final Pattern MATRICULE = Pattern.compile("[A-Z0-9][A-Z0-9/-]{2,19}");
    private static final Pattern REFERENCE = Pattern.compile("[A-Z0-9][A-Z0-9./-]{3,39}");

    private Validators() {
    }

    /**
     * Cleans and checks a student matricule.
     *
     * @param raw the matricule as typed
     * @return the matricule in upper case without surrounding spaces
     * @throws IllegalArgumentException if it is empty or contains unexpected characters
     */
    public static String normalizeMatricule(String raw) {
        String value = requireText(raw, "The matricule").toUpperCase();
        if (!MATRICULE.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid matricule '" + value
                    + "': use 3 to 20 letters, digits, '/' or '-'.");
        }
        return value;
    }

    /**
     * Cleans and checks a bank transaction reference (transfer number or deposit slip number).
     *
     * @param raw the reference as typed
     * @return the reference in upper case
     * @throws IllegalArgumentException if it is empty or malformed
     */
    public static String normalizeReference(String raw) {
        String value = requireText(raw, "The transaction reference").toUpperCase();
        if (!REFERENCE.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid transaction reference '" + value
                    + "': use 4 to 40 letters, digits, '.', '/' or '-' without spaces.");
        }
        return value;
    }

    /**
     * Rejects null or blank text.
     *
     * @param value     the text to check
     * @param fieldName the name shown in the error message
     * @return the trimmed text
     * @throws IllegalArgumentException if the text is null or blank
     */
    public static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
        return value.trim();
    }

    /**
     * Turns free text into a single clean line that is safe to store in a CSV file.
     *
     * @param note the text typed by the operator, possibly null
     * @return an empty string for null, otherwise the text on one line
     */
    public static String cleanNote(String note) {
        if (note == null) {
            return "";
        }
        return note.replace('\r', ' ').replace('\n', ' ').trim();
    }

    /**
     * Checks a receipt location. Receipts are always stored relative to the data folder,
     * never with a path that points to somebody's personal folder.
     *
     * @param path the stored path, possibly null or empty
     * @return an empty string when there is no receipt, otherwise the path with '/' separators
     * @throws IllegalArgumentException if the path is absolute or tries to leave the data folder
     */
    public static String cleanRelativePath(String path) {
        if (path == null || path.isBlank()) {
            return "";
        }
        String value = path.trim().replace('\\', '/');
        if (value.startsWith("/") || value.matches("^[A-Za-z]:.*") || value.contains("..")) {
            throw new IllegalArgumentException("Receipt paths must be relative to the data folder.");
        }
        return value;
    }
}
