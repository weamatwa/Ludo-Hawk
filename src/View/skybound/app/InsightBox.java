package View.skybound.app;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Hawk's Insight on a question card: why the answer is right, and the lecture it came from. */
public final class InsightBox extends VBox {

    /** What the box says. */
    public record Text(String why, String source) { }

    public InsightBox(Text text) {
        super(6);
        getStyleClass().add("insight");
        setPadding(new Insets(12, 16, 12, 16));
        Label why = Ui.auto(text.why());
        why.setWrapText(true);
        why.setMinHeight(USE_PREF_SIZE);
        Label source = Ui.label(text.source(), "small", "muted");
        source.setWrapText(true);
        getChildren().addAll(Ui.label("HAWK'S INSIGHT", "caps"), why, source);
        setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
    }
}
