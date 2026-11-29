package Controller;

import static Model.TestKit.check;
import static Model.TestKit.section;

import Model.Game;
import Model.GameResult;
import Model.GameSetup;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.TestKit;
import Model.TurnOutcome;
import View.GamePanel;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** What the game screen shows as the controller runs turns. */
public final class GameControllerTest {

    private GameControllerTest() {
    }

    public static void run() {
        section("game screen controller");

        Game game = newGame(3, 6, 6, 6);
        GamePanel view = new GamePanel();
        GameController c = new GameController(view, () -> { }, r -> { });
        c.start(game);
        Player mor = game.getPlayers().get(0);
        Player safa = game.getPlayers().get(1);
        check(view.getTurnText().equals("Mor - Roll the die"), "first player is shown and asked to roll");
        check(view.isRollEnabled() && view.getDieValue() == 0, "roll button is on and the die is empty");

        c.roll();
        check(view.getDieValue() == 3, "die shows the rolled value");
        check(view.getTurnText().equals("Mor - No move, turn passes"), "a roll with no move says so");
        check(!view.isRollEnabled(), "roll button stays off while the message shows");
        c.roll();
        check(game.getLastRoll().step() == 3, "pressing roll during the message does nothing");
        c.showTurn();
        check(view.getTurnText().equals("Safa - Roll the die") && view.isRollEnabled(), "then the next player is shown");

        c.roll();
        Set<Piece> offered = view.getBoardView().getSelectable();
        check(view.getTurnText().equals("Safa - Pick a piece to bring out"), "a 6 asks to bring a piece out");
        check(offered.size() == 4 && offered.containsAll(safa.getPieces()), "all of Safa's castle pieces are highlighted");
        check(!view.isRollEnabled(), "can't roll while a piece has to be picked");

        c.pieceChosen(mor.getPiece(1));
        check(mor.countInCastle() == 4 && game.getOutcome() == TurnOutcome.MUST_MOVE, "clicking another player's piece does nothing");
        c.pieceChosen(safa.getPiece(2));
        check(safa.getPiece(2).isOnBoard() && safa.getPiece(2).getSteps() == 0, "the clicked piece leaves the castle");
        check(view.getTurnText().equals("Safa - Rolled a 6, roll again") && view.isRollEnabled(), "after a 6 the same player rolls again");
        check(view.getBoardView().getSelectable().isEmpty(), "no piece is highlighted any more");

        c.roll();
        check(game.getLastRoll().step() == 6 && game.getOutcome() == TurnOutcome.MUST_MOVE, "second 6 needs another piece picked");
        c.pieceChosen(safa.getPiece(3));
        c.roll();
        check(view.getTurnText().equals("Safa - Third 6 in a row, turn passes"), "the third 6 in a row is announced");
        check(safa.countInCastle() == 2, "nothing moved on the third 6");
        c.showTurn();
        check(game.getCurrentPlayer().getName().equals("Noy") && view.getTurnText().equals("Noy - Roll the die"),
                "the turn goes on to the third player");

        c.stop();
        movingOnScreen();
        finishingOnScreen();
        gameOverOnScreen();
        countersFollowTheGame();
        check(GameController.format(Duration.ofSeconds(3725)).equals("01:02:05"), "clock shows HH:MM:SS");
        check(GameController.format(Duration.ZERO).equals("00:00:00"), "clock starts at 00:00:00");
    }

