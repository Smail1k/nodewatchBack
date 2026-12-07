package ru.nodewatch.domain;

import java.io.StringWriter;
import java.util.Arrays;

public final class CsvChecks {
    private CsvChecks() { }
    public static void run() throws java.io.IOException {
        expect("", CsvEncoder.cell(null));
        expect("\"a,\"\"b\"\"\r\nc\"", CsvEncoder.cell("a,\"b\"\r\nc"));
        for (String value : new String[]{"=SUM(1)", " +test", "-cmd", "@cmd", "\tcmd", "\rcmd"}) {
            if (!CsvEncoder.cell(value).startsWith("\"'")) throw new AssertionError("Formula not escaped");
        }
        var writer = new StringWriter();
        for (int i = 0; i < 205; i++) CsvEncoder.row(writer, Arrays.asList("строка", null, "100"));
        if (writer.toString().lines().count() != 205) throw new AssertionError("CSV truncated");
        if (!writer.toString().endsWith("\r\n")) throw new AssertionError("Missing CRLF");
        System.out.println("CSV checks passed: null, quotes, delimiters, newlines, formula safety, 205 rows.");
    }
    private static void expect(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Unexpected CSV encoding");
    }
}
