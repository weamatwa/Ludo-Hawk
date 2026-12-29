package View.skybound.app;

import Model.Difficulty;
import Model.Question;
import View.AdminLoginView;
import View.AdminView;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The administrator's questions: all of them on the left, the open one on the right, in the look of every other Skybound
 * screen. It only shows and reports; the rules, and who may change anything, are the controller's.
 */
public final class QuestionsScreen extends Pane implements AdminView {

    private final Supplier<ViewSettings> settings;
    private final AdminSignIn signIn = new AdminSignIn();
    private final VBox card = new VBox();
    private final Label summary = Ui.label("", "small", "muted");
    private final Label notice = Ui.label("", "small", "bad");
    private final Button reload = Ui.button("Reload", "small-quiet", () -> this.onReload.run());
    private final Button leave = Ui.button("Back to menu", "small-quiet", () -> this.onLogOut.run());

    // the list
    private final HBox filters = new HBox(4);
    private final Map<Difficulty, Button> levelFilters = new EnumMap<>(Difficulty.class);
    private final Button all = Ui.button("All", "chip", () -> filter(null));
    private final VBox rows = new VBox(6);
    private final FitScroll list = new FitScroll(rows, () -> Double.MAX_VALUE);
    private final VBox left = new VBox(8, filters, list);
    private List<Question> questions = List.of();
    private Difficulty only;
    private int selected = -1;

    // the form
    private final Label title = Ui.label("New question", "h3");
    private final TextArea text = area();
    private final Map<Difficulty, Button> levels = new EnumMap<>(Difficulty.class);
    private Difficulty level = Difficulty.EASY;
    private final List<Button> marks = new ArrayList<>();
    private final List<TextArea> answers = new ArrayList<>();
    private int correct = -1;
    private final Label message = Ui.label("", "small");
    private final VBox form = new VBox(10);
    private final FitScroll formScroll = new FitScroll(form, () -> Double.MAX_VALUE);
    private final Button fresh = Ui.button("New question", "small-quiet", () -> this.onNew.run());
    private final Button delete = Ui.button("Delete", "quiet", () -> this.onDelete.run());
    private final Button save = Ui.button("Add Question", "primary", () -> this.onSave.run());
    private final HBox actions = new HBox(10, delete, Ui.spacer(), save);
    private final Label asked = Ui.label("");
    private final Button no = Ui.button("Keep", "quiet", () -> answer(false));
    private final Button yes = Ui.button("Delete", "primary", () -> answer(true));
    private final VBox asking = new VBox(10, asked, new HBox(10, Ui.spacer(), no, yes));
    private final VBox right = new VBox(10);
    private final HBox both = new HBox(26, left, right);

    private boolean login;
    private boolean busy;
    private boolean editing;
    private Object question;
    private Runnable onReload = () -> { };
    private Runnable onLogOut = () -> { };
    private Runnable onNew = () -> { };
    private Runnable onSave = () -> { };
    private Runnable onDelete = () -> { };
    private Runnable onSelect = () -> { };

    public QuestionsScreen(Supplier<ViewSettings> settings) {
        this.settings = settings;
        card.getStyleClass().add("glass");
        Words.turns(card);
        for (Label l : List.of(summary, notice, message, asked)) {
            l.setWrapText(true);
            l.setMinHeight(Region.USE_PREF_SIZE);
            l.managedProperty().bind(l.textProperty().isNotEmpty());
        }
        buildList();
        buildForm();
        getChildren().add(card);
        showLogin(false);
        showForm(null);
    }

    private void buildList() {
        filters.getChildren().add(all);
        for (Difficulty d : Difficulty.values()) {
            Button b = Ui.button(nameOf(d), "chip", () -> filter(d));
            levelFilters.put(d, b);
            filters.getChildren().add(b);
        }
        filters.getChildren().forEach(b -> ((Button) b).setMinWidth(Region.USE_PREF_SIZE));
        rows.setPadding(new Insets(3, 10, 3, 3));
        VBox.setVgrow(list, Priority.ALWAYS);
    }

