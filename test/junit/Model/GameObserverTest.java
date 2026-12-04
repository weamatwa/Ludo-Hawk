package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.GameEvent.MoveCause;
import Model.GameEvent.Type;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T2.10: the game as the subject of the Observer pattern. Listeners are told every roll, move, capture, question,
 * answer, piece home, finished player and turn change, once each, in the order it happened, after the game is in its
 * new state.
 * <p>
 * Easy, seed 1, counted in green's steps: 13 is yellow's start, 14, 18 and 22 protected, and 15 - 17 plain, so green
 * step s (13 or more) is yellow step s - 13 (see {@link CaptureAndBlockTest}).
 */
@DisplayName("Game events for observers (T2.10)")
class GameObserverTest {

    private final Player mor = new Player("Mor", PlayerColor.GREEN);
    private final Player noy = new Player("Noy", PlayerColor.YELLOW);

    /** Keeps every event and what the game looked like when it came. */
    private static class Recorder implements GameListener {
        final List<GameEvent> events = new ArrayList<>();

        @Override
        public void gameChanged(GameEvent event) {
            events.add(event);
        }

        List<Type> types() {
            return events.stream().map(GameEvent::type).toList();
        }

        GameEvent first(Type type) {
            return events.stream().filter(e -> e.type() == type).findFirst().orElseThrow();
        }
    }

    private Game game(Difficulty level, DiceStrategy dice) {
        Game g = new Game(level, List.of(mor, noy), Clock.systemUTC(), new Random(1));
        g.start(BoardFactory.create(level, new Random(1)));
        g.setDice(dice);
        return g;
    }

    private Game easy(int... steps) {
        return game(Difficulty.EASY, new StepOnlyDice(fixed(6, steps)));
    }

    private static Piece put(Player player, int number, int steps) {
        Piece piece = player.getPiece(number);
        piece.enterBoard();
        piece.moveTo(steps);
        return piece;
    }

    private static Piece putOnGreenStep(Game g, Player player, int number, int greenStep) {
        Square square = g.getBoard().squareAt(PlayerColor.GREEN, greenStep);
        int steps = g.getBoard().getRoute(player.getColor()).indexOf(square);
        assertTrue(steps >= 0, "test setup: green step " + greenStep + " is on " + player.getColor() + "'s way");
        return put(player, number, steps);
    }

    private static Move moveOf(Game g, Piece piece) {
        return g.getLegalMoves().stream().filter(m -> m.piece() == piece).findFirst().orElseThrow();
    }

    // ---------------------------------------------------------------- registration

    @Test
    @DisplayName("a listener is registered once: adding it again changes nothing, so it never hears an event twice")
    void noDuplicates() {
        Game g = easy(3);
        Recorder r = new Recorder();
        assertTrue(g.addListener(r));
        assertFalse(g.addListener(r), "the second add is ignored");
        assertEquals(List.of(r), g.getListeners());
        g.roll(mor);
        assertEquals(1, r.events.stream().filter(e -> e.type() == Type.DICE_ROLLED).count(), "one roll, one event");
        assertThrows(IllegalArgumentException.class, () -> g.addListener(null));
    }

    @Test
    @DisplayName("a removed listener hears nothing more; every other listener still does")
    void removal() {
        Game g = easy(3, 3);
        Recorder gone = new Recorder();
        Recorder stays = new Recorder();
        g.addListener(gone);
        g.addListener(stays);
        g.roll(mor);
        int before = gone.events.size();
        assertTrue(g.removeListener(gone));
        assertFalse(g.removeListener(gone), "removing twice is harmless");
        g.roll(noy);
        assertEquals(before, gone.events.size());
        assertEquals(List.of(stays), g.getListeners());
        assertEquals(List.of(Type.DICE_ROLLED, Type.TURN_CHANGED, Type.DICE_ROLLED, Type.TURN_CHANGED), stays.types());
    }

