package View.skybound.app;

import View.skybound.art.ArtKit;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** The main menu: the HAWK mark over the cloud ocean, and a short column of choices. */
public final class MenuScreen extends Pane {

    private final ArtKit art;
    private final Supplier<ViewSettings> settings;
    private final Canvas logo = new Canvas();
    private final VBox items = new VBox();
    private final HBox footer;
    private final Button play;
    private final Button resume;
    private final Button flock;
    private final Button nest;
    private final Button history;
    private final Button progress;
    private final Button howTo;
    private final Button settingsButton;
    private final Button credits;
    private final Button admin;
    private final Button exit;
    private final Button store = Ui.button("Store", "menu-item", () -> { });
    private final Label player = Ui.label("", "h3");
    private final Label amount = Ui.plain("", "h3");
    private final Label mark = Ui.label("Admin", "stand", "worn");
    private final Label invite = Ui.label("Sign In", "tile-name");
    private final HBox purse = new HBox(8, Ui.coin(), amount);
    private final Button account = accountButton();

    public MenuScreen(ArtKit art, Supplier<ViewSettings> settings) {
        this.art = art;
        this.settings = settings;
        play = Ui.button("Play", "menu-item", () -> { });
        resume = Ui.button("Continue", "menu-item", () -> { });
        flock = Ui.button("Watch a Game", "menu-item", () -> { });
        nest = Ui.button("Practice", "menu-item", () -> { });
        history = Ui.button("History", "link", () -> { });
        progress = Ui.button("Progress", "link", () -> { });
        howTo = Ui.button("How to Play", "link", () -> { });
        settingsButton = Ui.button("Settings", "link", () -> { });
        credits = Ui.button("Credits", "link", () -> { });
        admin = Ui.button("Questions", "link", () -> { });
        exit = Ui.button("Exit Game", "menu-item", () -> { });
        Ui.tip(progress, "What each player knows by course topic, and the trophies");
        Ui.tip(admin, "Add, change or delete questions (for the administrator)");
        items.getChildren().addAll(choice(play, "with friends or against the computer"),
                choice(store, "new looks for the coins you earn"),
                choice(resume, "your saved game"), choice(flock, "four computer players, you only watch"),
                choice(nest, "answer again the questions you got wrong"), choice(exit, null));
        items.setAlignment(Pos.CENTER);
        items.setSpacing(6);
        footer = new HBox(14, howTo, progress, history, settingsButton, admin, credits);
        footer.setAlignment(Pos.CENTER);
        getChildren().addAll(logo, items, footer, account);
        setAccount(null, "", false);
    }

    /** Who is signed in, in the corner. */
    private Button accountButton() {
        HBox line = new HBox(12, Ui.person(16), player, mark, purse, invite);
        line.setAlignment(Pos.CENTER);
        purse.setAlignment(Pos.CENTER);
        for (Label l : List.of(amount, mark, invite)) {
            l.setMinWidth(USE_PREF_SIZE);
        }
        amount.setStyle("-fx-font-family: 'Segoe UI Semibold';"); // digits of one height
        Button b = Ui.button("", "coins", () -> store.fire());
        b.setGraphic(line);
        Ui.tip(b, "Your account");
        Words.turns(b);
        player.textProperty().addListener((o, was, is) -> sayAccount(b));
        invite.textProperty().addListener((o, was, is) -> sayAccount(b)); // another language
        return b;
    }

    /** Who is signed in; pressing it should open the account, see {@link #setAccount}. */
    public Button account() {
        return account;
    }

    /**
     * Shows who is signed in.
     *
     * @param name empty or null for a guest, who has no coins and is invited to sign in
     * @param coins as written, for example "1,250", or "∞"
     */
    public void setAccount(String name, String coins, boolean admin) {
        boolean guest = name == null || name.isBlank();
        amount.setText(guest ? "" : coins);
        shown(purse, !guest);
        shown(mark, admin && !guest);
        shown(invite, guest);
        player.setText(guest ? "Guest" : name);
        sayAccount(account);
        requestLayout();
    }

    private void sayAccount(Button b) {
        b.setAccessibleText(player.getText() + ", " + (invite.isVisible() ? invite.getText()
                : Words.t(amount.getText().equals("∞") ? "Unlimited coins" : amount.getText() + " coins")));
    }

    private static void shown(javafx.scene.Node n, boolean on) {
        n.setVisible(on);
        n.setManaged(on);
    }

    /** Until the program knows accounts: how many coins {@code name} has; null: nobody has played here yet. */
    public void setCoins(String name, int count) {
        setAccount(name, String.format(Locale.ROOT, "%,d", count), false);
    }

    /** A choice with a line under it that says what it does; the line goes when the choice does. */
    private static VBox choice(Button b, String what) {
        b.setMaxWidth(Double.MAX_VALUE);
        VBox box = new VBox(-3, b);
        box.setAlignment(Pos.CENTER);
        box.visibleProperty().bind(b.visibleProperty());
        box.managedProperty().bind(b.managedProperty());
        if (what != null) {
            Label line = Ui.label(what, "small");
            line.setMouseTransparent(true);
            box.getChildren().add(line);
        }
        return box;
    }

