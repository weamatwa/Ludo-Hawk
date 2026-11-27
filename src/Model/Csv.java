package Model;

import java.util.ArrayList;
import java.util.List;

/** Just enough CSV for the game's data files: commas between fields, quotes around fields that need them. */
public final class Csv {

    private Csv() {
    }

    /** One line from the given fields. A field with a comma, quote or line break is quoted (DATA-01). */
    public static String join(List<String> fields) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(quote(fields.get(i) == null ? "" : fields.get(i)));
        }
        return line.toString();
    }

    static String quote(String field) {
        if (field.contains(",") || field.contains("\"") || field.contains("\n") || field.contains("\r")) {
            return "\"" + field.replace("\"", "\"\"") + "\"";
        }
        return field;
    }

    /** One row of a file: its text as it is in the file, and its fields, or null fields if a quote is never closed. */
    public record Row(String text, List<String> fields) {
    }

    /**
     * Splits a whole file into rows. Rows end at a line break ("\n" or "\r\n"). If {@code quotedLineBreaks} is true,
     * a line break inside a quoted field belongs to that field, so one row can take more than one line. A quote that
     * is still open at the end of the file can't be trusted: then only its first line is taken as a broken row and
     * reading carries on with the next line, so a single bad row never hides the rows after it.
     */
    public static List<Row> rows(String text, boolean quotedLineBreaks) {
        List<Row> rows = new ArrayList<>();
        if (!quotedLineBreaks) {
            for (String line : text.split("\r?\n", -1)) {
                rows.add(new Row(line, split(line)));
            }
            return rows;
        }
        int start = 0;
        while (start <= text.length()) {
            int end = rowEnd(text, start);
            String rowText;
            int next;
            if (end >= 0) {
                rowText = text.substring(start, end);
                next = end < text.length() && text.charAt(end) == '\r' ? end + 2 : end + 1;
            } else {
                int lineBreak = text.indexOf('\n', start);
                int lineEnd = lineBreak < 0 ? text.length() : lineBreak;
                if (lineBreak >= 0 && lineEnd > start && text.charAt(lineEnd - 1) == '\r') {
                    lineEnd--;
                }
                rowText = text.substring(start, lineEnd);
                next = lineBreak < 0 ? text.length() + 1 : lineBreak + 1;
            }
            rows.add(new Row(rowText, split(rowText)));
            start = next;
        }
        return rows;
    }

    /**
     * Where the row starting at {@code start} ends: the index of its line break ("\r" of "\r\n", or "\n"), or the
     * end of the text. -1 if a quote opened in the row is never closed.
     */
    private static int rowEnd(String text, int start) {
        boolean quoted = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                quoted = !quoted;
            } else if (!quoted && c == '\n') {
                return i > start && text.charAt(i - 1) == '\r' ? i - 1 : i;
            }
        }
        return quoted ? -1 : text.length();
    }

    /** Splits one line into fields. Returns null if a quote is never closed. */
    public static List<String> split(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        if (quoted) {
            return null;
        }
        fields.add(field.toString());
        return fields;
    }
}