    private void buildForm() {
        HBox choice = new HBox(4);
        for (Difficulty d : Difficulty.values()) {
            Button b = Ui.button(nameOf(d), "chip", () -> pickLevel(d));
            b.setMinWidth(Region.USE_PREF_SIZE);
            levels.put(d, b);
            choice.getChildren().add(b);
        }
        VBox four = new VBox(8);
        for (int i = 0; i < Question.ANSWERS; i++) {
            int index = i;
            Button mark = Ui.button(String.valueOf(i + 1), "mark", () -> pickCorrect(index));
            mark.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            Ui.tip(mark, "This is the correct answer");
            TextArea f = area();
            HBox.setHgrow(f, Priority.ALWAYS);
            HBox row = new HBox(10, mark, f);
            row.setAlignment(Pos.CENTER_LEFT);
            marks.add(mark);
            answers.add(f);
            four.getChildren().add(row);
        }
        Label questionTitle = caption("Question", text);
        Label answersTitle = Ui.label("Answers: press the number of the correct one", "small", "muted");
        form.getChildren().addAll(questionTitle, text, Ui.label("Level", "small", "muted"), choice, answersTitle, four);
        form.setPadding(new Insets(0, 10, 4, 2));
        HBox head = new HBox(10, title, Ui.spacer(), fresh);
        head.setAlignment(Pos.CENTER_LEFT);
        actions.setAlignment(Pos.CENTER_LEFT);
        for (Button b : List.of(fresh, delete, save, no, yes, reload, leave)) {
            b.setMinWidth(Region.USE_PREF_SIZE);
        }
        right.getChildren().addAll(head, formScroll, message, actions, asking);
        ask(null);
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);
        VBox.setVgrow(both, Priority.ALWAYS);
        both.setMinHeight(0);
        left.setMinHeight(0);
        right.setMinHeight(0);
    }

    private static Label caption(String words, TextInputControl f) {
        Label l = Ui.label(words, "small", "muted");
        l.setLabelFor(f);
        f.setAccessibleText(l.getText());
        l.textProperty().addListener((o, was, is) -> f.setAccessibleText(is));
        return l;
    }

    /** A field as high as its text, which is one line of the bank: Enter does nothing and Tab goes to the next field. */
    private static TextArea area() {
        TextArea f = new Grown();
        f.setWrapText(true);
        f.setMinHeight(Region.USE_PREF_SIZE);
        f.setPrefColumnCount(10);
        f.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ENTER) {
                e.consume();
            } else if (e.getCode() == KeyCode.TAB && !e.isControlDown()) {
                f.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, e.getCharacter(), e.getText(), KeyCode.TAB,
                        e.isShiftDown(), true, false, false)); // Ctrl+Tab leaves a field of several lines
                e.consume();
            }
        });
        directed(f);
        return f;
    }

    private static final class Grown extends TextArea {

        private final Text ruler = new Text();

        Grown() {
            textProperty().addListener((o, was, is) -> requestLayout());
        }

        @Override
        public Orientation getContentBias() {
            return Orientation.HORIZONTAL;
        }

        @Override
        protected double computePrefHeight(double width) {
            ruler.setText(getText().isEmpty() ? " " : getText());
            ruler.setFont(getFont());
            double w = width > 0 ? width : getWidth();
            // without the air at its sides, and the room JavaFX keeps for a scroll bar while the text is a line too long
            ruler.setWrappingWidth(w > 80 ? w - 44 : 0);
            return Math.ceil(ruler.getLayoutBounds().getHeight()) + 18;
        }
    }

    /** A Hebrew or Arabic question is written from the right, an English one from the left, whatever the interface is in. */
    private static void directed(TextInputControl f) {
        f.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        f.textProperty().addListener((o, was, is) -> f.setNodeOrientation(direction(is)));
    }

    private static NodeOrientation direction(String s) {
        return Ui.languageOf(s == null ? "" : s).equals("en") ? NodeOrientation.LEFT_TO_RIGHT
                : NodeOrientation.RIGHT_TO_LEFT;
    }

    // ---- the login and the way out --------------------------------------------------------------------------------

    public AdminLoginView signIn() {
        return signIn;
    }

    /** The login, or else the questions. */
    public void showLogin(boolean on) {
        login = on;
        if (on) {
            card.getChildren().setAll(signIn);
        } else {
            VBox words = new VBox(2, Ui.label("Manage Questions", "h2"), summary);
            HBox.setHgrow(words, Priority.ALWAYS);
            HBox head = new HBox(8, words, reload, leave);
            head.setAlignment(Pos.TOP_LEFT);
            card.getChildren().setAll(head, notice, both);
        }
        requestLayout();
    }

    /** One step back: out of a question that was asked, else to the menu. */
    public void back() {
        if (question != null) {
            answer(false);
        } else if (login) {
            signIn.back();
        } else {
            onLogOut.run();
        }
    }

    public void focusFirst() {
        if (login) {
            signIn.focusUsername();
        } else {
            all.requestFocus();
        }
    }

    // ---- the list ---------------------------------------------------------------------------------------------------

    @Override
    public void showQuestions(List<Question> all, String line) {
        questions = List.copyOf(all);
        summary.setText(line == null ? "" : line);
        selected = -1;
        fill();
    }

    /** Shows the questions of one level, or all of them for null. The open question stays open. */
    void filter(Difficulty d) {
        only = d;
        fill();
        list.setVvalue(0);
    }

    private void fill() {
        chosen(all, only == null);
        levelFilters.forEach((d, b) -> chosen(b, d == only));
        rows.getChildren().clear();
        for (int i = 0; i < questions.size(); i++) {
            if (only == null || questions.get(i).level() == only) {
                rows.getChildren().add(row(i));
            }
        }
        if (rows.getChildren().isEmpty()) {
            rows.getChildren().add(Ui.label("No questions to show.", "muted"));
        }
        mark();
    }

    private Button row(int index) {
        Question q = questions.get(index);
        Label number = Ui.plain(String.valueOf(q.id()), "small", "muted");
        Label of = Ui.label(nameOf(q.level()), "level", styleOf(q.level()));
        for (Label l : List.of(number, of)) {
            l.setMinWidth(Region.USE_PREF_SIZE);
        }
        VBox head = new VBox(5, of, number);
        head.setAlignment(Pos.TOP_CENTER);
        head.setMinWidth(74 * settings.get().uiScale());
        Label asks = Ui.plain(q.text());
        Label right = Ui.plain("✓  " + (q.correctAnswer() >= 0 && q.correctAnswer() < q.answers().size()
                ? q.answers().get(q.correctAnswer()) : ""), "small", "muted");
        VBox words = new VBox(3, asks, right);
        words.setNodeOrientation(direction(q.text()));
        for (Label l : List.of(asks, right)) {
            l.setWrapText(true);
            l.setMinHeight(Region.USE_PREF_SIZE);
        }
        HBox.setHgrow(words, Priority.ALWAYS);
        HBox inside = new HBox(12, head, words);
        inside.setAlignment(Pos.CENTER_LEFT);
        Button b = Ui.button("", "tile", () -> choose(index));
        b.setGraphic(inside);
        b.setContentDisplay(javafx.scene.control.ContentDisplay.GRAPHIC_ONLY);
        b.setAccessibleText(q.id() + ". " + q.text());
        b.setUserData(index);
        b.setMaxWidth(Double.MAX_VALUE);
        // the row is as wide as the list, and as high as its words then need
        inside.prefWidthProperty().bind(rows.widthProperty().subtract(42));
        inside.maxWidthProperty().bind(inside.prefWidthProperty());
        b.minHeightProperty().bind(Bindings.createDoubleBinding(
                () -> Math.ceil(inside.prefHeight(Math.max(60, rows.getWidth() - 42))) + 20 * settings.get().uiScale(),
                rows.widthProperty(), inside.heightProperty()));
        b.prefHeightProperty().bind(b.minHeightProperty());
        return b;
    }

    private static String nameOf(Difficulty d) {
        return switch (d) {
            case EASY -> "Easy";
            case MEDIUM -> "Medium";
            case HARD -> "Hard";
        };
    }

    private static String styleOf(Difficulty d) {
        return switch (d) {
            case EASY -> "easy";
            case MEDIUM -> "medium";
            case HARD -> "hard";
        };
    }

    private void choose(int index) {
        if (busy || question != null) {
            return;
        }
        selected = index;
        mark();
        onSelect.run();
    }

    @Override
    public void selectRow(int row) {
        selected = row < 0 || row >= questions.size() ? -1 : row;
        if (selected >= 0 && only != null && questions.get(selected).level() != only) {
            only = null; // it was just saved with another level: it has to be seen
            fill();
        } else {
            mark();
        }
        toSelected();
    }

    @Override
    public int getSelectedRow() {
        return selected;
    }

    private void mark() {
        rows.getChildren().forEach(n -> chosen(n, Integer.valueOf(selected).equals(n.getUserData())));
    }

    /** Scrolls so far that the selected question is seen. */
    private void toSelected() {
        if (getScene() == null || selected < 0) {
            return;
        }
        applyCss();
        layout();
        rows.getChildren().stream().filter(n -> Integer.valueOf(selected).equals(n.getUserData())).findFirst()
                .ifPresent(n -> {
                    double hidden = rows.getHeight() - list.getViewportBounds().getHeight();
                    if (hidden > 0) {
                        double middle = n.getBoundsInParent().getCenterY() - list.getViewportBounds().getHeight() / 2;
                        list.setVvalue(Math.max(0, Math.min(1, middle / hidden)));
                    }
                });
    }

    private static void chosen(javafx.scene.Node n, boolean on) {
        n.getStyleClass().remove("on");
        if (on) {
            n.getStyleClass().add("on");
        }
    }

    @Override
    public void showNotice(String s) {
        notice.setText(s == null ? "" : s);
    }

    @Override
    public void clearQuestions() {
        answer(false);
        only = null;
        showQuestions(List.of(), "");
        showNotice(null);
        showForm(null);
        showMessage(null, false);
    }

    // ---- the form ---------------------------------------------------------------------------------------------------

    @Override
    public void showForm(Question q) {
        editing = q != null;
        title.setText(editing ? "Question " + q.id() : "New question");
        text.setText(editing ? q.text() : "");
        text.positionCaret(0);
        pickLevel(editing && q.level() != null ? q.level() : Difficulty.EASY);
        for (int i = 0; i < Question.ANSWERS; i++) {
            answers.get(i).setText(editing && i < q.answers().size() ? q.answers().get(i) : "");
        }
        pickCorrect(editing ? q.correctAnswer() : -1);
        save.setText(editing ? "Save Changes" : "Add Question");
        if (!editing) {
            selected = -1;
            mark();
        }
        formScroll.setVvalue(0);
        lock();
    }

    private void pickLevel(Difficulty d) {
        level = d;
        levels.forEach((l, b) -> chosen(b, l == d));
    }

    private void pickCorrect(int index) {
        correct = index;
        for (int i = 0; i < marks.size(); i++) {
            chosen(marks.get(i), i == index);
            marks.get(i).setText(i == index ? "✓" : String.valueOf(i + 1));
            marks.get(i).setAccessibleText((i + 1) + (i == index ? ". " + Words.t("Chosen") : ""));
        }
    }

    @Override
    public void showMessage(String s, boolean error) {
        message.getStyleClass().removeAll("good", "bad", "muted");
        message.getStyleClass().add(error ? "bad" : busy ? "muted" : "good");
        message.setText(s == null ? "" : s);
    }

    @Override
    public String getQuestionText() {
        return text.getText();
    }

    @Override
    public Difficulty getLevel() {
        return level;
    }

    @Override
    public List<String> getAnswers() {
        return answers.stream().map(TextArea::getText).toList();
    }

    @Override
    public int getCorrectAnswer() {
        return correct;
    }

    @Override
    public void setBusy(boolean on) {
        busy = on;
        lock();
        if (on) {
            showMessage("Working with the online question database...", false);
        } else {
            showMessage(null, false);
        }
    }

    /** What can be pressed now. */
    private void lock() {
        boolean closed = busy || question != null;
        left.setDisable(closed);
        form.setDisable(closed);
        fresh.setDisable(closed);
        reload.setDisable(closed);
        save.setDisable(closed);
        delete.setDisable(closed || !editing);
        delete.setVisible(editing);
    }

    // ---- "Are you sure?" --------------------------------------------------------------------------------------------

    /** Asks under the form and waits for the answer; Esc and leaving the screen mean no. */
    @Override
    public boolean confirm(String head, String words) {
        if (question != null) {
            return false;
        }
        question = new Object();
        showMessage(null, false);
        ask("Delete this question? This can't be undone.");
        lock();
        no.requestFocus();
        return Boolean.TRUE.equals(Platform.enterNestedEventLoop(question));
    }

    private void answer(boolean is) {
        if (question == null) {
            return;
        }
        Object key = question;
        question = null;
        ask(null);
        lock();
        Platform.exitNestedEventLoop(key, is);
    }

    private void ask(String words) {
        asked.setText(words == null ? "" : words);
        asking.setVisible(words != null);
        asking.setManaged(words != null);
        actions.setVisible(words == null);
        actions.setManaged(words == null);
    }

    // ---- who listens ------------------------------------------------------------------------------------------------

    @Override
    public void onReload(Runnable listener) {
        onReload = listener;
    }

    @Override
    public void onLogOut(Runnable listener) {
        onLogOut = listener;
    }

    @Override
    public void onNew(Runnable listener) {
        onNew = listener;
    }

    @Override
    public void onSave(Runnable listener) {
        onSave = listener;
    }

    @Override
    public void onDelete(Runnable listener) {
        onDelete = listener;
    }

    @Override
    public void onSelect(Runnable listener) {
        onSelect = listener;
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        double k = settings.get().uiScale();
        double cw = Math.min((login ? 500 : 1180) * k, w - 32);
        double tight = Math.max(0.5, Math.min(1, h / (720 * k)));
        Insets air = new Insets(26 * tight, 32, 24 * tight, 32);
        if (!air.equals(card.getPadding())) {
            card.setPadding(air);
        }
        card.setSpacing(12 * tight);
        double inside = cw - 64 - both.getSpacing();
        left.setPrefWidth(inside * 0.5);
        left.setMinWidth(inside * 0.5);
        right.setPrefWidth(inside * 0.5);
        right.setMinWidth(0);
        double ch = login ? Math.min(card.prefHeight(cw), h - 16) : Math.min(780 * k, h - 32);
        card.resizeRelocate(Math.round((w - cw) / 2), Math.round((h - ch) / 2), cw, ch);
    }
}
