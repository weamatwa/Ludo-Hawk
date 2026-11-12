package Model;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * The game history CSV (SRS 3.6.1). Reading never changes the file; a file whose header isn't the
 * template's is left alone (DATA-03). Saving adds one row at the end and keeps everything before it.
 */
public class HistoryFile {

    public static final String FILE_NAME = "history.csv";
    private static final String NEWLINE = "\r\n";

    private final Path path;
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
        this.path = path;
        this.zone = zone;
    }

    public Path getPath() {
        return path;
    }

    /** history.csv next to the jar, or in the working folder when running from the classes (NFR-09). */
    public static Path defaultPath() {
        try {
            Path code = Path.of(HistoryFile.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path folder = Files.isRegularFile(code) ? code.getParent() : Path.of("").toAbsolutePath();
            return folder.resolve(FILE_NAME);
        } catch (URISyntaxException | SecurityException | NullPointerException e) {
            return Path.of(FILE_NAME).toAbsolutePath();
        }
    }

    /** Reads every finished game in the file, oldest first. A missing or empty file means no games yet. */
    public Loaded load() {
        List<String> lines;
        try {
            lines = readLines();
        } catch (IOException e) {
            return new Loaded(List.of(), 0, "Couldn't read the history file (" + e.getMessage() + ").");
        }
        if (lines.isEmpty()) {
            return new Loaded(List.of(), 0, null);
        }
        if (!headerMatches(lines.get(0))) {
            return new Loaded(List.of(), 0, "The history file's first line isn't the expected header, so it wasn't read.");
        }
        List<HistoryRecord> records = new ArrayList<>();
        int skipped = 0;
        for (String line : lines.subList(1, lines.size())) {
            if (line.isBlank()) {
                continue;
            }
            HistoryRecord r = HistoryRecord.parse(Csv.split(line));
            if (r == null) {
                skipped++;
            } else {
                records.add(r);
            }
        }
        return new Loaded(records, skipped, null);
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
        List<String> lines;
        try {
            lines = readLines();
        } catch (IOException e) {
            throw new HistoryException("Couldn't read the history file before saving (" + e.getMessage() + ").", e);
        }
        if (!lines.isEmpty() && !headerMatches(lines.get(0))) {
            throw new HistoryException("The history file's first line isn't the expected header, so the game wasn't saved and the file wasn't changed.");
        }

        HistoryRecord record = HistoryRecord.of(highestId(lines) + 1, result, zone);
        String problem = record.problem();
        if (problem == null && record.playerCount() != result.standings().size()) {
            problem = "the number of names doesn't match the number of players";
        }
        if (problem != null) {
            throw new HistoryException("The game wasn't saved: " + problem + ".");
        }

        StringBuilder text = new StringBuilder();
        if (lines.isEmpty()) {
            text.append(Csv.join(HistoryRecord.HEADER)).append(NEWLINE);
        } else {
            try {
                text.append(Files.readString(path, StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new HistoryException("Couldn't read the history file before saving (" + e.getMessage() + ").", e);
            }
            if (text.length() > 0 && text.charAt(text.length() - 1) != '\n') {
                text.append(NEWLINE);
            }
        }
        text.append(Csv.join(record.toFields())).append(NEWLINE);
        write(text.toString());
        return record;
    }

    /** Highest number in the id column, broken rows included, so a new id is never reused. 0 if none. */
    private static int highestId(List<String> lines) {
        int max = 0;
        for (int i = 1; i < lines.size(); i++) {
            List<String> fields = Csv.split(lines.get(i));
            if (fields == null || fields.isEmpty()) {
                continue;
            }
            try {
                max = Math.max(max, Integer.parseInt(fields.get(0).trim()));
            } catch (NumberFormatException ignored) {
                // not a game row
            }
        }
        return max;
    }

    private void write(String text) throws HistoryException {
        Path folder = path.toAbsolutePath().getParent();
        Path temp = null;
        try {
            Files.createDirectories(folder);
            temp = Files.createTempFile(folder, "history", ".tmp");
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
            throw new HistoryException("Couldn't save the game to the history file (" + e.getMessage() + ").", e);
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

    /** All lines of the file, without line endings. Empty if the file is missing or has no text. */
    List<String> readLines() throws IOException {
        if (!Files.exists(path)) {
            return List.of();
        }
        String text = Files.readString(path, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        if (text.isBlank()) {
            return List.of();
        }
        return List.of(text.split("\r?\n", -1));
    }

    /** The first fields must be the template's, in order. Extra fields after them are allowed (CON-06). */
    static boolean headerMatches(String line) {
        List<String> fields = Csv.split(line);
        if (fields == null || fields.size() < HistoryRecord.HEADER.size()) {
            return false;
        }
        for (int i = 0; i < HistoryRecord.HEADER.size(); i++) {
            if (!fields.get(i).trim().equals(HistoryRecord.HEADER.get(i))) {
                return false;
            }
        }
        return true;
    }
}
