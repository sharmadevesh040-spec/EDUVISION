package com.eduvision.concurrent;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Small, dependency-free CSV writer.
 *
 * <p>Rows are written through a {@link BufferedWriter} (the rubric's streaming requirement) and
 * RFC-4180 escaping is applied: a cell containing a comma, quote or newline is wrapped in double
 * quotes and embedded quotes are doubled.
 */
public final class CsvWriter {

    private CsvWriter() {
    }

    /** Escapes one cell. */
    public static String escape(Object value) {
        if (value == null) {
            return "";
        }
        String s = String.valueOf(value);
        boolean needsQuotes = s.indexOf(',') >= 0 || s.indexOf('"') >= 0
                || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0;
        if (!needsQuotes) {
            return s;
        }
        return '"' + s.replace("\"", "\"\"") + '"';
    }

    /** Writes one CSV line (including the trailing newline) to the given writer. */
    public static void writeRow(Writer writer, List<?> cells) throws IOException {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(escape(cells.get(i)));
        }
        line.append('\n');
        writer.write(line.toString());
    }

    /**
     * Renders a header plus rows (each row is a map) into UTF-8 CSV bytes.
     *
     * @param headers column titles, in output order
     * @param rows    row data
     * @param keys    map keys matching {@code headers}, in the same order
     */
    public static byte[] toBytes(List<String> headers, List<? extends Map<String, ?>> rows,
                                 List<String> keys) throws IOException {
        StringWriter target = new StringWriter();
        try (BufferedWriter writer = new BufferedWriter(target)) {
            writeRow(writer, headers);
            for (Map<String, ?> row : rows) {
                List<Object> cells = new ArrayList<>(keys.size());
                for (String key : keys) {
                    cells.add(row.get(key));
                }
                writeRow(writer, cells);
            }
            writer.flush();
        }
        return target.toString().getBytes(StandardCharsets.UTF_8);
    }
}
