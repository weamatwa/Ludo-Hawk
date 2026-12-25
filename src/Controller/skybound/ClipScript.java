package Controller.skybound;

import Analysis.Leader;
import Controller.record.Recording;
import Model.Game;
import Model.Player;
import Model.PlayerColor;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * Plays the signature moments one after another on a fixed schedule (started with {@code --clips}), printing when each
 * one starts and ends, so a screen recorder running beside it can cut short showcase clips. Uses the demo scenarios,
 * so the clips are the same on every run.
 */
final class ClipScript {

    private final SkyboundApp app;
    private final List<Object[]> steps = new ArrayList<>();
    private final long start = System.currentTimeMillis();

    ClipScript(SkyboundApp app) {
        this.app = app;
    }

    private void step(double wait, Runnable r) {
        steps.add(new Object[]{wait, r});
    }

    private void mark(String text) {
        step(0, () -> System.out.printf("CLIP %s %d%n", text, System.currentTimeMillis()));
    }

    void run() {
        List<DemoScenarios.Scenario> sc = DemoDirector.scenarios();
        DemoScenarios.Scenario dive = find(sc, "The Hawk Dive");
        DemoScenarios.Scenario vision = find(sc, "Hawk Vision");
        DemoScenarios.Scenario win = find(sc, "Victory");
        DemoScenarios.Scenario question = find(sc, "A question");
        if (Boolean.getBoolean("clips.new")) {
            newest(find(sc, "The Hawk Cam"), win);
            return;
        }
        step(3.0, () -> { });
        mark("menu_start");
        step(5.0, () -> { });
        mark("menu_end");
        mark("leader_start");
        int change = leadChange(dive.full());
        step(11.0, () -> app.startScripted(dive.full(), Math.max(0, change - 1), dive.full().size(),
                DemoDirector.people(dive), false));
        mark("leader_end");
        mark("dive_start");
        step(8.5, () -> DemoDirector.launch(app, dive));
        mark("dive_end");
        mark("vision_start");
        step(2.0, () -> DemoDirector.launch(app, vision));
        step(1.6, () -> app.gameScreen().board().focusNext(1));
        step(1.6, () -> app.gameScreen().board().focusNext(1));
        step(1.6, () -> app.gameScreen().board().focusNext(1));
        mark("vision_end");
        step(0.2, () -> app.director().toggleVision());
        mark("question_start");
        step(6.0, () -> DemoDirector.launch(app, question));
        mark("question_end");
        mark("victory_start");
        step(10.0, () -> DemoDirector.launch(app, win));
        mark("victory_end");
        step(0.5, () -> {
            Platform.exit();
            System.exit(0);
        });
        next(0);
    }

    /** Only the Hawk Cam and the last part of a game, with the evening sky and the living islands. */
    private void newest(DemoScenarios.Scenario cam, DemoScenarios.Scenario win) {
        boolean[] seen = new boolean[1];
        app.loop().add((now, dt) -> {
            if (!seen[0] && app.gameScreen().board().isCovered()) {
                System.out.printf("CLIP cry %d%n", System.currentTimeMillis());
                seen[0] = true;
            }
        });
        step(3.0, () -> { });
        mark("new_start");
        step(9.0, () -> DemoDirector.launch(app, cam));
        mark("sky_start");
        step(9.0, () -> app.startScripted(win.full(), win.full().size() - 14, win.full().size(),
                DemoDirector.people(win), false));
        mark("new_end");
        step(0.5, () -> {
            Platform.exit();
            System.exit(0);
        });
        next(0);
    }

    /** The decision with which the lead passes from one player to another for the first time. */
    private static int leadChange(Recording rec) {
        Game game = rec.table().newGame(Recording.FIXED_CLOCK);
        Leader leader = new Leader();
        for (int i = 0; i < rec.size(); i++) {
            PlayerColor before = leader.color();
            Player turn = game.getCurrentPlayer();
            rec.decisions().get(i).applyTo(game);
            if (game.getCurrentPlayer() != turn && leader.update(game) != before && before != null) {
                return i;
            }
        }
        return 0;
    }

    private static DemoScenarios.Scenario find(List<DemoScenarios.Scenario> list, String name) {
        for (DemoScenarios.Scenario s : list) {
            if (s.name().startsWith(name)) {
                return s;
            }
        }
        return list.get(0);
    }

    private void next(int i) {
        if (i >= steps.size()) {
            return;
        }
        Object[] s = steps.get(i);
        ((Runnable) s[1]).run();
        double wait = (double) s[0];
        if (wait <= 0) {
            next(i + 1);
            return;
        }
        PauseTransition p = new PauseTransition(Duration.seconds(wait));
        p.setOnFinished(e -> next(i + 1));
        p.play();
    }
}
