package Model;

import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;

/**
 * The game history CSV (SRS 3.6.1), in the course template's format. Reading never changes the file; a file whose
 * header isn't the template's is left alone (DATA-03). Saving adds one row at the end and keeps everything before
 * it (FR-40, DATA-02). Reading, checking and writing the file are the shared steps of {@link CsvFileStore}; this
 * class supplies the template's header and how a finished game becomes a row.
 */
public class HistoryFile extends CsvFileStore<HistoryRecord, HistoryException> {

    public static final String FILE_NAME = "history.csv";

    private final ZoneId zone;
    /** The game being saved, guarded by the file's write lock. Its row is built only after the file was read. */
    private GameResult saving;

    /** What reading the file gave: the good rows, how many broken rows were skipped, and any error. */
    public record Loaded(List<HistoryRecord> records, int skippedRows, String error) {

        public Loaded {
            records = List.copyOf(records);
        }

        public boolean ok() {
            return error == null;
        }
    }

    public HistoryFile(Path path) {
        this(path, ZoneId.systemDefault());
    }

    public HistoryFile(Path path, ZoneId zone) {
        super(path, "history file", "game");
        this.zone = zone;
    }

    /** history.csv next to the jar, or in the working folder when running from the classes (NFR-09). */
    public static Path defaultPath() {
        return besideTheJar(FILE_NAME);
    }

    /** Reads every finished game in the file, oldest first. A missing or empty file means no games yet. */
    public Loaded load() {
        Rows<HistoryRecord> rows = read();
        return new Loaded(rows.records(), rows.skippedRows(), rows.error());
    }

    /**
     * Adds a finished game at the end of the file and returns the row that was written (FR-40).
     * A missing or empty file is created with the template's header (DATA-01). The new id is the highest
     * id in the file plus one, and the row is checked before writing (DATA-02). The file is written to a
     * temporary file first and a copy of the previous one is kept as history.csv.bak, so a failed save
     * can't leave a half written file behind.
     */
    public HistoryRecord save(GameResult result) throws HistoryException {
        if (result == null) {
            throw new IllegalArgumentException("only a finished game can be saved");
        }
        return withWriteLock(() -> {
            saving = result;
            try {
                return appendLocked(null);
            } finally {
                saving = null;
            }
        }, true);
    }

    @Override
    protected List<String> header() {
        return HistoryRecord.HEADER;
    }

    @Override
    protected HistoryRecord parse(List<String> fields) {
        return HistoryRecord.parse(fields);
    }

    @Override
    protected List<String> toFields(HistoryRecord record) {
        return record.toFields();
    }

    /**
     * The row's own checks, then, while a game is being saved, that every player got a name column. This runs at
     * the same point as in iteration 1, after the file was read and the id given, so the same problem is reported first.
     */
    @Override
    protected String problemWith(HistoryRecord record) {
        String problem = record.problem();
        if (problem == null && saving != null && record.playerCount() != saving.standings().size()) {
            problem = "the number of names doesn't match the number of players";
        }
        return problem;
    }

    /**
     * The row with its id. While a game is being saved, the row is built here from the game, after the file was read
     * and checked, so problems are found in the same order as in iteration 1.
     */
    @Override
    protected HistoryRecord withId(HistoryRecord record, int id) {
        if (record == null) {
            return HistoryRecord.of(id, saving, zone);
        }
        return new HistoryRecord(id, record.difficulty(), record.timestamp(), record.names(), record.duration());
    }

    /** A file Excel saved in its default "CSV (Comma delimited)" format, with a Hebrew name in it for example. */
    @Override
    protected String encodingAdvice() {
        return "Open it in Excel, use Save As and choose \"CSV UTF-8 (Comma delimited)\", keeping the name "
                + FILE_NAME + ". The games already in it are kept.";
    }

    @Override
    protected HistoryException failure(String message, Throwable cause) {
        return new HistoryException(message, cause);
    }
}
