package View.skybound.app;

import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The inside of the account sheet: who is signed in, and what they can do with their account. */
public final class AccountSheet extends VBox {

    /** The title for the sheet around it. */
    public static final String TITLE = "Account";

    /**
     * Who is signed in.
     *
     * @param name empty for a guest
     * @param coins as written, for example "1,250"
     * @param rank the title of the player's rank, for example "Gold II"
     * @param ranks the administrator: the ranks to choose from
     * @param shown the administrator: the chosen one of them, or empty for none
     */
    public record Data(String name, boolean admin, String coins, String rank, List<String> ranks, String shown) {

        public static Data guest() {
            return new Data("", false, "", "", List.of(), "");
        }

        public static Data player(String name, String coins, String rank) {
            return new Data(name, false, coins, rank, List.of(), "");
        }

        public static Data admin(String name, List<String> ranks, String shown) {
            return new Data(name, true, "∞", "", List.copyOf(ranks), shown == null ? "" : shown);
        }

        boolean isGuest() {
            return name == null || name.isBlank();
        }
    }

    private static final String NONE = "None";

    private final double k;
    private final SignForm change = new SignForm(SignForm.Kind.CHANGE, "Back", this::showMain,
            (name, old, password) -> this.onChangePassword.accept(old, password));
    private final Label done = Ui.label("", "small", "good");
    private final ContextMenu ranks = new ContextMenu();
    private Data data = Data.guest();
    private Node first;
    private Runnable onSignIn = () -> { };
    private Runnable onSignUp = () -> { };
    private Runnable onSignOut = () -> { };
    private Runnable onQuestions = () -> { };
    private BiConsumer<char[], char[]> onChangePassword = (o, n) -> { };
    private Consumer<String> onRank = r -> { };

    public AccountSheet(Supplier<ViewSettings> settings) {
        k = settings.get().uiScale();
        setPrefWidth(500 * k);
        setSpacing(18 * k);
        done.managedProperty().bind(done.textProperty().isNotEmpty());
        showMain();
    }

    public void setData(Data d) {
        data = d;
        done.setText("");
        showMain();
    }

    private void showMain() {
        boolean hadFocus = getScene() != null && change.getScene() != null;
        change.forget();
        Button out = Ui.button("Sign Out", "quiet", () -> onSignOut.run());
        HBox row = new HBox(10 * k);
        row.setAlignment(Pos.CENTER_LEFT);
        getChildren().setAll(head());
        if (data.isGuest()) {
            Button in = Ui.button("Sign In", "primary", () -> onSignIn.run());
            row.getChildren().addAll(Ui.spacer(), Ui.button("Sign Up", "quiet", () -> onSignUp.run()), in);
            first = in;
        } else if (data.admin()) {
            Button questions = Ui.button("Manage Questions", "quiet", () -> onQuestions.run());
            getChildren().add(chooser());
            row.getChildren().addAll(questions, Ui.spacer(), out);
            first = questions;
        } else {
            Button password = Ui.button("Change Password", "quiet", this::showChange);
            row.getChildren().addAll(password, Ui.spacer(), out);
            first = password;
        }
        row.getChildren().stream().filter(Button.class::isInstance)
                .forEach(b -> ((Button) b).setMinWidth(Region.USE_PREF_SIZE));
        getChildren().addAll(done, row);
        if (hadFocus) {
            focusFirst();
        }
    }

