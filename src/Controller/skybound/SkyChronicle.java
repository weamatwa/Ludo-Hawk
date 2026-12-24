package Controller.skybound;

import Analysis.HuntReport;
import Analysis.fork.Fork;
import Controller.record.Decision;
import Controller.record.Recording;
import View.skybound.app.ChronicleView;
import View.skybound.app.FrameLoop;
import javafx.scene.input.KeyCode;

import java.util.List;

/**
 * Opens the Sky Chronicle of a finished game: hands the Hunt Report's numbers to the view, and leads from a moment to
 * the replay or to Fork in the Wind.
 */
final class SkyChronicle {

    private final SkyboundApp app;
    private final Recording recording;
    private final List<String> playedBy;
    private final Runnable onClose;
    private final HuntReport report;
    private final List<HuntReport.Moment> moments;
    private final ChronicleView view;
    private FrameLoop.Part part;

    private SkyChronicle(SkyboundApp app, Recording recording, List<String> playedBy, Runnable onClose) {
        this.app = app;
        this.recording = recording;
        this.playedBy = List.copyOf(playedBy);
        this.onClose = onClose;
        this.report = HuntReport.of(recording);
        this.moments = moments(report);
        this.view = new ChronicleView(app.art(), app.settings(), app.sound(), flights(report), marks(report),
                report.turningPoint(), new ChronicleView.Actions(this::watch, this::whatIf, this::close));
    }

    /** Shows it in place of the screen; {@code onClose} brings that screen back. */
    static SkyChronicle open(SkyboundApp app, Recording recording, List<String> playedBy, Runnable onClose) {
        SkyChronicle c = new SkyChronicle(app, recording, playedBy, onClose);
        c.part = (now, dt) -> {
            if (app.shell().current() == c.view) {
                c.view.tick(now, dt);
            } else {
                app.loop().remove(c.part); // another screen came: this one's work ends
            }
        };
        app.setChronicle(c);
        app.shell().show(c.view);
        app.loop().add(c.part);
        return c;
    }

    // ---- from the report to the view -----------------------------------------------------------------------------

    static List<ChronicleView.Flight> flights(HuntReport report) {
        return report.lines().values().stream()
                .map(l -> new ChronicleView.Flight(l.name, l.color, l.place, l.home, List.copyOf(l.progress)))
                .toList();
    }

    /** The moments with a mark: captures, the turning point and the finishes, in the order of the game. */
    static List<HuntReport.Moment> moments(HuntReport report) {
        return report.rolls() == 0 ? List.of() : report.moments().stream().filter(m -> sign(m) != null).toList();
    }

    static List<ChronicleView.Mark> marks(HuntReport report) {
        // what a last move changed has no roll after it: it stands at the end of the ribbon
        return moments(report).stream().map(m -> new ChronicleView.Mark(sign(m),
                Math.min(m.roll(), report.rolls() - 1), m.about(), m.color(), m.text())).toList();
    }

    private static ChronicleView.Sign sign(HuntReport.Moment m) {
        return switch (m.kind()) {
            case CAPTURE -> ChronicleView.Sign.CAPTURE;
            case TURNING_POINT -> ChronicleView.Sign.TURNING_POINT;
            case FINISH -> ChronicleView.Sign.FINISH;
            default -> null;
        };
    }

    /** The roll that led to decision {@code at}: the replay starts there, so the moment is seen coming. */
    static int watchFrom(Recording recording, int at) {
        int i = at;
        while (i > 0 && !(recording.decisions().get(i) instanceof Decision.Roll)) {
            i--;
        }
        return i;
    }

    // ---- what the buttons do -------------------------------------------------------------------------------------

    private void watch(int moment) {
        ReplayTheatre.openAt(app, recording, playedBy, watchFrom(recording, moments.get(moment).decision()));
    }

    private void whatIf(int moment) {
        HuntReport.Moment m = moments.get(moment);
        ReplayTheatre.openFork(app, recording, playedBy, m.kind() == HuntReport.Kind.TURNING_POINT
                ? Fork.suggested(recording, report) : m.decision());
    }

    void close() {
        onClose.run();
    }

    /** Takes a key while the chronicle is on screen; true if it meant something here. */
    boolean key(KeyCode k) {
        switch (k) {
            case ESCAPE -> close();
            case LEFT -> view.step(-1);
            case RIGHT -> view.step(1);
            case HOME, DIGIT0, NUMPAD0 -> view.overview();
            default -> {
                return false;
            }
        }
        return true;
    }

    ChronicleView view() {
        return view;
    }
}
