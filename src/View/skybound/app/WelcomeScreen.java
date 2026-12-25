package View.skybound.app;

import View.skybound.art.ArtKit;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Who is playing: sign in, sign up, or play as a guest. It checks no password and knows no account; it hands over what
 * was written and shows what it is told.
 */
public final class WelcomeScreen extends Pane {

    private final ArtKit art;
    private final Supplier<ViewSettings> settings;
    private final Canvas logo = new Canvas();
    private final VBox card = new VBox();
    private final Label title = Ui.label("", "h2");
    private final Button in = Ui.button("Sign In", "primary", this::showSignIn);
    private final Button up = Ui.button("Sign Up", "quiet", this::showSignUp);
    private final Button guest = Ui.button("Play as Guest", "quiet", () -> this.onGuest.run());
    private final Button menu = Ui.button("Back to menu", "link", this::back);
    private final Label guestText = Ui.label("A guest can play everything except Ranked. Only finished Classic games are kept, in the history.",
            "small", "muted");
    private final SignForm signIn = new SignForm(SignForm.Kind.SIGN_IN, "Back", this::back,
            (name, old, password) -> this.onSignIn.accept(name, password));
    private final SignForm signUp = new SignForm(SignForm.Kind.SIGN_UP, "Back", this::back,
            (name, old, password) -> this.onSignUp.accept(name, password));
    private final Label problem = Ui.label("", "small", "bad");
    /** The open form, or null: the three choices. */
    private SignForm form;
    /** What was last written as the name; it needn't be written again on the other form. */
    private String name = "";
    private String paintedFor = "";
    private BiConsumer<String, char[]> onSignIn = (n, p) -> { };
    private BiConsumer<String, char[]> onSignUp = (n, p) -> { };
    private Runnable onGuest = () -> { };
    private Runnable onBack;

    public WelcomeScreen(ArtKit art, Supplier<ViewSettings> settings) {
        this.art = art;
        this.settings = settings;
        card.getStyleClass().add("glass");
        card.setAlignment(Pos.CENTER);
        Words.turns(card);
        for (Button b : new Button[]{in, up, guest}) {
            b.setMaxWidth(Double.MAX_VALUE);
            b.setMinHeight(Region.USE_PREF_SIZE);
        }
        for (Label l : new Label[]{guestText, problem}) {
            l.setWrapText(true);
            l.setMinHeight(Region.USE_PREF_SIZE);
            l.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        }
        problem.managedProperty().bind(problem.textProperty().isNotEmpty());
        logo.setMouseTransparent(true);
        getChildren().addAll(logo, card, menu);
        onBack(null);
        open(null);
        // before the fields: they keep Esc for themselves
        addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                back();
                e.consume();
            }
        });
    }

    private void open(SignForm f) {
        if (form != null) {
            name = form.name();
            form.forget();
        }
        problem.setText("");
        form = f;
        if (f == null) {
            title.setText("Who is playing?");
            card.getChildren().setAll(title, in, up, guest, guestText, problem);
        } else {
            title.setText(f == signIn ? "Sign In" : "Sign Up");
            f.setName(name, false);
            card.getChildren().setAll(title, f);
        }
        showMenuLink();
    }

    /** Opens the fields for an account that exists. */
    public void showSignIn() {
        open(signIn);
        focusFirst();
    }

    /** Opens the fields for a new account. */
    public void showSignUp() {
        open(signUp);
        focusFirst();
    }

    /** Forgets who signed in here before: the next one may not be told. */
    public void clear() {
        open(null);
        name = "";
        signIn.setName("", false);
        signUp.setName("", false);
        showProblem("");
    }

    /** Back to the three choices, as when the screen is new. */
    public void showChoices() {
        open(null);
        focusFirst();
    }

    /** The name and the password; the array belongs to the receiver, who should overwrite it after use. */
    public void onSignIn(BiConsumer<String, char[]> c) {
        onSignIn = c;
    }

    /** The name and the password, which was written twice the same; the array belongs to the receiver. */
    public void onSignUp(BiConsumer<String, char[]> c) {
        onSignUp = c;
    }

    public void onGuest(Runnable r) {
        onGuest = r;
    }

    /** The way back to the menu when the screen was opened from there; null: there is none. */
    public void onBack(Runnable r) {
        onBack = r;
        showMenuLink();
    }

    /** Beside the three choices only: from the fields one goes back a step at a time. */
    private void showMenuLink() {
        menu.setVisible(onBack != null && form == null);
        requestLayout();
    }

    /** What to say about a name while somebody signs up with it, for example that it has a rank; empty for nothing. */
    public void setNameNote(Function<String, String> f) {
        signUp.setNote(f);
    }

    /** While a password is checked: nothing can be pressed, and the button says so. */
    public void setBusy(boolean on) {
        if (form != null) {
            form.setBusy(on);
        }
        menu.setDisable(on);
    }

    public void showProblem(String text) {
        if (form != null) {
            form.showProblem(text);
        } else {
            problem.setText(text == null ? "" : text);
        }
    }

    /** One step back: from the fields to the three choices, from there to the menu if it came from there. */
    public void back() {
        if (form != null) {
            if (!form.isBusy()) {
                showChoices();
            }
        } else if (onBack != null) {
            onBack.run();
        }
    }

    public void focusFirst() {
        if (form != null) {
            form.focusFirst();
        } else {
            in.requestFocus();
        }
    }

    /** After a change of the language, the colours, or the size of the interface. */
    public void refresh() {
        Words.refresh(this);
        paintedFor = "";
        requestLayout();
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        double k = settings.get().uiScale();
        double cw = Math.min((form == null ? 440 : 500) * k, w - 40);
        // a small window with large text: less air
        double tight = Math.max(0.5, Math.min(1, h / (720 * k)));
        Insets air = new Insets(28 * k * tight, 36 * k * tight, 26 * k * tight, 36 * k * tight);
        if (!air.equals(card.getPadding())) {
            card.setPadding(air);
        }
        card.setSpacing(13 * k * tight);
        signIn.setSpacing(13 * k * tight);
        signUp.setSpacing(13 * k * tight);
        double ch = Math.min(card.prefHeight(cw), h - 16);
        menu.autosize();
        double below = !menu.isVisible() ? 0 : menu.getHeight() + 8 * k;
        double gap = 14 * k * tight;
        // the mark takes what the card leaves; where it would be too small to read, the card stands alone
        double free = h - ch - below - gap - 32;
        double lw = Math.min(Math.min(500 * k, w * 0.45), free / 0.46);
        logo.setVisible(lw >= 150);
        double lh = logo.isVisible() ? lw * 0.46 : 0;
        double top = Math.max(8, (h - lh - ch - below - (lh > 0 ? gap : 0)) / 2);
        if (logo.isVisible()) {
            paintLogo(lw, lh);
            logo.relocate((w - lw) / 2, top);
            top += lh + gap;
        }
        card.resizeRelocate(Math.round((w - cw) / 2), Math.round(top), cw, ch);
        menu.relocate((w - menu.getWidth()) / 2, top + ch + 8 * k);
    }

    private void paintLogo(double lw, double lh) {
        String key = Math.round(lw) + " " + settings.get().mode();
        if (key.equals(paintedFor)) {
            return;
        }
        paintedFor = key;
        logo.setWidth(lw);
        logo.setHeight(lh);
        var g = logo.getGraphicsContext2D();
        g.clearRect(0, 0, lw, lh);
        art.paintLogo(g, lw / 2, lh / 2, lw * 0.9);
    }
}
