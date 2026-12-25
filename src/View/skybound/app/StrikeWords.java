package View.skybound.app;

import View.skybound.art.ArtKit;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.transform.Scale;

/** A player's sign and name in the {@link StrikeCutIn}, and under them what the rider says. */
final class StrikeWords extends Group {

    private final ArtKit art;
    private final StrikeCutIn.Side who;
    private final VBox box = new VBox();
    private final HBox row = new HBox();
    private final Label name;
    private final Label line;
    private final Scale small = new Scale(1, 1);

    /** @param line what it says in English, or null for nothing */
    StrikeWords(ArtKit art, StrikeCutIn.Side who, String line) {
        this.art = art;
        this.who = who;
        this.name = Ui.label(who.name());
        this.line = line == null ? null : Ui.label(line);
        row.setAlignment(Pos.CENTER_LEFT);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().add(row);
        if (line != null) {
            box.getChildren().add(this.line);
        }
        box.setNodeOrientation(Words.rightToLeft() ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
        box.setManaged(false);
        box.getTransforms().add(small);
        getChildren().add(box);
    }

    /** Fills {@code to} from its lower edge, at the side where reading begins. */
    void arrange(Rectangle2D to, double tall, double scale) {
        double letters = tall * 0.092 * scale;
        String family = "-fx-font-family: \"" + art.palette().display(12).getFamily() + "\"; -fx-text-fill: ";
        name.setStyle(family + "#FFE0A6; -fx-font-size: " + letters + "px;");
        Canvas sign = Ui.emblem(art, who.color(), Math.round(letters * 1.35));
        sign.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        row.getChildren().setAll(sign, name);
        row.setSpacing(letters * 0.45);
        if (line != null) {
            // Hebrew and Arabic have no slanted letters
            line.setStyle(family + "#FFF6E2; -fx-font-size: " + letters * 1.5 + "px;"
                    + (Words.rightToLeft() ? "" : " -fx-font-style: italic;"));
        }
        box.applyCss();
        double wide = Math.ceil(box.prefWidth(-1)) + 1;
        double high = Math.ceil(box.prefHeight(-1));
        box.resize(wide, high);
        box.layout();
        double k = StrikeLayout.fit(wide, high, to);
        small.setX(k);
        small.setY(k);
        box.setLayoutX(Words.rightToLeft() ? to.getMaxX() - wide * k : to.getMinX());
        box.setLayoutY(to.getMaxY() - high * k);
    }
}
