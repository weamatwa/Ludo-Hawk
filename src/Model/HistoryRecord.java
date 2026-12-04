package Model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;

/**
 * One finished game as a row of the history file, in the course template's order (SRS 3.6.1):
 * id, level, end time, the four place names (empty for missing players), game time.
 */
public record HistoryRecord(int gameId, Difficulty difficulty, LocalDateTime timestamp, List<String> names, Duration duration) {

    /** The template's header, copied as is, "4rd" included (SRS 3.6.1, CON-06). */
    public static final List<String> HEADER = List.of("gameID", "difficulty", "timestamp(DD/MM/YYYY; HH:MM:SS)",
            "1st_place_name", "2nd_place_name", "3rd_place_name", "4rd_place_name", "game_duration(HH:MM:SS)");

    private static final DateTimeFormatter WRITE_TIME = DateTimeFormatter.ofPattern("dd/MM/uuuu;HH:mm:ss");
    private static final DateTimeFormatter READ_TIME =
            DateTimeFormatter.ofPattern("dd/MM/uuuu;HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

    public HistoryRecord {
        List<String> padded = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            String n = names != null && i < names.size() ? Player.cleanName(names.get(i)) : "";
            padded.add(n);
        }
        names = List.copyOf(padded);
    }

    /** Builds the row for a finished game. The end time is taken in the computer's local time. */
    public static HistoryRecord of(int gameId, GameResult result, java.time.ZoneId zone) {
        List<String> names = new ArrayList<>();
        for (Player p : result.standings()) {
            names.add(p.getName());
        }
        return new HistoryRecord(gameId, result.difficulty(), LocalDateTime.ofInstant(result.endTime(), zone),
                names, result.duration());
    }

    public int playerCount() {
        return (int) names.stream().filter(n -> !n.isEmpty()).count();
    }

    /** What's wrong with this row, or null if it can be written (DATA-02). */
    public String problem() {
        if (gameId < 1) {
            return "game id must be 1 or more";
        }
        if (difficulty == null) {
            return "level is missing";
        }
        if (timestamp == null) {
            return "date and time are missing";
        }
        if (duration == null || duration.isNegative()) {
            return "game time is missing";
        }
        boolean gap = false;
        for (String n : names) {
            if (n.isEmpty()) {
                gap = true;
            } else if (gap) {
                return "a place is empty before a later place";
            }
        }
        if (playerCount() < GameSetup.MIN_PLAYERS) {
            return "a game needs at least 2 players";
        }
        return null;
    }

    public List<String> toFields() {
        List<String> fields = new ArrayList<>();
        fields.add(String.valueOf(gameId));
        fields.add(difficulty.getCsvName());
        fields.add(timestamp.format(WRITE_TIME));
        names.stream().map(CsvFileStore::escapeSpreadsheetText).forEach(fields::add);
        fields.add(formatDuration(duration));
        return fields;
    }

    /**
     * Reads a row. Spaces around values are ignored, as in the template's sample row.
     * Returns null for anything that doesn't make a valid record (DATA-03: such rows are skipped).
     */
    public static HistoryRecord parse(List<String> fields) {
        if (fields == null || fields.size() < HEADER.size()) {
            return null;
        }
        try {
            int id = Integer.parseInt(fields.get(0).trim());
            Difficulty level = Difficulty.fromCsv(fields.get(1));
            LocalDateTime time = LocalDateTime.parse(fields.get(2).trim().replace("; ", ";"), READ_TIME);
            Duration duration = parseDuration(fields.get(7).trim());
            List<String> names = fields.subList(3, 7).stream().map(CsvFileStore::unescapeSpreadsheetText).toList();
            HistoryRecord r = new HistoryRecord(id, level, time, names, duration);
            return r.problem() == null ? r : null;
        } catch (NumberFormatException | DateTimeParseException e) {
            return null;
        }
    }

    /** HH:MM:SS; hours keep going past 24. */
    public static String formatDuration(Duration d) {
        long s = d.getSeconds();
        return String.format("%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
    }

    static Duration parseDuration(String text) {
        String[] parts = text.split(":");
        if (parts.length != 3) {
            throw new NumberFormatException("not HH:MM:SS: " + text);
        }
        long h = Long.parseLong(parts[0]);
        long m = Long.parseLong(parts[1]);
        long s = Long.parseLong(parts[2]);
        if (h < 0 || m < 0 || m > 59 || s < 0 || s > 59) {
            throw new NumberFormatException("not HH:MM:SS: " + text);
        }
        return Duration.ofSeconds(h * 3600 + m * 60 + s);
    }
}
