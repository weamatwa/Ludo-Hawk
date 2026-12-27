package Model;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Template Method (T2.6): a data file of the game kept as a UTF-8 CSV file with one header line, one record per row
 * and the record's number in the first column. The game history and the question bank are kept this way
 * (SRS 3.6.1, DATA-01 to DATA-04).
 * <p>
 * The template methods {@link #read()}, {@link #append(Object)}, {@link #replaceAll(List)} and
 * {@link #replaceAllDroppingUnreadableRows(List)} are final: every file is read, protected and written by the same
 * steps. A file whose header isn't the expected one is never read into the game and never written over (DATA-03).
 * A broken row is skipped and reported with its line, and the rows around it are kept. A row is never dropped from
 * the file unless the caller asks for that by name. A new record gets the highest id now in the file plus one, broken
 * rows included, so it never takes an id that is in the file; an id freed by deleting a record may be given out again
 * later. A file is written in full to a temporary file first, the previous file is kept as {@code <name>.bak}, and only
 * then is the new file moved into place, so a failed save can't leave a half written file (NFR-04, SDP risk R7).
 * <p>
 * Each kind of file fills in its own steps: its header, how a row turns into a record and back, what makes a record
 * valid, how a new record gets its id, and the exception it reports problems with. Hooks with a default may be
 * overridden: {@link #fieldsMaySpanLines()}, {@link #allowsExtraColumns()}, {@link #allowsRewrite()},
 * {@link #encodingAdvice()} and {@link #conflict(Object, List)}. The defaults are the history file's rules.
 *
 * @param <R> the record kept in each row
 * @param <E> the exception this file reports problems with
 */
public abstract class CsvFileStore<R, E extends DataFileException> {

    /** Line ending written after every row, as in the course's history template. */
    static final String NEWLINE = "\r\n";

    private static final long WRITE_LOCK_WAIT = TimeUnit.SECONDS.toNanos(1);
    private static final Set<Path> WRITING = ConcurrentHashMap.newKeySet();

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

    /** The fields the header must start with, in order (see {@link #allowsExtraColumns()}). */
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

    /**
     * Whether the file is read by the strict CSV rules, where a quoted field may hold a line break and one record can
     * take more than one line (see {@link Csv#rows(String, boolean, java.util.function.Predicate)}). Such a file is also
     * read back in memory before every write, and only written if it reads back exactly as intended. No by default:
     * the history file keeps the iteration 1 line-by-line rules.
     */
    protected boolean fieldsMaySpanLines() {
        return false;
    }

    /**
     * Whether the header and the rows may have more fields than {@link #header()} names. Yes by default, because the
     * history template may get extra fields (CON-06). A file that says no takes exactly the header's fields.
     */
    protected boolean allowsExtraColumns() {
        return true;
    }

    /**
     * Whether the whole file may be written again by {@link #replaceAll(List)}. No by default: the history only ever
     * gets rows added at the end (DATA-02), so it can't be rewritten even by mistake.
     */
    protected boolean allowsRewrite() {
        return false;
    }

    /**
     * What to tell the user when the file isn't UTF-8 text, or null to report it like any other read error.
     * For example how to save the file as UTF-8 from Excel.
     */
    protected String encodingAdvice() {
        return null;
    }

    /**
     * Why a record can't be kept next to the records kept before it, like a second record with the same id, or null
     * if it can. When reading, such a record is skipped; when replacing the file, it stops the change. No conflicts
     * by default.
     */
    protected String conflict(R record, List<R> keptSoFar) {
        return null;
    }

    /**
     * Why the file may not be written again with these records in place of the records now in it, or null if it may.
     * Asked by {@link #replaceAll(List)} after the records were checked one by one, so a rule about the file as a whole
     * (like the question bank's minimum size) holds whoever calls it. No such rule by default.
     */
    protected String replaceRefusal(List<R> current, List<R> records) {
        return null;
    }

    // ---- template methods ----

    /** Reads every record in the file, in file order. A missing or empty file means no records yet. Never changes the file. */
    public final Rows<R> read() {
        String text;
        try {
            text = withoutBom(readText());
        } catch (CharacterCodingException e) {
            String message = encodingAdvice() == null
                    ? "Couldn't read the " + fileName + " (" + reason(e) + ")."
                    : "The " + fileName + " isn't saved as UTF-8 text, so it wasn't read. " + encodingAdvice();
            return new Rows<>(List.of(), List.of(), message);
        } catch (IOException e) {
            return new Rows<>(List.of(), List.of(), "Couldn't read the " + fileName + " (" + reason(e) + ").");
        }
        return scan(text).rows();
    }

    /**
     * Adds a record at the end of the file and returns it as written. Its id becomes the highest id now in the file
     * plus one, broken rows included. A missing or empty file is created with the header (DATA-01). Everything already
     * in the file is kept exactly as it was (DATA-02). In a strict file the new text is read back first, and the record
     * is only written if the file then reads as before plus exactly this record.
     */
    protected final R append(R draft) throws E {
        return withWriteLock(() -> appendLocked(draft), true);
    }

    /** The shared append steps, with the caller already holding the file's write lock. */
    final R appendLocked(R draft) throws E {
        String text = textBeforeChange(false);
        List<Csv.Row> rows = withoutBom(text).isBlank() ? List.of() : Csv.rows(withoutBom(text), fieldsMaySpanLines(), this::isRecord);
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
        out.append(row(record)).append(NEWLINE);
        if (fieldsMaySpanLines()) {
            Scan<R> before = scan(withoutBom(text));
            Scan<R> after = scan(withoutBom(out.toString()));
            List<R> expected = new ArrayList<>(before.records());
            expected.add(record);
            if (before.error() != null) {
                throw failure("The " + recordName + " wasn't saved, because the " + fileName + " can't be read safely. "
                        + before.error(), null);
            }
            if (after.error() != null || !after.records().equals(expected)) {
                throw failure("The " + recordName + " wasn't saved: " + readBackProblem(after) + " The file wasn't changed.", null);
            }
        }
        write(out.toString(), false);
        return record;
    }

    /**
     * Writes the file again with exactly these records, under the header. Every record is checked first, and records
     * that conflict (see {@link #conflict(Object, List)}) are refused. The file as it is now is read again first: if
     * any of its rows can't be read, the change is refused and those lines are named, because writing the file again
     * would lose them. If anything is wrong, the file isn't changed at all.
     */
    protected final void replaceAll(List<R> records) throws E {
        replaceWithLock(records, false);
    }

    /**
     * Same as {@link #replaceAll(List)}, except that rows of the current file that can't be read are dropped on
     * purpose. They aren't thrown away: their text is first added to {@code <name>.dropped.txt} next to the file,
     * which is only ever added to. A file that can't be read safely at all is still refused.
     */
    protected final void replaceAllDroppingUnreadableRows(List<R> records) throws E {
        replaceWithLock(records, true);
    }

    // ---- shared steps ----

    private void replaceWithLock(List<R> records, boolean dropUnreadableRows) throws E {
        withWriteLock(() -> {
            replaceLocked(records, dropUnreadableRows);
            return null;
        }, true);
    }

    /** Writes a replacement with the caller already holding the lock across the read and edit. */
    final void replaceLocked(List<R> records, boolean dropUnreadableRows) throws E {
        if (records == null) {
            throw new IllegalArgumentException("no " + recordName + "s to save");
        }
        if (!allowsRewrite()) {
            throw new UnsupportedOperationException("the " + fileName + " only gets rows added at the end, it is never rewritten");
        }
        Scan<R> current = scan(withoutBom(textBeforeChange(true)));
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
        String refused = replaceRefusal(current.records(), kept);
        if (refused != null) {
            throw failure("The " + fileName + " wasn't changed: " + refused + ".", null);
        }
        StringBuilder out = new StringBuilder(Csv.join(header())).append(NEWLINE);
        for (R record : kept) {
            out.append(row(record)).append(NEWLINE);
        }
        if (fieldsMaySpanLines()) {
            Scan<R> after = scan(out.toString());
            if (after.error() != null || !after.skipped().isEmpty() || !after.records().equals(kept)) {
                throw failure("The " + fileName + " wasn't changed: " + readBackProblem(after), null);
            }
        }
        long droppedBefore = unreadable.isEmpty() ? 0 : keepDroppedRows(unreadable);
        boolean written = false;
        try {
            write(out.toString(), true);
            written = true;
        } finally {
            if (!written && !unreadable.isEmpty()) {
                undoDroppedRows(droppedBefore);
            }
        }
    }

    interface LockedWrite<T, E extends DataFileException> {
        T run() throws E;
    }

    /**
     * Keeps the whole change, including reading and assigning ids, exclusive across running copies (FR-40, NFR-04).
     * The lock file stays in place so a waiting writer and a later writer always lock the same file. Within this
     * process only one channel is opened for it at a time, since closing a channel can release locks on some systems.
     */
    final <T> T withWriteLock(LockedWrite<T, E> change, boolean createFolder) throws E {
        Path lockPath = path.toAbsolutePath().resolveSibling(path.getFileName() + ".lock");
        Path lockKey = lockPath.normalize();
        Path folder = lockPath.getParent();
        String failed = createFolder ? "Couldn't save the " + recordName + " to the " + fileName
                : "The " + fileName + " " + path.getFileName() + " was missing and couldn't be created";
        long deadline = System.nanoTime() + WRITE_LOCK_WAIT;
        boolean ownsChannel = false;
        try {
            while (!(ownsChannel = WRITING.add(lockKey))) {
                waitForWriter(deadline, failed);
            }
            if (createFolder) {
                Files.createDirectories(folder);
            }
            try (FileChannel channel = FileChannel.open(lockPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                    FileLock lock = lockForWrite(channel, deadline, failed)) {
                return change.run();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failure(failed + ": waiting for the other save was interrupted.", e);
        } catch (IOException e) {
            throw failure(failed + ": " + whyNotCreated(e, folder) + ".", e);
        } catch (SecurityException e) {
            throw failure(failed + " (" + e.getMessage() + ").", e);
        } finally {
            if (ownsChannel) {
                WRITING.remove(lockKey);
            }
        }
    }

    private FileLock lockForWrite(FileChannel channel, long deadline, String failed) throws E, IOException, InterruptedException {
        while (true) {
            try {
                FileLock lock = channel.tryLock();
                if (lock != null) {
                    return lock;
                }
            } catch (OverlappingFileLockException ignored) {
                // Another channel in this process already holds the lock.
            }
            waitForWriter(deadline, failed);
        }
    }

    private void waitForWriter(long deadline, String failed) throws E, InterruptedException {
        long remaining = deadline - System.nanoTime();
        if (remaining <= 0) {
            throw failure(failed + ": it is locked by another save. Try again.", null);
        }
        TimeUnit.NANOSECONDS.sleep(Math.min(remaining, TimeUnit.MILLISECONDS.toNanos(25)));
    }

    /**
     * The text of one row. In a strict file a row with a line break inside a field gets every field quoted, which is
     * what lets it run over several lines when it is read (see {@link Csv#rows(String, boolean, java.util.function.Predicate)}).
     */
    protected final String row(R record) {
        List<String> fields = toFields(record);
        if (fieldsMaySpanLines()) {
            for (String field : fields) {
                if (field != null && (field.indexOf('\n') >= 0 || field.indexOf('\r') >= 0)) {
                    return Csv.joinAllQuoted(fields);
                }
            }
        }
        return Csv.join(fields);
    }

    /**
     * Protects a text column when a spreadsheet opens the CSV (DATA-02, NFR-04). A literal apostrophe before a
     * formula-like value is escaped as well so newly written text can always be read back exactly.
     */
    static String escapeSpreadsheetText(String text) {
        return formulaAfterApostrophes(text) ? "'" + text : text;
    }

    /**
     * Removes just the protection prefix. Unprefixed values, including formulas in older files, are read as typed.
     * A file can't show whether {@code '-'} is a protected {@code -'} or older text typed that way, like a Java char
     * literal. Text that starts with a char literal or is in single quotes is far more likely, so a value with one
     * leading apostrophe and another apostrophe two characters in, or at its end, is read as typed too. The text this
     * leaves out is checked by {@link #keepsExactly(String)}.
     */
    static String unescapeSpreadsheetText(String text) {
        boolean protectedText = text.startsWith("'") && formulaAfterApostrophes(text);
        return protectedText && !inSingleQuotes(text) ? text.substring(1) : text;
    }

    /**
     * Whether the text reads back exactly after {@link #escapeSpreadsheetText(String)}. Only text that starts with a
     * formula sign followed by an apostrophe, or ends with one, like {@code -'0'} or {@code =x'}, doesn't: written with
     * its protection it looks like older text in single quotes.
     */
    static boolean keepsExactly(String text) {
        return text == null || unescapeSpreadsheetText(escapeSpreadsheetText(text)).equals(text);
    }

    private static boolean inSingleQuotes(String text) {
        return text.length() >= 3 && text.charAt(1) != '\'' && (text.charAt(2) == '\'' || text.endsWith("'"));
    }

    private static boolean formulaAfterApostrophes(String text) {
        int start = 0;
        while (start < text.length() && text.charAt(start) == '\'') {
            start++;
        }
        return start < text.length() && "=+-@\t\r".indexOf(text.charAt(start)) >= 0;
    }

    /** Why text that was about to be written wouldn't read back as intended. */
    private String readBackProblem(Scan<R> after) {
        if (after.error() != null) {
            return "written like this, the last line of a text that runs over several lines would look like a whole "
                    + recordName + " row, so the file couldn't be read safely. Change that line of the text.";
        }
        return "it wouldn't read back from the file exactly as it was written.";
    }

    /** Reads the records out of the file's text (without a byte order mark). */
    private Scan<R> scan(String text) {
        if (text.isBlank()) {
            return new Scan<>(List.of(), List.of(), null);
        }
        List<Csv.Row> rows = Csv.rows(text, fieldsMaySpanLines(), this::isRecord);
        if (!headerMatches(rows.get(0).fields())) {
            return new Scan<>(List.of(), List.of(), "The " + fileName + "'s first line isn't the expected header, so it wasn't read.");
        }
        List<R> records = new ArrayList<>();
        List<Csv.Row> skipped = new ArrayList<>();
        for (Csv.Row row : rows.subList(1, rows.size())) {
            if (row.text().isBlank()) {
                continue;
            }
            String ambiguity = ambiguity(row);
            if (ambiguity != null) {
                return new Scan<>(List.of(), List.of(), ambiguity);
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

    /** Whether these fields make one complete, valid record of this file: the right number of fields and a record. */
    private boolean isRecord(List<String> fields) {
        int width = header().size();
        boolean widthOk = allowsExtraColumns() ? fields.size() >= width : fields.size() == width;
        return widthOk && parse(fields) != null;
    }

    /**
     * A second safety net for rows that run over several lines. Such a row is only accepted when every field is quoted
     * (see {@link Csv#rows(String, boolean, java.util.function.Predicate)}), which a quote opened by mistake in a row
     * written by hand practically never produces. If it still happens and the last line of the row, read on its own,
     * is a whole valid record, the two readings (one long row, or separate rows) can't be told apart safely, so the
     * file is refused instead of guessed. Writes are read back first (see {@link #append(Object)}), so the game never
     * writes a file this refuses. Returns the message, or null if the row is fine.
     */
    private String ambiguity(Csv.Row row) {
        if (!fieldsMaySpanLines() || row.fields() == null || row.lineCount() < 2) {
            return null;
        }
        String[] lines = Csv.lines(row.text());
        int lastLine = row.line() + lines.length - 1;
        List<Csv.Row> last = Csv.rows(lines[lines.length - 1], true);
        if (last.size() == 1 && last.get(0).fields() != null && isRecord(last.get(0).fields())) {
            return "The " + fileName + " couldn't be read safely: the quoted text that starts on line " + row.line()
                    + " runs on to line " + lastLine + ", which looks like a " + recordName + " of its own. Check the quotes on line "
                    + row.line() + ".";
        }
        return null;
    }

    /** Like "1 row (line 4)" or "2 rows (lines 4, 7)". */
    private static String describe(List<Csv.Row> rows) {
        String lines = String.join(", ", rows.stream().map(r -> String.valueOf(r.line())).toList());
        return rows.size() == 1 ? "1 row (line " + lines + ")" : rows.size() + " rows (lines " + lines + ")";
    }

    private Path droppedRowsFile() {
        return path.toAbsolutePath().resolveSibling(path.getFileName() + ".dropped.txt");
    }

    /**
     * Adds the text of dropped rows to {@code <name>.dropped.txt}, so dropping a row never destroys it. Returns the
     * file's length before, or -1 if it didn't exist, so the addition can be undone if the save then fails.
     */
    private long keepDroppedRows(List<Csv.Row> rows) throws E {
        Path kept = droppedRowsFile();
        StringBuilder text = new StringBuilder("# rows dropped from " + path.getFileName() + " on "
                + LocalDateTime.now().withNano(0) + " because they couldn't be read" + NEWLINE);
        for (Csv.Row row : rows) {
            text.append(row.text()).append(NEWLINE);
        }
        try {
            long before = Files.exists(kept) ? Files.size(kept) : -1;
            Files.writeString(kept, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            return before;
        } catch (IOException | SecurityException e) {
            throw failure("The " + fileName + " wasn't changed: the rows to drop couldn't be kept in " + kept.getFileName()
                    + " (" + e.getMessage() + ").", e);
        }
    }

    /** Takes back what {@link #keepDroppedRows(List)} added, after the save itself failed, so a retry doesn't add it twice. */
    private void undoDroppedRows(long lengthBefore) {
        Path kept = droppedRowsFile();
        try {
            if (lengthBefore < 0) {
                Files.deleteIfExists(kept);
            } else {
                try (FileChannel channel = FileChannel.open(kept, StandardOpenOption.WRITE)) {
                    channel.truncate(lengthBefore);
                }
            }
        } catch (IOException | SecurityException ignored) {
            // the rows stay in the file twice at worst; nothing is lost
        }
    }

    /**
     * The current text of the file before a change, after checking that it is ours to change. {@code wholeFile} says
     * whether the change writes the whole file again, so messages speak of the file rather than of one record.
     */
    private String textBeforeChange(boolean wholeFile) throws E {
        String refused = wholeFile ? "the " + fileName + " wasn't changed" : "the " + recordName + " wasn't saved and the file wasn't changed";
        String text;
        try {
            text = readText();
        } catch (CharacterCodingException e) {
            if (encodingAdvice() == null) {
                throw failure("Couldn't read the " + fileName + " before saving (" + e.getMessage() + ").", e);
            }
            throw failure("The " + fileName + " isn't saved as UTF-8 text, so " + refused + ". " + encodingAdvice(), e);
        } catch (IOException e) {
            throw failure("Couldn't read the " + fileName + " before saving (" + reason(e) + ").", e);
        }
        String content = withoutBom(text);
        if (!content.isBlank() && !headerMatches(Csv.rows(content, fieldsMaySpanLines(), this::isRecord).get(0).fields())) {
            throw failure("The " + fileName + "'s first line isn't the expected header, so " + refused + ".", null);
        }
        return text;
    }

    /** The first fields must be the header's, in order. Extra fields after them only if the file allows them (CON-06). */
    private boolean headerMatches(List<String> fields) {
        List<String> expected = header();
        if (fields == null || fields.size() < expected.size() || (!allowsExtraColumns() && fields.size() != expected.size())) {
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
     * Highest number in the first column, broken rows included. 0 if there is none. In a strict file the number at the
     * start of every row counts, read leniently: even when the row is too broken to split into fields, its id is quoted,
     * or invisible characters stand in front of it. So a new record never takes the id of a row waiting to be fixed.
     */
    private int highestId(List<Csv.Row> rows) {
        int max = 0;
        for (int i = 1; i < rows.size(); i++) {
            if (fieldsMaySpanLines()) {
                max = Math.max(max, leadingNumber(rows.get(i).text()));
                continue;
            }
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

    /** The number at the start of a row's text after any quotes and invisible characters, or 0. Capped at the largest int. */
    private static int leadingNumber(String text) {
        int i = 0;
        while (i < text.length() && (text.charAt(i) == '"' || Question.invisible(text.charAt(i)))) {
            i++;
        }
        long value = 0;
        int digits = 0;
        while (i < text.length() && text.charAt(i) >= '0' && text.charAt(i) <= '9') {
            value = Math.min(Integer.MAX_VALUE, value * 10 + (text.charAt(i) - '0'));
            digits++;
            i++;
        }
        return digits == 0 ? 0 : (int) value;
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

    private void write(String text, boolean wholeFile) throws E {
        Path folder = path.toAbsolutePath().getParent();
        String failed = wholeFile ? "Couldn't save the " + fileName : "Couldn't save the " + recordName + " to the " + fileName;
        Path temp = null;
        Path backupTemp = null;
        try {
            try {
                temp = Files.createTempFile(folder, stem(), ".tmp");
            } catch (IOException e) {
                throw failure(failed + ": " + whyNotCreated(e, folder) + ".", e);
            }
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            if (Files.exists(path)) {
                // The backup is written from the file's bytes into a new file, not copied: a copy keeps the file's
                // attributes on Windows, so a read-only file would leave a read-only backup that blocks every later
                // save. A backup the user made read-only is left as it is, and the save is refused.
                Path backup = folder.resolve(path.getFileName() + ".bak");
                backupTemp = Files.createTempFile(folder, stem(), ".tmp");
                Files.write(backupTemp, Files.readAllBytes(path));
                try {
                    moveInto(backupTemp, backup);
                } catch (IOException e) {
                    throw failure(failed + ": its backup, " + backup.getFileName() + ", couldn't be replaced ("
                            + reason(e) + ").", e);
                }
            }
            try {
                moveInto(temp, path);
            } catch (IOException e) {
                throw failure(failed + ": " + path.getFileName() + " couldn't be replaced (" + reason(e) + ").", e);
            }
        } catch (IOException | SecurityException e) {
            throw failure(failed + " (" + (e instanceof IOException io ? reason(io) : e.getMessage()) + ").", e);
        } finally {
            for (Path left : new Path[] {temp, backupTemp}) {
                if (left != null) {
                    try {
                        Files.deleteIfExists(left);
                    } catch (IOException ignored) {
                        // nothing left to clean up
                    }
                }
            }
        }
    }

    /**
     * What went wrong, without the file names a file system error starts with: a failed replace names the temporary
     * file, which means nothing to the user.
     */
    static String reason(IOException e) {
        if (e instanceof AccessDeniedException) {
            return "access was denied";
        }
        if (e instanceof NoSuchFileException) {
            return "a file it needed was missing";
        }
        String reason = e instanceof FileSystemException f ? f.getReason() : e.getMessage();
        return reason == null || reason.isBlank() ? "the system gave no reason" : reason.strip();
    }

    /**
     * Puts a finished temporary file in place of the target, atomically where the file system can. A target the user made
     * read-only stays: Windows refuses to replace it, Linux and Mac wouldn't.
     */
    private static void moveInto(Path temp, Path target) throws IOException {
        if (Files.exists(target) && !target.toFile().canWrite()) {
            throw new AccessDeniedException(target.toString());
        }
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** The file name without its extension, used for the temporary file. At least 3 letters, as Java asks. */
    private String stem() {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        return stem.length() >= 3 ? stem : stem + "___";
    }

    /**
     * Why a file couldn't be created in {@code folder}, in words for the user. A file system error names the temporary
     * file it was making rather than the reason, so the two usual reasons are said in plain words: the folder doesn't
     * exist, or it can't be written to (read-only, or no permission). Otherwise the error's own message.
     */
    static String whyNotCreated(IOException e, Path folder) {
        if (e instanceof NoSuchFileException) {
            return "its folder, " + folder + ", doesn't exist";
        }
        if (e instanceof AccessDeniedException) {
            return "its folder, " + folder + ", can't be written to (it is read-only, or you have no permission to "
                    + "change it). Copy the game folder to a folder you can write to, such as Documents";
        }
        return e.getMessage();
    }

    /** Why the data files aren't next to the jar, or null when they are. Set by {@link #besideTheJar(String)}. */
    private static volatile String locationWarning;

    /**
     * Why the game's data files are kept in the working folder instead of next to the jar, or null when the jar's
     * folder was found (NFR-09). The same text was written to the error output when it happened.
     */
    public static String locationWarning() {
        return locationWarning;
    }

    /** A file with this name next to the running jar, or in the working folder when running from the classes (NFR-09). */
    static Path besideTheJar(String name) {
        return besideTheJar(name, () -> CsvFileStore.class.getProtectionDomain().getCodeSource().getLocation());
    }

    /**
     * Same as {@link #besideTheJar(String)}, with the jar's location given. If the location can't be turned into a
     * folder, the working folder is still used, but not silently: the reason is kept for {@link #locationWarning()}
     * and written to the error output.
     */
    static Path besideTheJar(String name, Supplier<URL> codeLocation) {
        try {
            Path code = Path.of(codeLocation.get().toURI());
            Path folder = Files.isRegularFile(code) ? code.getParent() : Path.of("").toAbsolutePath();
            return folder.resolve(name);
        } catch (URISyntaxException | IllegalArgumentException | FileSystemNotFoundException | SecurityException
                | NullPointerException e) {
            Path fallback = Path.of(name).toAbsolutePath();
            String warning = "The game couldn't tell which folder it was started from (" + e + "), so " + name
                    + " is kept in the working folder, " + fallback.getParent() + ", instead of next to the game.";
            locationWarning = warning;
            System.err.println(warning);
            return fallback;
        }
    }
}
