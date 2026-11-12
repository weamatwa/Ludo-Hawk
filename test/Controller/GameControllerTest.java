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
        check(GameController.format(Duration.ofSeconds(3725)).equals("01:02:05"), "clock shows HH:MM:SS");
        check(GameController.format(Duration.ZERO).equals("00:00:00"), "clock starts at 00:00:00");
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
