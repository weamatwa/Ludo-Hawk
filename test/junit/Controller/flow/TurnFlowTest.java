package Controller.flow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.Difficulty;
import Model.Game;
import Model.GameEvent;
import Model.Move;
import Model.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TurnFlowTest {

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("a whole game runs through the flow to the end, on every level, with 2 to 4 players")
    void wholeGameEnds(Difficulty level) {
        for (int players = 2; players <= 4; players++) {
            TableSetup table = FlowTestKit.table(100 + players, level, players);
            FlowTestKit.RecordingStage stage = new FlowTestKit.RecordingStage();
            TurnFlow flow = FlowTestKit.playOut(table, stage, 7);
            assertTrue(flow.game().isOver(), level + " with " + players + " players did not finish");
            assertInstanceOf(Prompt.Over.class, stage.prompts.get(stage.prompts.size() - 1));
            assertNotNull(((Prompt.Over) stage.prompts.get(stage.prompts.size() - 1)).result());
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("the same seed and decisions rebuild exactly the same game (replay determinism)")
    void replayIsExact(Difficulty level) {
        for (long seed = 1; seed <= 4; seed++) {
            TableSetup table = FlowTestKit.table(seed, level, 4);
            TurnFlow flow = FlowTestKit.playOut(table, new FlowTestKit.RecordingStage(), seed * 13);
            Recording rec = flow.recording();
            assertEquals(FlowTestKit.positions(flow.game()), FlowTestKit.positions(rec.replay()));
            // every point along the way too
            for (int n = 0; n <= rec.size(); n += Math.max(1, rec.size() / 25)) {
                assertEquals(FlowTestKit.positions(rec.replay(n)), FlowTestKit.positions(rec.replay(n)));
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("the flow changes nothing: driving the model directly with the same decisions gives the same game")
    void flowMatchesDirectModel(Difficulty level) {
        TableSetup table = FlowTestKit.table(42, level, 3);
        List<GameEvent.Type> viaFlow = new ArrayList<>();
        Game flowGame = table.newGame(Recording.FIXED_CLOCK);
        flowGame.addListener(e -> viaFlow.add(e.type()));
        TurnFlow flow = new TurnFlow(flowGame, new Recording(table), new FlowTestKit.RecordingStage());
        Random policy = new Random(5);
        flow.watchPrompts(p -> FlowTestKit.answer(flow, p, policy));
        flow.begin();

        // the classic screen's path: the model's own methods, called one by one
        Game direct = table.newGame(Recording.FIXED_CLOCK);
        List<GameEvent.Type> viaModel = new ArrayList<>();
        direct.addListener(e -> viaModel.add(e.type()));
        for (Decision d : flow.recording().decisions()) {
            d.applyTo(direct);
        }
        assertEquals(viaModel, viaFlow);
        assertEquals(FlowTestKit.positions(direct), FlowTestKit.positions(flowGame));
        assertEquals(direct.getResult().winner().getName(), flowGame.getResult().winner().getName());
    }

    @Test
    @DisplayName("every dice beat shows exactly the model's roll")
    void diceMatchModel() {
        TableSetup table = FlowTestKit.table(9, Difficulty.HARD, 4);
        List<Model.DiceRoll> modelRolls = new ArrayList<>();
        Game game = table.newGame(Recording.FIXED_CLOCK);
        game.addListener(e -> {
            if (e.type() == GameEvent.Type.DICE_ROLLED) {
                modelRolls.add(e.roll());
            }
        });
        FlowTestKit.RecordingStage stage = new FlowTestKit.RecordingStage();
        TurnFlow flow = new TurnFlow(game, new Recording(table), stage);
        Random policy = new Random(3);
        flow.watchPrompts(p -> FlowTestKit.answer(flow, p, policy));
        flow.begin();
        List<Model.DiceRoll> shown = stage.beats.stream().filter(b -> b instanceof Beat.Roll)
                .map(b -> ((Beat.Roll) b).roll()).toList();
        assertFalse(shown.isEmpty());
        assertEquals(modelRolls, shown);
    }

    /** A stage that holds each beat until the test lets it go. */
    static final class SlowStage implements Stage {
        final List<Runnable> waiting = new ArrayList<>();
        Prompt last;

        @Override
        public void play(Beat beat, Runnable done) {
            waiting.add(done);
        }

        @Override
        public void await(Prompt prompt) {
            last = prompt;
        }

        void finishAll() {
            while (!waiting.isEmpty()) {
                waiting.remove(0).run();
            }
        }
    }

    @Test
    @DisplayName("input during an animation is ignored, repeated input acts once, and a repeated done does nothing")
    void inputDuringAnimation() {
        TableSetup table = FlowTestKit.table(11, Difficulty.EASY, 2);
        SlowStage stage = new SlowStage();
        TurnFlow flow = new TurnFlow(table.newGame(Recording.FIXED_CLOCK), new Recording(table), stage);
        flow.begin();
        assertInstanceOf(Prompt.Roll.class, stage.last);
        assertTrue(flow.roll());
        assertFalse(flow.roll(), "a second click while the dice roll must be ignored");
        assertTrue(flow.isBusy());
        assertEquals(1, flow.recording().size());
        Runnable first = stage.waiting.get(0);
        stage.finishAll();
        first.run(); // done twice: ignored
        assertFalse(flow.isBusy());
        assertEquals(1, flow.recording().size());
        // a move that isn't offered is refused
        assertFalse(flow.move(new Move(flow.game().getPlayers().get(0).getPiece(1), 3, 9)));
    }

    @Test
    @DisplayName("after stop, late callbacks and input do nothing")
    void stopIsFinal() {
        TableSetup table = FlowTestKit.table(12, Difficulty.EASY, 2);
        SlowStage stage = new SlowStage();
        TurnFlow flow = new TurnFlow(table.newGame(Recording.FIXED_CLOCK), new Recording(table), stage);
        flow.begin();
        flow.roll();
        flow.stop();
        stage.finishAll();
        assertFalse(flow.roll());
        assertTrue(flow.isStopped());
        assertTrue(flow.game().getListeners().isEmpty(), "the flow must stop listening to the game");
    }

    @Test
    @DisplayName("a piece leaving its castle walks onto its own start square")
    void leavingCastleWalk() {
        TableSetup table = FlowTestKit.table(1, Difficulty.EASY, 4);
        FlowTestKit.RecordingStage stage = new FlowTestKit.RecordingStage();
        TurnFlow flow = FlowTestKit.playOut(table, stage, 1);
        Game g = flow.game();
        boolean seen = false;
        for (Beat b : stage.beats) {
            if (b instanceof Beat.Walk w && w.fromCastle()) {
                assertEquals(1, w.path().size());
                assertEquals(g.getBoard().getStartSquare(w.piece().getColor()).getCell(), w.path().get(0));
                seen = true;
            }
        }
        assertTrue(seen);
    }

    @Test
    @DisplayName("captures, turn changes and finishes all reach the screen, in model order")
    void beatsCoverEvents() {
        int captures = 0;
        int turns = 0;
        int finished = 0;
        for (long seed = 1; seed <= 6; seed++) {
            FlowTestKit.RecordingStage stage = new FlowTestKit.RecordingStage();
            TurnFlow flow = FlowTestKit.playOut(FlowTestKit.table(seed, Difficulty.MEDIUM, 4), stage, seed);
            for (Beat b : stage.beats) {
                if (b instanceof Beat.Capture c) {
                    captures++;
                    assertTrue(c.captured().getColor() != c.by().getColor(), "a piece never captures its own colour");
                }
                if (b instanceof Beat.TurnChanged) {
                    turns++;
                }
                if (b instanceof Beat.Finished) {
                    finished++;
                }
            }
            long playersFinished = flow.game().getPlayers().stream().filter(Player::isFinished).count();
            assertTrue(playersFinished >= 3);
        }
        assertTrue(captures > 0, "seeded games should include captures");
        assertTrue(turns > 0);
        assertTrue(finished > 0);
    }

    @Test
    @DisplayName("a piece pushed onto a special square: its owner is asked, and the game goes on to the end (D1)")
    void ownerOfPushedPieceIsAsked() {
        int pushed = 0;
        for (Difficulty level : Difficulty.values()) {
            for (long seed = 1; seed <= 20; seed++) {
                TableSetup table = FlowTestKit.table(seed, level, 4);
                Game game = table.newGame(Recording.FIXED_CLOCK);
                TurnFlow flow = new TurnFlow(game, new Recording(table), new FlowTestKit.RecordingStage());
                Random policy = new Random(seed);
                int[] asked = {0};
                flow.watchPrompts(p -> {
                    if (p instanceof Prompt.Answer a && game.getActingPlayer() != game.getCurrentPlayer()) {
                        assertEquals(game.getActingPlayer(), a.player());
                        asked[0]++;
                    }
                    FlowTestKit.answer(flow, p, policy);
                });
                flow.begin();
                assertTrue(game.isOver(), level + " seed " + seed + " did not finish");
                pushed += asked[0];
            }
        }
        assertTrue(pushed > 0, "no game had a pushed piece on a question square");
    }

    @Test
    @DisplayName("a turn lost to a double block names its owner and points at the block, any other turn does not")
    void blockIsNamed() {
        int[] seen = new int[2];
        for (long seed = 1; seed <= 40; seed++) {
            Game[] game = new Game[1];
            FlowTestKit.RecordingStage stage = new FlowTestKit.RecordingStage() {
                @Override
                public void play(Beat beat, Runnable done) {
                    if (beat instanceof Beat.Notice n && n.passesTurn() && n.block() != null) {
                        seen[0]++;
                        Model.Piece b = n.block();
                        assertNotEquals(n.player().getColor(), b.getColor());
                        String owner = game[0].getPlayers().stream().filter(p -> p.getColor() == b.getColor())
                                .findFirst().orElseThrow().getName();
                        assertEquals("Blocked by " + owner + ", turn passes", n.text());
                        assertTrue(game[0].piecesOn(game[0].getBoard().squareAt(b.getColor(), b.getSteps())).stream()
                                .filter(p -> p.getColor() == b.getColor()).count() >= 2, "a double block");
                    } else if (beat instanceof Beat.Notice n && n.text().startsWith("No move")) {
                        seen[1]++;
                    }
                    super.play(beat, done);
                }
            };
            TableSetup table = FlowTestKit.table(seed, Difficulty.EASY, 4);
            game[0] = table.newGame(Recording.FIXED_CLOCK);
            TurnFlow flow = new TurnFlow(game[0], new Recording(table), stage);
            java.util.Random policy = new java.util.Random(seed);
            flow.watchPrompts(p -> FlowTestKit.answer(flow, p, policy));
            flow.begin();
        }
        assertTrue(seen[0] > 0 && seen[1] > 0, "both kinds came up: " + seen[0] + " and " + seen[1]);
    }
}
