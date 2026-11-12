package Model;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * The game history CSV (SRS 3.6.1). Reading never changes the file; a file whose header isn't the
 * template's is left alone (DATA-03).
 */
public class HistoryFile {

    public static final String FILE_NAME = "history.csv";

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

    /** All lines of the file, without line endings. Empty if the file is missing or has no text. */
    List<String> readLines() throws IOException {
        if (!Files.exists(path)) {
            return List.of();
        }
        String text = Files.readString(path, StandardCharsets.UTF_8);
        if (text.startsWith("﻿")) {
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
