package Model;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Template Method (T2.6): a data file of the game kept as a UTF-8 CSV file with one header line, one record per row
 * and the record's number in the first column. The game history and the question bank are kept this way
 * (SRS 3.6.1, DATA-01 to DATA-04).
 * <p>
 * The template methods {@link #read()}, {@link #append(Object)}, {@link #replaceAll(List)} and
 * {@link #replaceAllDroppingUnreadableRows(List)} are final: every file is read, protected and written by the same
 * steps. A file whose header isn't the expected one is never read into the game and never written over (DATA-03).
 * A broken row is skipped and reported with its line, and the rows around it are kept. A row is never dropped from
 * the file unless the caller asks for that by name. Ids are never reused. A file is written in full to a temporary
 * file first, the previous file is kept as {@code <name>.bak}, and only then is the new file moved into place, so a
 * failed save can't leave a half written file (NFR-04, SDP risk R7).
 * <p>
 * Each kind of file fills in its own steps: its header, how a row turns into a record and back, what makes a record
 * valid, how a new record gets its id, and the exception it reports problems with. Two hooks may be overridden:
 * {@link #fieldsMaySpanLines()} and {@link #conflict(Object, List)}.
 *
 * @param <R> the record kept in each row
 * @param <E> the exception this file reports problems with
 */
public abstract class CsvFileStore<R, E extends DataFileException> {

    /** Line ending written after every row, as in the course's history template. */
    static final String NEWLINE = "\r\n";

    private final Path path;
    private final String fileName;
    private final String recordName;

    /**
     * What reading the file gave: the good records, the lines of the rows that were skipped because they couldn't be
     * read (the header is line 1), and any error that stopped the file from being read at all.
     */
    public record Rows<R>(List<R> records, List<Integer> skippedLines, String error) {

        public Rows {
            records = List.copyOf(records);
            skippedLines = List.copyOf(skippedLines);
        }

        /** How many rows were skipped. */
        public int skippedRows() {
            return skippedLines.size();
        }

        public boolean ok() {
            return error == null;
        }
    }

    /** One pass over the file's text: the good records, the rows that couldn't be read, and any error. */
    private record Scan<R>(List<R> records, List<Csv.Row> skipped, String error) {

        Rows<R> rows() {
            return new Rows<>(records, skipped.stream().map(Csv.Row::line).toList(), error);
        }
    }

    /**
     * @param fileName   how messages name the file, like "history file"
     * @param recordName how messages name one record, like "game"
     */
    protected CsvFileStore(Path path, String fileName, String recordName) {
        this.path = path;
        this.fileName = fileName;
        this.recordName = recordName;
    }

    public Path getPath() {
        return path;
    }

    // ---- steps each kind of file fills in ----

    /** The fields the header must start with, in order. More fields after them are allowed (CON-06). */
    protected abstract List<String> header();

    /** Reads one row. Returns null if the fields don't make a valid record, so the row is skipped. */
    protected abstract R parse(List<String> fields);

    /** The fields of one row, in the header's order. */
    protected abstract List<String> toFields(R record);

    /** What's wrong with a record, or null if it can be written. */
    protected abstract String problemWith(R record);

    /** The same record with the given id. */
    protected abstract R withId(R record, int id);

    /** The exception this file reports a problem with. {@code cause} may be null. */
    protected abstract E failure(String message, Throwable cause);

    // ---- hooks ----

    /** Whether a quoted field may hold a line break, so one record can take more than one line. No by default. */
    protected boolean fieldsMaySpanLines() {
        return false;
    }

    /**
     * Why a record can't be kept next to the records kept before it, like a second record with the same id, or null
     * if it can. When reading, such a record is skipped; when replacing the file, it stops the change. No conflicts
     * by default.
     */
    protected String conflict(R record, List<R> keptSoFar) {
        return null;
    }

    // ---- template methods ----

    /** Reads every record in the file, in file order. A missing or empty file means no records yet. Never changes the file. */
    public final Rows<R> read() {
        String text;
        try {
            text = withoutBom(readText());
        } catch (IOException e) {
            return new Rows<>(List.of(), List.of(), "Couldn't read the " + fileName + " (" + e.getMessage() + ").");
        }
        return scan(text).rows();
    }

    /**
     * Adds a record at the end of the file and returns it as written. Its id becomes the highest id in the file plus
     * one, broken rows included, so an id is never reused. A missing or empty file is created with the header
     * (DATA-01). Everything already in the file is kept exactly as it was (DATA-02).
     */
    protected final R append(R draft) throws E {
        String text = textBeforeChange();
        List<Csv.Row> rows = withoutBom(text).isBlank() ? List.of() : Csv.rows(withoutBom(text), fieldsMaySpanLines());
        R record = withId(draft, highestId(rows) + 1);
        String problem = problemWith(record);
        if (problem != null) {
            throw failure("The " + recordName + " wasn't saved: " + problem + ".", null);
        }
        StringBuilder out = new StringBuilder();
        if (rows.isEmpty()) {
            out.append(Csv.join(header())).append(NEWLINE);
        } else {
            out.append(text);
            if (text.charAt(text.length() - 1) != '\n') {
                out.append(NEWLINE);
            }
        }
        out.append(Csv.join(toFields(record))).append(NEWLINE);
        write(out.toString());
        return record;
    }

    /**
     * Writes the file again with exactly these records, under the header. Every record is checked first, and records
     * that conflict (see {@link #conflict(Object, List)}) are refused. The file as it is now is read again first: if
     * any of its rows can't be read, the change is refused and those lines are named, because writing the file again
     * would lose them. If anything is wrong, the file isn't changed at all.
     */
    protected final void replaceAll(List<R> records) throws E {
        replace(records, false);
    }

    /**
     * Same as {@link #replaceAll(List)}, except that rows of the current file that can't be read are dropped on
     * purpose. They aren't thrown away: their text is first added to {@code <name>.dropped.txt} next to the file,
     * which is only ever added to. A file that can't be read safely at all is still refused.
     */
    protected final void replaceAllDroppingUnreadableRows(List<R> records) throws E {
        replace(records, true);
    }

    // ---- shared steps ----

    private void replace(List<R> records, boolean dropUnreadableRows) throws E {
        Scan<R> current = scan(withoutBom(textBeforeChange()));
        if (current.error() != null) {
            throw failure("The " + fileName + " wasn't changed. " + current.error(), null);
        }
        List<Csv.Row> unreadable = current.skipped();
        if (!unreadable.isEmpty() && !dropUnreadableRows) {
            String them = unreadable.size() == 1 ? "it" : "them";
            throw failure("The " + fileName + " wasn't changed: " + describe(unreadable) + " couldn't be read. Fix " + them
                    + " in the file, or drop " + them + " on purpose first.", null);
        }
        List<R> kept = new ArrayList<>();
        for (R record : records) {
            String problem = record == null ? "a " + recordName + " is missing" : problemWith(record);
            if (problem == null) {
                problem = conflict(record, kept);
            }
            if (problem != null) {
                throw failure("The " + fileName + " wasn't changed: " + problem + ".", null);
            }
            kept.add(record);
        }
        if (!unreadable.isEmpty()) {
            keepDroppedRows(unreadable);
        }
        StringBuilder out = new StringBuilder(Csv.join(header())).append(NEWLINE);
        for (R record : kept) {
            out.append(Csv.join(toFields(record))).append(NEWLINE);
        }
        write(out.toString());
    }

    /** Reads the records out of the file's text (without a byte order mark). */
    private Scan<R> scan(String text) {
        if (text.isBlank()) {
            return new Scan<>(List.of(), List.of(), null);
        }
        List<Csv.Row> rows = Csv.rows(text, fieldsMaySpanLines());
        if (!headerMatches(rows.get(0).fields())) {
            return new Scan<>(List.of(), List.of(), "The " + fileName + "'s first line isn't the expected header, so it wasn't read.");
        }
        List<R> records = new ArrayList<>();
        List<Csv.Row> skipped = new ArrayList<>();
        for (Csv.Row row : rows.subList(1, rows.size())) {
            if (row.text().isBlank()) {
                continue;
            }
            int hidden = hiddenRecordLine(row);
            if (hidden > 0) {
                return new Scan<>(List.of(), List.of(), "The " + fileName + " couldn't be read safely: the quoted text that"
                        + " starts on line " + row.line() + " runs on to line " + hidden + ", which looks like a " + recordName
                        + " of its own. Check the quotes on line " + row.line() + ".");
            }
            R record = row.fields() == null ? null : parse(row.fields());
            if (record != null && conflict(record, records) == null) {
                records.add(record);
            } else {
                skipped.add(row);
            }
        }
        return new Scan<>(records, skipped, null);
    }

    /**
     * A quoted field that runs over several lines is normal in a file whose fields may span lines. But if one of the
     * lines it runs over would be a valid record by itself, a quote was most likely left open by mistake, and the
     * file can't be read without guessing which rows were meant. Returns that line, or 0 if there's none.
     */
    private int hiddenRecordLine(Csv.Row row) {
        if (row.fields() == null || row.lineCount() < 2) {
            return 0;
        }
        String[] lines = row.text().split("\\r?\\n", -1);
        for (int i = 1; i < lines.length; i++) {
            List<Csv.Row> alone = Csv.rows(lines[i], true);
            if (alone.size() == 1 && alone.get(0).fields() != null && parse(alone.get(0).fields()) != null) {
                return row.line() + i;
            }
        }
        return 0;
    }

    /** Like "1 row (line 4)" or "2 rows (lines 4, 7)". */
    private static String describe(List<Csv.Row> rows) {
        String lines = String.join(", ", rows.stream().map(r -> String.valueOf(r.line())).toList());
        return rows.size() == 1 ? "1 row (line " + lines + ")" : rows.size() + " rows (lines " + lines + ")";
    }

    /** Adds the text of dropped rows to {@code <name>.dropped.txt}, so dropping a row never destroys it. */
    private void keepDroppedRows(List<Csv.Row> rows) throws E {
        Path kept = path.toAbsolutePath().resolveSibling(path.getFileName() + ".dropped.txt");
        StringBuilder text = new StringBuilder("# rows dropped from " + path.getFileName() + " on "
                + LocalDateTime.now().withNano(0) + " because they couldn't be read" + NEWLINE);
        for (Csv.Row row : rows) {
            text.append(row.text()).append(NEWLINE);
        }
        try {
            Files.writeString(kept, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException | SecurityException e) {
            throw failure("The " + fileName + " wasn't changed: the rows to drop couldn't be kept in " + kept.getFileName()
                    + " (" + e.getMessage() + ").", e);
        }
    }

    /** The current text of the file before a change, after checking that it is ours to change. */
    private String textBeforeChange() throws E {
        String text;
        try {
            text = readText();
        } catch (IOException e) {
            throw failure("Couldn't read the " + fileName + " before saving (" + e.getMessage() + ").", e);
        }
        String content = withoutBom(text);
        if (!content.isBlank() && !headerMatches(Csv.rows(content, fieldsMaySpanLines()).get(0).fields())) {
            throw failure("The " + fileName + "'s first line isn't the expected header, so the " + recordName
                    + " wasn't saved and the file wasn't changed.", null);
        }
        return text;
    }

    /** The first fields must be the header's, in order. Extra fields after them are allowed (CON-06). */
    private boolean headerMatches(List<String> fields) {
        List<String> expected = header();
        if (fields == null || fields.size() < expected.size()) {
            return false;
        }
        for (int i = 0; i < expected.size(); i++) {
            if (!fields.get(i).trim().equals(expected.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Highest number in the first column, broken rows included. 0 if there is none. In a file whose fields may span
     * lines, a row too broken to split into fields still counts with the number before its first comma, so a new
     * record never takes the id of a row that is waiting to be fixed.
     */
    private int highestId(List<Csv.Row> rows) {
        int max = 0;
        for (int i = 1; i < rows.size(); i++) {
            List<String> fields = rows.get(i).fields();
            if (fields == null && fieldsMaySpanLines()) {
                String text = rows.get(i).text();
                int comma = text.indexOf(',');
                fields = List.of(comma < 0 ? text : text.substring(0, comma));
            }
            if (fields == null || fields.isEmpty()) {
                continue;
            }
            try {
                max = Math.max(max, Integer.parseInt(fields.get(0).trim()));
            } catch (NumberFormatException ignored) {
                // not a record row
            }
        }
        return max;
    }

    /** The whole file as it is on disk. Empty if the file is missing. */
    private String readText() throws IOException {
        if (!Files.exists(path)) {
            return "";
        }
        return Files.readString(path, StandardCharsets.UTF_8);
    }

    private static String withoutBom(String text) {
        return text.startsWith("﻿") ? text.substring(1) : text;
    }

    private void write(String text) throws E {
        Path folder = path.toAbsolutePath().getParent();
        Path temp = null;
        try {
            Files.createDirectories(folder);
            temp = Files.createTempFile(folder, stem(), ".tmp");
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            if (Files.exists(path)) {
                Files.copy(path, folder.resolve(path.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | SecurityException e) {
            throw failure("Couldn't save the " + recordName + " to the " + fileName + " (" + e.getMessage() + ").", e);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // nothing left to clean up
                }
            }
        }
    }

    /** The file name without its extension, used for the temporary file. At least 3 letters, as Java asks. */
    private String stem() {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        return stem.length() >= 3 ? stem : stem + "___";
    }

    /** A file with this name next to the running jar, or in the working folder when running from the classes (NFR-09). */
    static Path besideTheJar(String name) {
        try {
            Path code = Path.of(CsvFileStore.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path folder = Files.isRegularFile(code) ? code.getParent() : Path.of("").toAbsolutePath();
            return folder.resolve(name);
        } catch (URISyntaxException | SecurityException | NullPointerException e) {
            return Path.of(name).toAbsolutePath();
        }
    }
}
