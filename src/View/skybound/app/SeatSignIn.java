package View.skybound.app;

import javafx.scene.layout.VBox;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** The inside of a sheet in which somebody at this computer signs in to a seat, or signs up. */
public final class SeatSignIn extends VBox {

    /** The title for the sheet around it. */
    public static final String TITLE = "Who sits here?";

    private final SignForm signIn = new SignForm(SignForm.Kind.SIGN_IN, "New here? Sign Up", this::showSignUp,
            (name, old, password) -> this.onSignIn.accept(name, password));
    private final SignForm signUp = new SignForm(SignForm.Kind.SIGN_UP, "I have an account", this::showSignIn,
            (name, old, password) -> this.onSignUp.accept(name, password));
    private final boolean fixed;
    private SignForm form = signIn;
    private BiConsumer<String, char[]> onSignIn = (n, p) -> { };
    private BiConsumer<String, char[]> onSignUp = (n, p) -> { };

    /** @param fixed whether the name can't be changed here */
    public SeatSignIn(Supplier<ViewSettings> settings, String name, boolean fixed) {
        this.fixed = fixed;
        setPrefWidth(500 * settings.get().uiScale());
        signIn.setName(name, fixed);
        signUp.setName(name, fixed);
        getChildren().add(signIn);
    }

    private void open(SignForm f) {
        String name = form.name();
        form.forget();
        form = f;
        f.setName(name, fixed);
        getChildren().setAll(f);
        f.focusFirst();
    }

    public void showSignIn() {
        open(signIn);
    }

    public void showSignUp() {
        open(signUp);
    }

    /** The name and the password; the array belongs to the receiver, who should overwrite it after use. */
    public void onSignIn(BiConsumer<String, char[]> c) {
        onSignIn = c;
    }

    /** The name and the password, which was written twice the same; the array belongs to the receiver. */
    public void onSignUp(BiConsumer<String, char[]> c) {
        onSignUp = c;
    }

    /** As in {@link WelcomeScreen#setNameNote}. */
    public void setNameNote(Function<String, String> f) {
        signUp.setNote(f);
    }

    public void setBusy(boolean on) {
        form.setBusy(on);
    }

    public void showProblem(String text) {
        form.showProblem(text);
    }

    public void focusFirst() {
        form.focusFirst();
    }

    public void refresh() {
        Words.refresh(this);
    }
}