    @Test
    @DisplayName("a listener may remove itself while it is being told, without upsetting the others")
    void removeWhileTold() {
        Game g = easy(3);
        Recorder other = new Recorder();
        List<GameEvent> once = new ArrayList<>();
        GameListener[] self = new GameListener[1];
        self[0] = e -> {
            once.add(e);
            g.removeListener(self[0]);
        };
        g.addListener(self[0]);
        g.addListener(other);
        g.roll(mor);
        assertEquals(1, once.size(), "it got the event it was told during, then nothing more");
        assertEquals(List.of(Type.DICE_ROLLED, Type.TURN_CHANGED), other.types());
    }

    @Test
    @DisplayName("an action the rules refuse changes nothing and sends nothing")
    void refusedActionIsSilent() {
        Game g = easy(3);
        Recorder r = new Recorder();
        g.addListener(r);
        assertThrows(IllegalStateException.class, () -> g.roll(noy), "not Noy's turn");
        assertTrue(r.events.isEmpty());
    }

    // ---------------------------------------------------------------- dice and turns

    @Test
    @DisplayName("a roll tells both dice: the Boost die on Medium, the UltraBoost die on Hard, none on Easy")
    void diceEvents() {
        Recorder easy = new Recorder();
        Game e = easy(4);
        e.addListener(easy);
        e.roll(mor);
        assertEquals(new DiceRoll(4), easy.first(Type.DICE_ROLLED).roll());
        assertFalse(easy.first(Type.DICE_ROLLED).roll().hasMultiplier());

        Recorder medium = new Recorder();
        Game m = game(Difficulty.MEDIUM, new BoostDice(fixed(6, 4), fixed(3, 3)));
        m.addListener(medium);
        m.roll(mor);
        GameEvent rolled = medium.first(Type.DICE_ROLLED);
        assertSame(mor, rolled.player());
        assertEquals(new DiceRoll(4, 3), rolled.roll());
        assertEquals(8, rolled.roll().steps(), "4 x (3 - 1) = 8 (FR-09)");

        Recorder hard = new Recorder();
        Game h = game(Difficulty.HARD, new UltraBoostDice(fixed(6, 5), fixed(6, 6)));
        h.addListener(hard);
        h.roll(mor);
        assertEquals(new DiceRoll(5, 6), hard.first(Type.DICE_ROLLED).roll());
        assertEquals(25, hard.first(Type.DICE_ROLLED).roll().steps(), "5 x (6 - 1) = 25");
    }

    @Test
    @DisplayName("the turn changes only when another player is up: a 6 that rolls again is no turn change")
    void turnChanges() {
        Game g = easy(3, 6, 6);
        Recorder r = new Recorder();
        g.addListener(r);
        g.roll(mor);
        assertEquals(List.of(Type.DICE_ROLLED, Type.TURN_CHANGED), r.types(), "a 3 with every piece home: turn passes");
        GameEvent turn = r.first(Type.TURN_CHANGED);
        assertSame(noy, turn.player());
        assertSame(noy, g.getCurrentPlayer(), "the listener is told after the turn really changed");

        r.events.clear();
        g.roll(noy);
        assertEquals(List.of(Type.DICE_ROLLED), r.types(), "a 6 asks to bring a piece out");
        Piece out = noy.getPiece(1);
        g.move(noy, moveOf(g, out));
        assertEquals(List.of(Type.DICE_ROLLED, Type.PIECE_MOVED), r.types(), "leaving the castle on a 6, then roll again");
        assertEquals(MoveCause.ROLL, r.events.get(1).cause());
        assertTrue(r.events.get(1).move().leavesCastle());
        assertSame(noy, g.getCurrentPlayer());
    }

    // ---------------------------------------------------------------- captures

