package Analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.Player;
import Model.PlayerColor;
import Model.Surprise;

import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Whose island the hawk sits on: the one clearly ahead, without jumping back and forth. */
class LeaderTest {

    private static final PlayerColor A = PlayerColor.values()[0];
    private static final PlayerColor B = PlayerColor.values()[1];
    private static final PlayerColor C = PlayerColor.values()[2];

    @Test
    @DisplayName("nobody leads at the start or while the first two are close")
    void nobodyYet() {
        Leader l = new Leader();
        assertNull(l.update(Map.of()));
        assertNull(l.update(Map.of(A, 0.0, B, 0.0, C, 0.0)));
        assertNull(l.update(Map.of(A, 0.10, B, 0.07, C, 0.0)));
    }

    @Test
    @DisplayName("the lead is taken at 4 points ahead, not before")
    void margin() {
        Leader l = new Leader();
        assertEquals(A, l.update(Map.of(A, 0.10, B, 0.02)));
        assertEquals(A, l.update(Map.of(A, 0.10, B, 0.13)));
        assertEquals(B, l.update(Map.of(A, 0.10, B, 0.14)));
    }

    @Test
    @DisplayName("two players passing each other by a little do not move the hawk")
    void noFlicker() {
        Leader l = new Leader();
        l.update(Map.of(A, 0.5, B, 0.4));
        for (int i = 0; i < 20; i++) {
            assertEquals(A, l.update(Map.of(A, 0.5, B, i % 2 == 0 ? 0.53 : 0.47)));
        }
    }

    @Test
    @DisplayName("in a whole game the hawk moves rarely and ends with the winner")
    void wholeGame() {
        TableSetup table = new TableSetup(5, Difficulty.MEDIUM, List.of(new TableSetup.Seat("A", PlayerColor.GREEN),
                new TableSetup.Seat("B", PlayerColor.RED), new TableSetup.Seat("C", PlayerColor.BLUE)),
                BuiltInQuestions.all());
        Game g = table.newGame(Recording.FIXED_CLOCK);
        Random choose = new Random(5);
        Recording rec = new Recording(table);
        Leader l = new Leader();
        PlayerColor last = null;
        int moves = 0;
        for (int i = 0; i < 5000 && !g.isOver(); i++) {
            Decision d = next(g, choose);
            Player turn = g.getCurrentPlayer();
            d.applyTo(g);
            rec.add(d);
            if (!g.isOver() && g.getCurrentPlayer() == turn) {
                continue;
            }
            PlayerColor now = l.update(g);
            if (i % 25 == 0) {
                assertEquals(now, Leader.of(rec).color(), "a game continued here has the hawk in the same place");
            }
            if (now != last) {
                moves++;
                last = now;
            }
        }
        assertTrue(g.isOver());
        assertEquals(g.getStandings().get(0).getColor(), last);
        assertTrue(moves >= 1 && moves <= 30, "changes of the lead: " + moves);
    }

    @Test
    @DisplayName("a leader who is thrown back loses the lead to whoever is best now")
    void thrownBack() {
        Leader l = new Leader();
        l.update(Map.of(A, 0.5, B, 0.3, C, 0.4));
        assertEquals(C, l.update(Map.of(A, 0.2, B, 0.3, C, 0.4)));
    }

    private static Decision next(Game g, Random choose) {
        return switch (g.getPhase()) {
            case ROLL -> new Decision.Roll();
            case MOVE -> Decision.MovePiece.of(g.getLegalMoves().get(choose.nextInt(g.getLegalMoves().size())));
            case ANSWER -> new Decision.Answer(choose.nextInt(4));
            default -> g.getPendingSurprise() == Surprise.MOVE_OPPONENT_BACK
                    && !g.getMovableOpponentPieces().isEmpty()
                    ? Decision.PickOpponent.of(g.getMovableOpponentPieces().get(0)) : new Decision.TakeSurprise();
        };
    }
}
