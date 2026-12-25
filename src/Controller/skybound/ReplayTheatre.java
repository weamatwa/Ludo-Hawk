package Controller.skybound;

import Analysis.fork.Fork;
import Controller.record.Recording;
import Model.Game;
import Model.GameEvent;
import View.skybound.app.FrameLoop;
import View.skybound.app.Ui;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;

/**
 * The replay theatre: the recorded game plays again on the real game screen, decision by decision, with the dice
 * reproduced exactly by the seed. A timeline shows where captures, surprises and finishes happened; drag it, step
 * back or forward, pause and play. "What if?" stops at a choice and opens Fork in the Wind; the other game it leads to
 * plays in a theatre of its own, with the way back to the real one.
 */
final class ReplayTheatre implements ForkDesk.Host {

    private final SkyboundApp app;
    private final Recording full;
    private final List<String> playedBy;
    private final Slider slider;
    private final Button playPause;
    private final Canvas markers = new Canvas();
    private final List<int[]> marks = new ArrayList<>();
    private boolean playing = true;
    private boolean dragging;
    private Region bar;
    private FrameLoop.Part follower;
    private ForkDesk desk;
    /** For a game that never happened: the replay it left, where, and what was different. Otherwise null. */
    private final ReplayTheatre origin;
    private final int leftAt;
    private final String how;

    private ReplayTheatre(SkyboundApp app, Recording full, List<String> playedBy, ReplayTheatre origin, int leftAt,
                          String how) {
        this.origin = origin;
        this.leftAt = leftAt;
        this.how = how;
        this.app = app;
        this.full = full;
        this.playedBy = playedBy;
        this.slider = new Slider(0, Math.max(1, full.size()), 0);
        this.playPause = Ui.icon(Ui.Icon.PAUSE, "Pause", this::togglePlay);
        findMarks();
    }

    static void open(SkyboundApp app, Recording recording, List<String> playedBy) {
        new ReplayTheatre(app, recording, playedBy, null, -1, null).start(0);
    }

    /** Opens the replay at decision {@code from} and plays on from there. */
    static void openAt(SkyboundApp app, Recording recording, List<String> playedBy, int from) {
        new ReplayTheatre(app, recording, playedBy, null, -1, null).start(from);
    }

    /** Opens the replay at the choice nearest to decision {@code at} and asks "what if?" there. */
    static void openFork(SkyboundApp app, Recording recording, List<String> playedBy, int at) {
        ReplayTheatre t = new ReplayTheatre(app, recording, playedBy, null, -1, null);
        t.start(0);
        t.ask(at);
    }

    /** Plays {@code recording} once more, as what it is: the real game, or one that never happened. */
    static void again(SkyboundApp app, Recording recording, List<String> playedBy) {
        ReplayTheatre t = app.theatre();
        if (t != null && t.full.decisions().equals(recording.decisions())) {
            t.playing = true;
            t.start(t.origin == null ? 0 : t.leftAt);
        } else {
            open(app, recording, playedBy);
        }
    }

    /** Where the moments are: 0 capture, 1 surprise, 2 finish, by decision index. */
    private void findMarks() {
        Game g = full.table().newGame(Recording.FIXED_CLOCK);
        List<GameEvent> events = new ArrayList<>();
        g.addListener(events::add);
        for (int i = 0; i < full.size(); i++) {
            events.clear();
            full.decisions().get(i).applyTo(g);
            for (GameEvent e : events) {
                switch (e.type()) {
                    case PIECE_CAPTURED -> marks.add(new int[]{i, 0});
                    case SURPRISE_DRAWN -> marks.add(new int[]{i, 1});
                    case PLAYER_FINISHED -> marks.add(new int[]{i, 2});
                    default -> {
                    }
                }
            }
        }
    }

    private void start(int from) {
        app.setTheatre(this);
        showPlaying();
        Button whatIf = Ui.button("What if?", "quiet", () -> ask(current()));
        Button back = Ui.icon(Ui.Icon.BACK, "Step back", () -> jump(current() - 1));
        Button forward = Ui.icon(Ui.Icon.FORWARD, "Step forward", () -> jump(current() + 1));
        Button close = Ui.icon(Ui.Icon.CLOSE, "Close the replay", () -> {
            app.gameScreen().closeOverlay(bar);
            app.showMenu();
        });
        slider.setOnMousePressed(e -> dragging = true);
        slider.setOnMouseReleased(e -> {
            dragging = false;
            jump((int) Math.round(slider.getValue()));
        });
        StackPane track = new StackPane(markers, slider);
        HBox.setHgrow(track, javafx.scene.layout.Priority.ALWAYS);
        HBox row = new HBox(10, back, playPause, forward, track);
        if (full.table().mode() == Controller.record.Mode.CLASSIC) { // the fork's chances are for the classic game
            row.getChildren().add(whatIf);
        }
        if (origin != null) {
            row.getChildren().add(Ui.button("Real game", "quiet", this::backToOrigin));
        }
        row.getChildren().add(close);
        for (javafx.scene.Node n : row.getChildren()) {
            if (n instanceof Region r && n != track) {
                r.setMinWidth(Region.USE_PREF_SIZE);
            }
        }
        row.setAlignment(Pos.CENTER);
        VBox box = new VBox(2);
        if (origin != null) {
            box.getChildren().add(Ui.label("What if  ·  " + how, "h3")); // never mistaken for the real game
        }
        box.getChildren().add(row);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("glass");
        box.setPadding(new Insets(10, 18, 12, 18));
        box.setMaxHeight(Region.USE_PREF_SIZE);
        box.setMaxWidth(820 * app.settings().uiScale());
        bar = box;
        app.startScripted(full, from, full.size(), playedBy, true);
        if (!playing) {
            app.director().setPaused(true);
        }
        app.gameScreen().showOverlay(box);
        app.gameScreen().setBottomReserve(96 * app.settings().uiScale());
        StackPane.setAlignment(box, Pos.BOTTOM_CENTER);
        StackPane.setMargin(box, new Insets(0, 0, 18, 0));
        follower = (now, dt) -> follow(dt);
        app.loop().add(follower);
    }