    @Test
    @DisplayName("a capture by a roll's move: moved, then captured, then the turn passes, with the victim already in its castle")
    void captureByMove() {
        Game g = easy(4);
        Piece mine = put(mor, 1, 12);
        Piece theirs = putOnGreenStep(g, noy, 1, 16);
        Recorder r = new Recorder();
        boolean[] castleWhenTold = new boolean[1];
        g.addListener(r);
        g.addListener(e -> {
            if (e.type() == Type.PIECE_CAPTURED) {
                castleWhenTold[0] = e.piece().isInCastle();
            }
        });
        g.roll(mor);
        g.move(mor, moveOf(g, mine));
        assertEquals(List.of(Type.DICE_ROLLED, Type.PIECE_MOVED, Type.PIECE_CAPTURED, Type.TURN_CHANGED), r.types());
        GameEvent captured = r.first(Type.PIECE_CAPTURED);
        assertSame(mor, captured.player(), "the capturer");
        assertSame(theirs, captured.piece(), "the captured piece");
        assertSame(mine, captured.by(), "the piece that captured it");
        assertTrue(castleWhenTold[0], "listeners read the game after the capture");
        assertEquals(new Move(mine, 12, 16), r.first(Type.PIECE_MOVED).move());
    }

    @Test
    @DisplayName("a piece sent back that lands on a lone opponent captures it, and that is told too (FR-26)")
    void captureByMovingBack() {
        Game g = easy(4);
        Piece mine = put(mor, 1, 10);
        Piece theirs = putOnGreenStep(g, noy, 1, 7);
        Recorder r = new Recorder();
        g.addListener(r);
        g.moveBackward(mine, 3);
        assertEquals(List.of(Type.PIECE_MOVED, Type.PIECE_CAPTURED), r.types());
        assertEquals(MoveCause.BACKWARD, r.events.get(0).cause());
        assertSame(theirs, r.events.get(1).piece());
    }

    @Test
    @DisplayName("a question square: the move, then the question; the answer, then its move and the capture it causes (FR-29)")
    void captureByAnswer() {
        Game g = game(Difficulty.MEDIUM, new BoostDice(fixed(6, 2), fixed(3, 2)));
        Board b = g.getBoard();
        int q = -1;
        int steps = 0;
        for (int s = 3; s < b.stepsToArrow(PlayerColor.GREEN) - 4 && q < 0; s++) {
            Square sq = b.squareAt(PlayerColor.GREEN, s);
            if (sq.getType() != SquareType.QUESTION) {
                continue;
            }
            int n = Game.questionSteps(sq.getQuestionLevel());
            Square target = b.squareAt(PlayerColor.GREEN, s + n);
            if (b.squareAt(PlayerColor.GREEN, s - 1).isNormal() && b.squareAt(PlayerColor.GREEN, s - 2).isNormal()
                    && target.isNormal() && b.getRoute(PlayerColor.YELLOW).contains(target)) {
                q = s;
                steps = n;
            }
        }
        assertTrue(q > 0, "test setup: the seed 1 Medium board has a question square with a plain square after it");
        Difficulty level = b.squareAt(PlayerColor.GREEN, q).getQuestionLevel();
        g.useQuestions(List.of(new Question(1, "Which?", level, List.of("a", "b", "c", "d"), 2)));
        Piece mine = put(mor, 1, q - 2);
        Piece theirs = putOnGreenStep(g, noy, 1, q + steps);
        Recorder r = new Recorder();
        g.addListener(r);

        g.roll(mor);
        g.move(mor, moveOf(g, mine));
        assertEquals(List.of(Type.DICE_ROLLED, Type.PIECE_MOVED, Type.QUESTION_ASKED), r.types());
        GameEvent asked = r.first(Type.QUESTION_ASKED);
        assertSame(mor, asked.player());
        assertSame(mine, asked.piece());
        assertEquals(level, asked.question().level(), "the square's level (FR-28)");

        r.events.clear();
        AnswerResult result = g.answer(mor, 2);
        assertEquals(List.of(Type.QUESTION_ANSWERED, Type.PIECE_MOVED, Type.PIECE_CAPTURED, Type.TURN_CHANGED), r.types());
        assertSame(result, r.first(Type.QUESTION_ANSWERED).answer());
        assertTrue(r.first(Type.QUESTION_ANSWERED).answer().correct());
        assertEquals(MoveCause.ANSWER_FORWARD, r.first(Type.PIECE_MOVED).cause());
        assertEquals(new Move(mine, q, q + steps), r.first(Type.PIECE_MOVED).move());
        GameEvent captured = r.first(Type.PIECE_CAPTURED);
        assertSame(theirs, captured.piece());
        assertSame(mine, captured.by());
        assertSame(mor, captured.player());
        assertTrue(theirs.isInCastle());
    }

