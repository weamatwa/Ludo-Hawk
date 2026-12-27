package Controller.record;

import Analysis.store.Loadout;
import Analysis.store.Tally;
import Model.Difficulty;
import Model.PlayerColor;
import Model.Question;

import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A recorded game on disk, for resume and replay. Plain UTF-8 text, one fact per line, every free text field
 * URL-encoded so names and Hebrew questions with any character survive. Saved games never touch history.csv: a game
 * goes to the history only when it ends.
 * <pre>
 * HAWK-SKYBOUND 1
 * seed 123
 * level MEDIUM
 * elapsed 81234
 * turn 23.5
 * ranked 7
 * seat GREEN PERSON Noa
 * left GREEN 3 1 0
 * helped GREEN
 * match 123
 * look GREEN royal-dice,royal-pawns
 * out RED OWL
 * tally GREEN 3 0 0123456789ab,ba9876543210
 * question 7 MEDIUM text a1 a2 a3 a4 2
 * d R | M GREEN 1 -1 0 | A 2 | S | O RED 3
 * </pre>
 */
public final class SaveFile {

    private static final String MAGIC = "HAWK-SKYBOUND 1";
    /** More than any real match has: a tally above this was made up. */
    private static final int MOST_CAPTURES = 500;
    private static final int MOST_KEYS = 200;

    /** Nothing is known about the turn clock, so the next choice gets its full time. */
    public static final double FULL_TURN = -1;

    /**
     * @param players what a seat is played by: a person or one of the bots, by name
     * @param secondsLeft the time that was left for the open choice, or {@link #FULL_TURN}
     */
    public record Saved(Recording recording, List<String> players, long elapsedMillis, Map<PlayerColor, Left> left,
                        Set<PlayerColor> helped, Extras extras, double secondsLeft) { }

    /**
     * What a game carries besides its own course.
     *
     * @param match one number for the whole match: the seed of a knockout's first round, otherwise the game's own seed
     * @param looks what the players wear; a colour that isn't there has the plain look
     * @param tallies a knockout's earlier rounds, also of those who are out
     * @param fallen who played for those who are out: a person or a bird's name
     * @param kept whose people were signed in when the match began, so only theirs counts; null when it isn't known
     */
    public record Extras(long match, Map<PlayerColor, Loadout> looks, Map<PlayerColor, Tally> tallies,
                         Map<PlayerColor, String> fallen, Set<PlayerColor> kept) {

        public Extras(long match, Map<PlayerColor, Loadout> looks, Map<PlayerColor, Tally> tallies,
                      Map<PlayerColor, String> fallen) {
            this(match, looks, tallies, fallen, null);
        }

        public Extras(long match, Map<PlayerColor, Loadout> looks, Map<PlayerColor, Tally> tallies) {
            this(match, looks, tallies, Map.of());
        }

        public static Extras of(TableSetup table) {
            return new Extras(table.seed(), Map.of(), Map.of());
        }
    }

    /** How often a player may still use each help in this game, so that saving and continuing gives nothing back. */
    public record Left(int vision, int hints, int advice) { }

    private SaveFile() {
    }

    public static void write(Path file, Recording rec, List<String> playedBy, long elapsedMillis) throws IOException {
        write(file, rec, playedBy, elapsedMillis, Map.of());
    }

    public static void write(Path file, Recording rec, List<String> playedBy, long elapsedMillis,
                             Map<PlayerColor, Left> left) throws IOException {
        write(file, rec, playedBy, elapsedMillis, left, Set.of());
    }

    /** @param helped the people a bird played for in this game: it brings them no experience and no trophies */
    public static void write(Path file, Recording rec, List<String> playedBy, long elapsedMillis,
                             Map<PlayerColor, Left> left, Set<PlayerColor> helped) throws IOException {
        write(file, rec, playedBy, elapsedMillis, left, helped, Extras.of(rec.table()));
    }

    /** The same with what the game carries besides its own course. */
    public static void write(Path file, Recording rec, List<String> playedBy, long elapsedMillis,
                             Map<PlayerColor, Left> left, Set<PlayerColor> helped, Extras extras) throws IOException {
        write(file, rec, playedBy, elapsedMillis, left, helped, extras, FULL_TURN);
    }

