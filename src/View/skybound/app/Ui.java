package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

/** Small building blocks shared by the Skybound screens. */
public final class Ui {

    private Ui() {
    }

    public static final Interpolator SCREEN = Interpolator.SPLINE(0.2, 0, 0, 1);

    public static Button button(String text, String style, Runnable action) {
        Button b = new Button(text);
        b.getStyleClass().setAll(style);
        b.setOnAction(e -> action.run());
        b.setMnemonicParsing(false);
        if (!style.equals("answer")) {
            b.setAlignment(Pos.CENTER); // the default button style, which centres text, is replaced
        }
        easeHover(b);
        // answers are the course's own words
        return style.equals("answer") ? b : Words.follow(b);
    }

    /** How many steps the hover light has in the stylesheet ({@code :light1} to {@code :light6}). */
    static final int LIGHT_STEPS = 6;
    private static final PseudoClass[] LIGHT = new PseudoClass[LIGHT_STEPS + 1];

    static {
        for (int i = 1; i <= LIGHT_STEPS; i++) {
            LIGHT[i] = PseudoClass.getPseudoClass("light" + i);
        }
    }

    /** The hover (or keyboard focus) light fades in and out over 130 ms instead of switching. */
    static void easeHover(Button b) {
        DoubleProperty level = new SimpleDoubleProperty(0);
        int[] step = {0};
        level.addListener((o, was, is) -> {
            int next = (int) Math.round(is.doubleValue() * LIGHT_STEPS);
            if (next == step[0]) {
                return;
            }
            if (step[0] > 0) {
                b.pseudoClassStateChanged(LIGHT[step[0]], false);
            }
            if (next > 0) {
                b.pseudoClassStateChanged(LIGHT[next], true);
            }
            step[0] = next;
        });
        Timeline fade = new Timeline();
        ChangeListener<Boolean> update = (o, was, is) -> {
            double to = b.isHover() || b.isFocused() ? 1 : 0;
            fade.stop();
            fade.getKeyFrames().setAll(new KeyFrame(Duration.millis(130),
                    new KeyValue(level, to, Interpolator.EASE_OUT)));
            fade.play();
        };
        b.hoverProperty().addListener(update);
        b.focusedProperty().addListener(update);
    }

    /** The small drawings of the icon buttons, on a 16 by 16 grid. */
    public static final class Icon {
        public static final String BACK = "M3 2h2v12H3z M14 2v12L6 8z";
        public static final String FORWARD = "M11 2h2v12h-2z M2 2v12l8-6z";
        public static final String PLAY = "M4 1.5l10 6.5-10 6.5z";
        public static final String PAUSE = "M3 2h3.5v12H3z M9.5 2H13v12H9.5z";
        public static final String CLOSE = "M3 4.4L4.4 3 8 6.6 11.6 3 13 4.4 9.4 8 13 11.6 11.6 13 8 9.4 4.4 13 3 11.6 "
                + "6.6 8z";
        public static final String INFO = "M6.8 6.5h2.4V13.5H6.8z M6.8 2.5h2.4v2.4H6.8z";
        public static final String LEFT = "M10.5 2L12 3.5 7.5 8 12 12.5 10.5 14 4.5 8z";
        public static final String RIGHT = "M5.5 2L4 3.5 8.5 8 4 12.5 5.5 14 11.5 8z";

        public static final String DOWN = "M2.6 5L8 10.4 13.4 5 15 6.6 8 13.6 1 6.6z";
        public static final String PERSON = "M8 1.2a3.4 3.4 0 0 1 0 6.8 3.4 3.4 0 0 1 0-6.8z "
                + "M1.6 15c0-3.6 2.8-5.8 6.4-5.8s6.4 2.2 6.4 5.8z";
        public static final String LOCK_OPEN = "M2.5 7.5h11V15h-11z M4.6 7.5V4.4a3.4 3.4 0 0 1 6.6-1.1l-1.6.6"
                + "a1.7 1.7 0 0 0-3.3.5v3.1z";

        private Icon() {
        }
    }

    /** A small drawing that means the same in every direction of writing. */
    static SVGPath glyph(String drawing) {
        SVGPath p = new SVGPath();
        p.setContent(drawing);
        p.getStyleClass().add("glyph");
        p.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        return p;
    }

    /** A person's outline, {@code size} high: whoever is signed in. */
    static Region person(double size) {
        SVGPath p = glyph(Icon.PERSON);
        p.setScaleX(size / 16);
        p.setScaleY(size / 16);
        javafx.scene.layout.StackPane box = new javafx.scene.layout.StackPane(p);
        box.setMinSize(size, size);
        box.setMaxSize(size, size);
        return box;
    }

    /** A gold coin. */
    static Region coin() {
        Region r = new Region();
        r.getStyleClass().add("coin");
        r.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        r.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return r;
    }

