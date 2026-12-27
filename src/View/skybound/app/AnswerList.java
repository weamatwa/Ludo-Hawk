package View.skybound.app;

import Model.Question;

import javafx.geometry.NodeOrientation;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** The four numbered answers of a question. Only the first choice counts; afterwards the right one is marked. */
public final class AnswerList extends VBox {

    private final List<Button> buttons = new ArrayList<>();
    private boolean answered;

    public AnswerList(Question q, boolean open, IntConsumer chosen) {
        super(12);
        for (int i = 0; i < q.answers().size(); i++) {
            int index = i;
            String a = q.answers().get(i);
            Button b = Ui.button(a, "answer", () -> {
                if (!answered) {
                    answered = true;
                    chosen.accept(index);
                }
            });
            Label number = Ui.label(String.valueOf(i + 1), "caps");
            number.setMinWidth(18);
            number.setPrefWidth(18); // the button works out its height from this, not from the least width
            b.setGraphic(number);
            b.setGraphicTextGap(12);
            boolean rtl = Ui.isHebrew(a) || Ui.isHebrew(q.text());
            b.setNodeOrientation(rtl ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
            b.setStyle("-fx-alignment: center-left;"); // mirrored for right-to-left, so the number leads either way
            b.setMaxWidth(Double.MAX_VALUE);
            b.setWrapText(true);
            b.setMinHeight(USE_PREF_SIZE);
            b.setDisable(!open);
            buttons.add(b);
            getChildren().add(b);
        }
    }

    public void focusFirst() {
        if (!buttons.isEmpty() && !Ui.isWriting(this)) {
            buttons.get(0).requestFocus();
        }
    }

    /** Chooses an answer by its place (the keys 1 to 4). Returns false when there is no such answer. */
    public boolean choose(int index) {
        if (index < 0 || index >= buttons.size()) {
            return false;
        }
        buttons.get(index).fire();
        return true;
    }

    /** Takes a wrong answer away (a Lucky Hint): it cannot be chosen any more. */
    public void takeAway(int index) {
        Button b = buttons.get(index);
        b.setDisable(true);
        b.setOpacity(0.25);
    }

    /** Marks the right answer, and the chosen one if it was wrong. */
    public void mark(int right, int chosen) {
        for (int i = 0; i < buttons.size(); i++) {
            Button b = buttons.get(i);
            b.setDisable(false);
            b.setMouseTransparent(true);
            b.setFocusTraversable(false);
            if (i == right) {
                b.getStyleClass().add("right");
            } else if (i == chosen) {
                b.getStyleClass().add("wrong");
            }
        }
    }
}
