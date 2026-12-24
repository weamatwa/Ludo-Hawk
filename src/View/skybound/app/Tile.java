package View.skybound.app;

import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/** A large choice: a title, a small mark beside it, and a line or more that explains it. Tiles in a row are equal. */
final class Tile extends Button {

    static final String CHOSEN = "M2.5 8.2L4 6.7l2.6 2.6L12 3.6l1.5 1.5-6.9 7.1z";

    private final Label title;
    private final Label text;
    private final VBox box;
    private final BooleanProperty chosen = new SimpleBooleanProperty();

    /**
     * @param mark a drawing as in {@link Ui.Icon}
     * @param choice true: it can be the chosen one, and only then has its mark; false: pressing it goes on
     */
    Tile(String title, String text, String mark, boolean choice, Runnable action) {
        this.title = Ui.label(title, "h3");
        this.text = Ui.label(text, "small", "muted");
        this.title.setWrapText(true);
        this.text.setWrapText(true);
        this.text.setMinHeight(Region.USE_PREF_SIZE);
        SVGPath sign = new SVGPath();
        sign.setContent(mark);
        sign.getStyleClass().add("glyph");
        if (choice) {
            sign.visibleProperty().bind(chosen);
            sign.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT); // arrows turn with the language, this doesn't
        }
        HBox top = new HBox(4, this.title, sign);
        this.title.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(this.title, Priority.ALWAYS);
        top.setAlignment(Pos.CENTER_LEFT);
        box = new VBox(3, top, this.text);
        box.setMouseTransparent(true);
        getStyleClass().setAll("tile");
        setGraphic(box);
        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        setAlignment(Pos.TOP_LEFT);
        setMinWidth(0);
        setPrefWidth(100);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        HBox.setHgrow(this, Priority.ALWAYS);
        setOnAction(e -> action.run());
        Ui.easeHover(this);
        // made of what is on screen, so it follows the language too
        accessibleTextProperty().bind(Bindings.createStringBinding(() -> this.title.getText() + ". "
                        + this.text.getText() + (chosen.get() ? " " + Words.t("Chosen") : ""),
                this.title.textProperty(), this.text.textProperty(), chosen));
    }

    void setChosen(boolean on) {
        chosen.set(on);
        getStyleClass().setAll("tile");
        if (on) {
            getStyleClass().add("on");
        }
    }

    boolean isChosen() {
        return chosen.get();
    }

    void explain(String what) {
        text.setText(what);
    }

    /** Without its text it needs little room; a screen reader still says it. */
    void setShort(boolean on) {
        shown(text, !on);
    }

    private static void shown(Node n, boolean on) {
        n.setVisible(on);
        n.setManaged(on);
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    @Override
    protected double computePrefHeight(double width) {
        Insets in = getInsets();
        double w = (width > 0 ? width : getPrefWidth()) - in.getLeft() - in.getRight();
        return in.getTop() + in.getBottom() + Math.ceil(box.prefHeight(w));
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    @Override
    protected void layoutChildren() {
        Insets in = getInsets();
        box.setPrefWidth(getWidth() - in.getLeft() - in.getRight());
        super.layoutChildren();
    }
}
