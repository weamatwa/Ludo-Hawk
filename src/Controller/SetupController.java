package Controller;

import Model.Game;
import Model.GameSetup;
import View.SetupPanel;
import java.util.List;
import java.util.function.Consumer;

/** Reads the setup screen, checks it with GameSetup and starts the game when everything is valid. */
public class SetupController {

    private final SetupPanel view;
    private final Consumer<Game> onGameReady;

    public SetupController(SetupPanel view, Consumer<Game> onGameReady, Runnable onBack) {
        this.view = view;
        this.onGameReady = onGameReady;
        view.onStart(e -> tryStart());
        view.onBack(e -> {
            view.clearErrors();
            onBack.run();
        });
    }

    private void tryStart() {
        GameSetup setup = new GameSetup();
        setup.setDifficulty(view.getDifficulty());
        for (int i = 0; i < view.getPlayerCount(); i++) {
            setup.addPlayer(view.getPlayerName(i), view.getPlayerColor(i));
        }

        view.clearErrors();
        List<GameSetup.Problem> problems = setup.validate();
        if (!problems.isEmpty()) {
            show(problems);
            return;
        }

        Game game = setup.createGame();
        game.start();
        onGameReady.accept(game);
    }

    private void show(List<GameSetup.Problem> problems) {
        int firstRow = -1;
        for (GameSetup.Problem p : problems) {
            if (p.player() < 0) {
                view.showFormError(p.message());
                continue;
            }
            if (p.field() == GameSetup.Field.NAME) {
                view.showNameError(p.player(), p.message());
            } else {
                view.showColorError(p.player(), p.message());
            }
            if (firstRow < 0) {
                firstRow = p.player();
            }
        }
        if (firstRow >= 0) {
            view.focusPlayer(firstRow);
        }
    }
}
