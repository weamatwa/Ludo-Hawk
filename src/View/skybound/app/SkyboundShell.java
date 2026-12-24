package View.skybound.app;

import View.skybound.art.ArtKit;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The window's content: the living sky behind everything, the current screen, and a layer for sheets (settings,
 * history, dialogs). Screens change with a short cross-fade. The sky keeps moving across screen changes, so the world
 * feels continuous.
 */
public final class SkyboundShell extends StackPane implements FrameLoop.Part {

    private final ArtKit art;
    private final Supplier<ViewSettings> settings;
    /** The sky: cached layers moved by the GPU, plus a small canvas for the moving details. */
    private final Pane sky = new Pane();
    private final Canvas details = new Canvas();
    private final Region light = new Region();
    private final List<javafx.scene.image.ImageView[]> banks = new ArrayList<>();
    private javafx.scene.image.ImageView background;
    /** The sky of the evening and of the last steps, over the background; and their light on the clouds. */
    private final List<javafx.scene.image.ImageView> evening = new ArrayList<>();
    private final Region warmth = new Region();
    private Daylight daylight = Daylight.MORNING;
    private double sunset;
    private double gold;
    private String skyKey = "";
    private int detailFrame;
    private final Pane screens = new Pane() {
        @Override
        protected void layoutChildren() {
            for (Node n : getChildren()) {
                n.resizeRelocate(0, 0, getWidth(), getHeight());
            }
        }
    };
    private final StackPane sheets = new StackPane();
    private Node current;
    private double parallaxX;
    private double parallaxY;
    private double targetX;
    private double targetY;
    private double pace = 1;
    private double paceTarget = 1;
    private double clearing;
    private double clearingTarget;
    private double skyTime;
    /** What is drawn between the sky and the screens (the opening), or null. */
    private Node backdrop;
    private double nextHawk = 38;
    private double hawkStart = -1;

    public SkyboundShell(ArtKit art, Supplier<ViewSettings> settings) {
        this.art = art;
        this.settings = settings;
        sheets.setPickOnBounds(false);
        sky.setMouseTransparent(true);
        light.setMouseTransparent(true);
        light.setOpacity(0);
        warmth.setMouseTransparent(true);
        warmth.setOpacity(0);
        getChildren().addAll(sky, screens, sheets);
        setOnMouseMoved(e -> {
            targetX = getWidth() > 0 ? e.getSceneX() / getWidth() * 2 - 1 : 0;
            targetY = getHeight() > 0 ? e.getSceneY() / getHeight() * 2 - 1 : 0;
        });
        addEventFilter(javafx.scene.input.MouseEvent.MOUSE_MOVED, e -> {
            targetX = getWidth() > 0 ? e.getSceneX() / getWidth() * 2 - 1 : 0;
            targetY = getHeight() > 0 ? e.getSceneY() / getHeight() * 2 - 1 : 0;
        });
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        sky.resizeRelocate(0, 0, getWidth(), getHeight());
        details.setWidth(getWidth());
        details.setHeight(getHeight());
        light.resizeRelocate(0, 0, getWidth(), getHeight());
        warmth.resizeRelocate(0, 0, getWidth(), getHeight());
    }