    private boolean explained = true;

    /** The lines under the choices. */
    private List<Label> lines() {
        return items.getChildren().stream().flatMap(box -> ((VBox) box).getChildren().stream())
                .filter(Label.class::isInstance).map(Label.class::cast).toList();
    }

    /** The living board beside the choices, or null: then they stand in the middle. */
    public void setShow(BoardCanvas board) {
        if (show != null) {
            getChildren().remove(show);
        }
        show = board;
        if (board != null) {
            board.setMouseTransparent(true);
            getChildren().add(0, board);
        }
        requestLayout();
    }

    private BoardCanvas show;

    public Button play() {
        return play;
    }

    public Button store() {
        return store;
    }

    public Button resume() {
        return resume;
    }

    public Button flock() {
        return flock;
    }

    public Button nest() {
        return nest;
    }

    /** How many missed questions wait for practice. */
    public void setWaiting(int n) {
        nest.setText(n == 0 ? "Practice" : "Practice  ·  " + n);
    }

    public Button history() {
        return history;
    }

    public Button progress() {
        return progress;
    }

    public Button howTo() {
        return howTo;
    }

    public Button settings() {
        return settingsButton;
    }

    public Button credits() {
        return credits;
    }

    public Button admin() {
        return admin;
    }

    public Button exit() {
        return exit;
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        double k = settings.get().uiScale();
        double iw = 320 * k;
        footer.autosize();
        // where all choices don't fit, the lines under them go: the logo needs 92, and the gaps 50
        double hidden = explained ? 0 : lines().stream().filter(l -> l.getParent().isManaged())
                .mapToDouble(l -> l.prefHeight(-1) - 3).sum();
        boolean room = items.prefHeight(iw) + hidden + footer.getHeight() + 92 + 50 * k <= h;
        if (room != explained) { // only then: a change asks for another layout
            explained = room;
            lines().forEach(l -> {
                l.setVisible(room);
                l.setManaged(room);
            });
        }
        double ih = items.prefHeight(iw);
        player.setMaxWidth(130 * k);
        account.autosize();
        // with the board beside them, the choices stand in the left part
        double cx = show == null ? w / 2 : Math.max(iw / 2 + 24, w * 0.235);
        if (show != null) {
            double side = Math.min(w * 0.62, h * 1.12);
            show.resizeRelocate(0, 0, w, h);
            show.setBoardRect(w * 0.695 - side / 2, (h - side) / 2, side);
        }
        // the logo takes what the choices leave, never pushing them off the screen
        double free = h - ih - footer.getHeight() - 70 * k;
        double logoW = Math.max(200, Math.min(Math.min(500 * k, w * (show == null ? 0.45 : 0.36)), free / 0.5));
        double logoH = logoW * 0.46;
        double top = Math.max(16, (h - logoH - ih - footer.getHeight() - 50 * k) / 2);
        if (logo.getWidth() != logoW) {
            logo.setWidth(logoW);
            logo.setHeight(logoH);
            repaintLogo();
        }
        logo.relocate(cx - logoW / 2, top);
        items.resizeRelocate(cx - iw / 2, top + logoH + 18 * k, iw, ih);
        footer.relocate(Math.max(16, cx - footer.getWidth() / 2), h - footer.getHeight() - 18 * k);
        // under the place where the window's own buttons slide in
        account.relocate(w - account.getWidth() - 20, 54);
    }

    /**
     * The menu arriving at the end of the opening; 1 and 1 is the finished menu.
     *
     * @param mark 0 to 1: the logo fades in large and low, then settles into its place
     * @param choices 0 to 1: the choices rise in, one after another
     */
    public void reveal(double mark, double choices) {
        double k = Ease.LIFT.at(mark);
        logo.setOpacity(Ease.clamp(mark * 2.2));
        logo.setScaleX(Ease.lerp(1.45, 1, k));
        logo.setScaleY(Ease.lerp(1.45, 1, k));
        logo.setTranslateY(Ease.lerp(getHeight() * 0.16, 0, k));
        if (show != null) {
            show.setOpacity(Ease.clamp(mark * 1.4 - 0.4));
            show.setVisible(show.getOpacity() > 0); // not seen, it is not drawn either
        }
        int n = items.getChildren().size();
        for (int i = 0; i < n; i++) {
            double own = Ease.LIFT.at(Ease.clamp(choices * 2 - (double) i / n));
            items.getChildren().get(i).setOpacity(own);
            items.getChildren().get(i).setTranslateY((1 - own) * 16);
        }
        footer.setOpacity(Ease.clamp(choices * 2 - 1));
        account.setOpacity(footer.getOpacity());
        setMouseTransparent(choices < 1);
    }

    public void repaintLogo() {
        var g = logo.getGraphicsContext2D();
        g.clearRect(0, 0, logo.getWidth(), logo.getHeight());
        art.paintLogo(g, logo.getWidth() / 2, logo.getHeight() / 2, logo.getWidth() * 0.9);
    }

    /** Puts the keyboard focus on the first choice. */
    public void focusFirst() {
        play.requestFocus();
    }
}
