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
        HistoryRecord draft = HistoryRecord.of(1, result, zone);
        if (draft.problem() == null && draft.playerCount() != result.standings().size()) {
            throw new HistoryException("The game wasn't saved: the number of names doesn't match the number of players.");
        }
        return append(draft);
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

    @Override
    protected String problemWith(HistoryRecord record) {
        return record.problem();
    }

    @Override
    protected HistoryRecord withId(HistoryRecord record, int id) {
        return new HistoryRecord(id, record.difficulty(), record.timestamp(), record.names(), record.duration());
    }

    @Override
    protected HistoryException failure(String message, Throwable cause) {
        return new HistoryException(message, cause);
    }
}
