package Analysis.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Analysis.HuntReport;
import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.SaveFile;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.PlayerColor;
import Model.Question;
import Model.Surprise;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Progress by course topic, the trophies, and the story for a player who stepped away. */
@DisplayName("Progress, trophies and stepping away")
class ProgressTest {

    private static Question question(String text) {
        return new Question(1, text, Difficulty.EASY, List.of("a", "b", "c", "d"), 0);
    }

    private static final Question TESTING = question("What is black-box testing?");
    private static final Question AGILE = question("What is a sprint in Scrum?");

    /** A whole game with random legal choices. */
    private static Recording game(long seed, Difficulty level) {
        TableSetup table = new TableSetup(seed, level, List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
                new TableSetup.Seat("Omer", PlayerColor.RED), new TableSetup.Seat("Lior", PlayerColor.BLUE)),
                BuiltInQuestions.all());
        Game g = table.newGame(Recording.FIXED_CLOCK);
        Recording rec = new Recording(table);
        Random choose = new Random(seed);
        while (!g.isOver()) {
            Decision d = switch (g.getPhase()) {
                case ROLL -> new Decision.Roll();
                case MOVE -> Decision.MovePiece.of(g.getLegalMoves().get(choose.nextInt(g.getLegalMoves().size())));
                case ANSWER -> new Decision.Answer(choose.nextInt(4));
                default -> g.getPendingSurprise() == Surprise.MOVE_OPPONENT_BACK
                        && !g.getMovableOpponentPieces().isEmpty()
                        ? Decision.PickOpponent.of(g.getMovableOpponentPieces().get(0)) : new Decision.TakeSurprise();
            };
            d.applyTo(g);
            rec.add(d);
        }
        return rec;
    }

    @Test
    @DisplayName("nearly every built-in question has a course topic of its own")
    void topics() {
        Map<CourseTopic, Integer> count = new EnumMap<>(CourseTopic.class);
        BuiltInQuestions.all().forEach(q -> count.merge(CourseTopic.of(q), 1, Integer::sum));
        assertTrue(count.getOrDefault(CourseTopic.GENERAL, 0) <= 4, count.toString());
        assertTrue(count.size() >= 5, count.toString());
    }

    @Test
    @DisplayName("answers count per player and topic, whatever the capitals and spaces of the name")
    void answers() {
        Logbook b = new Logbook();
        b.answered("Noa", TESTING, true);
        b.answered(" noa ", TESTING, false);
        b.answered("Omer", AGILE, true);
        b.answered("  ", AGILE, true);
        assertEquals(List.of("Noa", "Omer"), b.names());
        assertEquals(new Logbook.Score(1, 2), b.topic("NOA", CourseTopic.TESTING));
        assertEquals(new Logbook.Score(1, 1), b.total("omer"));
        assertEquals(new Logbook.Score(0, 0), b.total("nobody"));
    }

    @Test
    @DisplayName("the weakest topic needs enough answers and at least one miss")
    void weakest() {
        Logbook b = new Logbook();
        b.answered("Noa", AGILE, false);
        assertNull(b.weakest("Noa"), "one answer says nothing");
        for (int i = 0; i < 4; i++) {
            b.answered("Noa", TESTING, true);
        }
        assertNull(b.weakest("Noa"), "everything right is not weak");
        b.answered("Noa", TESTING, false);
        assertEquals(CourseTopic.TESTING, b.weakest("Noa"));
        b.answered("Noa", AGILE, false);
        b.answered("Noa", AGILE, true);
        assertEquals(CourseTopic.METHODS, b.weakest("Noa"));
    }

    @Test
    @DisplayName("the logbook reads back as it was written; damaged lines are left out")
    void lines() {
        Logbook b = new Logbook();
        b.answered("Noa Bar", TESTING, true);
        b.answered("נועה", AGILE, false);
        b.award("Noa Bar", Set.of(Trophy.SKY_CROWN), Set.of());
        List<String> lines = new java.util.ArrayList<>(b.toLines());
        lines.addAll(List.of("", "topic", "topic NOTHING 1 1 X", "topic TESTING 5 2 X", "topic TESTING a b X",
                "trophy SKY_CROWN", "trophy NOPE X", "trophy SKY_CROWN  ", "hello"));
        Logbook back = Logbook.fromLines(lines);
        assertEquals(b.toLines(), back.toLines());
        assertEquals(Set.of(Trophy.SKY_CROWN), back.trophies("noa bar"));
    }

    @Test
    @DisplayName("a trophy is new only once, and fifty right answers bring the Scholar")
    void awardOnce() {
        Logbook b = new Logbook();
        for (int i = 0; i < Trophy.SCHOLAR_ANSWERS - 1; i++) {
            b.answered("Noa", TESTING, true);
        }
        assertEquals(Set.of(Trophy.FIRST_FLIGHT), b.award("Noa", Set.of(Trophy.FIRST_FLIGHT), Set.of()));
        assertEquals(Set.of(), b.award("Noa", Set.of(Trophy.FIRST_FLIGHT), Set.of()));
        b.answered("Noa", TESTING, true);
        assertEquals(Set.of(Trophy.SCHOLAR), b.award("Noa", Set.of(), Set.of()));
    }

    @Test
    @DisplayName("Every Current needs a right answer in each topic of the question bank, so it can be won with it")
    void everyTopic() {
        Logbook b = new Logbook();
        Set<CourseTopic> bank = CourseTopic.in(BuiltInQuestions.all());
        for (Question q : BuiltInQuestions.all()) {
            boolean last = b.award("Noa", Set.of(), bank).contains(Trophy.ALL_TOPICS);
            assertEquals(last, last && bank.stream().allMatch(t -> b.topic("Noa", t).right() > 0));
            b.answered("Noa", q, true);
        }
        b.award("Noa", Set.of(), bank);
        assertTrue(b.trophies("Noa").contains(Trophy.ALL_TOPICS));
        assertEquals(Set.of(), b.award("Omer", Set.of(), Set.of()), "an empty bank brings nothing");
    }

    @Test
    @DisplayName("the trophies of a game agree with its Hunt Report, and every kind of game trophy can be won")
    void ofGame() {
        Set<Trophy> seen = EnumSet.noneOf(Trophy.class);
        for (int seed = 0; seed < 60; seed++) {
            Recording rec = game(seed, Difficulty.values()[seed % 3]);
            HuntReport report = HuntReport.of(rec);
            int winners = 0;
            for (PlayerColor c : List.of(PlayerColor.GREEN, PlayerColor.RED)) {
                Set<Trophy> t = Trophy.ofGame(rec, report, List.of("PERSON", "PERSON", "HAWK"), c);
                HuntReport.Line me = report.lines().get(c);
                HuntReport.Line hawk = report.lines().get(PlayerColor.BLUE);
                assertTrue(t.contains(Trophy.FIRST_FLIGHT));
                assertEquals(me.place == 1, t.contains(Trophy.SKY_CROWN));
                assertEquals(me.place > 0 && (hawk.place <= 0 || me.place < hawk.place),
                        t.contains(Trophy.HAWK_TAMER));
                assertEquals(me.captures >= 3, t.contains(Trophy.THREE_TALONS));
                winners += t.contains(Trophy.SKY_CROWN) ? 1 : 0;
                seen.addAll(t);
            }
            assertTrue(winners <= 1);
        }
        assertEquals(EnumSet.complementOf(EnumSet.of(Trophy.SCHOLAR, Trophy.ALL_TOPICS)), seen);
    }

    @Test
    @DisplayName("the story counts the rolls of the time away, tells its captures, and changes nothing")
    void story() {
        Recording full = game(5, Difficulty.MEDIUM);
        int from = full.size() / 3;
        Recording now = full.prefix(2 * full.size() / 3);
        List<Decision> before = List.copyOf(now.decisions());
        for (PlayerColor c : List.of(PlayerColor.GREEN, PlayerColor.RED, PlayerColor.BLUE)) {
            Game g = full.table().newGame(Recording.FIXED_CLOCK);
            int rolls = 0;
            for (int i = 0; i < now.size(); i++) {
                if (i >= from && now.decisions().get(i) instanceof Decision.Roll
                        && g.getCurrentPlayer().getColor() == c) {
                    rolls++;
                }
                now.decisions().get(i).applyTo(g);
            }
            List<String> story = AwayStory.of(now, from, c);
            assertTrue(story.get(0).contains(rolls == 1 ? "once" : rolls + " times"), story.toString());
            assertTrue(story.size() <= 2 + AwayStory.MOMENTS);
        }
        assertEquals(before, now.decisions());
        assertEquals(1, AwayStory.of(now, now.size(), PlayerColor.GREEN).size(), "nothing happened yet");
    }

    @Test
    @DisplayName("a saved game remembers who had a bird's help")
    void helpedIsSaved(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("save.txt");
        Recording rec = game(3, Difficulty.EASY).prefix(20);
        List<String> who = List.of("PERSON", "PERSON", "OWL");
        SaveFile.write(file, rec, who, 0, Map.of(), Set.of(PlayerColor.RED));
        assertEquals(Set.of(PlayerColor.RED), SaveFile.read(file).helped());
        SaveFile.write(file, rec, who, 0);
        assertFalse(SaveFile.read(file).helped().contains(PlayerColor.RED));
    }
}
