package Controller;

import static Model.TestKit.check;
import static Model.TestKit.section;

import Model.Game;
import Model.GameSetup;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.TestKit;
import Model.TurnOutcome;
import View.GamePanel;
import java.time.Duration;
import java.util.Set;

/** What the game screen shows as the controller runs turns. */
public final class GameControllerTest {

    private GameControllerTest() {
    }

    public static void run() {
        section("game screen controller");

        Game game = newGame(3, 6, 6, 6);
        GamePanel view = new GamePanel();
        GameController c = new GameController(view, () -> { });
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
        check(GameController.format(Duration.ofSeconds(3725)).equals("01:02:05"), "clock shows HH:MM:SS");
        check(GameController.format(Duration.ZERO).equals("00:00:00"), "clock starts at 00:00:00");
    }

    private static void movingOnScreen() {
        section("moving pieces on screen");
        Game game = newGame(6, 4, 2, 3, 6);
        GamePanel view = new GamePanel();
        GameController c = new GameController(view, () -> { });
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
