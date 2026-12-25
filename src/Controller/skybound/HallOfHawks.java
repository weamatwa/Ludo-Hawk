package Controller.skybound;

import Analysis.HuntReport;
import Model.GameResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The file behind the Hall of the Hawks: one row for every player of every finished Classic game. history.csv keeps
 * the course's format, so these numbers have a file of their own.
 */
final class HallOfHawks {

    static final int SHOWN = 10;
    private static final String HEAD = "time,level,name,colour,place,captures,right,asked\n";

    /** What one name has done in all its games. */
    record Entry(String name, int wins, int games, int captures, int right, int asked) {

        private Entry plus(Entry e) {
            return new Entry(name, wins + e.wins, games + e.games, captures + e.captures, right + e.right,
                    asked + e.asked);
        }
    }

    private final Path file;

    HallOfHawks(Path file) {
        this.file = file;
    }

    /** Adds the finished game, one row per player. */
    void add(HuntReport report, GameResult result) throws IOException {
        StringBuilder sb = new StringBuilder();
        if (!Files.exists(file)) {
            sb.append(HEAD);
        }
        String when = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        for (HuntReport.Line l : report.lines().values()) {
            sb.append(when).append(',').append(result.difficulty().name()).append(',')
                    .append(l.name.replace(",", " ")).append(',').append(l.color.name()).append(',')
                    .append(l.place).append(',').append(l.captures).append(',').append(l.right).append(',')
                    .append(l.asked).append('\n');
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                StandardOpenOption.APPEND);
    }

    /** The best names first: by wins, then by captures. A row that can't be read is left out, the others count. */
    List<Entry> best() throws IOException {
        if (!Files.exists(file)) {
            return List.of();
        }
        Map<String, Entry> byName = new LinkedHashMap<>();
        // not readAllLines: it gives up on the whole file for one damaged letter
        for (String line : new String(Files.readAllBytes(file), StandardCharsets.UTF_8).split("\\R")) {
            Entry e = row(line);
            if (e != null) {
                byName.merge(e.name(), e, Entry::plus);
            }
        }
        return byName.values().stream()
                .sorted(Comparator.comparingInt(Entry::wins).thenComparingInt(Entry::captures).reversed())
                .limit(SHOWN).toList();
    }

    private static Entry row(String line) {
        String[] f = line.split(",");
        if (f.length < 8) {
            return null;
        }
        try {
            return new Entry(f[2], Integer.parseInt(f[4]) == 1 ? 1 : 0, 1, Integer.parseInt(f[5]),
                    Integer.parseInt(f[6]), Integer.parseInt(f[7]));
        } catch (NumberFormatException e) {
            return null; // the heading, or a damaged row
        }
    }
}
