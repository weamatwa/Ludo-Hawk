package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.flow.TurnFlow;
import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.SaveFile;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.GameResult;
import Model.ManualClock;
import Model.PlayerColor;
import Model.TurnPhase;
import View.skybound.app.GameScreen;
import View.skybound.app.SkyboundShell;
import View.skybound.app.SoundBank;
import View.skybound.app.ViewSettings;
import View.skybound.art.SkyboundArt;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The real game screen when a saved game goes on, when a game is paused and when one is replayed. */
class SavedTurnTest {

    /** The screens need JavaFX running; no window is shown. Without a screen these tests are skipped. */
    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException running) {
            return; // another test has started it
        } catch (UnsupportedOperationException | UnsatisfiedLinkError noScreen) {
            Assumptions.abort("no JavaFX here");
        }
        Platform.setImplicitExit(false);
    }

    private interface Check {
        void run() throws Exception;
    }

    private static void onScreen(Check check) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                check.run();
                done.complete(null);
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        try {
            done.get(60, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            if (e.getCause() instanceof AssertionError failed) {
                throw failed;
            }
            throw e;
        }
    }

    /** A game on its screen, with a clock moved by hand. */
    private static final class Table {
        final ManualClock time = new ManualClock();
        final GameScreen screen;
        final GameDirector director;

        Table() {
            SkyboundArt art = new SkyboundArt();
            ViewSettings settings = ViewSettings.defaults();
            SoundBank sound = new SoundBank();
            sound.setEnabled(false);
            screen = new GameScreen(art, sound, () -> settings);
            director = new GameDirector(screen, new SkyboundShell(art, () -> settings), sound, () -> settings,
                    new GameDirector.Exit() {
                        @Override
                        public void over(TurnFlow flow, GameResult result) {
                        }

                        @Override
                        public void left(TurnFlow flow, boolean save) {
                        }
                    });
        }

        void open(Recording rec) {
            Game game = rec.replay(rec.size(), time, new Controller.record.ScriptedRandom(rec.table().seed()),
                    new Controller.record.ScriptedRandom(TableSetup.surpriseSeed(rec.table().seed())));
            director.start(game, new Recording(rec.table(), rec.decisions()), Map.of(), 1);
        }

        List<String> texts() {
            List<String> out = new ArrayList<>();
            collect(screen, out);
            return out;
        }

        private static void collect(Node n, List<String> out) {
            if (n instanceof Label l) {
                out.add(l.getText());
            }
            if (n instanceof Parent p) {
                p.getChildrenUnmodifiable().forEach(c -> collect(c, out));
            }
        }

        boolean shows(String part) {
            return texts().stream().anyMatch(t -> t != null && t.contains(part));
        }
    }

    private static final List<TableSetup.Seat> SEATS = List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
            new TableSetup.Seat("Omer", PlayerColor.YELLOW), new TableSetup.Seat("Lior", PlayerColor.BLUE),
            new TableSetup.Seat("Yael", PlayerColor.RED));

    private static TableSetup ranked() {
        return TableSetup.ranked(5, Difficulty.MEDIUM, SEATS, BuiltInQuestions.all(), false, 0);
    }

    /** A game that waits for a move: somebody has rolled and not moved yet. */
    private static Recording rolled(TableSetup table) {
        Recording rec = new Recording(table);
        Game g = table.newGame(Recording.FIXED_CLOCK);
        while (g.getPhase() != TurnPhase.MOVE) {
            assertEquals(TurnPhase.ROLL, g.getPhase());
            Decision d = new Decision.Roll();
            d.applyTo(g);
            rec.add(d);
        }
        return rec;
    }

    @Test
    @DisplayName("a game saved after the roll shows that roll again")
    void rollIsBack() throws Exception {
        onScreen(() -> {
            for (Difficulty level : Difficulty.values()) {
                Recording rec = rolled(new TableSetup(5, level, SEATS, BuiltInQuestions.all()));
                Table t = new Table();
                t.open(rec);
                Game g = t.director.flow().game();
                boolean onlyOut = g.getLegalMoves().stream().allMatch(Model.Move::leavesCastle);
                String line = GameScreen.castleText(g.getLastRoll(), onlyOut);
                assertTrue(t.shows(line), level + ": " + line + " in " + t.texts());
                assertEquals(g.getLastRoll(), t.screen.shownRoll(), level + ": on the dice");
                t.director.stop();
            }
        });
    }

    @Test
    @DisplayName("a game saved before the roll has blank dice")
    void nothingRolled() throws Exception {
        onScreen(() -> {
            Table t = new Table();
            t.open(new Recording(ranked()));
            assertEquals(null, t.screen.shownRoll());
            t.director.stop();
        });
    }

    @Test
    @DisplayName("the turn clock goes on with the seconds that were left, never with more than a full turn")
    void secondsLeft() throws Exception {
        onScreen(() -> {
            Table t = new Table();
            t.open(rolled(ranked()));
            double full = t.director.secondsLeft();
            assertTrue(full > 20, "a full turn: " + full);
            t.director.setSecondsLeft(12.5);
            assertEquals(12.5, t.director.secondsLeft());
            assertTrue(t.shows("13 s"), t.texts().toString());
            t.director.setSecondsLeft(SaveFile.FULL_TURN);
            assertEquals(12.5, t.director.secondsLeft(), "an old save says nothing");
            t.director.setSecondsLeft(9999);
            assertEquals(full, t.director.secondsLeft());
            t.director.stop();
            assertEquals(SaveFile.FULL_TURN, t.director.secondsLeft(), "nobody chooses now");
        });
    }

    @Test
    @DisplayName("a game without a turn clock saves no seconds")
    void noTurnClock() throws Exception {
        onScreen(() -> {
            Table t = new Table();
            t.open(rolled(new TableSetup(5, Difficulty.EASY, SEATS, BuiltInQuestions.all())));
            assertEquals(SaveFile.FULL_TURN, t.director.secondsLeft());
            t.director.stop();
        });
    }

    @Test
    @DisplayName("the game's time stands still during a pause")
    void pause() throws Exception {
        onScreen(() -> {
            Table t = new Table();
            t.open(new Recording(ranked()));
            Game g = t.director.flow().game();
            t.time.advance(Duration.ofSeconds(97));
            t.director.setPaused(true);
            t.time.advance(Duration.ofSeconds(20));
            assertEquals(Duration.ofSeconds(97), g.getElapsed());
            t.director.setPaused(true); // a second sheet over the first
            t.time.advance(Duration.ofSeconds(20));
            t.director.setPaused(false);
            t.time.advance(Duration.ofSeconds(3));
            assertEquals(Duration.ofSeconds(100), g.getElapsed());
            t.director.stop();
        });
    }

    @Test
    @DisplayName("a replay shows the level and no time, the next game shows its time again")
    void replay() throws Exception {
        onScreen(() -> {
            Table t = new Table();
            Recording rec = rolled(new TableSetup(5, Difficulty.EASY, SEATS, BuiltInQuestions.all()));
            t.director.setTimeKnown(false);
            t.open(rec);
            assertTrue(t.texts().contains("EASY"), t.texts().toString());
            assertFalse(t.shows("00:00:"), t.texts().toString());
            t.director.setTimeKnown(true);
            t.open(rec);
            assertTrue(t.shows("EASY  ·  00:00:00"), t.texts().toString());
            t.director.stop();
        });
    }
}