    @Test
    @DisplayName("a question square with no question of its level is told, and the game goes on (FR-32)")
    void noQuestion() {
        Game g = game(Difficulty.MEDIUM, new BoostDice(fixed(6, 2), fixed(3, 2)));
        Board b = g.getBoard();
        int q = 3;
        while (b.squareAt(PlayerColor.GREEN, q).getType() != SquareType.QUESTION
                || !b.squareAt(PlayerColor.GREEN, q - 1).isNormal() || !b.squareAt(PlayerColor.GREEN, q - 2).isNormal()) {
            q++;
        }
        g.useQuestions(List.of());
        Piece mine = put(mor, 1, q - 2);
        Recorder r = new Recorder();
        g.addListener(r);
        g.roll(mor);
        g.move(mor, moveOf(g, mine));
        assertEquals(List.of(Type.DICE_ROLLED, Type.PIECE_MOVED, Type.NO_QUESTION, Type.TURN_CHANGED), r.types());
        assertEquals(b.squareAt(PlayerColor.GREEN, q).getQuestionLevel(), r.first(Type.NO_QUESTION).level());
        assertNull(g.getPendingQuestion());
    }

    // ---------------------------------------------------------------- finishing

    @Test
    @DisplayName("the last piece home: piece home, player finished in 1st place, and with one player left the game is over")
    void finishAndGameOver() {
        Game g = easy(3);
        int finish = g.getBoard().stepsToFinish(PlayerColor.GREEN);
        for (int i = 1; i <= 3; i++) {
            put(mor, i, finish).reachHome();
        }
        Piece last = put(mor, 4, finish - 3);
        Recorder r = new Recorder();
        g.addListener(r);
        g.roll(mor);
        g.move(mor, moveOf(g, last));
        assertEquals(List.of(Type.DICE_ROLLED, Type.PIECE_MOVED, Type.PIECE_HOME, Type.PLAYER_FINISHED, Type.GAME_OVER),
                r.types());
        assertSame(last, r.first(Type.PIECE_HOME).piece());
        assertEquals(1, r.first(Type.PLAYER_FINISHED).place());
        assertSame(mor, r.first(Type.PLAYER_FINISHED).player());
        assertTrue(g.isOver(), "told after the game is over");
    }

    // ---------------------------------------------------------------- edge cases

    @Test
    @DisplayName("a listener that rolls while it is being told: the new roll's events wait, so every listener hears one order")
    void nestedRollKeepsOneOrder() {
        Game g = easy(3, 3);
        List<String> heard = new ArrayList<>();
        boolean[] rolled = new boolean[1];
        // A rolls for Noy as soon as it hears the turn pass to Noy, before B and C have heard that turn change
        GameListener a = e -> {
            heard.add("A " + e.type() + " " + e.player().getName());
            if (e.type() == Type.TURN_CHANGED && e.player() == noy && !rolled[0]) {
                rolled[0] = true;
                g.roll(noy);
            }
        };
        GameListener b = e -> heard.add("B " + e.type() + " " + e.player().getName());
        GameListener c = e -> heard.add("C " + e.type() + " " + e.player().getName());
        g.addListener(a);
        g.addListener(b);
        g.addListener(c);

        g.roll(mor);

        assertTrue(rolled[0], "test setup: the nested roll happened");
        assertEquals(List.of(
                "A DICE_ROLLED Mor", "B DICE_ROLLED Mor", "C DICE_ROLLED Mor",
                "A TURN_CHANGED Noy", "B TURN_CHANGED Noy", "C TURN_CHANGED Noy",
                "A DICE_ROLLED Noy", "B DICE_ROLLED Noy", "C DICE_ROLLED Noy",
                "A TURN_CHANGED Mor", "B TURN_CHANGED Mor", "C TURN_CHANGED Mor"), heard,
                "each event reaches every listener before the next one, and the nested roll comes after Mor's events");
        assertSame(mor, g.getCurrentPlayer(), "both 3s passed the turn");
    }

