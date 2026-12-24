package View.skybound.app;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * The fields for signing in, signing up or changing a password, shared by every place that asks for one. A password
 * is only ever in a {@link PasswordField} and in the {@code char[]} that is handed over, which then belongs to the
 * receiver. The fields are emptied with every try and when the form leaves the screen.
 */
final class SignForm extends VBox {

    enum Kind { SIGN_IN, SIGN_UP, CHANGE }

    /** What was filled in. {@code old} is null unless a password is being changed; the arrays are the receiver's. */
    interface Taker {
        void take(String name, char[] old, char[] password);
    }

    /** The longest name an account can have; the administrator's may be longer. */
    private static final int LONGEST_NAME = 20;
    private static final int LONGEST_ADMIN = 30;
    private static final int LONGEST_PASSWORD = 100;

    private final Kind kind;
    private final TextField name = new TextField();
    private final PasswordField old = secret();
    private final PasswordField password = secret();
    private final PasswordField again = secret();
    private final HBox pair = new HBox(12);
    private final Label note = Ui.label("", "small", "good");
    private final Label problem = Ui.label("", "small", "bad");
    private final Button submit;
    private final Button aside;
    private final Taker taker;
    private Function<String, String> noteOf = n -> "";
    private boolean busy;

    /** @param aside the quiet choice beside the main one, for example "Back" */
    SignForm(Kind kind, String aside, Runnable onAside, Taker taker) {
        this.kind = kind;
        this.taker = taker;
        submit = Ui.button(verb(), "primary", this::submit);
        this.aside = Ui.button(aside, "link", onAside);
        int most = kind == Kind.SIGN_UP ? LONGEST_NAME : LONGEST_ADMIN;
        name.setTextFormatter(new TextFormatter<>(c -> c.getControlNewText().length() <= most ? c : null));
        name.textProperty().addListener((o, was, is) -> {
            showProblem("");
            showNote();
        });
        for (PasswordField f : List.of(old, password, again)) {
            f.textProperty().addListener((o, was, is) -> {
                if (!is.isEmpty()) {
                    showProblem("");
                }
            });
        }
        for (Label l : List.of(note, problem)) {
            l.setWrapText(true);
            l.setMinHeight(Region.USE_PREF_SIZE);
            l.managedProperty().bind(l.textProperty().isNotEmpty());
        }
        switch (kind) {
            case SIGN_IN -> getChildren().addAll(field("Name", name), field("Password", password));
            case SIGN_UP -> {
                twice("Password");
                getChildren().addAll(field("Name", name), note, pair, rule());
            }
            case CHANGE -> {
                twice("New password");
                getChildren().addAll(field("Old password", old), pair, rule());
            }
        }
        HBox row = new HBox(12, this.aside, Ui.spacer(), submit);
        row.setAlignment(Pos.CENTER_LEFT);
        this.aside.setMinWidth(Region.USE_PREF_SIZE);
        submit.setMinWidth(Region.USE_PREF_SIZE);
        getChildren().addAll(problem, row);
        setSpacing(12);
        addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ENTER && e.getTarget() instanceof TextInputControl) {
                submit();
                e.consume();
            }
        });
        sceneProperty().addListener((o, was, is) -> {
            if (is == null) {
                forget();
            }
        });
    }

    private static PasswordField secret() {
        PasswordField f = new PasswordField();
        f.setTextFormatter(new TextFormatter<>(c -> c.getControlNewText().length() <= LONGEST_PASSWORD ? c : null));
        return f;
    }

    private String verb() {
        return switch (kind) {
            case SIGN_IN -> "Sign In";
            case SIGN_UP -> "Sign Up";
            case CHANGE -> "Change Password";
        };
    }

    private void twice(String first) {
        VBox one = field(first, password);
        VBox two = field("The same again", again);
        for (VBox v : List.of(one, two)) {
            v.setPrefWidth(100);
            HBox.setHgrow(v, Priority.ALWAYS);
        }
        pair.getChildren().addAll(one, two);
    }

    private static Label rule() {
        Label l = Ui.label("At least 6 characters. A forgotten password can't be recovered.", "small", "muted");
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        return l;
    }

    private static VBox field(String title, TextInputControl f) {
        Label l = Ui.label(title, "small", "muted");
        l.setLabelFor(f);
        f.setAccessibleText(l.getText()); // the field's title, never what is in it
        l.textProperty().addListener((o, was, is) -> f.setAccessibleText(is));
        return new VBox(3, l, f);
    }

    // ---- a try ---------------------------------------------------------------------------------------------------

    private void submit() {
        if (busy) {
            return;
        }
        for (TextInputControl f : fields()) {
            if (isEmpty(f)) {
                showProblem(f == name ? "Write a name" : f == again ? "Write the password a second time"
                        : "Write a password");
                f.requestFocus();
                return;
            }
        }
        String who = name.getText().strip();
        char[] before = kind == Kind.CHANGE ? read(old) : null;
        char[] first = read(password);
        char[] second = kind == Kind.SIGN_IN ? null : read(again);
        clear();
        boolean same = second == null || Arrays.equals(first, second);
        wipe(second);
        if (!same) {
            wipe(before);
            wipe(first);
            showProblem("The two passwords are different");
            focusFirst();
            return;
        }
        showProblem("");
        taker.take(who, before, first);
    }

    /** The fields to fill in, in the order they are asked. */
    private List<TextInputControl> fields() {
        return switch (kind) {
            case SIGN_IN -> List.of(name, password);
            case SIGN_UP -> List.of(name, password, again);
            case CHANGE -> List.of(old, password, again);
        };
    }

    private boolean isEmpty(TextInputControl f) {
        return f == name ? name.getText() == null || name.getText().isBlank() : f.getLength() == 0;
    }

    /** Letter by letter, so that no String of the password is made here. */
    private static char[] read(PasswordField f) {
        CharSequence s = f.getCharacters();
        char[] out = new char[s.length()];
        for (int i = 0; i < out.length; i++) {
            out[i] = s.charAt(i);
        }
        return out;
    }

    private static void wipe(char[] c) {
        if (c != null) {
            Arrays.fill(c, '\0');
        }
    }

    private void clear() {
        for (PasswordField f : List.of(old, password, again)) {
            f.clear();
        }
    }

    /** Leaves nothing of the last try behind; the name stays. */
    void forget() {
        clear();
        showProblem("");
        setBusy(false);
    }

    // ---- what the screen around it tells it ----------------------------------------------------------------------

    void setName(String n, boolean fixed) {
        name.setText(n == null ? "" : n);
        name.setEditable(!fixed);
        name.setFocusTraversable(!fixed);
        name.setOpacity(fixed ? 0.75 : 1);
    }

    String name() {
        return name.getText() == null ? "" : name.getText().strip();
    }

    void setNote(Function<String, String> f) {
        noteOf = f;
        showNote();
    }

    private void showNote() {
        String n = kind == Kind.SIGN_UP && !name().isEmpty() ? noteOf.apply(name()) : "";
        note.setText(n == null ? "" : n);
    }

    /** While a password is checked nothing can be changed or sent twice. */
    void setBusy(boolean on) {
        if (on == busy) {
            return;
        }
        busy = on;
        fields().forEach(f -> f.setDisable(on));
        submit.setDisable(on);
        aside.setDisable(on);
        submit.setText(on ? "Checking…" : verb());
        if (!on && getScene() != null) {
            focusFirst();
        }
    }

    boolean isBusy() {
        return busy;
    }

    void showProblem(String text) {
        String t = text == null ? "" : text;
        problem.setText(t);
        fields().forEach(f -> f.setAccessibleHelp(t.isEmpty() ? null : Words.t(t)));
    }

    /** The keyboard goes to the first field that is still empty. */
    void focusFirst() {
        for (TextInputControl f : fields()) {
            if (isEmpty(f) && f.isEditable()) {
                f.requestFocus();
                return;
            }
        }
        password.requestFocus();
    }
}
