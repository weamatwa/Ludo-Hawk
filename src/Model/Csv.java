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

    /**
     * One row of a file: the line it starts on (the first line of the file is 1), its text as it is in the file,
     * and its fields, or null fields if the row is malformed.
     */
    public record Row(int line, String text, List<String> fields) {

        /** How many lines of the file the row takes: more than 1 when a quoted field holds line breaks. */
        public int lineCount() {
            return text.split("\r?\n", -1).length;
        }
    }

    /**
     * Splits a whole file into rows. Rows end at a line break ("\n" or "\r\n").
     * <p>
     * With {@code quotedLineBreaks} false, every line is one row, split by {@link #split(String)}. The history file
     * is read this way, exactly as in iteration 1.
     * <p>
     * With {@code quotedLineBreaks} true, the file is read by the strict rules of RFC 4180, so a quoted field may hold
     * commas, doubled quotes ("") and line breaks:
     * <ul>
     *   <li>a quote starts a quoted field only as the field's first character; anywhere else in an unquoted field it
     *       is an ordinary character, so {@code A 5" pipe} reads as it is written;</li>
     *   <li>a quoted field ends at a quote that is followed by a comma, a line break or the end of the file;</li>
     *   <li>anything else after a closing quote, or a quote that is never closed, makes the row malformed. Then only
     *       the first line of that row is a (broken) row and reading starts again on the next line, so a malformed
     *       row never takes the rows after it with it.</li>
     * </ul>
     */
    public static List<Row> rows(String text, boolean quotedLineBreaks) {
        List<Row> rows = new ArrayList<>();
        if (!quotedLineBreaks) {
            String[] lines = text.split("\r?\n", -1);
            for (int i = 0; i < lines.length; i++) {
                rows.add(new Row(i + 1, lines[i], split(lines[i])));
            }
            return rows;
        }
        int pos = 0;
        int line = 1;
        while (pos <= text.length()) {
            Record record = record(text, pos);
            if (record != null) {
                String rowText = text.substring(pos, record.end());
                rows.add(new Row(line, rowText, record.fields()));
                line += rowText.split("\r?\n", -1).length;
                pos = record.next();
            } else {
                int lineBreak = text.indexOf('\n', pos);
                int lineEnd = lineBreak < 0 ? text.length() : lineBreak;
                if (lineBreak >= 0 && lineEnd > pos && text.charAt(lineEnd - 1) == '\r') {
                    lineEnd--;
                }
                rows.add(new Row(line, text.substring(pos, lineEnd), null));
                line++;
                pos = lineBreak < 0 ? text.length() + 1 : lineBreak + 1;
            }
        }
        return rows;
    }

    /** A row read by the strict rules: its fields, where its text ends, and where the next row starts. */
    private record Record(List<String> fields, int end, int next) {
    }

    /** Reads the row that starts at {@code start} by the strict rules, or returns null if it is malformed. */
    private static Record record(String text, int start) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        int length = text.length();
        int i = start;
        while (true) {
            if (i < length && text.charAt(i) == '"') {
                i++;
                while (true) {
                    if (i >= length) {
                        return null;
                    }
                    char c = text.charAt(i);
                    if (c == '"') {
                        if (i + 1 < length && text.charAt(i + 1) == '"') {
                            field.append('"');
                            i += 2;
                            continue;
                        }
                        i++;
                        break;
                    }
                    field.append(c);
                    i++;
                }
                if (i < length && text.charAt(i) != ',' && text.charAt(i) != '\n'
                        && !(text.charAt(i) == '\r' && i + 1 < length && text.charAt(i + 1) == '\n')) {
                    return null;
                }
            } else {
                while (i < length) {
                    char c = text.charAt(i);
                    if (c == ',' || c == '\n' || (c == '\r' && i + 1 < length && text.charAt(i + 1) == '\n')) {
                        break;
                    }
                    field.append(c);
                    i++;
                }
            }
            fields.add(field.toString());
            field.setLength(0);
            if (i >= length) {
                return new Record(fields, length, length + 1);
            }
            char c = text.charAt(i);
            if (c == ',') {
                i++;
            } else if (c == '\n') {
                return new Record(fields, i, i + 1);
            } else {
                return new Record(fields, i, i + 2);
            }
        }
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