    /** What a listener that breaks the {@link GameListener} rule throws. */
    private static class ListenerFailure extends RuntimeException {
        ListenerFailure() {
            super("listener failed");
        }
    }

    @Test
    @DisplayName("a listener that throws does not stop the others: every listener hears every event in order, then the exception reaches the caller (D4)")
    void throwingListener() {
        Game g = easy(3, 3);
        List<Type> first = new ArrayList<>();
        ListenerFailure thrown = new ListenerFailure();
        GameListener thrower = e -> {
            first.add(e.type());
            if (e.type() == Type.DICE_ROLLED) {
                throw thrown;
            }
        };
        Recorder second = new Recorder();
        g.addListener(thrower);
        g.addListener(second);

        ListenerFailure caught = assertThrows(ListenerFailure.class, () -> g.roll(mor),
                "the exception still reaches the caller of roll(), so the bug is not hidden");
        assertSame(thrown, caught, "it is the listener's own exception");
        assertEquals(List.of(Type.DICE_ROLLED, Type.TURN_CHANGED), first,
                "the thrower is still told the events after the one it threw on");
        assertEquals(List.of(Type.DICE_ROLLED, Type.TURN_CHANGED), second.types(),
                "the second listener hears the whole action, so its screen stays in step with the game");
        assertSame(noy, g.getCurrentPlayer(), "the roll itself is done: the 3 with every piece home passed the turn");

        g.removeListener(thrower);
        g.roll(noy);
        assertEquals(List.of(Type.DICE_ROLLED, Type.TURN_CHANGED, Type.DICE_ROLLED, Type.TURN_CHANGED),
                second.types(), "the next action is told normally and nothing is sent twice");
    }

    @Test
    @DisplayName("two listeners that throw: the first exception reaches the caller with the later one suppressed, and the listener between them hears everything (D4)")
    void twoThrowingListeners() {
        Game g = easy(3, 3);
        ListenerFailure early = new ListenerFailure();
        ListenerFailure late = new ListenerFailure();
        Recorder middle = new Recorder();
        g.addListener(e -> {
            if (e.type() == Type.DICE_ROLLED) {
                throw early;
            }
        });
        g.addListener(middle);
        g.addListener(e -> {
            if (e.type() == Type.TURN_CHANGED) {
                throw late;
            }
        });

        ListenerFailure caught = assertThrows(ListenerFailure.class, () -> g.roll(mor));
        assertSame(early, caught, "the first failure in event order is the one thrown");
        assertEquals(List.of(late), List.of(caught.getSuppressed()), "the later failure is attached, not lost");
        assertEquals(List.of(Type.DICE_ROLLED, Type.TURN_CHANGED), middle.types(),
                "the listener between them hears both events");
    }

    @Test
    @DisplayName("a listener that throws while another one rolls inside the delivery: one global order is kept for everyone (D4)")
    void throwingListenerKeepsTheNestedOrder() {
        Game g = easy(3, 3);
        List<String> heard = new ArrayList<>();
        boolean[] rolled = new boolean[1];
        GameListener a = e -> {
            heard.add("A " + e.type() + " " + e.player().getName());
            if (e.type() == Type.TURN_CHANGED && e.player() == noy && !rolled[0]) {
                rolled[0] = true;
                g.roll(noy);
            }
        };
        GameListener b = e -> {
            heard.add("B " + e.type() + " " + e.player().getName());
            throw new ListenerFailure();
        };
        g.addListener(a);
        g.addListener(b);

        assertThrows(ListenerFailure.class, () -> g.roll(mor));
        assertEquals(List.of(
                "A DICE_ROLLED Mor", "B DICE_ROLLED Mor",
                "A TURN_CHANGED Noy", "B TURN_CHANGED Noy",
                "A DICE_ROLLED Noy", "B DICE_ROLLED Noy",
                "A TURN_CHANGED Mor", "B TURN_CHANGED Mor"), heard,
                "every event reaches both listeners, and the nested roll still comes after Mor's events");
        assertSame(mor, g.getCurrentPlayer(), "both 3s passed the turn");
    }
}