    /** The person's mark, the name with what they are, and the coins. */
    private Node head() {
        boolean guest = data.isGuest();
        Label name = guest ? Ui.label("Guest", "h3") : Ui.plain(data.name(), "h3");
        HBox top = new HBox(8 * k, name);
        top.setAlignment(Pos.CENTER_LEFT);
        if (data.admin()) {
            Label mark = Ui.label("Admin", "stand", "worn");
            mark.setMinWidth(Region.USE_PREF_SIZE);
            top.getChildren().add(mark);
        }
        Label what = Ui.label(guest ? "You can play everything except Ranked. Only finished Classic games are kept, in the history."
                : data.admin() ? "Every item is yours, and your games are not recorded."
                : data.rank(), "small", "muted");
        what.setWrapText(true);
        what.setMinHeight(Region.USE_PREF_SIZE);
        VBox text = new VBox(1, top, what);
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox line = new HBox(14 * k, Ui.person(26 * k), text);
        line.setAlignment(Pos.CENTER_LEFT);
        if (!guest) {
            Label coins = Ui.plain(data.coins(), "sum");
            coins.setMinWidth(Region.USE_PREF_SIZE);
            HBox purse = new HBox(7 * k, Ui.coin(), coins);
            purse.setMinWidth(Region.USE_PREF_SIZE);
            purse.setAlignment(Pos.CENTER);
            coins.setAccessibleText(Words.t(data.admin() ? "Unlimited coins" : data.coins() + " coins"));
            line.getChildren().add(purse);
        }
        return line;
    }

    /** "Rank to show": only how the administrator looks, nothing is won or lost with it. */
    private Node chooser() {
        String now = data.shown().isEmpty() ? NONE : data.shown();
        Button pick = Ui.button(now, "quiet", () -> { });
        pick.setGraphic(Ui.glyph(Ui.Icon.DOWN));
        pick.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
        pick.setGraphicTextGap(10 * k);
        pick.setMinWidth(Region.USE_PREF_SIZE);
        pick.setOnAction(e -> openRanks(pick));
        Label title = Ui.label("Rank to show");
        title.setMinWidth(Region.USE_PREF_SIZE);
        pick.setAccessibleText(title.getText() + ": " + pick.getText());
        Label why = Ui.label("Only for show. It changes no real rank.", "small", "muted");
        why.setWrapText(true);
        why.setMinHeight(Region.USE_PREF_SIZE);
        VBox text = new VBox(1, title, why);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox line = new HBox(12 * k, text, pick);
        line.setAlignment(Pos.CENTER_LEFT);
        return line;
    }

    private void openRanks(Button under) {
        ranks.getItems().clear();
        List<String> all = new ArrayList<>(List.of(""));
        all.addAll(data.ranks());
        for (String r : all) {
            MenuItem i = new MenuItem(Words.t(r.isEmpty() ? NONE : r));
            i.setMnemonicParsing(false);
            i.getStyleClass().setAll("known-name");
            i.setOnAction(e -> {
                setData(Data.admin(data.name(), data.ranks(), r));
                focusRank();
                onRank.accept(r);
            });
            ranks.getItems().add(i);
        }
        ranks.show(under, Side.BOTTOM, 0, 4);
    }

    /** The keyboard stays on the chooser, which was made again with the new rank. */
    private void focusRank() {
        ((HBox) getChildren().get(1)).getChildren().get(1).requestFocus();
    }

    private void showChange() {
        done.setText("");
        change.setSpacing(12 * k);
        getChildren().setAll(change);
        change.focusFirst();
    }

    /** The password was changed: says so, and shows the account again. */
    public void showChanged() {
        showMain();
        done.setText("Your password was changed.");
    }

    public void onSignIn(Runnable r) {
        onSignIn = r;
    }

    public void onSignUp(Runnable r) {
        onSignUp = r;
    }

    public void onSignOut(Runnable r) {
        onSignOut = r;
    }

    /** "Manage Questions". */
    public void onQuestions(Runnable r) {
        onQuestions = r;
    }

    /** The old and the new password; both arrays belong to the receiver, who should overwrite them after use. */
    public void onChangePassword(BiConsumer<char[], char[]> c) {
        onChangePassword = c;
    }

    /** The rank the administrator wants to show; empty for none. */
    public void onRank(Consumer<String> c) {
        onRank = c;
    }

    /** While the old password is checked. */
    public void setBusy(boolean on) {
        change.setBusy(on);
    }

    /** What is wrong with the change of the password. */
    public void showProblem(String text) {
        change.showProblem(text);
    }

    public void focusFirst() {
        if (change.getScene() != null) {
            change.focusFirst();
        } else {
            first.requestFocus();
        }
    }

    public void refresh() {
        Words.refresh(this);
    }
}
