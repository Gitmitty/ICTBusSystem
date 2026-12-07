package com.ict.bus.shared;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal CSV reader and writer used by the repositories.
 *
 * <p>Fields that contain a comma or a quote are wrapped in quotes, and quotes inside a
 * field are doubled, which is the usual CSV convention. Files are written to a temporary
 * file first and then moved into place, so a crash in the middle of a save cannot leave a
 * half-written financial file.
 */
public final class CsvUtil {

    private CsvUtil() {
    }

    /**
     * Builds one CSV line.
     *
     * @param fields the values of the row
     * @return the escaped line, without a line break
     */
    public static String toLine(List<String> fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escape(fields.get(i)));
        }
        return sb.toString();
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.contains(",") || value.contains("\"") || value.startsWith(" ") || value.endsWith(" ");
        if (!needsQuotes) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    /**
     * Splits one CSV line into its fields.
     *
     * @param line a line produced by {@link #toLine(List)}
     * @return the unescaped values
     */
    public static List<String> parseLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    /**
     * Reads every data row of a CSV file, skipping the header and blank lines.
     *
     * @param file the CSV file; a missing file is treated as empty
     * @return the rows, each one a list of fields
     * @throws UncheckedIOException if the file exists but cannot be read
     */
    public static List<List<String>> readRows(Path file) {
        if (!Files.exists(file)) {
            return new ArrayList<>();
        }
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            List<List<String>> rows = new ArrayList<>();
            for (int i = 1; i < lines.size(); i++) {
                if (!lines.get(i).isBlank()) {
                    rows.add(parseLine(lines.get(i)));
                }
            }
            return rows;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
    }

    /**
     * Writes a complete CSV file, replacing the previous version safely.
     *
     * @param file   the destination file
     * @param header the column names
     * @param rows   the data rows
     * @throws UncheckedIOException if the file cannot be written
     */
    public static void writeRows(Path file, List<String> header, List<List<String>> rows) {
        List<String> lines = new ArrayList<>();
        lines.add(toLine(header));
        for (List<String> row : rows) {
            lines.add(toLine(row));
        }
        try {
            Path parent = file.toAbsolutePath().getParent();
            Files.createDirectories(parent);
            Path temp = parent.resolve(file.getFileName() + ".tmp");
            Files.write(temp, lines, StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + file, e);
        }
    }
}
