package View.skybound.app;

import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Minimize, a smaller window, and close, for the full screen, where Windows shows no buttons of its own. They slide in
 * when the cursor touches the top right corner of the screen, and go away with it.
 */
public final class WindowButtons extends HBox {

    private static final double WIDE = 50;
    private static final double HIGH = 34;
    /** The cursor calls them only from the very edge, so they never come while somebody uses the buttons below. */
    private static final double EDGE = 4;
    private static final double REACH = 3 * WIDE + 60;

    private final Button minimize;
    private final Button smaller;
    private final Button close;
    private final TranslateTransition slide = new TranslateTransition(Duration.millis(160), this);
    private final PauseTransition leaving = new PauseTransition(Duration.millis(450));
    private boolean out;

    public WindowButtons(Runnable onMinimize, Runnable onSmaller, Runnable onClose) {
        minimize = button("M 0 5 L 10 5", "Minimize", "rgba(128,128,128,0.28)", null, onMinimize);
        smaller = button("M 0 3 L 7 3 L 7 10 L 0 10 Z M 3 3 L 3 0 L 10 0 L 10 7 L 7 7", "Smaller window (F11)",
                "rgba(128,128,128,0.28)", null, onSmaller);
        close = button("M 0 0 L 10 10 M 10 0 L 0 10", "Close the game", "#C42B1C", Color.WHITE, onClose);
        getChildren().addAll(minimize, smaller, close);
        getStyleClass().add("glass");
        setStyle("-fx-background-radius: 0 0 0 12; -fx-border-width: 0;");
        setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        setTranslateY(-HIGH - 30);
        setVisible(false);
        leaving.setOnFinished(e -> show(false));
    }

    private static Button button(String icon, String what, String under, Color on, Runnable run) {
        Button b = new Button();
        SVGPath p = new SVGPath();
        p.setContent(icon);
        p.setFill(Color.TRANSPARENT);
        p.setStrokeWidth(1.2);
        p.setStrokeLineCap(StrokeLineCap.ROUND);
        b.setGraphic(p);
        b.getStyleClass().setAll("chip");
        b.setFocusTraversable(false); // Space rolls the dice, it must not press these
        b.setMinSize(WIDE, HIGH);
        b.setPrefSize(WIDE, HIGH);
        b.setOnAction(e -> run.run());
        p.strokeProperty().bind(javafx.beans.binding.Bindings.createObjectBinding(
                () -> b.isHover() && on != null ? on : b.getTextFill(), b.hoverProperty(), b.textFillProperty()));
        b.styleProperty().bind(javafx.beans.binding.Bindings.when(b.hoverProperty())
                .then("-fx-background-radius: 0; -fx-background-color: " + under + ";").otherwise(""));
        Ui.tip(b, what);
        b.setAccessibleText(what);
        return b;
    }

    /** Watches the cursor; {@code needed} says whether the window has no buttons of its own now. */
    public void watch(Scene scene, BooleanSupplier needed) {
        scene.addEventFilter(MouseEvent.ANY, e -> {
            if (e.getEventType() != MouseEvent.MOUSE_MOVED && e.getEventType() != MouseEvent.MOUSE_DRAGGED) {
                return;
            }
            boolean near = e.getSceneX() > scene.getWidth() - REACH;
            if (!needed.getAsBoolean()) {
                show(false);
            } else if (near && e.getSceneY() <= EDGE) {
                leaving.stop();
                show(true);
            } else if (out && near && e.getSceneY() <= HIGH + 14) {
                leaving.stop();
            } else if (out && leaving.getStatus() != javafx.animation.Animation.Status.RUNNING) {
                leaving.playFromStart();
            }
        });
    }

    private void show(boolean on) {
        if (out == on) {
            return;
        }
        out = on;
        leaving.stop();
        slide.stop();
        setVisible(true);
        slide.setToY(on ? 0 : -HIGH - 30);
        slide.setOnFinished(e -> setVisible(on));
        slide.play();
    }

    public boolean isOut() {
        return out;
    }

    /** Minimize, smaller, close. */
    public List<Button> buttons() {
        return List.of(minimize, smaller, close);
    }
}
