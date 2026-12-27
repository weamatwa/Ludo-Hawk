package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.flow.TurnFlow;
import Controller.record.Decision;
import Controller.record.Recording;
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

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** What the game screen says while somebody at another computer makes their choice. */
class OnlineWaitTest {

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

        /** Everybody but {@code own} plays at another computer. */
        void open(Recording rec, PlayerColor own) {
            Game game = rec.replay(rec.size(), time, new Controller.record.ScriptedRandom(rec.table().seed()),
                    new Controller.record.ScriptedRandom(TableSetup.surpriseSeed(rec.table().seed())));
            Map<PlayerColor, String> remote = new EnumMap<>(PlayerColor.class);
            rec.table().seats().stream().filter(s -> s.color() != own).forEach(s -> remote.put(s.color(), "online"));
            director.start(game, new Recording(rec.table(), rec.decisions()), Map.of(), 1, Map.of(), Map.of(),
                    Map.of(), new GameDirector.Link(remote, (i, d) -> { }, seat -> { }));
        }

        void pass(double seconds) {
            for (double s = 0; s < seconds; s += 0.5) {
                director.countDown();
            }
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

    private static final TableSetup TABLE = new TableSetup(5, Difficulty.MEDIUM, SEATS, BuiltInQuestions.all());

    private static Recording until(Predicate<Game> stop) {
        for (long seed = 1; seed < 500; seed++) {
            Recording rec = new Recording(new TableSetup(seed, Difficulty.MEDIUM, SEATS, BuiltInQuestions.all()));
            Game g = rec.table().newGame(Recording.FIXED_CLOCK);
            for (int i = 0; i < 60 && !stop.test(g); i++) {
                Decision d = switch (g.getPhase()) {
                    case ROLL -> new Decision.Roll();
                    case MOVE -> Decision.MovePiece.of(g.getLegalMoves().get(0));
                    default -> null;
                };
                if (d == null) {
                    break;
                }
                d.applyTo(g);
                rec.add(d);
            }
            if (stop.test(g)) {
                return rec;
            }
        }
        throw new AssertionError("no such game");
    }

    @Test
    @DisplayName("after a few seconds the screen says who is thinking and how long they have")
    void countdown() throws Exception {
        onScreen(() -> {
            Table t = new Table();
            Recording rec = new Recording(TABLE);
            Game g = TABLE.newGame(Recording.FIXED_CLOCK);
            String name = g.getActingPlayer().getName();
            PlayerColor other = g.getPlayers().stream().map(Model.Player::getColor)
                    .filter(c -> c != g.getActingPlayer().getColor()).findFirst().orElseThrow();
            t.open(rec, other);
            t.pass(2);
            assertFalse(t.shows("is thinking"), "a quick choice needs no words");
            t.pass(8);
            assertTrue(t.shows(name + " is thinking  ·  50 s"), t.texts().toString());
            t.pass(60);
            assertTrue(t.texts().contains(name + " is thinking"), "their computer ends the turn, not this one");
            assertEquals(0, t.director.flow().recording().size(), "nothing was played for them");
            t.director.stop();
        });
    }

    @Test
    @DisplayName("their question card shows the time too")
    void question() throws Exception {
        onScreen(() -> {
            Recording rec = until(g -> g.getPhase() == TurnPhase.ANSWER);
            Game g = rec.table().newGame(Recording.FIXED_CLOCK);
            rec.decisions().forEach(d -> d.applyTo(g));
            PlayerColor other = g.getPlayers().stream().map(Model.Player::getColor)
                    .filter(c -> c != g.getActingPlayer().getColor()).findFirst().orElseThrow();
            Table t = new Table();
            t.open(rec, other);
            t.pass(10);
            assertTrue(t.texts().contains("Thinking…  ·  50 s"), t.texts().toString());
            t.director.stop();
        });
    }

    @Test
    @DisplayName("the player at this computer sees their own turn clock, not the wait")
    void ownTurn() throws Exception {
        onScreen(() -> {
            Table t = new Table();
            t.open(new Recording(TABLE), TABLE.newGame(Recording.FIXED_CLOCK).getActingPlayer().getColor());
            t.pass(10);
            assertFalse(t.shows("is thinking"), t.texts().toString());
            assertEquals(50, t.director.secondsLeft());
            t.director.stop();
        });
    }
}
