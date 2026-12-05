package com.eduvision.concurrent;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvWriterTest {

    @Test
    void escapesCommasQuotesAndNewlines() {
        assertEquals("plain", CsvWriter.escape("plain"));
        assertEquals("\"a,b\"", CsvWriter.escape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", CsvWriter.escape("say \"hi\""));
        assertEquals("\"line1\nline2\"", CsvWriter.escape("line1\nline2"));
        assertEquals("", CsvWriter.escape(null));
    }

    @Test
    void rendersHeaderAndRowsAsUtf8Csv() throws IOException {
        byte[] bytes = CsvWriter.toBytes(
                List.of("Name", "Note"),
                List.of(Map.of("name", "Ravi, Sharma", "note", "said \"ok\"")),
                List.of("name", "note"));

        String csv = new String(bytes, StandardCharsets.UTF_8);
        String[] lines = csv.split("\n");
        assertEquals("Name,Note", lines[0]);
        assertTrue(lines[1].startsWith("\"Ravi, Sharma\","));
        assertTrue(lines[1].contains("\"\"ok\"\""));
    }
}
