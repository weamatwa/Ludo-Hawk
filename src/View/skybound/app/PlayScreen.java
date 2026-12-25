package View.skybound.app;

import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The first step to every game: what to play, then with whom. Who has a friend's code needs neither, because the host
 * has chosen the mode. The choice stays for as long as the program runs.
 */
public final class PlayScreen extends Pane {

    private final Supplier<ViewSettings> settings;
    private final VBox card = new VBox();
    private final HBox modes = new HBox();
    private final HBox company = new HBox();
    private final Label modeText = Ui.label("", "small", "muted");
    private final Button solo = Ui.button("Solo", "chip", () -> pickKind(false));
    private final Button pair = Ui.button("Duo", "chip", () -> pickKind(true));
    private final HBox under = new HBox(6, modeText, Ui.spacer(), solo, pair);
    private final Tile here;
    private final Tile friends;
    private final Tile match;
    private final Tile signIn;
    private final Label withWhom = Ui.label("With whom?", "h2");
    private final TextField code = new TextField();
    private final Label problem = Ui.label("", "small", "bad");
    private SetupScreen.ModeChoice mode;
    private boolean duo;
    /** Whether the game knows a server, where strangers can meet. */
    private boolean server;
    private boolean small;
    /** A guest has no rank, so Ranked first asks to sign in. */
    private boolean guest;
    private Consumer<String> onHere = m -> { };
    private Consumer<String> onFriends = m -> { };
    private Consumer<String> onMatch = m -> { };
    private Consumer<String> onJoin = c -> { };
    private Runnable onBack = () -> { };
    private static final String RANKED_MATCH = "Players near your rank, from anywhere. After 30 seconds computer players "
            + "take the empty seats.";
    private static final String MATCH = "Players from anywhere. After 30 seconds computer players take the empty seats.";
    private Runnable onSignIn = () -> { };

    public PlayScreen(Supplier<ViewSettings> settings) {
        this.settings = settings;
        card.getStyleClass().add("glass");
        Words.turns(card);
        here = new Tile("This computer", "Together at one screen, or against computer players.", Ui.Icon.RIGHT, false,
                () -> onHere.accept(choice()));
        friends = new Tile("Friends, by room code", "", Ui.Icon.RIGHT, false, () -> onFriends.accept(choice()));
        match = new Tile("Find a match", MATCH, Ui.Icon.RIGHT, false, () -> onMatch.accept(choice()));
        signIn = new Tile("Sign In", "A rank belongs to an account. A guest can play everything else.",
                Ui.Icon.RIGHT, false, () -> onSignIn.run());
        company.getChildren().addAll(here, friends);
        modeText.setWrapText(true);
        modeText.setMinHeight(Region.USE_PREF_SIZE);
        under.setAlignment(Pos.CENTER_LEFT);
        for (Button b : List.of(solo, pair)) {
            b.setMinWidth(Region.USE_PREF_SIZE);
            b.textProperty().addListener((o, was, is) -> sayKind()); // another language
        }
        problem.setWrapText(true);
        problem.managedProperty().bind(problem.textProperty().isNotEmpty());

        code.setPromptText("K7M-3QX");
        code.setPrefColumnCount(9);
        code.setMinWidth(Region.USE_PREF_SIZE);
        code.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        Label got = Ui.label("Got a code from a friend?");
        got.textProperty().addListener((o, was, is) -> code.setAccessibleText(is));
        code.setAccessibleText(got.getText());
        got.setMinWidth(Region.USE_PREF_SIZE);
        Button join = Ui.button("Join", "quiet", () -> onJoin.accept(code.getText()));
        join.setMinWidth(Region.USE_PREF_SIZE);
        code.setOnAction(e -> join.fire());
        code.textProperty().addListener((o, was, is) -> showProblem(""));
        Button back = Ui.button("Back", "link", () -> onBack.run());
        HBox last = new HBox(12, back, Ui.spacer(), got, code, join);
        last.setAlignment(Pos.CENTER_LEFT);

        card.getChildren().addAll(Ui.label("What do you want to play?", "h2"), modes, under,
                withWhom, company, problem, last);
        getChildren().add(card);
    }

    /** What can be played; the first is chosen. */
    public void setModes(List<SetupScreen.ModeChoice> all) {
        modes.getChildren().clear();
        for (SetupScreen.ModeChoice m : all) {
            Tile t = new Tile(m.title(), m.text(), Tile.CHOSEN, true, () -> pick(m));
            t.setUserData(m);
            t.setShort(small);
            modes.getChildren().add(t);
        }
        pick(all.get(0));
    }

    /** Chooses by name, {@link SetupScreen#RANKED_SOLO} and {@link SetupScreen#RANKED_DUO} too. */
    public void choose(String id) {
        duo = id.equals(SetupScreen.RANKED_DUO);
        for (Node n : modes.getChildren()) {
            SetupScreen.ModeChoice m = (SetupScreen.ModeChoice) n.getUserData();
            if (id.startsWith(m.id())) {
                pick(m);
            }
        }
    }

