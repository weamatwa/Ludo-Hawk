package Controller;

import static Model.TestKit.check;
import static Model.TestKit.section;

import Model.Game;
import Model.GameSetup;
import Model.PlayerColor;
import Model.TurnPhase;
import View.GamePanel;
import java.time.Duration;

/** What the game screen shows as the controller runs a turn. */
public final class GameControllerTest {

    private GameControllerTest() {
    }

    public static void run() {
        section("game screen controller");

        Game game = newGame();
        GamePanel view = new GamePanel();
        GameController c = new GameController(view, () -> { });
        c.start(game);
        check(view.getTurnText().equals("Mor - Roll the die"), "first player is shown and asked to roll");
        check(view.isRollEnabled(), "roll button is on at the start");
        check(view.getDieValue() == 0, "die is empty before the first roll");

        c.roll();
        check(view.getDieValue() >= 1 && view.getDieValue() <= 6, "die shows the rolled value");
        check(view.getDieValue() == game.getLastRoll().step(), "screen and model agree on the roll");
        check(!view.isRollEnabled() && game.getPhase() == TurnPhase.MOVE, "roll button is off after rolling");

        int before = game.getLastRoll().step();
        c.roll();
        check(game.getLastRoll().step() == before, "pressing roll again does nothing");

        c.nextTurn();
        check(game.getCurrentPlayer().getName().equals("Safa"), "turn moves to the next player");
        check(view.getTurnText().equals("Safa - Roll the die") && view.isRollEnabled(), "screen shows the new turn");

        c.stop();
        check(GameController.format(Duration.ofSeconds(3725)).equals("01:02:05"), "clock shows HH:MM:SS");
        check(GameController.format(Duration.ZERO).equals("00:00:00"), "clock starts at 00:00:00");
    }

    private static Game newGame() {
        GameSetup setup = new GameSetup();
        setup.addPlayer("Mor", PlayerColor.GREEN);
        setup.addPlayer("Safa", PlayerColor.BLUE);
        Game game = setup.createGame();
        game.start();
        return game;
    }
}
