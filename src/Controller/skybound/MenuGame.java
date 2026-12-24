package Controller.skybound;

import Analysis.Leader;
import Analysis.flock.Bot;
import Analysis.flock.Personality;
import Controller.flow.Beat;
import Controller.flow.Prompt;
import Controller.flow.Stage;
import Controller.flow.TurnFlow;
import Controller.record.Recording;
import Model.Difficulty;
import Model.PlayerColor;
import View.skybound.app.BoardCanvas;
import View.skybound.app.SoundBank;
import View.skybound.app.ViewSettings;
import View.skybound.art.ArtKit;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.util.Duration;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * The living board beside the menu: four birds play a real game on it, by the model's rules, without a sound, while the
 * camera goes slowly around. Nothing of it is saved. When a game ends, the next one begins.
 */
final class MenuGame implements Stage {

    private final BoardCanvas board;
    private final Map<PlayerColor, Bot> birds = new EnumMap<>(PlayerColor.class);
    private final Random seeds = new Random();
    private final ExecutorService thinking = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "menu game");
        t.setDaemon(true);
        return t;
    });
    private TurnFlow flow;
    private Leader leader = new Leader();

    MenuGame(ArtKit art, SoundBank sound, Supplier<ViewSettings> settings) {
        board = new BoardCanvas(art, sound, () -> settings.get().withSpeed(0.8));
        board.setQuiet(true);
        board.setTurning(true);
        board.setSolid(true);
    }

    BoardCanvas board() {
        return board;
    }

    boolean isPlaying() {
        return flow != null;
    }

    /** Begins a game that is already under way, so there is something to see at once. */
    void start() {
        stop();
        long seed = 1 + seeds.nextInt(1_000_000);
        Recording whole = DemoScenarios.play(DemoScenarios.table(seed, Difficulty.MEDIUM), seed);
        Recording begun = whole.prefix(whole.size() / 4);
        birds.clear();
        Personality[] who = Personality.values();
        int i = 0;
        for (var seat : begun.table().seats()) {
            // the strongest bird thinks long; the menu does without it
            birds.put(seat.color(), Bot.of(who[i++ % 3], seed + i));
        }
        var game = begun.replay();
        leader = Leader.of(begun);
        board.setGame(game.getBoard(), game.getPlayers());
        board.setLeader(leader.color());
        flow = new TurnFlow(game, new Recording(begun.table(), begun.decisions()), this);
        flow.begin();
    }

    void stop() {
        if (flow != null) {
            flow.stop();
            flow = null;
        }
    }

    void shutdown() {
        stop();
        thinking.shutdownNow();
    }

    void tick(double now, double dt) {
        if (flow != null && board.isVisible()) {
            board.tick(now, dt);
        }
    }

    /** After a change of the settings. */
    void restyle() {
        if (flow != null) {
            board.repaintBase();
        }
    }

    private void later(double seconds, Runnable r) {
        TurnFlow at = flow;
        PauseTransition p = new PauseTransition(Duration.seconds(seconds));
        p.setOnFinished(e -> {
            if (flow == at && at != null) {
                r.run();
            }
        });
        p.play();
    }

    @Override
    public void play(Beat beat, Runnable done) {
        TurnFlow at = flow;
        Runnable next = () -> {
            if (flow == at) {
                done.run();
            }
        };
        if (beat instanceof Beat.Walk w) {
            board.walk(w.piece(), w.path(), w.fromCastle(), next);
        } else if (beat instanceof Beat.Capture c) {
            board.hawkDive(c.captured(), c.by(), c.at(), next);
        } else if (beat instanceof Beat.BackToCastle c) {
            board.returnToCastle(c.piece(), next);
        } else if (beat instanceof Beat.PieceHome h) {
            board.flyHome(h.piece(), next);
        } else if (beat instanceof Beat.TurnChanged t) {
            board.setCurrent(t.player().getColor());
            board.setLeader(leader.update(flow.game()));
            next.run();
        } else {
            next.run();
        }
    }

    @Override
    public void await(Prompt prompt) {
        TurnFlow at = flow;
        if (at == null) {
            return;
        }
        board.syncToModel();
        if (prompt instanceof Prompt.Over) {
            later(4, this::start);
            return;
        }
        if (prompt instanceof Prompt.Roll) {
            later(0.35, () -> at.roll());
            return;
        }
        Bot bird = birds.get(at.game().getActingPlayer().getColor());
        Recording copy = new Recording(at.recording().table(), at.recording().decisions());
        thinking.submit(() -> {
            int pick;
            try {
                pick = bird.choose(prompt, copy).index();
            } catch (RuntimeException e) {
                pick = 0;
            }
            int index = pick;
            Platform.runLater(() -> {
                if (flow != at || at.prompt() != prompt) {
                    return;
                }
                if (prompt instanceof Prompt.PickMove m) {
                    at.move(m.moves().get(index));
                } else if (prompt instanceof Prompt.Answer) {
                    at.answer(index);
                } else if (prompt instanceof Prompt.PickOpponent o) {
                    at.pickOpponent(o.pieces().get(index));
                }
            });
        });
    }
}
