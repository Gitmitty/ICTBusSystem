package com.ict.bus.shared;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Append-only trail of every financial action.
 *
 * <p>Transactions are never deleted. When a status changes, the new state is saved in the
 * payment file and a line is added here, so an auditor can see who did what and when.
 */
public final class AuditLog {

    private static final List<String> HEADER = List.of("timestamp", "operator", "action", "entityId", "detail");

    private final Path file;
    private final Clock clock;

    /**
     * Creates a log writing to a file.
     *
     * @param file  the audit CSV file (created on first use)
     * @param clock the clock used for timestamps
     */
    public AuditLog(Path file, Clock clock) {
        this.file = file;
        this.clock = clock;
    }

    /**
     * Adds one line to the log.
     *
     * @param operator the person who performed the action
     * @param action   a short action code such as PAYMENT_VERIFIED
     * @param entityId the payment or subscription identifier
     * @param detail   extra information, for example a rejection reason
     * @throws UncheckedIOException if the file cannot be written
     */
    public synchronized void record(String operator, String action, String entityId, String detail) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            if (!Files.exists(file)) {
                Files.writeString(file, CsvUtil.toLine(HEADER) + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE);
            }
            String line = CsvUtil.toLine(List.of(LocalDateTime.now(clock).withNano(0).toString(),
                    operator, action, entityId, detail == null ? "" : detail));
            Files.writeString(file, line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write the audit log " + file, e);
        }
    }
}
