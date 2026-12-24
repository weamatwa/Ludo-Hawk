package Analysis.proof;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.BoostDice;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.FairDie;
import Model.Game;
import Model.Piece;
import Model.PlayerColor;
import Model.StepDie;
import Model.StepOnlyDice;
import Model.Surprise;
import Model.TurnPhase;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The Proof finds identical games identical and fair dice fair, and it notices when they are not. */
class ProofTest {

    /** A whole game on {@code level} with seeded choices. */
    private static Recording game(Difficulty level, long seed) {
        TableSetup table = new TableSetup(seed, level, List.of(new TableSetup.Seat("A", PlayerColor.GREEN),
                new TableSetup.Seat("B", PlayerColor.RED)), BuiltInQuestions.all());
        Recording rec = new Recording(table);
        Game g = table.newGame(Recording.FIXED_CLOCK);
        Random choice = new Random(seed);
        while (!g.isOver()) {
            Decision d;
            if (g.getPhase() == TurnPhase.ROLL) {
                d = new Decision.Roll();
            } else if (g.getPhase() == TurnPhase.MOVE) {
                d = Decision.MovePiece.of(g.getLegalMoves().get(choice.nextInt(g.getLegalMoves().size())));
            } else if (g.getPhase() == TurnPhase.ANSWER) {
                d = new Decision.Answer(choice.nextInt(4));
            } else {
                List<Piece> pieces = g.getMovableOpponentPieces();
                d = g.getPendingSurprise() == Surprise.MOVE_OPPONENT_BACK && !pieces.isEmpty()
                        ? Decision.PickOpponent.of(pieces.get(0)) : new Decision.TakeSurprise();
            }
            d.applyTo(g);
            rec.add(d);
        }
        return rec;
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("on every level a game replayed again and again is always the same game, and the recording is unchanged")
    void identical(Difficulty level) throws InterruptedException {
        Recording rec = game(level, 21);
        List<Decision> before = List.copyOf(rec.decisions());
        try (ProofRun run = ProofRun.start(rec, 12, 25_000)) {
            assertTrue(run.await(60_000));
            assertNull(run.problem());
            assertTrue(run.isComplete());
            assertEquals(12, run.replays().identical());
            assertEquals(-1, run.replays().first());
            assertEquals(25_000, run.dice().rolls());
            assertTrue(run.breaksAt() < rec.size(), "other dice must not lead through the same game");
        }
        assertEquals(before, rec.decisions());
    }

    @Test
    @DisplayName("the fingerprint notices other dice, another choice and a missing last decision")
    void fingerprintNotices() {
        Recording rec = game(Difficulty.MEDIUM, 4);
        String code = Fingerprint.of(rec);
        assertEquals(64, code.length());
        assertEquals(code, Fingerprint.of(rec));
        assertNotEquals(code, Fingerprint.of(rec.prefix(rec.size() - 1)));
        assertNotEquals(code, Fingerprint.of(game(Difficulty.MEDIUM, 5)));
        int at = 0;
        while (!(rec.decisions().get(at) instanceof Decision.Answer)) {
            at++;
        }
        int given = ((Decision.Answer) rec.decisions().get(at)).chosen();
        java.util.Set<String> codes = new java.util.HashSet<>();
        for (int a = 0; a < 4; a++) {
            Recording other = rec.prefix(at);
            other.add(new Decision.Answer(a));
            codes.add(Fingerprint.of(other));
        }
        assertTrue(codes.size() >= 2, "a right and a wrong answer are different games (given: " + given + ")");
    }

    @Test
    @DisplayName("the expected shares are the ones counted by hand: Medium gives 0 steps in 6 of 18 cases, 6 in 2")
    void expectedShares() {
        DiceCount medium = DiceCount.empty(3);
        assertEquals(List.of(0, 1, 2, 3, 4, 5, 6, 8, 10, 12), medium.steps());
        assertEquals(6 / 18.0, medium.expected(0), 1e-12);
        assertEquals(1 / 18.0, medium.expected(1), 1e-12);
        assertEquals(2 / 18.0, medium.expected(6), 1e-12);
        DiceCount easy = DiceCount.empty(0);
        assertEquals(List.of(1, 2, 3, 4, 5, 6), easy.steps());
        assertEquals(1 / 6.0, easy.expected(5), 1e-12);
        double sum = 0;
        DiceCount hard = DiceCount.empty(6);
        for (int i = 0; i < hard.steps().size(); i++) {
            sum += hard.expected(i);
        }
        assertEquals(1, sum, 1e-12);
    }

    @Test
    @DisplayName("fair dice pass and a die that shows 6 a little too often is caught")
    void loadedDieIsCaught() {
        Random r = new Random(3);
        DiceCount fair = DiceCount.empty(3).roll(new BoostDice(new StepDie(r), new FairDie(3, r)), 300_000);
        assertTrue(fair.pValue() > 0.01, "p = " + fair.pValue());
        assertTrue(fair.largestGap() < 0.005);
        Model.Die loaded = new Model.Die() {
            @Override
            public int faces() {
                return 6;
            }

            @Override
            public int roll() {
                return r.nextInt(100) < 2 ? 6 : 1 + r.nextInt(6);
            }
        };
        DiceCount unfair = DiceCount.empty(0).roll(new StepOnlyDice(loaded), 300_000);
        assertTrue(unfair.pValue() < 1e-6, "p = " + unfair.pValue());
    }

    @Test
    @DisplayName("the chi-square chances agree with the printed tables")
    void chiSquareTable() {
        assertEquals(0.05, DiceCount.chance(11.070, 5), 1e-4);
        assertEquals(0.01, DiceCount.chance(21.666, 9), 1e-4);
        assertEquals(0.95, DiceCount.chance(3.940, 10), 1e-4);
        assertEquals(0.05, DiceCount.chance(3.841, 1), 1e-4);
        assertEquals(1, DiceCount.chance(0, 9));
        assertEquals(0, DiceCount.chance(90_000, 9));
    }

    @Test
    @DisplayName("closing stops the work early")
    void close() throws InterruptedException {
        ProofRun run = ProofRun.start(game(Difficulty.EASY, 2), 1_000_000, 2_000_000_000);
        run.close();
        assertTrue(run.await(20_000));
        assertTrue(!run.isComplete());
    }
}