    /** Rebuilds the sky layers when the size, mode or quality changed. */
    private void ensureSky() {
        int w = (int) Math.ceil(getWidth());
        int h = (int) Math.ceil(getHeight());
        if (w <= 0 || h <= 0) {
            return;
        }
        ViewSettings s = settings.get();
        String key = w + "x" + h + s.mode() + s.quality();
        if (key.equals(skyKey) && art.theme().equals(skyTheme)) {
            return;
        }
        if (!art.isSkyReady(w, h)) {
            return; // the sky before stays until the new one is worked out in the background
        }
        if (!art.theme().equals(skyTheme)) {
            leave(s);
            details.getGraphicsContext2D().clearRect(0, 0, w, h);
        }
        skyKey = key;
        skyTheme = art.theme();
        List<javafx.scene.image.Image> layers = art.skyLayers(w, h);
        sky.getChildren().clear();
        banks.clear();
        background = new javafx.scene.image.ImageView(layers.get(0));
        background.setFitWidth(w + 16);
        background.setFitHeight(h + 16);
        background.relocate(-8, -8);
        sky.getChildren().add(background);
        evening.clear();
        for (boolean golden : new boolean[]{false, true}) {
            // a theme's evening is painted a little later: a game never begins with it
            boolean later = !art.theme().isEmpty();
            javafx.scene.image.Image picture = later ? null : art.eveningSky(w, h, golden);
            if (picture != null || later) {
                javafx.scene.image.ImageView v = new javafx.scene.image.ImageView(picture);
                v.setFitWidth(w + 16);
                v.setFitHeight(h + 16);
                v.relocate(-8, -8);
                v.setVisible(false);
                evening.add(v);
                sky.getChildren().add(v);
            }
        }
        eveningIn = art.theme().isEmpty() ? -1 : 1.5;
        for (int i = 1; i < layers.size(); i++) {
            javafx.scene.image.ImageView a = new javafx.scene.image.ImageView(layers.get(i));
            javafx.scene.image.ImageView b = new javafx.scene.image.ImageView(layers.get(i));
            for (javafx.scene.image.ImageView v : List.of(a, b)) {
                v.setFitWidth(w + 1);
                v.setFitHeight(h + 10);
                v.setY(-5);
            }
            banks.add(new javafx.scene.image.ImageView[]{a, b});
            sky.getChildren().addAll(a, b);
        }
        boolean night = s.mode() == ArtKit.Mode.NIGHT;
        light.setStyle("-fx-background-color: radial-gradient(center 50% 50%, radius 60%, "
                + (night ? "rgba(146,172,220,0.55)" : "rgba(255,246,223,0.85)") + ", transparent);");
        View.skybound.art.Scenery scenery = art.scenery();
        warmth.setStyle("-fx-background-color: linear-gradient(to bottom, rgba(255,170,110,0) 20%, "
                + (night ? "rgba(255,150,110,0.16) 55%, rgba(120,80,130,0.10)" : "rgba(255,150,90,0.30) 55%, "
                + "rgba(190,110,130,0.20)") + ");");
        if (scenery != null) {
            Color c = scenery.sky().warmth();
            warmth.setStyle("-fx-background-color: linear-gradient(to bottom, " + Styles.rgba(c, 0) + " 20%, "
                    + Styles.rgba(c, night ? 0.14 : 0.22) + " 55%, " + Styles.rgba(c, 0.10) + ");");
        }
        sky.getChildren().addAll(warmth, light, details);
        if (leaving != null) {
            sky.getChildren().add(leaving);
        }
    }

    /** The look before, over the new one while it fades away; null most of the time. */
    private Group leaving;
    private String skyTheme = "";
    private static final double CHANGE = 0.8;

    /** Lets the sky that is shown now fade away slowly, when a theme comes or goes. */
    private void leave(ViewSettings s) {
        leaving = null;
        if (background == null || s.reducedMotion()) {
            return;
        }
        List<Node> old = new ArrayList<>(sky.getChildren());
        old.removeAll(List.of(warmth, light, details));
        old.removeIf(n -> n instanceof Group);
        sky.getChildren().clear();
        leaving = new Group(old);
    }

    /** Seconds until the next evening picture of a theme is painted, or below 0. */
    private double eveningIn = -1;

    /** Paints a theme's evening pictures one at a time, while the first turns are played. */
    private void tickEvening(double dt) {
        if (eveningIn < 0) {
            return;
        }
        eveningIn -= dt;
        for (int i = 0; i < evening.size() && eveningIn < 0; i++) {
            if (evening.get(i).getImage() == null) {
                evening.get(i).setImage(art.eveningSky((int) Math.ceil(getWidth()), (int) Math.ceil(getHeight()),
                        i == 1));
                eveningIn = i == 0 ? 1 : -1;
                break;
            }
        }
    }

    private void tickLeaving(double dt) {
        if (leaving != null) {
            leaving.setOpacity(leaving.getOpacity() - Math.min(dt, 0.05) / CHANGE);
            if (leaving.getOpacity() <= 0) {
                sky.getChildren().remove(leaving);
                leaving = null;
            }
        }
    }

    /** Re-applies the style sheet after a settings change. */
    /** Buttons that stand above everything, sheets too. */
    public void setWindowButtons(WindowButtons b) {
        StackPane.setAlignment(b, javafx.geometry.Pos.TOP_RIGHT);
        getChildren().add(b);
    }

    public void applyStyles(Scene scene) {
        scene.getStylesheets().setAll(Styles.dataUri(Styles.css(art.palette(), settings.get())));
    }

    /** Shows {@code screen} with a cross-fade. */
    public void show(Node screen) {
        if (screen == current) {
            return;
        }
        Node old = current;
        current = screen;
        if (!screens.getChildren().contains(screen)) {
            screens.getChildren().add(screen);
        }
        screen.toFront();
        Ui.enter(screen, settings.get(), 10);
        if (old != null) {
            Ui.exit(old, settings.get(), () -> {
                if (current != old) {
                    screens.getChildren().remove(old);
                    old.setOpacity(1);
                }
            });
        }
    }