    private static void movingOnScreen() {
        section("moving pieces on screen");
        Game game = newGame(6, 4, 2, 3, 6);
        GamePanel view = new GamePanel();
        GameController c = new GameController(view, () -> { }, r -> { });
        c.setStepDelay(0);
        c.start(game);
        Player mor = game.getPlayers().get(0);
        c.roll();
        c.pieceChosen(mor.getPiece(1));
        c.roll();
        check(view.getTurnText().equals("Mor - Pick a piece to move"), "a piece on the board asks to pick a piece to move");
        check(view.getBoardView().getSelectable().equals(Set.of(mor.getPiece(1))), "only that piece is highlighted");
        view.getBoardView().setHovered(mor.getPiece(1));
        check(game.getBoard().cellAt(mor.getColor(), 4).equals(view.getBoardView().getShownTarget()),
                "hovering it shows the square 4 steps ahead");
        c.pieceChosen(mor.getPiece(1));
        check(mor.getPiece(1).getSteps() == 4, "clicking it moves it 4 steps");
        check(view.getBoardView().getShownTarget() == null, "the landing hint goes away");
        check(view.getTurnText().equals("Safa - Roll the die"), "a 4 hands the turn on");

        c.roll();
        c.showTurn();
        c.roll();
        c.showTurn();
        check(game.getCurrentPlayer() == mor, "Safa and Noy can't move, back to Mor");
        c.setStepDelay(40);
        c.roll();
        Piece piece = mor.getPiece(1);
        Piece fresh = mor.getPieces().stream().filter(Piece::isInCastle).findFirst().orElseThrow();
        check(view.getBoardView().getSelectable().containsAll(Set.of(piece, fresh)), "on a 6 both the board piece and castle pieces can be picked");
        c.pieceChosen(piece);
        check(piece.getSteps() == 10 && view.getBoardView().isAnimating(), "the model moves at once while the screen walks the piece");
        check(!view.isRollEnabled(), "no rolling while the piece is walking");
        sleep(600);
        check(!view.getBoardView().isAnimating(), "the walk finishes");
        check(view.getTurnText().equals("Mor - Rolled a 6, roll again") && view.isRollEnabled(), "then the 6 gives another roll");
        c.stop();
    }

    private static void finishingOnScreen() {
        section("reaching the finish on screen");
        Game game = newGame(3, 1, 2, 6);
        GamePanel view = new GamePanel();
        view.setSize(1366, 768);
        view.doLayout();
        GameController c = new GameController(view, () -> { }, r -> { });
        c.setStepDelay(0);
        c.start(game);
        Player mor = game.getPlayers().get(0);
        Piece piece = mor.getPiece(1);
        piece.enterBoard();
        piece.moveTo(53);
        Piece other = mor.getPiece(2);
        other.enterBoard();
        other.moveTo(50);
        c.roll();
        view.getBoardView().setHovered(piece);
        check(game.getBoard().getFinish().equals(view.getBoardView().getShownTarget()), "hovering shows the finish as the landing square");
        c.pieceChosen(piece);
        check(piece.isHome(), "the piece goes into the finish");
        check(view.getTurnText().equals("Mor - Piece home, 1/4"), "the turn card says a piece got home");
        check(view.getCountsText(mor).equals("Castle 2 | Track 1 | Home lane 0 | Finished 1"),
                "the players list shows castle 2, track 1 (the piece on its arrow), finished 1");
        check(view.getBoardView().pieceShapes().get(piece) != null
                && view.getBoardView().finishTriangle(mor.getColor())
                        .contains(view.getBoardView().pieceShapes().get(piece).getCenterX(),
                                view.getBoardView().pieceShapes().get(piece).getCenterY()),
                "the finished piece is drawn in its own color's triangle");
        c.showTurn();
        c.roll();
        c.showTurn();
        c.roll();
        c.showTurn();
        check(game.getCurrentPlayer() == mor, "Safa and Noy can't move, back to Mor");
        c.roll();
        Piece next = other;
        check(view.getBoardView().getSelectable().contains(next), "a 6 from its arrow (5 lane squares, then the finish) can take the next piece home");
        c.pieceChosen(next);
        check(next.isHome() && view.getTurnText().equals("Mor - Piece home, roll again") && view.isRollEnabled(),
                "a piece home on a 6 still gives another roll");
        check(view.getCountsText(mor).equals("Castle 2 | Track 0 | Home lane 0 | Finished 2"),
                "the piece from the arrow moves to finished: finished 2");
        c.stop();
    }

