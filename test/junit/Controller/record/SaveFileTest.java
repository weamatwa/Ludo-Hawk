package Controller.record;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import Analysis.store.Catalogue;
import Analysis.store.Loadout;
import Analysis.store.Tally;
import Controller.flow.FlowTestKitAccess;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.Piece;
import Model.PlayerColor;
import Model.Question;
import Model.Surprise;
import Model.TurnPhase;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveFileTest {

    @TempDir
    Path dir;

    static Recording halfGame(Difficulty level, List<Question> questions, int decisions) {
        TableSetup t = new TableSetup(321, level, List.of(new TableSetup.Seat("נועה כהן", PlayerColor.GREEN),
                new TableSetup.Seat("Omer, \"the\" fast", PlayerColor.BLUE)), questions);
        Recording rec = new Recording(t);
        Game g = t.newGame(Recording.FIXED_CLOCK);
        Random policy = new Random(4);
        while (!g.isOver() && rec.size() < decisions) {
            Decision d;
            if (g.getPhase() == TurnPhase.ROLL) {
                d = new Decision.Roll();
            } else if (g.getPhase() == TurnPhase.MOVE) {
                d = Decision.MovePiece.of(g.getLegalMoves().get(policy.nextInt(g.getLegalMoves().size())));
            } else if (g.getPhase() == TurnPhase.ANSWER) {
                d = new Decision.Answer(policy.nextInt(4));
            } else {
                List<Piece> ps = g.getMovableOpponentPieces();
                d = g.getPendingSurprise() == Surprise.MOVE_OPPONENT_BACK && !ps.isEmpty()
                        ? Decision.PickOpponent.of(ps.get(0)) : new Decision.TakeSurprise();
            }
            d.applyTo(g);
            rec.add(d);
        }
        return rec;
    }

    @Test
    @DisplayName("a saved ranked game is still ranked, in the same lobby; other games have none")
    void rankedTable() throws IOException {
        List<TableSetup.Seat> four = List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
                new TableSetup.Seat("Owl", PlayerColor.YELLOW), new TableSetup.Seat("Omer", PlayerColor.BLUE),
                new TableSetup.Seat("Falcon", PlayerColor.RED));
        for (boolean duo : new boolean[]{false, true}) {
            TableSetup t = TableSetup.ranked(5, Difficulty.MEDIUM, four, BuiltInQuestions.all(), duo, 7);
            Path file = dir.resolve("ranked" + duo);
            SaveFile.write(file, new Recording(t), List.of("PERSON", "OWL", "PERSON", "FALCON"), 0);
            TableSetup back = SaveFile.read(file).recording().table();
            assertEquals(t, back);
            assertTrue(back.isRanked());
            assertEquals(7, back.lobby());
            assertEquals(duo ? "Ranked Duo" : "Ranked Solo", back.title());
        }
        assertFalse(halfGame(Difficulty.EASY, BuiltInQuestions.all(), 1).table().isRanked());
    }

    @Test
    @DisplayName("a saved game reads back with the same table and decisions, and resumes exactly where it was")
    void roundTrip() throws IOException {
        List<Question> qs = new ArrayList<>(BuiltInQuestions.all());
        qs.set(0, new Question(qs.get(0).id(), "מהי מטרת בדיקות יחידה? | עם תו מיוחד, ופסיק", qs.get(0).level(),
                List.of("תשובה א", "B, with comma", "ג %20 encoded?", "ד\tטאב"), 2));
        for (Difficulty level : Difficulty.values()) {
            Recording rec = halfGame(level, qs, 260);
            Path file = dir.resolve("save-" + level + ".txt");
            var left = java.util.Map.of(rec.table().seats().get(0).color(), new SaveFile.Left(2, 1, 0));
            SaveFile.write(file, rec, List.of("PERSON", "OWL"), 123_456, left);
            SaveFile.Saved back = SaveFile.read(file);
            assertEquals(left, back.left(), "used help stays used");
            assertEquals(rec.table(), back.recording().table());
            assertEquals(rec.decisions(), back.recording().decisions());
            assertEquals(List.of("PERSON", "OWL"), back.players());
            assertEquals(123_456, back.elapsedMillis());
            Game original = rec.replay();
            Game resumed = back.recording().replay();
            assertEquals(FlowTestKitAccess.positions(original), FlowTestKitAccess.positions(resumed));
            assertEquals(original.getPhase(), resumed.getPhase());
            // and the dice go on the same way after resuming
            if (!original.isOver() && original.getPhase() == TurnPhase.ROLL) {
                assertEquals(original.roll(original.getCurrentPlayer()), resumed.roll(resumed.getCurrentPlayer()));
            }
        }
    }

    @Test
    @DisplayName("a damaged or foreign file is refused with a clear error, never half loaded")
    void damaged() throws IOException {
        Path bad = dir.resolve("bad.txt");
        Files.writeString(bad, "hello", StandardCharsets.UTF_8);
        assertThrows(IOException.class, () -> SaveFile.read(bad));
        Recording rec = halfGame(Difficulty.MEDIUM, BuiltInQuestions.all(), 80);
        Path file = dir.resolve("ok.txt");
        SaveFile.write(file, rec, List.of("PERSON", "PERSON"), 0);
        List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
        // a decision that no longer fits the game
        lines.add("d M GREEN 1 40 99");
        Files.write(file, lines, StandardCharsets.UTF_8);
        assertThrows(IOException.class, () -> SaveFile.read(file));
    }

    private static final String FULL = String.join(",", Catalogue.ALL.subList(0, 3).stream().map(i -> i.id()).toList());

    private static SaveFile.Saved withLines(String... more) throws IOException {
        Recording rec = halfGame(Difficulty.MEDIUM, BuiltInQuestions.all(), 40);
        List<String> lines = SaveFile.lines(rec, List.of("PERSON", "OWL"), 5, Map.of(), Set.of());
        lines.removeIf(l -> l.startsWith("match "));
        lines.addAll(3, List.of(more));
        SaveFile.Saved back = SaveFile.parse(lines);
        assertEquals(rec.decisions(), back.recording().decisions());
        return back;
    }

    @Test
    @DisplayName("the match, the looks and the tallies survive saving, also of a player who is out")
    void extras() throws IOException {
        TableSetup t = new TableSetup(9, Difficulty.EASY, List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
                new TableSetup.Seat("Omer", PlayerColor.BLUE)), BuiltInQuestions.all(), Mode.KNOCKOUT,
                List.of(new TableSetup.Seat("Lior", PlayerColor.RED)));
        SaveFile.Extras x = new SaveFile.Extras(-77, Map.of(PlayerColor.GREEN, Loadout.parse(FULL),
                PlayerColor.BLUE, Loadout.NONE), Map.of(PlayerColor.GREEN, Tally.NONE, PlayerColor.RED,
                new Tally(4, List.of(Tally.key("one"), Tally.key("שתיים")), true)));
        assertEquals(3, x.looks().get(PlayerColor.GREEN).items().size());
        Path file = dir.resolve("extras");
        SaveFile.write(file, new Recording(t), List.of("PERSON", "PERSON"), 0, Map.of(), Set.of(), x);
        assertEquals(x, SaveFile.read(file).extras());
        assertEquals("HAWK-SKYBOUND 1", Files.readAllLines(file).get(0));
        SaveFile.write(file, new Recording(t), List.of("PERSON", "PERSON"), 0);
        assertEquals(SaveFile.Extras.of(t), SaveFile.read(file).extras());
    }

    @Test
    @DisplayName("a save knows whose people were signed in, also when nobody was")
    void kept() throws IOException {
        TableSetup t = new TableSetup(9, Difficulty.EASY, List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
                new TableSetup.Seat("Omer", PlayerColor.BLUE)), BuiltInQuestions.all(), Mode.KNOCKOUT, List.of());
        for (Set<PlayerColor> kept : List.of(Set.<PlayerColor>of(), Set.of(PlayerColor.GREEN),
                Set.of(PlayerColor.GREEN, PlayerColor.RED))) {
            SaveFile.Extras x = new SaveFile.Extras(9, Map.of(), Map.of(), Map.of(), kept);
            Path file = dir.resolve("kept");
            SaveFile.write(file, new Recording(t), List.of("PERSON", "PERSON"), 0, Map.of(), Set.of(), x);
            assertEquals(kept, SaveFile.read(file).extras().kept());
        }
    }

    @Test
    @DisplayName("a save from before the store has the defaults, and damaged extra lines never cost the game")
    void damagedExtras() throws IOException {
        SaveFile.Extras none = new SaveFile.Extras(321, Map.of(), Map.of());
        assertEquals(none, withLines().extras());
        String key = "0123456789ab";
        String many = String.join(",", IntStream.range(0, 201).mapToObj(i -> String.format("%012x", i)).toList());
        for (String bad : new String[]{"match", "match x", "match 99999999999999999999", "look", "look GREEN",
            "look PINK " + FULL, "tally", "tally GREEN", "tally PINK 1 0 -", "tally GREEN x 0 -", "tally GREEN -1 0 -",
            "tally GREEN 501 0 -", "tally GREEN 1 2 -", "tally GREEN 1 0", "tally GREEN 1 0 " + key.toUpperCase(),
            "tally GREEN 1 0 " + key + ",", "tally GREEN 1 0 " + key + "0", "tally GREEN 1 0 " + many}) {
            assertEquals(none, withLines(bad).extras(), bad);
        }
        for (String odd : new String[]{"nothing", "x".repeat(100_000), ",,,", "../../a", "<b>"}) {
            assertTrue(withLines("look GREEN " + odd).extras().looks().get(PlayerColor.GREEN).isNone());
        }
    }

    @Test
    @DisplayName("only the first line of a colour counts")
    void firstLine() throws IOException {
        SaveFile.Extras x = withLines("match 5", "match 6", "look GREEN " + FULL, "look GREEN -", "tally GREEN x 0 -",
                "tally GREEN 2 1 -", "tally GREEN 400 0 -").extras();
        assertEquals(new SaveFile.Extras(5, Map.of(PlayerColor.GREEN, Loadout.parse(FULL)),
                Map.of(PlayerColor.GREEN, new Tally(2, List.of(), true))), x);
    }

    @Test
    @DisplayName("a tally above the limits is cut when written, so one's own save always reads back")
    void limits() throws IOException {
        Recording rec = halfGame(Difficulty.EASY, BuiltInQuestions.all(), 5);
        Tally huge = new Tally(9000, IntStream.range(0, 300).mapToObj(i -> Tally.key("q" + i)).toList(), false);
        Tally back = SaveFile.parse(SaveFile.lines(rec, List.of("PERSON", "OWL"), 0, Map.of(), Set.of(),
                new SaveFile.Extras(1, Map.of(), Map.of(PlayerColor.GREEN, huge)))).extras().tallies()
                .get(PlayerColor.GREEN);
        assertEquals(500, back.captures());
        assertEquals(huge.answered().subList(0, 200), back.answered());
    }

    @Test
    @DisplayName("the time left for a choice is kept; without it, or when it is damaged, the choice gets a full turn")
    void secondsLeft() throws IOException {
        Path file = dir.resolve("turn.txt");
        Recording rec = halfGame(Difficulty.EASY, BuiltInQuestions.all(), 5);
        SaveFile.write(file, rec, List.of("PERSON", "OWL"), 0, Map.of(), Set.of(), SaveFile.Extras.of(rec.table()), 23.5);
        assertEquals(23.5, SaveFile.read(file).secondsLeft());
        SaveFile.write(file, rec, List.of("PERSON", "OWL"), 0);
        assertEquals(SaveFile.FULL_TURN, SaveFile.read(file).secondsLeft());
        for (String damaged : List.of("turn", "turn x", "turn -3", "turn NaN")) {
            assertEquals(SaveFile.FULL_TURN, withLines(damaged).secondsLeft(), damaged);
        }
    }

    @Test
    @DisplayName("every kind of decision survives the text form")
    void decisionCodec() {
        List<Decision> all = List.of(new Decision.Roll(), new Decision.MovePiece(PlayerColor.RED, 3, -1, 0),
                new Decision.Answer(3), new Decision.TakeSurprise(), new Decision.PickOpponent(PlayerColor.YELLOW, 2));
        for (Decision d : all) {
            assertEquals(d, SaveFile.decode(SaveFile.encode(d)));
        }
    }
}