    /** Ends this theatre's work: another one opens, or the screen is left. */
    void stop() {
        closeDesk();
        app.loop().remove(follower);
    }

    // ---- what if? ------------------------------------------------------------------------------------------------

    /** Stops at the choice nearest to decision {@code at} and lets its futures fly. */
    private void ask(int at) {
        int place = Fork.near(full, at);
        if (place >= 0) {
            openDesk(place);
        }
    }

    private void openDesk(int place) {
        if (playing) {
            togglePlay();
        }
        jump(place);
        desk = new ForkDesk(app, Fork.at(full, place), this);
    }

    private void closeDesk() {
        if (desk != null) {
            desk.close();
            desk = null;
        }
    }

    /** Closes the fork and stays at its place; false if none is open. */
    boolean leaveFork() {
        boolean open = isAsking();
        closeDesk();
        return open;
    }

    boolean isAsking() {
        return desk != null && !desk.isClosed();
    }

    ForkDesk desk() {
        return desk;
    }

    @Override
    public void otherChoice(int at, int direction) {
        List<Integer> places = Fork.places(full);
        int i = places.indexOf(at) + direction;
        if (i >= 0 && i < places.size()) {
            openDesk(places.get(i));
        }
    }

    @Override
    public void fly(Recording branch, int at, String change) {
        new ReplayTheatre(app, branch, playedBy, this, at, change).start(at);
    }

    @Override
    public void goOn() {
        if (!playing) {
            togglePlay();
        }
    }

    /** Back to the game this one left, at the same choice. */
    void backToOrigin() {
        origin.playing = false;
        origin.start(leftAt);
        origin.openDesk(leftAt);
    }

    private int current() {
        return app.director().flow() == null ? 0 : app.director().flow().recording().size();
    }

    private void jump(int n) {
        closeDesk();
        int to = Math.max(0, Math.min(full.size(), n));
        app.startScripted(full, to, full.size(), playedBy, true);
        if (!playing) {
            app.director().setPaused(true);
        }
        if (bar.getParent() == null) {
            app.gameScreen().showOverlay(bar);
            StackPane.setAlignment(bar, Pos.BOTTOM_CENTER);
            StackPane.setMargin(bar, new Insets(0, 0, 18, 0));
        }
        app.gameScreen().setBottomReserve(96 * app.settings().uiScale());
    }

    private void showPlaying() {
        Ui.setIcon(playPause, playing ? Ui.Icon.PAUSE : Ui.Icon.PLAY, playing ? "Pause" : "Play");
    }

    private void togglePlay() {
        playing = !playing;
        showPlaying();
        app.director().setPaused(!playing);
    }

    private void follow(double dt) {
        if (bar.getParent() == null) {
            if (app.shell().current() != app.gameScreen()) {
                stop();
            }
            return;
        }
        int at = current();
        if (desk != null) {
            if (at != desk.fork().at()) {
                closeDesk(); // the game went on: the question no longer fits what the board shows
            } else {
                desk.tick(dt);
            }
        }
        if (!dragging) {
            slider.setValue(at);
        }
        double w = slider.getWidth();
        if (w > 0 && (markers.getWidth() != w)) {
            markers.setWidth(w);
            markers.setHeight(slider.getHeight());
            GraphicsContext g = markers.getGraphicsContext2D();
            g.clearRect(0, 0, w, markers.getHeight());
            Color[] colors = {Color.web("#A43249"), Color.web("#D9B875"), Color.web("#08765E")};
            for (int[] m : marks) {
                double x = 8 + (w - 16) * m[0] / Math.max(1.0, full.size());
                g.setFill(colors[m[1]]);
                g.fillOval(x - 3, 1, 6, 6);
            }
            if (leftAt >= 0) {
                // where this game leaves the real one
                g.fillRect(8 + (w - 16) * leftAt / Math.max(1.0, full.size()) - 1, 0, 2, markers.getHeight());
            }
        }
    }
}
