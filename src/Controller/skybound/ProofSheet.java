package Controller.skybound;

import Analysis.proof.DiceCount;
import Analysis.proof.ProofRun;
import Controller.record.Recording;
import Model.Difficulty;
import View.skybound.app.FrameLoop;
import View.skybound.app.ProofPanel;
import View.skybound.app.Ui;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Proof (Demo Director): replays a finished game 100 times while you watch and rolls the dice of its level, and
 * shows what came out. The work runs on background threads and ends when the sheet is closed.
 */
final class ProofSheet {

    static final int GAMES = 100;
    static final int ROLLS = 1_000_000;
    /** Fair dice look worse than this once in a hundred times. */
    static final double DOUBT = 0.01;
    /** The numbers are drawn this often, in seconds; more is not readable. */
    private static final double REFRESH = 0.05;

    private final SkyboundApp app;
    private final Recording recording;
    private final ProofPanel panel;
    private final Region sheet;
    private final FrameLoop.Part part = (now, dt) -> tick(dt);
    private ProofRun run;
    private double wait;
    private boolean settled;

    private ProofSheet(SkyboundApp app, Recording recording) {
        this.app = app;
        this.recording = recording;
        this.panel = new ProofPanel(app.art(), app.settings(), GAMES, diceName(recording.table().difficulty()));
        this.sheet = app.shell().sheet("The Proof", panel, Ui.button("Run again", "quiet", this::begin),
                Ui.button("Close", "primary", this::close));
        begin();
        app.loop().add(part);
    }

    static ProofSheet open(SkyboundApp app, Recording recording) {
        return new ProofSheet(app, recording);
    }

    private static String diceName(Difficulty level) {
        String rolls = String.format(Locale.ROOT, "%,d rolls, ", ROLLS);
        return rolls + switch (level) {
            case EASY -> "step die";
            case MEDIUM -> "step and Boost dice";
            case HARD -> "step and UltraBoost dice";
        };
    }

    private void begin() {
        if (run != null) {
            run.close();
        }
        run = ProofRun.start(recording, GAMES, ROLLS);
        settled = false;
        wait = 0;
    }

    void close() {
        run.close();
        app.shell().closeSheet(sheet);
    }

    private void tick(double dt) {
        if (sheet.getScene() == null) { // closed, by whichever way
            run.close();
            app.loop().remove(part);
            return;
        }
        wait -= dt;
        if (settled || wait > 0) {
            return;
        }
        wait = REFRESH;
        settled = run.isComplete() || run.problem() != null; // read first: what is drawn next is then the last word
        showReplays();
        showDice();
    }

    private void showReplays() {
        ProofRun.Replays r = run.replays();
        String code = run.fingerprint();
        String facts = run.problem() != null ? "The proof stopped: " + run.problem().getMessage()
                : code.isEmpty() ? "" : String.format(Locale.ROOT, "%,d decisions each, %.1f s in all%nFingerprint %s %s",
                recording.size(), r.nanos() / 1e9, code.substring(0, 4), code.substring(4, 8));
        panel.replays(r.done(), r.identical(), facts, run.breaksAt() < 0 ? "" : control(run.breaksAt()));
    }

    private String control(int breaksAt) {
        return breaksAt < recording.size() ? "Control: with other dice, the same decisions fail at number "
                + (breaksAt + 1) + "."
                : "Control: with other dice, all the decisions were still possible.";
    }

    private void showDice() {
        DiceCount d = run.dice();
        boolean done = d.rolls() == ROLLS;
        panel.dice(bars(d), done ? verdict(d) : "Rolling…", String.format(Locale.ROOT,
                "%,d rolls  ·  largest gap %.2f points%n%s", d.rolls(), d.largestGap() * 100,
                done ? String.format(Locale.ROOT, "chi-square %.1f, p = %.2f", d.chiSquare(), d.pValue()) : ""));
    }

    static List<ProofPanel.Bar> bars(DiceCount d) {
        List<ProofPanel.Bar> bars = new ArrayList<>();
        for (int i = 0; i < d.steps().size(); i++) {
            bars.add(new ProofPanel.Bar(String.valueOf(d.steps().get(i)), d.rolled(i), d.expected(i)));
        }
        return bars;
    }

    /** No test proves dice fair; it can only fail to find them unfair, and the words say so. */
    static String verdict(DiceCount d) {
        return d.pValue() >= DOUBT ? "No sign of unfair dice" : "These dice look unfair";
    }

    ProofRun run() {
        return run;
    }

    boolean isSettled() {
        return settled;
    }
}