    public Node current() {
        return current;
    }

    /** The sky slows (Hawk Vision), or stops (reduced motion). */
    public void setPace(double pace) {
        this.paceTarget = pace;
    }

    /** Puts {@code node} between the sky and the screens, filling the window; null takes it away. */
    public void setBackdrop(Node node) {
        getChildren().remove(backdrop);
        backdrop = node;
        if (node != null) {
            getChildren().add(1, node);
        }
    }

    /**
     * Looks down at the sky's cloud ocean, 0 to 1: the painted sky grows and slides up, and its lower edge stays on
     * the window's.
     */
    public void setGaze(double gaze) {
        double grow = 0.4 * Ease.clamp(gaze);
        sky.setScaleX(1 + grow);
        sky.setScaleY(1 + grow);
        sky.setTranslateY(-getHeight() * grow / 2);
        // the far birds belong to the level view: they fade out, and their canvas is not repainted meanwhile
        details.setOpacity(Ease.clamp(1 - gaze * 5));
        details.setVisible(gaze < 0.2);
    }

    /** The time of day follows the race: how much of the way home the leader has done, 0 to 1. */
    public void setDay(double way) {
        daylight = Daylight.at(way);
    }

    /** Fades slowly toward the wanted time of day. A sky that is not seen costs nothing. */
    private void tickDay(double dt) {
        sunset = near(Ease.approach(sunset, daylight.sunset(), dt, 5), daylight.sunset());
        gold = near(Ease.approach(gold, daylight.gold(), dt, 5), daylight.gold());
        double[] seen = {sunset, gold};
        for (int i = 0; i < evening.size(); i++) {
            javafx.scene.image.ImageView v = evening.get(i);
            v.setVisible(seen[i] > 0 && (i == 1 || gold < 1));
            v.setOpacity(seen[i]);
            v.setTranslateX(parallaxX * 4);
            v.setTranslateY(parallaxY * 4);
        }
        warmth.setVisible(sunset > 0);
        warmth.setOpacity(sunset * (1 - 0.4 * gold));
    }

    private static double near(double value, double wanted) {
        return Math.abs(value - wanted) < 0.004 ? wanted : value;
    }

    /** The clouds part (victory), 0 to 1. */
    public void setClearing(double clearing) {
        this.clearingTarget = clearing;
    }

    @Override
    public void tick(double now, double dt) {
        ViewSettings s = settings.get();
        double p = s.reducedMotion() ? 0 : paceTarget;
        pace = Ease.approach(pace, p, dt, 0.6);
        clearing = Ease.approach(clearing, clearingTarget, dt, 1.8);
        parallaxX = Ease.approach(parallaxX, s.reducedMotion() ? 0 : targetX, dt, 0.9);
        parallaxY = Ease.approach(parallaxY, s.reducedMotion() ? 0 : targetY, dt, 0.9);
        skyTime += dt * pace;
        double hawk = -1;
        if (!s.reducedMotion() && s.quality() == ArtKit.Quality.HIGH) {
            if (detailFrame < 0) {
                detailFrame = 0;
            }
            if (hawkStart < 0 && skyTime > nextHawk) {
                hawkStart = skyTime;
            }
            if (hawkStart >= 0) {
                hawk = (skyTime - hawkStart) / 14.0;
                if (hawk >= 1) {
                    hawkStart = -1;
                    nextHawk = skyTime + 55 + (skyTime * 7) % 30;
                    hawk = -1;
                }
            }
        }
        ensureSky();
        tickLeaving(dt);
        tickEvening(dt);
        tickDay(dt);
        double w = getWidth();
        if (background != null) {
            background.setTranslateX(parallaxX * 4);
            background.setTranslateY(parallaxY * 4);
        }
        for (int i = 0; i < banks.size(); i++) {
            double depth = (i + 1.0) / banks.size();
            double offset = (skyTime * art.cloudSpeed(i + 1)) % Math.max(1, w);
            double px = parallaxX * 6 * (1 - depth * 0.6);
            javafx.scene.image.ImageView[] pair = banks.get(i);
            pair[0].setTranslateX(offset + px - w);
            pair[1].setTranslateX(offset + px);
            pair[0].setTranslateY(parallaxY * 3 * (1 - depth * 0.6));
            pair[1].setTranslateY(parallaxY * 3 * (1 - depth * 0.6));
            double fade = 1 - clearing * (0.45 + 0.4 * depth);
            pair[0].setOpacity(fade);
            pair[1].setOpacity(fade);
        }
        light.setOpacity(clearing);
        // the details are small strokes; repaint them every other frame at most
        if (s.quality() == ArtKit.Quality.HIGH && details.isVisible() && pace > 0.01
                && (detailFrame++ % 2 == 0 || hawk >= 0)) {
            var g = details.getGraphicsContext2D();
            g.clearRect(0, 0, details.getWidth(), details.getHeight());
            art.paintSkyDetails(g, details.getWidth(), details.getHeight(),
                    new ArtKit.SkyState(skyTime, parallaxX, parallaxY, pace, clearing, hawk));
        } else if (s.quality() == ArtKit.Quality.LOW && detailFrame != -1) {
            details.getGraphicsContext2D().clearRect(0, 0, details.getWidth(), details.getHeight());
            detailFrame = -1;
        }
    }

