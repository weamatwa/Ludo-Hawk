package Analysis.fork;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Analysis.HuntReport;
import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.Move;
import Model.PlayerColor;
import Model.TurnPhase;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Fork in the Wind: the real game is never changed, the options are the model's, the estimate is repeatable. */
class ForkTest {

    static Recording game(long seed, Difficulty level) {
        return Flight.finish(new Recording(new TableSetup(seed, level, List.of(
                new TableSetup.Seat("Noa", PlayerColor.GREEN), new TableSetup.Seat("Omer", PlayerColor.YELLOW),
                new TableSetup.Seat("Lior", PlayerColor.BLUE), new TableSetup.Seat("Yael", PlayerColor.RED)),
                BuiltInQuestions.all())), seed);
    }

    private static int middle(Recording rec) {
        return Fork.near(rec, rec.size() / 2);
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("the quick judgement plays whole games by the rules: the recording it makes replays to the end")
    void flightFinishesGames(Difficulty level) {
        for (long seed = 1; seed <= 5; seed++) {
            assertTrue(game(seed, level).replay().isOver(), level + " seed " + seed);
        }
    }

    @Test
    @DisplayName("a place with a choice is every move with two different legal moves, no more and no fewer")
    void places() {
        Recording rec = game(3, Difficulty.MEDIUM);
        List<Integer> places = Fork.places(rec);
        for (int i = 0; i < rec.size(); i++) {
            if (!(rec.decisions().get(i) instanceof Decision.MovePiece)) {
                continue;
            }
            Set<String> different = new HashSet<>();
            for (Move m : rec.replay(i).getLegalMoves()) {
                different.add(m.from() + ">" + m.to());
            }
            assertEquals(different.size() >= 2, places.contains(i), "decision " + i);
        }
        assertFalse(places.stream().anyMatch(i -> rec.decisions().get(i) instanceof Decision.Roll));
    }

    @Test
    @DisplayName("every option is accepted by the model; the first is the one really played, and only that one says so")
    void optionsAreLegal() {
        for (Difficulty level : Difficulty.values()) {
            Recording rec = game(4, level);
            Fork.places(rec).parallelStream().forEach(at -> {
                Fork fork = Fork.at(rec, at);
                assertEquals(rec.decisions().get(at), fork.options().get(0).decision());
                assertTrue(fork.options().size() >= 2);
                for (Fork.Option o : fork.options()) {
                    assertEquals(o == fork.options().get(0), o.played());
                    assertFalse(o.text().isBlank());
                    o.decision().applyTo(rec.replay(at));
                }
                assertEquals(fork.options().size(),
                        new HashSet<>(fork.options().stream().map(Fork.Option::decision).toList()).size());
            });
        }
    }

    @Test
    @DisplayName("near finds the next choice, or the last one when none is left; a roll is not a choice")
    void near() {
        Recording rec = game(5, Difficulty.EASY);
        List<Integer> places = Fork.places(rec);
        assertEquals(places.get(0), Fork.near(rec, 0));
        assertEquals(places.get(3), Fork.near(rec, places.get(2) + 1));
        assertEquals(places.get(3), Fork.near(rec, places.get(3)));
        assertEquals(places.get(places.size() - 1), Fork.near(rec, rec.size()));
        assertEquals(-1, Fork.near(new Recording(rec.table()), 0));
        assertThrows(IllegalArgumentException.class, () -> Fork.at(rec, 0));
        assertThrows(IllegalArgumentException.class, () -> Fork.at(rec, rec.size()));
    }

    @Test
    @DisplayName("flying futures and branches leaves the original recording and its game exactly as they were")
    void originalUnchanged() {
        Recording rec = game(6, Difficulty.HARD);
        List<Decision> before = new ArrayList<>(rec.decisions());
        String end = positions(rec.replay());
        Fork fork = Fork.at(rec, middle(rec));
        fork.estimate(30);
        fork.branch(1);
        assertEquals(before, rec.decisions());
        assertEquals(end, positions(rec.replay()));
    }

    @Test
    @DisplayName("the same recording gives the same estimate every time, with one thread or many")
    void repeatable() throws InterruptedException {
        Recording rec = game(7, Difficulty.MEDIUM);
        int at = middle(rec);
        Odds one = Fork.at(rec, at).estimate(60);
        Odds two = Fork.at(new Recording(rec.table(), rec.decisions()), at).estimate(60);
        assertEquals(one, two);
        try (ForkRun run = ForkRun.start(Fork.at(rec, at), 60)) {
            assertTrue(run.await(60_000));
            assertEquals(one, run.odds());
        }
    }

    @Test
    @DisplayName("different futures roll different dice")
    void futuresDiffer() {
        Recording rec = game(8, Difficulty.EASY);
        Fork fork = Fork.at(rec, Fork.places(rec).get(0));
        Set<PlayerColor> takers = new HashSet<>();
        for (int i = 0; i < 40; i++) {
            takers.add(fork.future(0, i));
        }
        assertTrue(takers.size() >= 2, "forty futures from the opening all end the same: " + takers);
    }

    @Test
    @DisplayName("the chances mean something: they foretell the real winners far better than an even guess")
    void chancesForetellWinners() {
        // late in 60 finished games: the chance given to the player to move, against what really happened
        double[] error = IntStream.rangeClosed(1, 60).parallel().mapToObj(seed -> {
            Recording rec = game(seed, Difficulty.EASY);
            Game end = rec.replay();
            int won = rec.size();
            while (rec.replay(won - 1).getStandings().size() > 0) {
                won--;
            }
            Fork fork = Fork.at(rec, Fork.near(rec, won * 4 / 5));
            double real = end.getStandings().get(0).getColor() == fork.color() ? 1 : 0;
            double chance = fork.estimate(80).chance(0);
            return new double[]{(chance - real) * (chance - real), (0.25 - real) * (0.25 - real)};
        }).reduce(new double[2], (x, y) -> new double[]{x[0] + y[0], x[1] + y[1]});
        assertTrue(error[0] < 0.75 * error[1], "squared error " + error[0] / 60 + ", even guess " + error[1] / 60);
    }

    @Test
    @DisplayName("after somebody has won, the chance is for the next free place")
    void nextPlace() {
        Recording rec = game(9, Difficulty.EASY);
        int last = Fork.near(rec, rec.size());
        assertEquals(rec.replay(last).getStandings().size() + 1, Fork.at(rec, last).place());
        assertEquals(1, Fork.at(rec, Fork.places(rec).get(0)).place());
    }

    @Test
    @DisplayName("a branch is a real game: the same start, the other choice, then a finished game on the same seed")
    void branch() {
        Recording rec = game(10, Difficulty.MEDIUM);
        int at = middle(rec);
        Fork fork = Fork.at(rec, at);
        Recording other = fork.branch(1);
        assertEquals(rec.table(), other.table());
        assertEquals(rec.decisions().subList(0, at), other.decisions().subList(0, at));
        assertEquals(fork.options().get(1).decision(), other.decisions().get(at));
        assertNotEquals(rec.decisions().get(at), other.decisions().get(at));
        assertTrue(other.replay().isOver());
        assertEquals(other.decisions(), fork.branch(1).decisions());
    }

    @Test
    @DisplayName("the suggested place is the last choice before the lead changed for good")
    void suggested() {
        Recording rec = game(11, Difficulty.MEDIUM);
        HuntReport report = HuntReport.of(rec);
        assertTrue(report.turningPoint() > 0);
        int roll = -1;
        int seen = 0;
        for (int i = 0; i < rec.size() && roll < 0; i++) {
            if (rec.decisions().get(i) instanceof Decision.Roll && seen++ == report.turningPoint()) {
                roll = i;
            }
        }
        int at = Fork.suggested(rec, report);
        List<Integer> places = Fork.places(rec);
        assertTrue(at < roll && places.contains(at));
        int limit = roll;
        assertTrue(places.stream().noneMatch(p -> p > at && p < limit));
    }

    @Test
    @DisplayName("an answered question offers right and wrong, whichever was given")
    void answers() {
        Recording rec = game(12, Difficulty.HARD);
        int asked = 0;
        for (int at : Fork.places(rec)) {
            if (rec.decisions().get(at) instanceof Decision.Answer) {
                Game g = rec.replay(at);
                assertEquals(TurnPhase.ANSWER, g.getPhase());
                int right = g.getPendingQuestion().correctAnswer();
                List<Boolean> kinds = Fork.at(rec, at).options().stream()
                        .map(o -> ((Decision.Answer) o.decision()).chosen() == right).sorted().toList();
                assertEquals(List.of(false, true), kinds);
                asked++;
            }
        }
        assertTrue(asked > 0);
    }

    @Test
    @DisplayName("cancelling stops the work at once and the numbers stay still")
    void cancel() throws InterruptedException {
        Recording rec = game(13, Difficulty.HARD);
        ForkRun run = ForkRun.start(Fork.at(rec, Fork.places(rec).get(0)), 1_000_000);
        long end = System.nanoTime() + 20_000_000_000L;
        while (run.odds().games() == 0 && System.nanoTime() < end) {
            Thread.sleep(5);
        }
        run.close();
        assertTrue(run.await(5_000), "threads still at work after cancel");
        Odds still = run.odds();
        assertTrue(still.games() > 0 && still.games() < 1_000_000);
        Thread.sleep(150);
        assertEquals(still, run.odds());
        assertFalse(run.isComplete());
    }

    static String positions(Game g) {
        StringBuilder sb = new StringBuilder();
        g.getPlayers().forEach(p -> p.getPieces().forEach(q -> sb.append(q.getState()).append(q.getSteps())
                .append(' ')));
        assertNotNull(g.getBoard());
        return sb.append(g.getStandings().stream().map(Model.Player::getName).toList()).toString();
    }
}
