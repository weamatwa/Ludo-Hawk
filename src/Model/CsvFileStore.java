package Model;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Template Method (T2.6): a data file of the game kept as a UTF-8 CSV file with one header line, one record per row
 * and the record's number in the first column. The game history and the question bank are kept this way
 * (SRS 3.6.1, DATA-01 to DATA-04).
 * <p>
 * The template methods {@link #read()}, {@link #append(Object)} and {@link #replaceAll(List)} are final: every file
 * is read, protected and written by the same steps. A file whose header isn't the expected one is never read into
 * the game and never written over (DATA-03). A broken row is skipped, and the rows around it are kept. Ids are never
 * reused. A file is written in full to a temporary file first, the previous file is kept as {@code <name>.bak}, and
 * only then is the new file moved into place, so a failed save can't leave a half written file (NFR-04, SDP risk R7).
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

    /** What reading the file gave: the good records, how many broken rows were skipped, and any error. */
    public record Rows<R>(List<R> records, int skippedRows, String error) {

        public Rows {
            records = List.copyOf(records);
        }

        public boolean ok() {
            return error == null;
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
            return new Rows<>(List.of(), 0, "Couldn't read the " + fileName + " (" + e.getMessage() + ").");
        }
        if (text.isBlank()) {
            return new Rows<>(List.of(), 0, null);
        }
        List<Csv.Row> rows = Csv.rows(text, fieldsMaySpanLines());
        if (!headerMatches(rows.get(0).fields())) {
            return new Rows<>(List.of(), 0, "The " + fileName + "'s first line isn't the expected header, so it wasn't read.");
        }
        List<R> records = new ArrayList<>();
        int skipped = 0;
        for (Csv.Row row : rows.subList(1, rows.size())) {
            if (row.text().isBlank()) {
                continue;
            }
            R record = row.fields() == null ? null : parse(row.fields());
            if (record != null && conflict(record, records) == null) {
                records.add(record);
            } else {
                skipped++;
            }
        }
        return new Rows<>(records, skipped, null);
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
     * that conflict (see {@link #conflict(Object, List)}) are refused; if anything is wrong the file isn't changed.
     */
    protected final void replaceAll(List<R> records) throws E {
        textBeforeChange();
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
        StringBuilder out = new StringBuilder(Csv.join(header())).append(NEWLINE);
        for (R record : kept) {
            out.append(Csv.join(toFields(record))).append(NEWLINE);
        }
        write(out.toString());
    }

    // ---- shared steps ----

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

    /** Highest number in the first column, broken rows included. 0 if there is none. */
    private static int highestId(List<Csv.Row> rows) {
        int max = 0;
        for (int i = 1; i < rows.size(); i++) {
            List<String> fields = rows.get(i).fields();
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
