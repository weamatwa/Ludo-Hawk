package Controller.skybound;

import Analysis.fork.Fork;
import Analysis.fork.ForkRun;
import Analysis.fork.Odds;
import Controller.record.Recording;
import Model.Cell;
import Model.Game;
import Model.Piece;
import Model.Player;
import View.skybound.app.BoardCanvas;
import View.skybound.app.ForkPanel;
import View.skybound.app.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fork in the Wind on the replay screen: holds the replay at a choice, flies the futures of every option in the
 * background, and shows the odds as they come in. It lasts as long as the replay stands at that choice.
 */
final class ForkDesk {

    /** Futures for each option: at most 4 percentage points of margin, in a few seconds. */
    static final int FUTURES = 600;
    /** Seconds between two looks at the numbers: readable, and the text isn't laid out again on every frame. */
    private static final double EVERY = 0.2;

    /** What the desk asks of the replay. */
    interface Host {
        /** Go to the first choice after decision {@code at} ({@code +1}) or the last one before it ({@code -1}). */
        void otherChoice(int at, int direction);

        /** Play {@code branch}, which leaves the shown game at decision {@code at}; {@code how} tells the change. */
        void fly(Recording branch, int at, String how);

        /** Go on with the replay as it was. */
        void goOn();
    }

    private final SkyboundApp app;
    private final Host host;
    private final Fork fork;
    private final ForkRun run;
    private final ForkPanel panel;
    private int shownGames = -1;
    private double sinceShown = 1;
    private boolean picked;
    private boolean choosing;
    private boolean closed;

    ForkDesk(SkyboundApp app, Fork fork, Host host) {
        this.app = app;
        this.fork = fork;
        this.host = host;
        List<ForkPanel.Row> rows = new ArrayList<>();
        for (Fork.Option o : fork.options()) {
            rows.add(new ForkPanel.Row(letter(rows.size()), o.text(), o.played()));
        }
        String place = fork.place() == 1 ? "win" : "take " + Ui.ordinal(fork.place()) + " place";
        panel = new ForkPanel(app.art(), app.settings(), app.art().palette().player(fork.color()), fork.situation(),
                "Chance to " + place, rows,
                this::fly, () -> host.otherChoice(fork.at(), -1), () -> host.otherChoice(fork.at(), 1),
                this::close);
        panel.onSelect(i -> {
            picked |= !choosing;
            mark(i);
        });
        app.gameScreen().setAside(panel);
        choose(1);
        app.shell().setPace(0); // the sky holds its breath while the processor is busy
        run = ForkRun.start(fork, FUTURES);
    }

    static String letter(int i) {
        return String.valueOf((char) ('A' + i));
    }

    private void choose(int i) {
        choosing = true;
        panel.select(i);
        choosing = false;
    }

    /** Draws every option on the board, the selected one strongest. */
    private void mark(int selected) {
        Game game = app.director().flow().game();
        List<BoardCanvas.Choice> choices = new ArrayList<>();
        for (int i = 0; i < fork.options().size(); i++) {
            Fork.Option o = fork.options().get(i);
            if (o.piece() == null) {
                continue; // an answer has no place on the board
            }
            Player owner = game.getPlayers().stream().filter(p -> p.getColor() == o.piece().color()).findFirst()
                    .orElseThrow();
            Piece piece = owner.getPiece(o.piece().number());
            Cell to = o.to() == o.from() ? null : game.getBoard().cellAt(o.piece().color(), o.to());
            choices.add(new BoardCanvas.Choice(piece, to, letter(i), i == selected));
        }
        app.gameScreen().board().setChoices(choices);
    }

    /** Plays the selected option: another game, or the real one again. */
    void fly() {
        int i = panel.selected();
        if (i == 0) {
            close();
            host.goOn();
            return;
        }
        Fork.Option o = fork.options().get(i);
        String how = fork.situation() + ": " + o.text().substring(0, 1).toLowerCase(Locale.ROOT)
                + o.text().substring(1);
        close();
        host.fly(fork.branch(i), fork.at(), how);
    }

    Fork fork() {
        return fork;
    }

    ForkRun run() {
        return run;
    }

    ForkPanel panel() {
        return panel;
    }

    boolean isClosed() {
        return closed;
    }

    /** Shows the newest numbers; called every frame. */
    void tick(double dt) {
        if (closed) {
            return;
        }
        Odds odds = run.odds();
        sinceShown += dt;
        boolean due = odds.games() >= 20 && sinceShown > EVERY;
        if (odds.games() != shownGames && (due || run.isComplete())) {
            sinceShown = 0;
            shownGames = odds.games();
            show(odds);
        }
        if (run.problem() != null) {
            panel.setStatus("The futures couldn't be flown: " + run.problem().getMessage());
        }
        panel.tick(dt, app.settings().reducedMotion());
    }

    private void show(Odds odds) {
        List<ForkPanel.Chance> chances = new ArrayList<>();
        for (int i = 0; i < fork.options().size(); i++) {
            chances.add(new ForkPanel.Chance(odds.chance(i), odds.margin(i), odds.gain(i), odds.isClear(i)));
        }
        panel.setChances(chances, run.isComplete());
        String count = String.format(Locale.ROOT, "%,d", odds.games());
        if (!run.isComplete()) {
            panel.setVerdict("Looking ahead…");
            panel.setStatus(count + " games simulated for each choice");
            return;
        }
        app.shell().setPace(1);
        int best = odds.best();
        panel.setVerdict(best < 0 ? "Too close to call" : best == 0 ? "The best choice was made"
                : letter(best) + " was better");
        panel.setStatus("An estimate: " + count + " simulated games for each choice, every player playing alike.");
        if (best > 0 && !picked) {
            choose(best);
        }
    }

    /** Ends the work and gives the screen back. */
    void close() {
        if (closed) {
            return;
        }
        closed = true;
        run.close();
        app.shell().setPace(1);
        app.gameScreen().board().setChoices(List.of());
        app.gameScreen().setAside(null);
    }
}
