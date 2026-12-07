package ru.nodewatch.domain;

import java.io.IOException;
import java.io.Writer;
import java.util.List;

/** Формат CSV согласован отдельно; Spring не предоставляет CSV-кодек этого формата. */
public final class CsvEncoder {
    private CsvEncoder() { }

    public static String cell(String value) {
        if (value == null) return "";
        String first = value.stripLeading();
        if ((!first.isEmpty() && "=+-@".indexOf(first.charAt(0)) >= 0)
                || value.startsWith("\t") || value.startsWith("\r")) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    public static void row(Writer writer, List<String> cells) throws IOException {
        for (int i = 0; i < cells.size(); i++) {
            if (i != 0) writer.write(',');
            writer.write(cell(cells.get(i)));
        }
        writer.write("\r\n");
    }
}
