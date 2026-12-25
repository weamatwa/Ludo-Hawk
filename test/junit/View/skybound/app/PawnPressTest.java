package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.Cell;
import Model.Difficulty;
import Model.Game;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import View.skybound.app.BoardCanvas.Preview;
import View.skybound.app.PawnPress.Act;
import View.skybound.art.SkyboundArt;
import javafx.application.Platform;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** One press moves a pawn; with the setting off, the first press only shows where it lands. */
class PawnPressTest {

    @Nested
    @DisplayName("the rule")
    class Rule {

        @Test
        @DisplayName("one press moves, and the second press of a double-click does nothing")
        void onePress() {
            assertEquals(Act.MOVE, PawnPress.onLitPawn(true, false, 1));
            assertEquals(Act.MOVE, PawnPress.onLitPawn(true, true, 1));
            assertEquals(Act.IGNORE, PawnPress.onLitPawn(true, false, 2));
        }

        @Test
        @DisplayName("with two presses the first shows, the second or a double-click moves")
        void twoPresses() {
            assertEquals(Act.SHOW, PawnPress.onLitPawn(false, false, 1));
            assertEquals(Act.MOVE, PawnPress.onLitPawn(false, true, 1));
            assertEquals(Act.MOVE, PawnPress.onLitPawn(false, false, 2));
        }

        @Test
        @DisplayName("a landing square moves the only pawn that reaches it, and never guesses between two")
        void landing() {
            Map<String, Integer> to = Map.of("a", 5, "b", 5, "c", 9);
            assertEquals("c", PawnPress.byLanding(true, null, to, to::get, 9));
            assertNull(PawnPress.byLanding(true, null, to, to::get, 5));
            assertEquals("a", PawnPress.byLanding(true, "a", to, to::get, 5));
            assertNull(PawnPress.byLanding(true, null, to, to::get, 7));
            assertNull(PawnPress.byLanding(true, null, to, to::get, null));
            assertNull(PawnPress.byLanding(false, null, to, to::get, 9));
            assertEquals("c", PawnPress.byLanding(false, "c", to, to::get, 9));
        }
    }

    /** Real clicks on a real board that is in no window. */
    @Nested
    @DisplayName("on the board")
    class OnTheBoard {

        private ViewSettings settings = ViewSettings.defaults().withSolid(false).withSound(false);
        private final List<Piece> moved = new ArrayList<>();
        private final List<Piece> shown = new ArrayList<>();
        private final Piece[] under = new Piece[1];
        private BoardCanvas board;
        private Piece first;
        private Piece second;
        private Piece stuck;
        private Piece enemy;
        private Cell landing;

        private void setUp(boolean onePress) {
            settings = settings.withOnePress(onePress);
            Player noa = new Player("Noa", PlayerColor.GREEN);
            Player omer = new Player("Omer", PlayerColor.BLUE);
            Game game = new Game(Difficulty.EASY, List.of(noa, omer));
            game.start();
            first = noa.getPieces().get(0);
            second = noa.getPieces().get(1);
            stuck = noa.getPieces().get(2);
            enemy = omer.getPieces().get(0);
            board = new BoardCanvas(new SkyboundArt(), new SoundBank(), () -> settings);
            board.resize(900, 900);
            board.setGame(game.getBoard(), game.getPlayers());
            board.setOnPieceChosen(moved::add);
            board.setOnPieceSelected(shown::add);
            board.setOnPieceHovered(p -> under[0] = p);
            landing = game.getBoard().getStartSquare(PlayerColor.RED).getCell();
            Cell other = game.getBoard().getStartSquare(PlayerColor.YELLOW).getCell();
            Map<Piece, Preview> offers = new LinkedHashMap<>();
            offers.put(first, new Preview(List.of(landing), landing));
            offers.put(second, new Preview(List.of(other), other));
            board.offerMoves(offers);
        }

