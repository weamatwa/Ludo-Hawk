package Model;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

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

    /**
     * One line from the given fields with every field in quotes. A row that runs over several lines must be written
     * this way: the strict rules only let a row span lines when all its fields are quoted (see {@link #rows}).
     */
    public static String joinAllQuoted(List<String> fields) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                line.append(',');
            }
            String field = fields.get(i) == null ? "" : fields.get(i);
            line.append('"').append(field.replace("\"", "\"\"")).append('"');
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
     * One row of a file: the line it starts on (the first line of the file is 1), how many lines it takes, its text
     * as it is in the file, and its fields, or null fields if the row is malformed.
     */
    public record Row(int line, int lineCount, String text, List<String> fields) {
    }

    /** Same as {@link #rows(String, boolean, Predicate)}, accepting any well-formed row that spans lines. */
    public static List<Row> rows(String text, boolean strict) {
        return rows(text, strict, fields -> true);
    }

    /**
     * Splits a whole file into rows.
     * <p>
     * With {@code strict} false, every line is one row ("\n" or "\r\n" ends it), split by {@link #split(String)}.
     * The history file is read this way, exactly as in iteration 1.
     * <p>
     * With {@code strict} true, the file is read by the rules of RFC 4180, so a quoted field may hold commas, doubled
     * quotes ("") and line breaks:
     * <ul>
     *   <li>outside quotes, "\r\n", "\n" and a lone "\r" each end a row;</li>
     *   <li>a quote starts a quoted field only as the field's first character; anywhere else in an unquoted field it
     *       is an ordinary character, so {@code A 5" pipe} reads as it is written;</li>
     *   <li>a quoted field ends at a quote that is followed by a comma, a line break or the end of the file;</li>
     *   <li>anything else after a closing quote, or a quote that is never closed, makes the row malformed;</li>
     *   <li>a row may run over more than one line only if every one of its fields is quoted and
     *       {@code multiLineRowOk} accepts its fields, meaning they make a complete, valid record. Rows written with a
     *       line break inside a field are written with every field quoted ({@link #joinAllQuoted(List)}). A quote
     *       opened by mistake in a row written by hand leaves other fields of that row, or of the rows it would swallow,
     *       unquoted, so it can't make one row out of several.</li>
     * </ul>
     * When a row is malformed or not accepted, only its first line is taken as a (broken) row and reading starts again
     * on the next line, so a bad row never takes the rows after it with it.
     */
    public static List<Row> rows(String text, boolean strict, Predicate<List<String>> multiLineRowOk) {
        List<Row> rows = new ArrayList<>();
        if (!strict) {
            String[] lines = text.split("\r?\n", -1);
            for (int i = 0; i < lines.length; i++) {
                rows.add(new Row(i + 1, 1, lines[i], split(lines[i])));
            }
            return rows;
        }
        int pos = 0;
        int line = 1;
        while (pos <= text.length()) {
            Record record = record(text, pos);
            String rowText = record == null ? null : text.substring(pos, record.end());
            int lineCount = rowText == null ? 1 : lineBreaks(rowText) + 1;
            if (record != null && (lineCount == 1 || (record.allQuoted() && multiLineRowOk.test(record.fields())))) {
                rows.add(new Row(line, lineCount, rowText, record.fields()));
                line += lineCount;
                pos = record.next();
            } else {
                int lineEnd = pos;
                while (lineEnd < text.length() && text.charAt(lineEnd) != '\n' && text.charAt(lineEnd) != '\r') {
                    lineEnd++;
                }
                rows.add(new Row(line, 1, text.substring(pos, lineEnd), null));
                line++;
                pos = afterLineBreak(text, lineEnd);
            }
        }
        return rows;
    }

    /** The lines of a row's text, split at "\r\n", "\n" or a lone "\r", as the strict rules count them. */
    public static String[] lines(String rowText) {
        return rowText.split("\r\n|\r|\n", -1);
    }

    /** How many line breaks ("\r\n", "\n" or a lone "\r") the text holds. */
    private static int lineBreaks(String text) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n' || (c == '\r' && (i + 1 >= text.length() || text.charAt(i + 1) != '\n'))) {
                count++;
            }
        }
        return count;
    }

    /** Where the next row starts when a row ends at {@code i}: after its "\r\n", "\n" or "\r", or past the end. */
    private static int afterLineBreak(String text, int i) {
        if (i >= text.length()) {
            return text.length() + 1;
        }
        return text.charAt(i) == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n' ? i + 2 : i + 1;
    }

    /**
     * A row read by the strict rules: its fields, whether every field was quoted, where its text ends, and where the
     * next row starts.
     */
    private record Record(List<String> fields, boolean allQuoted, int end, int next) {
    }

    /** Reads the row that starts at {@code start} by the strict rules, or returns null if it is malformed. */
    private static Record record(String text, int start) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        int length = text.length();
        int i = start;
        boolean allQuoted = true;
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
                if (i < length && text.charAt(i) != ',' && text.charAt(i) != '\n' && text.charAt(i) != '\r') {
                    return null;
                }
            } else {
                allQuoted = false;
                while (i < length) {
                    char c = text.charAt(i);
                    if (c == ',' || c == '\n' || c == '\r') {
                        break;
                    }
                    field.append(c);
                    i++;
                }
            }
            fields.add(field.toString());
            field.setLength(0);
            if (i < length && text.charAt(i) == ',') {
                i++;
            } else {
                return new Record(fields, allQuoted, Math.min(i, length), afterLineBreak(text, i));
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
