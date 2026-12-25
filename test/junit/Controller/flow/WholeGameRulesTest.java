package Controller.flow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.Difficulty;
import Model.Game;
import Model.GameEvent;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.Surprise;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Whole seeded games of the Skybound turn flow against the plain model, with the two team rules that are easiest to
 * break: D1 (a pushed piece sets off its square, and its owner plays it) and D5 (lose a turn after a 6 cancels the
 * extra roll only).
 */
class WholeGameRulesTest {

    private static final int SEEDS = 10;

    /** Everything an event says, as text, so two games with different piece objects can be compared. */
    private static String text(GameEvent e) {
        return e.type() + " " + (e.player() == null ? "-" : e.player().getName()) + " " + piece(e.piece()) + " by "
                + piece(e.by()) + " " + e.roll() + " " + move(e.move()) + " " + e.cause() + " "
                + (e.question() == null ? "-" : e.question().text()) + " "
                + (e.answer() == null ? "-" : e.answer().chosen() + "" + e.answer().correct()) + " " + e.place() + " "
                + e.surprise();
    }

    private static String piece(Piece p) {
        return p == null ? "-" : p.getColor() + "" + p.getNumber();
    }

    private static String move(Move m) {
        return m == null ? "-" : piece(m.piece()) + ":" + m.from() + ">" + m.to();
    }