    /** The same with the time left for the open choice, so that saving and continuing gives no new time to think. */
    public static void write(Path file, Recording rec, List<String> playedBy, long elapsedMillis,
                             Map<PlayerColor, Left> left, Set<PlayerColor> helped, Extras extras,
                             double secondsLeft) throws IOException {
        List<String> lines = lines(rec, playedBy, elapsedMillis, left, helped, extras);
        if (secondsLeft >= 0) {
            lines.add("turn " + secondsLeft);
        }
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(tmp, lines, StandardCharsets.UTF_8);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    /** The game as lines of text: what a save holds, and what a room sends to its players. */
    public static List<String> lines(Recording rec, List<String> playedBy, long elapsedMillis,
                                     Map<PlayerColor, Left> left, Set<PlayerColor> helped) {
        return lines(rec, playedBy, elapsedMillis, left, helped, Extras.of(rec.table()));
    }

    /** The same with what the game carries besides its own course; older programs skip those lines. */
    public static List<String> lines(Recording rec, List<String> playedBy, long elapsedMillis,
                                     Map<PlayerColor, Left> left, Set<PlayerColor> helped, Extras extras) {
        TableSetup t = rec.table();
        List<String> lines = new ArrayList<>();
        lines.add(MAGIC);
        lines.add("seed " + t.seed());
        lines.add("level " + t.difficulty().name());
        lines.add("elapsed " + elapsedMillis);
        lines.add("mode " + t.mode().name());
        if (t.isRanked()) {
            lines.add("ranked " + t.lobby());
        }
        t.fallen().forEach(s -> lines.add("fallen " + s.color().name() + " " + enc(s.name())));
        for (int i = 0; i < t.seats().size(); i++) {
            TableSetup.Seat s = t.seats().get(i);
            lines.add("seat " + s.color().name() + " " + enc(playedBy.get(i)) + " " + enc(s.name()));
        }
        left.forEach((c, l) -> lines.add("left " + c.name() + " " + l.vision() + " " + l.hints() + " " + l.advice()));
        helped.forEach(c -> lines.add("helped " + c.name()));
        lines.add("match " + extras.match());
        extras.looks().forEach((c, l) -> lines.add("look " + c.name() + " " + l.toWord()));
        if (extras.kept() != null) {
            lines.add("kept " + String.join(",", extras.kept().stream().map(Enum::name).sorted().toList()));
        }
        extras.fallen().forEach((c, w) -> lines.add("out " + c.name() + " " + enc(w)));
        extras.tallies().forEach((c, y) -> lines.add("tally " + c.name() + " " + encode(y)));
        for (Question q : t.questions()) {
            StringBuilder sb = new StringBuilder("question ").append(q.id()).append(' ').append(q.level().name())
                    .append(' ').append(enc(q.text()));
            for (String a : q.answers()) {
                sb.append(' ').append(enc(a));
            }
            sb.append(' ').append(q.correctAnswer());
            lines.add(sb.toString());
        }
        for (Decision d : rec.decisions()) {
            lines.add("d " + encode(d));
        }
        return lines;
    }

    public static Saved read(Path file) throws IOException {
        return parse(Files.readAllLines(file, StandardCharsets.UTF_8));
    }

    /** The game in {@code lines}, refused when it is damaged or doesn't replay. */
    public static Saved parse(List<String> lines) throws IOException {
        if (lines.isEmpty() || !lines.get(0).equals(MAGIC)) {
            throw new IOException("not a saved game");
        }
        long seed = 0;
        Difficulty level = null;
        long elapsed = 0;
        double secondsLeft = FULL_TURN; // also for a save from before this was kept
        Mode mode = Mode.CLASSIC; // a save from before the modes
        int lobby = TableSetup.NO_LOBBY;
        List<TableSetup.Seat> fallen = new ArrayList<>();
        List<TableSetup.Seat> seats = new ArrayList<>();
        List<String> playedBy = new ArrayList<>();
        Map<PlayerColor, Left> left = new EnumMap<>(PlayerColor.class);
        Set<PlayerColor> helped = EnumSet.noneOf(PlayerColor.class);
        Long match = null;
        Map<PlayerColor, Loadout> looks = new EnumMap<>(PlayerColor.class);
        Map<PlayerColor, Tally> tallies = new EnumMap<>(PlayerColor.class);
        Map<PlayerColor, String> out = new EnumMap<>(PlayerColor.class);
        Set<PlayerColor> kept = null;
        List<Question> questions = new ArrayList<>();
        List<Decision> decisions = new ArrayList<>();
        try {
            for (String line : lines.subList(1, lines.size())) {
                String[] f = line.split(" ");
                switch (f[0]) {
                    case "seed" -> seed = Long.parseLong(f[1]);
                    case "level" -> level = Difficulty.valueOf(f[1]);
                    case "mode" -> mode = Mode.valueOf(f[1]);
                    case "ranked" -> lobby = Math.max(0, Integer.parseInt(f[1]));
                    case "fallen" -> fallen.add(new TableSetup.Seat(dec(f[2]), PlayerColor.valueOf(f[1])));
                    case "elapsed" -> elapsed = Long.parseLong(f[1]);
                    case "turn" -> {
                        Double s = orNull(() -> Double.valueOf(f[1]));
                        secondsLeft = s != null && s >= 0 ? s : FULL_TURN;
                    }
                    case "seat" -> {
                        seats.add(new TableSetup.Seat(dec(f[3]), PlayerColor.valueOf(f[1])));
                        playedBy.add(dec(f[2]));
                    }
                    case "left" -> left.put(PlayerColor.valueOf(f[1]), new Left(Integer.parseInt(f[2]),
                            Integer.parseInt(f[3]), Integer.parseInt(f[4])));
                    case "helped" -> helped.add(PlayerColor.valueOf(f[1]));
                    case "match" -> {
                        if (match == null) {
                            match = orNull(() -> Long.valueOf(f[1]));
                        }
                    }
                    case "look" -> {
                        PlayerColor c = orNull(() -> PlayerColor.valueOf(f[1]));
                        if (c != null && f.length > 2) {
                            looks.putIfAbsent(c, Loadout.parse(f[2]));
                        }
                    }
                    case "kept" -> {
                        kept = EnumSet.noneOf(PlayerColor.class);
                        for (String c : (f.length > 1 ? f[1] : "").split(",")) {
                            PlayerColor known = orNull(() -> PlayerColor.valueOf(c));
                            if (known != null) {
                                kept.add(known);
                            }
                        }
                    }
                    case "out" -> {
                        PlayerColor c = orNull(() -> PlayerColor.valueOf(f[1]));
                        String w = orNull(() -> dec(f[2]));
                        if (c != null && w != null) {
                            out.putIfAbsent(c, w);
                        }
                    }
                    case "tally" -> {
                        PlayerColor c = orNull(() -> PlayerColor.valueOf(f[1]));
                        Tally y = orNull(() -> tally(f));
                        if (c != null && y != null) {
                            tallies.putIfAbsent(c, y);
                        }
                    }
                    case "question" -> questions.add(new Question(Integer.parseInt(f[1]), dec(f[3]),
                            Difficulty.valueOf(f[2]), List.of(dec(f[4]), dec(f[5]), dec(f[6]), dec(f[7])),
                            Integer.parseInt(f[8])));
                    case "d" -> decisions.add(decode(line.substring(2)));
                    default -> {
                        // a line from a newer version: ignored
                    }
                }
            }
        } catch (RuntimeException e) {
            throw new IOException("the saved game is damaged: " + e.getMessage(), e);
        }
        if (level == null || seats.size() < 2) {
            throw new IOException("the saved game is incomplete");
        }
        Recording rec = new Recording(new TableSetup(seed, level, seats, questions, mode, fallen, lobby),
                decisions);
        try {
            rec.replay(); // a save that doesn't replay is refused now, not halfway through a game
        } catch (RuntimeException e) {
            throw new IOException("the saved game doesn't replay: " + e.getMessage(), e);
        }
        return new Saved(rec, playedBy, elapsed, left, helped,
                new Extras(match == null ? seed : match, looks, tallies, out, kept), secondsLeft);
    }

    /** Null for a damaged part that the game can do without. */
    private static <T> T orNull(java.util.function.Supplier<T> part) {
        try {
            return part.get();
        } catch (RuntimeException damaged) {
            return null;
        }
    }

    private static String encode(Tally y) {
        List<String> keys = y.answered().stream().limit(MOST_KEYS).toList();
        return Math.min(MOST_CAPTURES, y.captures()) + (y.helped() ? " 1 " : " 0 ")
                + (keys.isEmpty() ? "-" : String.join(",", keys));
    }

    /** Refuses whatever {@link #encode(Tally)} wouldn't write: a tally is worth coins. */
    private static Tally tally(String[] f) {
        int captures = Integer.parseInt(f[2]);
        List<String> keys = f[4].equals("-") ? List.of() : List.of(f[4].split(",", -1));
        if (captures < 0 || captures > MOST_CAPTURES || !f[3].matches("[01]") || keys.size() > MOST_KEYS
                || !keys.stream().allMatch(k -> k.matches("[0-9a-f]{12}"))) {
            throw new IllegalArgumentException("not a tally");
        }
        return new Tally(captures, keys, f[3].equals("1"));
    }

    public static String encode(Decision d) {
        if (d instanceof Decision.Roll) {
            return "R";
        }
        if (d instanceof Decision.MovePiece m) {
            return "M " + m.color().name() + " " + m.number() + " " + m.from() + " " + m.to();
        }
        if (d instanceof Decision.Answer a) {
            return "A " + a.chosen();
        }
        if (d instanceof Decision.TakeSurprise) {
            return "S";
        }
        Decision.PickOpponent o = (Decision.PickOpponent) d;
        return "O " + o.color().name() + " " + o.number();
    }

    public static Decision decode(String s) {
        String[] f = s.trim().split(" ");
        return switch (f[0]) {
            case "R" -> new Decision.Roll();
            case "M" -> new Decision.MovePiece(PlayerColor.valueOf(f[1]), Integer.parseInt(f[2]),
                    Integer.parseInt(f[3]), Integer.parseInt(f[4]));
            case "A" -> new Decision.Answer(Integer.parseInt(f[1]));
            case "S" -> new Decision.TakeSurprise();
            case "O" -> new Decision.PickOpponent(PlayerColor.valueOf(f[1]), Integer.parseInt(f[2]));
            default -> throw new IllegalArgumentException("unknown decision " + s);
        };
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String dec(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }
}