    /** With a server friends can be anywhere, and Ranked finds players; without one a room is for this Wi-Fi. */
    public void setServer(boolean known) {
        server = known;
        friends.explain(known ? "Open a room and tell your friends its code. They can be anywhere."
                : "One player opens a room and tells the others its code. All computers must be on the same "
                + "Wi-Fi or phone hotspot.");
        refresh();
    }

    private void pick(SetupScreen.ModeChoice m) {
        mode = m;
        showProblem("");
        refresh();
    }

    private void pickKind(boolean two) {
        duo = two;
        refresh();
    }

    private void sayKind() {
        solo.setAccessibleText(solo.getText() + (duo ? "" : ". " + Words.t("Chosen")));
        pair.setAccessibleText(pair.getText() + (duo ? ". " + Words.t("Chosen") : ""));
    }

    private boolean isRanked() {
        return mode != null && mode.id().equals(SetupScreen.RANKED);
    }

    private void refresh() {
        for (Node n : modes.getChildren()) {
            ((Tile) n).setChosen(n.getUserData() == mode);
        }
        solo.getStyleClass().setAll("chip");
        pair.getStyleClass().setAll("chip");
        (duo ? pair : solo).getStyleClass().add("on");
        sayKind();
        solo.setVisible(isRanked());
        pair.setVisible(isRanked());
        String kind = !isRanked() ? "" : duo ? "Duo: partners in opposite corners." : "Solo: everyone for themselves.";
        modeText.setText(mode == null ? "" : !small ? kind : kind.isEmpty() ? mode.text() : mode.text() + "\n" + kind);
        boolean more = small || isRanked();
        under.setVisible(more);
        under.setManaged(more);
        match.explain(isRanked() ? RANKED_MATCH : MATCH);
        boolean closed = isRanked() && guest;
        withWhom.setText(closed ? "Sign in to play Ranked" : "With whom?");
        List<Tile> ways = closed ? List.of(signIn) : server ? List.of(here, friends, match)
                : List.of(here, friends);
        if (!company.getChildren().equals(ways)) {
            company.getChildren().setAll(ways);
        }
        requestLayout();
    }

    /** Whether nobody is signed in: then Ranked shows the way to sign in instead of starting. */
    public void setGuest(boolean on) {
        guest = on;
        refresh();
    }

    /** "Sign In", which a guest sees when Ranked is chosen. */
    public void onSignIn(Runnable r) {
        onSignIn = r;
    }

    /** The chosen mode: a name of the game's list, or RANKED_SOLO or RANKED_DUO. */
    public String choice() {
        return !isRanked() ? mode.id() : duo ? SetupScreen.RANKED_DUO : SetupScreen.RANKED_SOLO;
    }

    /** "This computer", with the {@link #choice}. */
    public void onHere(Consumer<String> c) {
        onHere = c;
    }

    /** "Friends, by room code", with the {@link #choice}. */
    public void onFriends(Consumer<String> c) {
        onFriends = c;
    }

    /** "Find a match", with the {@link #choice}. */
    public void onMatch(Consumer<String> c) {
        onMatch = c;
    }

    /** "Join", with what was typed. */
    public void onJoin(Consumer<String> c) {
        onJoin = c;
    }

    public void onBack(Runnable r) {
        onBack = r;
    }

    public void back() {
        onBack.run();
    }

    public void showProblem(String text) {
        problem.setText(text == null ? "" : text);
    }

    /** The code to come back with. */
    public void showCode(String text) {
        code.setText(text);
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        double k = settings.get().uiScale();
        double cw = Math.min(980 * k, w - 40);
        // little room: only the chosen mode is explained, under the five
        boolean little = cw < 880 * k || h < 620 * k;
        if (little != small) {
            small = little;
            modes.getChildren().forEach(n -> ((Tile) n).setShort(small));
            refresh();
        }
        double tight = Math.min(1, h / (620 * k));
        Insets air = new Insets(28 * tight, 36, 24 * tight, 36);
        if (!air.equals(card.getPadding())) {
            card.setPadding(air);
        }
        card.setSpacing(12 * tight);
        modes.setSpacing(10);
        company.setSpacing(10);
        under.setMinHeight(38 * k);
        double ch = Math.min(card.prefHeight(cw), h - 16);
        // the top stays where it is when Ranked adds its row: what was just pressed doesn't move away
        double most = ch + (under.isManaged() ? 0 : under.prefHeight(cw) + card.getSpacing());
        card.resizeRelocate((w - cw) / 2, Math.max(8, (h - most) / 2), cw, ch);
    }

    /** Puts the keyboard on the chosen mode. */
    public void focusFirst() {
        modes.getChildren().stream().filter(n -> ((Tile) n).isChosen()).findFirst().ifPresent(Node::requestFocus);
    }
}