    /** Plays a game with the model's own methods only, as the classic screens do; no flow, no recording. */
    private static void playPlainModel(Game g, Random policy) {
        while (!g.isOver()) {
            Player p = g.getActingPlayer();
            switch (g.getPhase()) {
                case ROLL -> g.roll(p);
                case MOVE -> g.move(p, g.getLegalMoves().get(policy.nextInt(g.getLegalMoves().size())));
                case ANSWER -> g.answer(p, policy.nextInt(4));
                case SURPRISE -> {
                    List<Piece> pieces = g.getMovableOpponentPieces();
                    if (pieces.isEmpty()) {
                        g.takeSurprise(p);
                    } else {
                        g.moveOpponentBack(p, pieces.get(policy.nextInt(pieces.size())));
                    }
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("whole games through the flow equal the plain model event by event, also with pushed pieces (D1)")
    void matchesPlainModel(Difficulty level) {
        int pushed = 0;
        int lostTurns = 0;
        for (long seed = 1; seed <= SEEDS; seed++) {
            for (int players = 2; players <= 4; players++) {
                String name = level + " seed " + seed + " players " + players;
                TableSetup table = FlowTestKit.table(seed, level, players);

                Game viaFlow = table.newGame(Recording.FIXED_CLOCK);
                List<String> flowEvents = new ArrayList<>();
                viaFlow.addListener(e -> flowEvents.add(text(e)));
                TurnFlow flow = new TurnFlow(viaFlow, new Recording(table), new FlowTestKit.RecordingStage());
                Random flowPolicy = new Random(seed);
                flow.watchPrompts(p -> FlowTestKit.answer(flow, p, flowPolicy));
                flow.begin();

                Game plain = table.newGame(Recording.FIXED_CLOCK);
                List<String> plainEvents = new ArrayList<>();
                int[] seen = new int[2];
                plain.addListener(e -> {
                    plainEvents.add(text(e));
                    if (e.type() == GameEvent.Type.QUESTION_ASKED && e.player() != plain.getCurrentPlayer()) {
                        seen[0]++;
                    }
                    if (e.surprise() == Surprise.LOSE_TURN) {
                        seen[1]++;
                    }
                });
                playPlainModel(plain, new Random(seed));

                assertEquals(plainEvents, flowEvents, name);
                assertEquals(FlowTestKit.positions(plain), FlowTestKit.positions(viaFlow), name);
                assertEquals(plain.getResult().standings().stream().map(Player::getName).toList(),
                        viaFlow.getResult().standings().stream().map(Player::getName).toList(), name);
                pushed += seen[0];
                lostTurns += seen[1];
            }
        }
        if (level == Difficulty.EASY) {
            assertEquals(0, pushed + lostTurns, "Easy has no question or surprise squares");
        } else {
            assertTrue(pushed > 0, "no game had a pushed piece on a question square, so D1 was not checked");
            assertTrue(lostTurns > 0, "no game had a lost turn, so D5 was not checked");
        }
    }

    /**
     * Follows one game from outside: whether the 6 of the player whose turn it is still gives another roll, and who has
     * a turn to lose. It is worked out from the events and decisions alone, not asked from the model.
     */
    private static final class TurnWatcher {
        final Game game;
        final FlowTestKit.RecordingStage stage = new FlowTestKit.RecordingStage();
        final Set<Player> toSkip = new HashSet<>();
        boolean sixOwed;
        boolean specialRoll;
        /** A pushed piece's surprise pushed another piece: too deep for this simple follower, so it stops looking. */
        boolean tooDeep;
        Player pusher;
        Player cancelled;
        int afterSix;
        int withoutSix;
        int skipped;
        int rollKeptForPusher;

        TurnWatcher(TableSetup table, long policySeed) {
            game = table.newGame(Recording.FIXED_CLOCK);
            TurnFlow flow = new TurnFlow(game, new Recording(table), stage);
            Random policy = new Random(policySeed);
            game.addListener(this::event);
            flow.watchDecisions(this::decision);
            flow.watchPrompts(p -> {
                prompt(p);
                FlowTestKit.answer(flow, p, policy);
            });
            flow.begin();
            assertTrue(game.isOver());
        }

        private void event(GameEvent e) {
            if (tooDeep) {
                return;
            }
            switch (e.type()) {
                case DICE_ROLLED -> {
                    if (pusher == null) {
                        sixOwed = e.roll().isSix() || specialRoll && sixOwed;
                    }
                    specialRoll = false;
                }
                case TURN_SKIPPED -> {
                    assertTrue(toSkip.remove(e.player()), e.player() + " lost a turn that was not taken from them");
                    skipped++;
                }
                case TURN_CHANGED -> assertFalse(toSkip.contains(e.player()), "the lost turn was not skipped");
                default -> {
                    // nothing about whose turn it is
                }
            }
        }

        private void decision(Decision d) {
            if (tooDeep) {
                return;
            }
            boolean own = game.getActingPlayer() == game.getCurrentPlayer();
            if (d instanceof Decision.PickOpponent) {
                if (!own) {
                    tooDeep = true;
                } else {
                    pusher = game.getCurrentPlayer(); // cleared at the next prompt if the square does nothing
                }
            } else if (d instanceof Decision.TakeSurprise) {
                Surprise s = game.getPendingSurprise();
                if (s == Surprise.ULTRA_BOOST_ROLL) {
                    specialRoll = own;
                } else if (s == Surprise.LOSE_TURN) {
                    if (own && sixOwed) {
                        cancelled = game.getCurrentPlayer();
                        sixOwed = false;
                        afterSix++;
                    } else {
                        toSkip.add(game.getActingPlayer());
                        withoutSix++;
                    }
                }
            }
        }

        private void prompt(Prompt p) {
            if (tooDeep || p instanceof Prompt.Over) {
                return;
            }
            if (cancelled != null) {
                assertInstanceOf(Prompt.Roll.class, p);
                assertNotSame(cancelled, ((Prompt.Roll) p).player(), "the extra roll must be gone");
                assertEquals(toSkip.contains(cancelled), game.losesNextTurn(cancelled),
                        "the next turn must not be lost as well");
                assertTrue(stage.beats.stream().anyMatch(b -> b instanceof Beat.Notice n && n.player() == cancelled
                        && n.text().equals("The extra roll for the 6 is lost")));
                cancelled = null;
            }
            if (pusher != null && game.getActingPlayer() == game.getCurrentPlayer()) {
                if (sixOwed && !pusher.isFinished()) {
                    assertInstanceOf(Prompt.Roll.class, p);
                    assertSame(pusher, ((Prompt.Roll) p).player(), "a pushed piece must not cost the pusher's 6");
                    rollKeptForPusher++;
                }
                pusher = null;
            }
        }
    }

    @Test
    @DisplayName("lose a turn after a 6 takes only the extra roll, without a 6 exactly one turn (D5), and the 6 of "
            + "who pushed a piece is kept (D1)")
    void lostTurnsInWholeGames() {
        int afterSix = 0;
        int withoutSix = 0;
        int skipped = 0;
        int kept = 0;
        for (Difficulty level : List.of(Difficulty.MEDIUM, Difficulty.HARD)) {
            for (long seed = 1; seed <= 4 * SEEDS; seed++) {
                TurnWatcher w = new TurnWatcher(FlowTestKit.table(seed, level, 3), seed * 7);
                afterSix += w.afterSix;
                withoutSix += w.withoutSix;
                skipped += w.skipped;
                kept += w.rollKeptForPusher;
            }
        }
        assertTrue(afterSix > 0, "no lost turn came after a 6");
        assertTrue(withoutSix > 0, "no lost turn came without a 6");
        assertTrue(skipped > 0, "no turn was skipped");
        assertTrue(kept > 0, "nobody pushed a piece after a 6");
    }
}