    // ---- sheets --------------------------------------------------------------------------------------------------

    /** {@code r} runs when a click beside the last open sheet closed it, so whatever waited for the sheet goes on. */
    public void onDismiss(Runnable r) {
        onDismiss = r;
    }

    private Runnable onDismiss = () -> { };

    /** A centred glass sheet with a title, content and actions. Returns it so the caller can close it. */
    public Region sheet(String title, Node content, Button... actions) {
        VBox card = new VBox(16);
        card.getStyleClass().add("card");
        Words.turns(card);
        card.setPadding(new Insets(28, 34, 26, 34));
        card.setMaxWidth(Math.min(720 * settings.get().uiScale(), getWidth() - 40));
        card.setMaxHeight(Math.min(getHeight() - 60, Region.USE_PREF_SIZE));
        Label t = Ui.label(title, "h2");
        card.getChildren().add(t);
        if (content != null) {
            card.getChildren().add(content);
        }
        if (actions.length > 0) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_RIGHT);
            row.getChildren().add(Ui.spacer());
            row.getChildren().addAll(actions);
            card.getChildren().add(row);
        }
        StackPane scrim = new StackPane(card);
        scrim.setStyle("-fx-background-color: rgba(6,17,36,0.18);");
        scrim.setOnMouseClicked(e -> {
            if (e.getTarget() == scrim) {
                boolean last = sheets.getChildren().size() == 1;
                closeSheet(scrim);
                if (last) {
                    onDismiss.run();
                }
            }
        });
        sheets.getChildren().add(scrim);
        Ui.enter(card, settings.get(), 16);
        if (actions.length > 0) {
            actions[actions.length - 1].requestFocus();
        }
        return scrim;
    }

    /** A scrolling body for long sheets. */
    public static ScrollPane scroll(Node body, double maxHeight) {
        ScrollPane sp = new ScrollPane(body);
        sp.setFitToWidth(true);
        sp.setMaxHeight(maxHeight);
        sp.setPrefViewportHeight(maxHeight);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return sp;
    }

    public void closeSheet(Node sheet) {
        Ui.exit(sheet, settings.get(), () -> sheets.getChildren().remove(sheet));
    }

    public void closeAllSheets() {
        for (Node n : new ArrayList<>(sheets.getChildren())) {
            closeSheet(n);
        }
    }

    public boolean hasSheet() {
        return !sheets.getChildren().isEmpty();
    }

    public boolean isLastSheet() {
        return sheets.getChildren().size() == 1;
    }

    /** The topmost sheet, or null. */
    public Node topSheet() {
        List<Node> list = sheets.getChildren();
        return list.isEmpty() ? null : list.get(list.size() - 1);
    }

    /** A yes / no dialog in the game's own style. */
    public void confirm(String title, String text, String yes, String no, Runnable onYes, Runnable onNo) {
        Label body = Ui.label(text, "muted");
        body.setWrapText(true);
        Region[] holder = new Region[1];
        Button noB = Ui.button(no, "quiet", () -> {
            closeSheet(holder[0]);
            onNo.run();
        });
        Button yesB = Ui.button(yes, "primary", () -> {
            closeSheet(holder[0]);
            onYes.run();
        });
        holder[0] = sheet(title, body, noB, yesB);
    }

    /** A dialog with three choices. */
    public void choose(String title, String text, String a, Runnable onA, String b, Runnable onB, String c,
                       Runnable onC) {
        Label body = Ui.label(text, "muted");
        body.setWrapText(true);
        Region[] holder = new Region[1];
        Button cb = Ui.button(c, "link", () -> {
            closeSheet(holder[0]);
            onC.run();
        });
        Button bb = Ui.button(b, "quiet", () -> {
            closeSheet(holder[0]);
            onB.run();
        });
        Button ab = Ui.button(a, "primary", () -> {
            closeSheet(holder[0]);
            onA.run();
        });
        holder[0] = sheet(title, body, cb, bb, ab);
    }
}
