package View.skybound.app;

import View.AdminLoginView;

import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** The administrator's login in front of {@link QuestionsScreen}, with the same fields as every sign-in of the game. */
public final class AdminSignIn extends VBox implements AdminLoginView {

    private final SignForm form = new SignForm(SignForm.Kind.SIGN_IN, "Back", () -> this.onBack.run(),
            (name, old, password) -> take(name, password));
    private String name = "";
    private char[] password = new char[0];
    private Runnable onLogIn = () -> { };
    private Runnable onBack = () -> { };

    AdminSignIn() {
        super(12);
        Label why = Ui.label("Only the administrator can add, change or delete questions.", "small", "muted");
        why.setWrapText(true);
        why.setMinHeight(Region.USE_PREF_SIZE);
        getChildren().addAll(Ui.label("Administrator sign-in", "h2"), why, form);
    }

    private void take(String who, char[] typed) {
        name = who;
        password = typed;
        onLogIn.run();
    }

    void back() {
        if (!form.isBusy()) {
            onBack.run();
        }
    }

    @Override
    public void clear() {
        java.util.Arrays.fill(password, '\0');
        password = new char[0];
        name = "";
        form.setName("", false);
        form.forget();
    }

    @Override
    public void focusUsername() {
        form.focusFirst();
    }

    @Override
    public String getUsername() {
        return name;
    }

    /** The array the form handed over; here it is forgotten at once. */
    @Override
    public char[] takePassword() {
        char[] taken = password;
        password = new char[0];
        return taken;
    }

    @Override
    public void setBusy(boolean busy) {
        form.setBusy(busy);
    }

    @Override
    public void showMessage(String text) {
        form.showProblem(text);
    }

    @Override
    public void onLogIn(Runnable listener) {
        onLogIn = listener;
    }

    @Override
    public void onBack(Runnable listener) {
        onBack = listener;
    }
}