        @Test
        @DisplayName("one press on a lit pawn moves exactly that pawn once")
        void moves() throws Exception {
            onFx(() -> {
                setUp(true);
                click(second, 1);
                assertEquals(List.of(second), moved);
                assertTrue(shown.isEmpty());
            });
        }

        @Test
        @DisplayName("a double-click moves once")
        void doubleClick() throws Exception {
            onFx(() -> {
                setUp(true);
                click(first, 1);
                click(first, 2);
                assertEquals(List.of(first), moved);
            });
        }

        @Test
        @DisplayName("a pawn that can't move, an opponent's pawn and an empty place move nothing")
        void nothing() throws Exception {
            onFx(() -> {
                setUp(true);
                click(stuck, 1);
                click(enemy, 1);
                click(board.boardLayout().finishCenter().getX(), board.boardLayout().finishCenter().getY(), 1);
                assertTrue(moved.isEmpty());
            });
        }

        @Test
        @DisplayName("a press on the landing square moves the pawn that reaches it")
        void landingSquare() throws Exception {
            onFx(() -> {
                setUp(true);
                click(board.boardLayout().center(landing).getX(), board.boardLayout().center(landing).getY(), 1);
                assertEquals(List.of(first), moved);
            });
        }

        @Test
        @DisplayName("with the setting off the first press shows and the second moves")
        void twoPresses() throws Exception {
            onFx(() -> {
                setUp(false);
                click(first, 1);
                assertTrue(moved.isEmpty());
                assertEquals(List.of(first), shown);
                click(first, 1);
                assertEquals(List.of(first), moved);
            });
        }

        @Test
        @DisplayName("the piece a surprise sends back is still one press, in both settings")
        void sendBack() throws Exception {
            onFx(() -> {
                for (boolean one : new boolean[]{true, false}) {
                    moved.clear();
                    setUp(one);
                    board.offerPieces(Set.of(enemy));
                    click(enemy, 1);
                    assertEquals(List.of(enemy), moved);
                }
            });
        }

        @Test
        @DisplayName("the keyboard still shows first and moves on Space")
        void keyboard() throws Exception {
            onFx(() -> {
                setUp(true);
                board.focusNext(1);
                assertTrue(moved.isEmpty());
                assertEquals(1, shown.size());
                board.confirmFocus();
                assertEquals(shown, moved);
            });
        }

        /** Points at the board until this pawn is under the mouse, then clicks there. */
        private void click(Piece p, int clicks) {
            for (double y = 4; y < 900; y += 6) {
                for (double x = 4; x < 900; x += 6) {
                    board.fireEvent(event(MouseEvent.MOUSE_MOVED, x, y, 0));
                    if (under[0] == p) {
                        click(x, y, clicks);
                        return;
                    }
                }
            }
            assertNotNull(null, "the pawn is nowhere on the board");
        }

        private void click(double x, double y, int clicks) {
            board.fireEvent(event(MouseEvent.MOUSE_CLICKED, x, y, clicks));
        }

        private MouseEvent event(javafx.event.EventType<MouseEvent> type, double x, double y, int clicks) {
            return new MouseEvent(type, x, y, x, y, clicks == 0 ? MouseButton.NONE : MouseButton.PRIMARY, clicks,
                    false, false, false, false, false, false, false, false, false, true, null);
        }
    }

    /** Without a screen (a build server) the tests with clicks are skipped. */
    private static void onFx(Runnable test) throws Exception {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException running) {
            // another test has started it
        } catch (UnsupportedOperationException | UnsatisfiedLinkError noScreen) {
            Assumptions.abort("no JavaFX here");
        }
        Platform.setImplicitExit(false);
        FutureTask<Void> run = new FutureTask<>(test, null);
        Platform.runLater(run);
        try {
            run.get(60, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            if (e.getCause() instanceof AssertionError a) {
                throw a;
            }
            throw e;
        }
    }
}