    private static void gameOverOnScreen() {
        section("end of the game on screen");
        Game game = newGame(1, 2, 3, 1);
        GamePanel view = new GamePanel();
        List<GameResult> shown = new ArrayList<>();
        GameController c = new GameController(view, () -> { }, shown::add);
        c.setStepDelay(0);
        c.start(game);
        Player mor = game.getPlayers().get(0);
        Player safa = game.getPlayers().get(1);
        nearlyDone(mor);
        nearlyDone(safa);
        c.roll();
        c.pieceChosen(mor.getPiece(4));
        check(view.getTurnText().equals("Mor - Finished, 1st place"), "a player who finishes is told their place");
        check(shown.isEmpty() && !game.isOver(), "with 3 players the game goes on");
        c.afterPause();
        check(game.getCurrentPlayer() == safa && view.getTurnText().equals("Safa - Roll the die"), "then the next player rolls");
        Player noy = game.getPlayers().get(2);
        c.roll();
        c.afterPause();
        check(game.getCurrentPlayer() == noy, "a 2 is no move for Safa's last piece, Noy is next");
        c.roll();
        c.afterPause();
        check(game.getCurrentPlayer() == safa, "Noy can't move either, back to Safa (Mor is skipped)");
        c.roll();
        c.pieceChosen(safa.getPiece(4));
        check(view.getTurnText().equals("Safa - Finished, 2nd place. Game over"), "the second finisher ends a 3 player game");
        check(!view.isRollEnabled(), "nothing can be rolled any more");
        check(shown.isEmpty(), "the message shows before the results");
        c.afterPause();
        check(shown.size() == 1, "then the results are handed over once");
        GameResult r = shown.get(0);
        check(r.standings().equals(List.of(mor, safa, noy)), "with Mor 1st, Safa 2nd and Noy 3rd");
        c.afterPause();
        check(shown.size() == 1, "and not a second time");
        c.stop();
    }

    private static void countersFollowTheGame() {
        section("player counters follow the game");
        Game game = newGame(6, 6, 4, 1, 2, 3);
        GamePanel view = new GamePanel();
        GameController c = new GameController(view, () -> { }, r -> { });
        c.setStepDelay(0);
        c.start(game);
        Player mor = game.getPlayers().get(0);
        check(view.getCountsText(mor).equals("Castle 4 | Track 0 | Home lane 0 | Finished 0"), "start: castle 4");
        c.roll();
        c.pieceChosen(mor.getPiece(1));
        check(view.getCountsText(mor).equals("Castle 3 | Track 1 | Home lane 0 | Finished 0"), "after leaving the castle: track 1");
        c.roll();
        c.pieceChosen(mor.getPiece(1));
        check(mor.getPiece(1).getSteps() == 6 && view.getCountsText(mor).equals("Castle 3 | Track 1 | Home lane 0 | Finished 0"),
                "after a move along the track: still track 1");
        mor.getPiece(1).moveTo(48);
        c.roll();
        c.pieceChosen(mor.getPiece(1));
        check(mor.getPiece(1).getSteps() == 52 && view.getCountsText(mor).equals("Castle 3 | Track 0 | Home lane 1 | Finished 0"),
                "after passing the arrow: home lane 1, not finished");
        c.afterPause();
        c.roll();
        c.afterPause();
        c.roll();
        c.afterPause();
        check(game.getCurrentPlayer() == mor, "back to Mor");
        mor.getPiece(1).moveTo(53);
        c.roll();
        c.pieceChosen(mor.getPiece(1));
        check(mor.getPiece(1).isHome() && view.getCountsText(mor).equals("Castle 3 | Track 0 | Home lane 0 | Finished 1"),
                "after the exact roll into the finish: finished 1");
        c.stop();

        Game next = newGame(3);
        c.start(next);
        check(view.getCountsText(next.getPlayers().get(0)).equals("Castle 4 | Track 0 | Home lane 0 | Finished 0"),
                "a new game starts the counters again from castle 4");
        game.start();
        c.start(game);
        check(view.getCountsText(mor).equals("Castle 4 | Track 0 | Home lane 0 | Finished 0"), "restarting a game resets them too");
        c.stop();
    }

    private static void nearlyDone(Player p) {
        for (int i = 1; i <= 3; i++) {
            Piece x = p.getPiece(i);
            x.enterBoard();
            x.moveTo(56);
            x.reachHome();
        }
        p.getPiece(4).enterBoard();
        p.getPiece(4).moveTo(55);
    }

    private static void sleep(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Game newGame(int... dieValues) {
        GameSetup setup = new GameSetup();
        setup.addPlayer("Mor", PlayerColor.GREEN);
        setup.addPlayer("Safa", PlayerColor.BLUE);
        setup.addPlayer("Noy", PlayerColor.RED);
        Game game = setup.createGame();
        game.setStepDie(new TestKit.FixedDie(dieValues));
        game.start();
        return game;
    }
}