    /** A button with a drawing instead of a word; {@code name} is its tooltip and what a screen reader says. */
    public static Button icon(String drawing, String name, Runnable action) {
        Button b = button("", "icon", action);
        setIcon(b, drawing, name);
        b.setMinWidth(Region.USE_PREF_SIZE);
        return b;
    }

    public static void setIcon(Button b, String drawing, String name) {
        SVGPath path = new SVGPath();
        path.setContent(drawing);
        path.getStyleClass().add("glyph");
        b.setGraphic(path);
        b.setAccessibleText(Words.t(name));
        tip(b, name);
    }

    /** A small explanation that appears only when the pointer rests on {@code node}. */
    public static void tip(Control node, String text) {
        Tooltip t = Words.tip(text);
        t.setShowDelay(Duration.millis(350));
        node.setTooltip(t);
    }

    /** A label in the language of the interface. */
    public static Label label(String text, String... styles) {
        return Words.follow(plain(text, styles));
    }

    /** A label that shows exactly {@code text}: a question, or what a player typed. */
    public static Label plain(String text, String... styles) {
        Label l = new Label(text);
        l.getStyleClass().addAll(styles);
        return l;
    }

    /** A label for Hebrew (or any right-to-left) text: right-aligned and laid out right to left. */
    public static Label rtl(String text, String... styles) {
        Label l = plain(text, styles);
        l.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        l.setWrapText(true);
        return l;
    }

    /** True when the text has Hebrew letters. */
    public static boolean isHebrew(String text) {
        for (int i = 0; i < text.length(); i++) {
            Character.UnicodeBlock b = Character.UnicodeBlock.of(text.charAt(i));
            if (b == Character.UnicodeBlock.HEBREW) {
                return true;
            }
        }
        return false;
    }

    /** The language {@code text} is most likely in: "he", "ar" or "en". */
    public static String languageOf(String text) {
        return isHebrew(text) ? "he" : text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c)
                == Character.UnicodeScript.ARABIC) ? "ar" : "en";
    }

    /** Whether the player is writing somewhere on the screen of {@code n}; nothing may take the cursor away then. */
    static boolean isWriting(javafx.scene.Node n) {
        return n.getScene() != null && n.getScene().getFocusOwner() instanceof javafx.scene.control.TextInputControl;
    }

    /** A label that picks its direction from its text. */
    public static Label auto(String text, String... styles) {
        return isHebrew(text) ? rtl(text, styles) : plain(text, styles);
    }

    /** A player's emblem as a small node. */
    public static Canvas emblem(ArtKit art, PlayerColor color, double size) {
        Canvas c = new Canvas(size, size);
        art.paintEmblem(c.getGraphicsContext2D(), color, size / 2, size / 2, size / 2 - 1);
        return c;
    }

    /** A league's badge; {@code step} 1 to 3. */
    public static Canvas badge(int league, int step, double size) {
        Canvas c = new Canvas(size, size);
        View.skybound.art.LeagueBadge.paint(c.getGraphicsContext2D(), 0, 0, size, league, step);
        return c;
    }

    /** Fades and slides a node in (an interface transition, 280 ms). */
    public static void enter(Node node, ViewSettings s, double fromY) {
        node.setOpacity(0);
        FadeTransition f = new FadeTransition(Duration.millis(280 / s.speed()), node);
        f.setToValue(1);
        f.setInterpolator(SCREEN);
        if (s.reducedMotion()) {
            f.play();
            return;
        }
        node.setTranslateY(fromY);
        TranslateTransition t = new TranslateTransition(Duration.millis(320 / s.speed()), node);
        t.setToY(0);
        t.setInterpolator(SCREEN);
        new ParallelTransition(f, t).play();
    }

    /** Fades a node out, then runs {@code then}. */
    public static void exit(Node node, ViewSettings s, Runnable then) {
        FadeTransition f = new FadeTransition(Duration.millis(200 / s.speed()), node);
        f.setToValue(0);
        f.setInterpolator(SCREEN);
        f.setOnFinished(e -> then.run());
        f.play();
    }

    /** A flexible gap. */
    public static Region spacer() {
        Region r = new Region();
        javafx.scene.layout.HBox.setHgrow(r, javafx.scene.layout.Priority.ALWAYS);
        javafx.scene.layout.VBox.setVgrow(r, javafx.scene.layout.Priority.ALWAYS);
        return r;
    }

    /** The jewel names of the four colours, as the screen shows them. */
    public static String jewel(PlayerColor c) {
        return switch (c) {
            case GREEN -> "Emerald";
            case BLUE -> "Sapphire";
            case RED -> "Ruby";
            case YELLOW -> "Amber";
        };
    }

    public static String ordinal(int n) {
        return switch (n) {
            case 1 -> "1st";
            case 2 -> "2nd";
            case 3 -> "3rd";
            default -> n + "th";
        };
    }
}
