package com.ict.bus.payment;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;

/**
 * Keeps copies of receipt files inside {@code data/receipts/}.
 *
 * <p>A receipt is a photo or scan that supports a transaction. Storing it never verifies it:
 * only an officer checking official bank information can do that.
 */
public final class ReceiptStore {

    private static final Set<String> EXTENSIONS = Set.of("jpg", "jpeg", "png", "pdf");

    private final Path dataDir;

    /**
     * Creates a store.
     *
     * @param dataDir the application's data folder
     */
    public ReceiptStore(Path dataDir) {
        this.dataDir = dataDir;
    }

    /**
     * Copies a receipt into the data folder under a name based on the payment id.
     *
     * @param source    the receipt file chosen by the operator
     * @param paymentId the payment the receipt belongs to
     * @return the relative path to store with the transaction, for example {@code receipts/receipt-PAY-0001.jpg}
     * @throws IllegalArgumentException if the file does not exist or is not a jpg, png or pdf
     * @throws UncheckedIOException     if the copy fails
     */
    public String importReceipt(Path source, String paymentId) {
        String extension = check(source);
        String relative = "receipts/receipt-" + paymentId + "." + extension;
        try {
            Path target = dataDir.resolve(relative);
            Files.createDirectories(target.getParent());
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot copy the receipt", e);
        }
        return relative;
    }

    /**
     * Checks that a receipt file exists and has an accepted type, without copying it.
     *
     * @param source the receipt file chosen by the operator
     * @return the lower-case file extension
     * @throws IllegalArgumentException if the file does not exist or is not a jpg, png or pdf
     */
    public String check(Path source) {
        if (!Files.isRegularFile(source)) {
            throw new IllegalArgumentException("Receipt file not found: " + source);
        }
        String name = source.getFileName().toString().toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        String extension = dot < 0 ? "" : name.substring(dot + 1);
        if (!EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Receipts must be jpg, png or pdf files.");
        }
        return extension;
    }

    /**
     * Resolves a stored relative path to a real file location.
     *
     * @param relativePath the path saved with the transaction
     * @return the file location inside the data folder
     */
    public Path resolve(String relativePath) {
        return dataDir.resolve(relativePath);
    }
}
