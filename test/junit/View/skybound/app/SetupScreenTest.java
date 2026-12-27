package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.Difficulty;
import View.skybound.app.SetupScreen.ModeChoice;
import View.skybound.app.SetupScreen.Seat;
import View.skybound.art.SkyboundArt;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** New Game: what it remembers, and when a message goes away. */
class SetupScreenTest {

    private static final Seat P = Seat.PERSON;
    private static final Seat NONE = Seat.EMPTY;
    private static final List<Seat> BIRDS = List.of(Seat.SPARROW, Seat.FALCON, Seat.OWL, Seat.HAWK);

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

    private static void with(java.util.function.Consumer<SetupScreen> check) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ViewSettings settings = ViewSettings.defaults();
                SetupScreen s = new SetupScreen(new SkyboundArt(), () -> settings);
                s.setModes(List.of(new ModeChoice("CLASSIC", "Classic", "", 2), new ModeChoice("TEAMS", "2v2", "", 4),
                        new ModeChoice(SetupScreen.RANKED, "Ranked", "", 4)));
                check.accept(s);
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

    private static <T extends Node> List<T> all(Node n, Class<T> type) {
        List<T> out = new ArrayList<>();
        if (type.isInstance(n)) {
            out.add(type.cast(n));
        }
        if (n instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(c -> out.addAll(all(c, type)));
        }
        return out;
    }

    /** The arrow for the next kind of player at this seat. */
    private static void next(SetupScreen s, int seat) {
        all(s, Button.class).stream().filter(b -> "Next kind of player".equals(b.getAccessibleText()))
                .toList().get(seat).fire();
    }

    /** The kinds of players that would play, without the empty seats. */
    private static List<Seat> players(SetupScreen s) {
        return s.choice().seats().stream().map(SetupScreen.SeatChoice::who).toList();
    }

    @Test
    @DisplayName("New Game keeps the computer player of the last game, also after Watch a Game")
    void keepsSeats() throws Exception {
        with(s -> {
            s.newGame();
            assertEquals(List.of(P, P), players(s), "the first time");
            s.preset(List.of(P, Seat.SPARROW, NONE, NONE));
            s.newGame();
            assertEquals(List.of(P, Seat.SPARROW), players(s));
            s.preset(BIRDS);
            assertTrue(s.isWatching());
            assertEquals(BIRDS, players(s));
            s.preset(BIRDS); // watched twice
            s.newGame();
            assertFalse(s.isWatching());
            assertEquals(List.of(P, Seat.SPARROW), players(s));
        });
    }

    @Test
    @DisplayName("seats that Ranked or 2v2 filled aren't kept, and a game without people isn't either")
    void keepsOnlyOwnSeats() throws Exception {
        with(s -> {
            s.preset(List.of(P, Seat.SPARROW, NONE, NONE));
            s.choose("TEAMS");
            assertEquals(4, players(s).size());
            s.newGame();
            s.choose("CLASSIC");
            assertEquals(List.of(P, Seat.SPARROW), players(s), "after 2v2");
            s.choose(SetupScreen.RANKED_SOLO);
            s.newGame();
            s.choose("CLASSIC");
            assertEquals(List.of(P, Seat.SPARROW), players(s), "after Ranked");
            for (int i = 0; i < Seat.values().length && players(s).contains(P); i++) {
                next(s, 0);
            }
            assertFalse(players(s).contains(P));
            s.newGame();
            assertFalse(s.isWatching());
            assertEquals(List.of(P, P), players(s), "somebody has to play");
        });
    }

    @Test
    @DisplayName("a message goes away when a name, a seat or the level changes")
    void messageGoes() throws Exception {
        with(s -> {
            String text = "Another player already has this name";
            List<Runnable> changes = List.of(() -> all(s, TextField.class).get(1).setText("Dana"), () -> next(s, 1),
                    () -> all(s, Button.class).stream().filter(b -> b.getUserData() == Difficulty.HARD).findFirst()
                            .orElseThrow().fire());
            for (Runnable change : changes) {
                s.showProblem(text);
                assertEquals(text, s.problem());
                change.run();
                assertEquals("", s.problem());
            }
            s.choose(SetupScreen.RANKED_SOLO);
            s.showProblem(text);
            next(s, 1);
            assertEquals("", s.problem(), "in Ranked");
        });
    }
}
