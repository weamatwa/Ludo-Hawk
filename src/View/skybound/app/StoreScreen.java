package View.skybound.app;

import View.skybound.art.ArtKit;
import View.skybound.art.Look;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleRole;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The store: categories, the items of the chosen one, and a large living preview of the chosen item with the one thing
 * that can be done with it. It only shows what it is given and says what was pressed; whether a purchase is asked
 * about, and what it does, is the program's business.
 */
public final class StoreScreen extends Pane implements FrameLoop.Part {

    public enum Kind { PAWNS, DICE, TRAIL, SYMBOL, CAPTURE, VICTORY, FRAME, TITLE, BOARD }

    /** One item. {@code collection} is the name of its set, "" when it belongs to none; then {@code style} is PLAIN. */
    public record Card(String id, String title, String collection, Kind kind, Look.Style style, int price) { }

    /**
     * Whose store it is now.
     *
     * @param player the name, or empty for a guest, who sees everything and can buy nothing
     * @param players who is signed in at this computer, to choose from
     * @param owned the ids of what the player bought
     * @param equipped the ids of what the player wears
     * @param admin everything is owned and the coins never end
     */
    public record State(String player, List<String> players, int coins, Set<String> owned, Set<String> equipped,
                        boolean admin) {

        public State(String player, List<String> players, int coins, Set<String> owned, Set<String> equipped) {
            this(player, players, coins, owned, equipped, false);
        }

        public static State guest() {
            return new State("", List.of(), 0, Set.of(), Set.of());
        }

        public static State admin(String player, List<String> players, Set<String> equipped) {
            return new State(player, players, 0, Set.of(), equipped, true);
        }

        boolean isGuest() {
            return player == null || player.isBlank();
        }
    }

    private static final String CHECK = "M6.2 12.8L1.6 8.2 3.2 6.6 6.2 9.6 12.8 3 14.4 4.6z";
    private static final String STAR = "M8 1l2.1 4.6 5 .6-3.7 3.4 1 5L8 12.1 3.6 14.6l1-5L.9 6.2l5-.6z";
    private static final String SETS = "M2 2h5v5H2z M9 2h5v5H9z M2 9h5v5H2z M9 9h5v5H9z";
    private static final String PAWN = "M8 1a3 3 0 0 1 1.9 5.3L11 11.5h1.5V15h-9v-3.5H5L6.1 6.3A3 3 0 0 1 8 1z";
    private static final String DIE = "M4 1h8a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H4a3 3 0 0 1-3-3V4a3 3 0 0 1 3-3z "
            + "M4 4v2.4h2.4V4z M9.6 9.6V12H12V9.6z";
    private static final String TRAIL = "M1 13c5 1 9-1 10-5l-2.4.3L12 2l3 6-2-.2C12 13 6 16 1 14.6z";

    private static final String MEDALLION = "M8 .8a7.2 7.2 0 1 0 0 14.4A7.2 7.2 0 0 0 8 .8z "
            + "M8 3.4l1.4 2.9 3.1.4-2.3 2.2.6 3.1L8 10.5 5.2 12l.6-3.1L3.5 6.7l3.1-.4z";
    private static final String BURST = "M8 0l1.6 4.3 4.1-2-2 4.1L16 8l-4.3 1.6 2 4.1-4.1-2L8 16l-1.6-4.3-4.1 2 "
            + "2-4.1L0 8l4.3-1.6-2-4.1 4.1 2z";
    private static final String CUP = "M4 1h8v1.5h3v2.2c0 2-1.4 3.3-3.3 3.5A4 4 0 0 1 9 10.4v2.1h2.5V15h-7v-2.5H7"
            + "v-2.1a4 4 0 0 1-2.7-2.2C2.4 8 1 6.7 1 4.7V2.5h3z M2.4 3.9v.8c0 1 .6 1.7 1.6 2V3.9z "
            + "M13.6 3.9H12v2.8c1-.3 1.6-1 1.6-2z";
    private static final String BORDER = "M1 2.5h14v11H1z M2.8 4.3v7.4h10.4V4.3z M5 7.2h6v1.6H5z";
    private static final String LINES = "M1 3h14v3.6H1z M3.5 9.4h9v2.6h-9z";
    private static final String BOARD = "M1 1h14v14H1z M2.6 2.6v3.2h3.2V2.6z M10.2 2.6v3.2h3.2V2.6z "
            + "M2.6 10.2v3.2h3.2v-3.2z M10.2 10.2v3.2h3.2v-3.2z M7 7v2h2V7z";

    private final ArtKit art;
    private final Supplier<ViewSettings> settings;
    private final boolean solid;

    private final VBox page = new VBox();
    private final Button back;
    private final Label title = Ui.label("Store", "h2");
    private final Label name = Ui.plain("", "tile-name");
    /** In place of a name when nobody is signed in. */
    private final Label guest = Ui.label("Guest", "tile-name");
    private final Button names;
    private final ContextMenu known = new ContextMenu();
    private final Label who = Ui.label("Player", "small", "muted");
    private final Label coins = Ui.plain("", "sum");
    private final HBox chooser;
    private final HBox purse;
    private final HBox top;

    private final VBox rail = new VBox();
    /** The categories scroll when the window is too low for all of them. */
    private final FitScroll railScroll = new FitScroll(rail, () -> 4000);
    private final VBox side = new VBox(railScroll);
    private final List<Button> categories = new ArrayList<>();
    private final VBox shelf = new VBox();
    private final ScrollPane scroll = new ScrollPane(shelf);
    private final VBox middle = new VBox(scroll);
    private final StackPane frame = new StackPane();
    private final StoreStage stage;
    private final Label caption = Ui.label("", "caps");
    private final Label itemName = Ui.label("");
    private final Label price = Ui.plain("");
    private final HBox priceRow;
    private final Label standing = Ui.label("");
    private final Label note = Ui.label("", "tile-name");
    private final Label problem = Ui.label("", "small", "bad");
    private final Button act;
    private final VBox detail = new VBox();
    private final HBox body = new HBox();
    private final Label earn = Ui.label("Earn coins:  finish a game 100  ·  win 500, on Hard 800  ·  "
            + "a question right for the first time 50  ·  a capture 25", "small");

    /** Makes the still pictures; never on the screen. */
    private final StoreStage studio;
    private final StoreShelf.Kept<Image> pictures = new StoreShelf.Kept<>(PICTURES,
            i -> (long) (i.getWidth() * i.getHeight() * 4));
    private String pictureTheme = "";
    private final List<Tile> tiles = new ArrayList<>();
    /** The lines beside the names of the sets: how much of each the player owns. */
    private final Map<String, Label> counts = new HashMap<>();
    /** The player's row in the large preview, or null. */
    private StoreScenes.Sample sample;

    private List<Card> cards = List.of();
    private State state = State.guest();
    /** The open category; null is the sets. */
    private Kind category;
    private String selected;
    private int columns = 3;
    private double tileWidth = 200;
    private double sizedFor = -1;
    private boolean playing;
    private boolean revealing;
    private int frames;

    private Consumer<String> onPlayer = n -> { };
    private Consumer<String> onBuy = id -> { };
    private Consumer<String> onEquip = id -> { };
    private Consumer<String> onTakeOff = id -> { };
    private Runnable onBack = () -> { };
    private Runnable onSignUp = () -> { };

    public StoreScreen(ArtKit art, Supplier<ViewSettings> settings) {
        this(art, settings, BoardCanvas.canBeSolid());
    }

    StoreScreen(ArtKit art, Supplier<ViewSettings> settings, boolean solid) {
        this.art = art;
        this.settings = settings;
        this.solid = solid;
        stage = new StoreStage(art, settings, solid);
        studio = StoreStage.forCards(art, settings, solid);
        back = Ui.button("Back", "quiet", () -> onBack.run());
        names = Ui.icon(Ui.Icon.DOWN, "Choose a player", this::openNames);
        act = Ui.button("Buy", "primary", this::act);
        purse = new HBox(Ui.coin(), coins);
        priceRow = new HBox(Ui.coin(), price, Ui.spacer(), standing);
        chooser = new HBox(who, name, guest, names);
        top = new HBox(back, title, Ui.spacer(), chooser, purse);
        build();
        choose(null);
    }

    private void build() {
        Words.turns(page);
        setFocusTraversable(false);
        top.setAlignment(Pos.CENTER_LEFT);
        for (Label l : List.of(title, who, guest, coins, price)) {
            l.setMinWidth(Region.USE_PREF_SIZE);
        }
        back.setMinWidth(Region.USE_PREF_SIZE);
        chooser.setAlignment(Pos.CENTER_LEFT);
        chooser.getStyleClass().add("purse");
        purse.setAlignment(Pos.CENTER);
        purse.getStyleClass().add("purse");
        purse.setMinWidth(Region.USE_PREF_SIZE);
        name.setMinWidth(0);

        side.getStyleClass().add("glass");
        rail.getChildren().addAll(category("Sets", SETS, null), category("Pawns", PAWN, Kind.PAWNS),
                category("Symbols", MEDALLION, Kind.SYMBOL), category("Dice", DIE, Kind.DICE),
                category("Trails", TRAIL, Kind.TRAIL), category("Captures", BURST, Kind.CAPTURE),
                category("Victories", CUP, Kind.VICTORY), category("Frames", BORDER, Kind.FRAME),
                category("Titles", LINES, Kind.TITLE), category("Boards", BOARD, Kind.BOARD));
        side.setMinWidth(Region.USE_PREF_SIZE);
        side.setMaxHeight(Region.USE_PREF_SIZE);
        railScroll.setMinWidth(Region.USE_PREF_SIZE);

        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setFocusTraversable(false);
        scroll.setMinHeight(0);
        // its size never follows the cards inside: rounded to whole pixels, each would keep changing the other
        scroll.setPrefSize(0, 0);
        // after the layout that found the new size, not in the middle of it
        scroll.widthProperty().addListener((o, was, is) -> Platform.runLater(this::sizeTiles));
        scroll.heightProperty().addListener((o, was, is) -> Platform.runLater(this::sizeTiles));
        middle.getStyleClass().add("glass");
        middle.setMinWidth(0);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        HBox.setHgrow(middle, Priority.ALWAYS);
        shelf.addEventFilter(KeyEvent.KEY_PRESSED, this::shelfKey);

        frame.getChildren().add(stage);
        frame.setMinHeight(0);
        frame.setPrefHeight(0);
        VBox.setVgrow(frame, Priority.ALWAYS);
        caption.setWrapText(true);
        caption.setMinHeight(Region.USE_PREF_SIZE);
        caption.managedProperty().bind(caption.textProperty().isNotEmpty());
        itemName.setWrapText(true);
        note.setWrapText(true);
        problem.setWrapText(true);
        problem.managedProperty().bind(problem.textProperty().isNotEmpty());
        note.managedProperty().bind(note.textProperty().isNotEmpty());
        for (Label l : List.of(itemName, note, problem)) {
            l.setMinHeight(Region.USE_PREF_SIZE);
        }
        priceRow.setAlignment(Pos.CENTER_LEFT);
        act.setMaxWidth(Double.MAX_VALUE);
        act.setMinHeight(Region.USE_PREF_SIZE);
        act.setWrapText(true);
        act.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        detail.getStyleClass().add("glass");
        detail.getChildren().addAll(caption, frame, itemName, priceRow, note, problem, act);

        body.setFillHeight(true);
        body.setAlignment(Pos.TOP_LEFT);
        body.setMinHeight(0);
        body.getChildren().addAll(side, middle, detail);
        VBox.setVgrow(body, Priority.ALWAYS);
        earn.setWrapText(true);
        earn.setMinHeight(Region.USE_PREF_SIZE);
        earn.getStyleClass().add("earn");
        page.getChildren().addAll(top, body, earn);
        getChildren().add(page);
        addEventHandler(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                onBack.run();
                e.consume();
            }
        });
    }

    private Button category(String text, String drawing, Kind kind) {
        Button b = Ui.button(text, "chip", () -> choose(kind));
        StackPane icon = new StackPane(Ui.glyph(drawing));
        icon.setMinSize(18, 18);
        b.setGraphic(icon);
        b.setGraphicTextGap(10);
        b.setAlignment(Pos.CENTER_LEFT);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setUserData(kind);
        b.addEventHandler(KeyEvent.KEY_PRESSED, e -> {
            int last = categories.size() - 1;
            int to = switch (e.getCode()) {
                case DOWN -> Math.min(last, categories.indexOf(b) + 1);
                case UP -> Math.max(0, categories.indexOf(b) - 1);
                case HOME -> 0;
                case END -> last;
                default -> -1;
            };
            if (to >= 0) {
                categories.get(to).requestFocus();
                e.consume();
            }
        });
        b.focusedProperty().addListener((o, was, is) -> {
            if (is) {
                reveal(railScroll, rail, b, 0);
            }
        });
        categories.add(b);
        return b;
    }

    // ---- what the program tells it -------------------------------------------------------------------------------

    /** Everything the store sells, in the order it is shown. */
    public void setCards(List<Card> all) {
        cards = List.copyOf(all);
        fillShelf();
    }

    /** Whose coins and items are shown. What is chosen and where the keyboard is stay as they were. */
    public void setState(State s) {
        state = new State(s.player() == null ? "" : s.player(), List.copyOf(s.players()), s.coins(),
                Set.copyOf(s.owned()), Set.copyOf(s.equipped()), s.admin());
        name.setText(state.player());
        tiles.stream().filter(t -> t.sample != null).forEach(t -> t.sample.player(someone()));
        if (sample != null) {
            sample.player(someone());
            stage.requestLayout();
        }
        showState();
        sizedFor = -1; // the arrow beside the name comes and goes
        requestLayout();
    }

    /** The name in the sample rows. */
    private String someone() {
        return state.isGuest() ? Words.t("Player") : state.player();
    }

    /** Another of the signed-in people was chosen. */
    public void onPlayer(Consumer<String> c) {
        onPlayer = c;
    }

    public void onBuy(Consumer<String> c) {
        onBuy = c;
    }

    public void onEquip(Consumer<String> c) {
        onEquip = c;
    }

    public void onTakeOff(Consumer<String> c) {
        onTakeOff = c;
    }

    /** "Sign up to earn coins", which a guest sees in place of "Buy". */
    public void onSignUp(Runnable r) {
        onSignUp = r;
    }

    public void onBack(Runnable r) {
        onBack = r;
    }

    /** A line under the item, for example that the purchase could not be saved; empty takes it away. */
    public void showProblem(String text) {
        problem.setText(text == null ? "" : text);
    }

    /** The preview moves from now on. */
    public void play() {
        playing = true;
    }

    /** The preview rests; the screen costs nothing then. */
    public void stop() {
        playing = false;
    }

    /** After a change of the language, the colours, or the size of the interface. */
    public void refresh() {
        Words.refresh(this);
        markCategories();
        sizedFor = -1;
        fillShelf();
        requestLayout();
    }

    /** The keyboard starts on the chosen item. */
    public void focusFirst() {
        if (getScene() != null && shelf.getScene() == null) {
            applyCss(); // the first time: the cards join the window only with the scroll pane's skin
        }
        Tile t = tileOf(selected);
        if (t == null) {
            back.requestFocus();
        } else {
            t.requestFocus();
        }
    }

    // ---- choosing ------------------------------------------------------------------------------------------------

    private void choose(Kind kind) {
        Card was = card(selected);
        category = kind;
        markCategories();
        // the same set's item of the new category
        if (was != null && kind != null && was.kind() != kind) {
            selected = StoreShelf.in(cards, kind).stream().filter(c -> c.collection().equals(was.collection()))
                    .map(Card::id).findFirst().orElse(null);
        }
        scroll.setVvalue(0);
        fillShelf();
    }

    /** Which category is open; Tab stops only at that one, the arrow keys go to the others. */
    private void markCategories() {
        for (Button b : categories) {
            boolean on = b.getUserData() == category;
            b.getStyleClass().setAll("chip");
            if (on) {
                b.getStyleClass().add("on");
            }
            b.setFocusTraversable(on);
            b.setAccessibleRoleDescription(on ? Words.t("Selected") : null);
        }
    }

    private Card card(String id) {
        return cards.stream().filter(c -> c.id().equals(id)).findFirst().orElse(null);
    }

    private Tile tileOf(String id) {
        return tiles.stream().filter(t -> t.card.id().equals(id)).findFirst().orElse(null);
    }

    private void select(Card c) {
        selected = c.id();
        showProblem("");
        showItem();
        showState();
    }

    /** Builds the cards of the open category. */
    private void fillShelf() {
        boolean focused = tiles.stream().anyMatch(this::holdsKeyboard);
        tiles.clear();
        counts.clear();
        shelf.getChildren().clear();
        List<Card> here = StoreShelf.in(cards, category);
        if (here.stream().noneMatch(c -> c.id().equals(selected))) {
            selected = here.isEmpty() ? null : here.get(0).id();
        }
        double k = settings.get().uiScale();
        String set = null;
        FlowPane row = null;
        for (Card c : here) {
            if (row == null || category == null && !c.collection().equals(set)) {
                set = c.collection();
                if (category == null) {
                    shelf.getChildren().add(heading(set, c.style(), row == null));
                }
                row = new FlowPane(12 * k, 12 * k);
                shelf.getChildren().add(row);
            }
            Tile t = new Tile(c);
            tiles.add(t);
            row.getChildren().add(t);
        }
        sizeTiles();
        showItem();
        showState();
        if (focused && tileOf(selected) != null) {
            tileOf(selected).requestFocus();
        }
        revealSelected();
    }

    private Node heading(String set, Look.Style style, boolean first) {
        double k = settings.get().uiScale();
        Label l = Ui.label(set, "h3");
        Label what = Ui.label(switch (style) {
            case SKYBORN -> "Crystal and clouds";
            case ROYAL -> "Deep colours and gold feathers";
            case FROZEN -> "Ice and snowflakes";
            case CELESTIAL -> "Night sky and stardust";
            case EMBER -> "Dark stone and glowing fire";
            case EMERALD -> "Carved wood and leaves";
            case PLAIN -> "";
        }, "small", "muted");
        what.setWrapText(true);
        Label owned = Ui.label("", "small");
        owned.setMinWidth(Region.USE_PREF_SIZE);
        counts.put(set, owned);
        HBox line = new HBox(10 * k, l, Ui.spacer(), owned);
        line.setAlignment(Pos.BASELINE_LEFT);
        VBox box = new VBox(0, line, what);
        box.setPadding(new Insets(first ? 0 : 10 * k, 4, 0, 2));
        return box;
    }

    /** The large picture and what stands above it; it does not depend on the player. */
    private void showItem() {
        Card c = card(selected);
        detail.setVisible(c != null);
        sample = null;
        if (c == null) {
            stage.show(null, Look.Style.PLAIN);
            return;
        }
        caption.setText(category == null ? "Shown with the rest of the set" : switch (c.kind()) {
            case SYMBOL -> "On the front of your pawns";
            case CAPTURE -> "When you capture a piece";
            case VICTORY -> "When you win a game";
            case FRAME -> "Around your name";
            case TITLE -> "Under your name";
            case BOARD -> "Your own board and sky; other players see theirs";
            default -> c.collection();
        });
        itemName.setText(c.title());
        price.setText(StoreShelf.number(c.price()));
        if (category == null) {
            stage.showSet(c.style(), showOf(c.kind()));
        } else if (isName(c.kind())) {
            sample = new StoreScenes.Sample(art, c, someone(), settings.get().uiScale());
            stage.showName(sample);
        } else {
            stage.show(showOf(c.kind()), c.style(), StoreShelf.word(c));
        }
        if (settings.get().reducedMotion()) {
            stage.at(StoreStage.STILL);
        }
    }

    private static StoreStage.Show showOf(Kind k) {
        return switch (k) {
            case PAWNS -> StoreStage.Show.PAWNS;
            case DICE -> StoreStage.Show.DICE;
            case TRAIL -> StoreStage.Show.TRAIL;
            case SYMBOL -> StoreStage.Show.SYMBOL;
            case CAPTURE -> StoreStage.Show.CAPTURE;
            case VICTORY -> StoreStage.Show.VICTORY;
            case FRAME, TITLE -> StoreStage.Show.NAME;
            case BOARD -> StoreStage.Show.BOARD;
        };
    }

    /** What is shown on a player's row, which is no picture but the row itself. */
    private static boolean isName(Kind k) {
        return k == Kind.FRAME || k == Kind.TITLE;
    }

    /** Everything that depends on the player: coins, badges and the button. */
    private void showState() {
        boolean someone = !state.isGuest();
        coins.setText(StoreShelf.coins(state));
        purse.setVisible(someone);
        purse.setManaged(someone);
        purse.setAccessibleText(Words.t(state.admin() ? "Unlimited coins" : StoreShelf.number(state.coins()) + " coins"));
        name.setVisible(someone);
        name.setManaged(someone);
        guest.setVisible(!someone);
        guest.setManaged(!someone);
        names.setVisible(state.players().size() > 1);
        names.setManaged(names.isVisible());
        tiles.forEach(Tile::update);
        counts.forEach((set, line) -> line.setText(StoreShelf.owned(cards, set, state)));
        Card c = card(selected);
        if (c == null) {
            return;
        }
        StoreShelf.Offer offer = StoreShelf.offer(c, state);
        badge(standing, StoreShelf.standing(c, state));
        boolean hadFocus = holdsKeyboard(act);
        act.setText(switch (offer) {
            case SIGN_UP -> "Sign up to earn coins";
            case BUY, TOO_FEW -> "Buy";
            case EQUIP -> "Equip";
            case TAKE_OFF -> "Take Off";
        });
        act.setDisable(offer == StoreShelf.Offer.TOO_FEW);
        act.setAccessibleText(act.getText() + ", " + itemName.getText());
        if (hadFocus && act.isDisable()) {
            focusFirst();
        }
        note.setText(switch (offer) {
            case SIGN_UP -> "Coins and what you buy are kept in your account";
            case TOO_FEW -> StoreShelf.missing(c, state);
            default -> c.kind() == Kind.TRAIL && settings.get().reducedMotion()
                    ? "Trails are not shown while Reduced motion is on" : "";
        });
    }

    /** "Owned" with a tick, or "Equipped" with a star; no text, no badge. */
    private static void badge(Label l, String text) {
        l.setText(text);
        l.setVisible(!text.isEmpty());
        boolean worn = text.equals("Equipped");
        l.getStyleClass().setAll("label", "stand");
        if (worn) {
            l.getStyleClass().add("worn");
        }
        l.setGraphic(text.isEmpty() ? null : Ui.glyph(worn ? STAR : CHECK));
        l.setGraphicTextGap(5);
        l.setMinWidth(Region.USE_PREF_SIZE);
    }

    private void act() {
        Card c = card(selected);
        if (c == null) {
            return;
        }
        showProblem("");
        switch (StoreShelf.offer(c, state)) {
            case SIGN_UP -> onSignUp.run();
            case BUY -> onBuy.accept(c.id());
            case EQUIP -> onEquip.accept(c.id());
            case TAKE_OFF -> onTakeOff.accept(c.id());
            case TOO_FEW -> { }
        }
    }

    // ---- the player ----------------------------------------------------------------------------------------------

    private void openNames() {
        known.getItems().clear();
        for (String n : state.players()) {
            MenuItem i = new MenuItem(n);
            i.setMnemonicParsing(false);
            i.getStyleClass().setAll("known-name");
            i.setOnAction(e -> {
                if (!n.equals(state.player())) {
                    onPlayer.accept(n);
                }
            });
            known.getItems().add(i);
        }
        known.show(chooser, Side.BOTTOM, 0, 4);
    }

    // ---- the keyboard --------------------------------------------------------------------------------------------

    private void shelfKey(KeyEvent e) {
        Tile now = tiles.stream().filter(this::holdsKeyboard).findFirst().orElse(null);
        if (now == null) {
            return;
        }
        int side = Words.rightToLeft() ? -1 : 1;
        int dx = e.getCode() == KeyCode.RIGHT ? side : e.getCode() == KeyCode.LEFT ? -side : 0;
        int dy = e.getCode() == KeyCode.DOWN ? 1 : e.getCode() == KeyCode.UP ? -1 : 0;
        int page = e.getCode() == KeyCode.PAGE_DOWN ? 1 : e.getCode() == KeyCode.PAGE_UP ? -1 : 0;
        if (e.getCode() == KeyCode.HOME || e.getCode() == KeyCode.END) {
            goTo(tiles.get(e.getCode() == KeyCode.HOME ? 0 : tiles.size() - 1));
            e.consume();
        } else if (dx != 0 || dy != 0 || page != 0) {
            List<double[]> at = tiles.stream().map(t -> {
                Bounds b = in(shelf, t);
                return new double[]{b.getCenterX(), b.getCenterY()};
            }).toList();
            int from = tiles.indexOf(now);
            goTo(tiles.get(page != 0 ? StoreShelf.page(at, from, page, scroll.getViewportBounds().getHeight())
                    : StoreShelf.step(at, from, dx, dy)));
            e.consume();
        } else if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
            act();
            e.consume();
        }
    }

    private void goTo(Tile to) {
        select(to.card);
        to.requestFocus();
        reveal(to);
    }

    private static Bounds in(Region box, Node n) {
        return box.sceneToLocal(n.localToScene(n.getLayoutBounds()));
    }

    /** Whether the keys go to {@code n}, also while a question stands before the window. */
    private boolean holdsKeyboard(Node n) {
        return getScene() != null && getScene().getFocusOwner() == n;
    }

    /** Scrolls a card into sight, with its set's name when it is in the first row. */
    private void reveal(Tile t) {
        boolean first = category == null && t.getLayoutY() < 1;
        reveal(scroll, shelf, t, first ? 64 * settings.get().uiScale() : 6);
    }

    private static void reveal(ScrollPane pane, Region all, Node n, double above) {
        double seen = pane.getViewportBounds().getHeight();
        double high = all.getHeight();
        if (high <= seen || seen <= 0) {
            return;
        }
        Bounds b = in(all, n);
        double y = StoreShelf.scrollTo(b.getMinY() - above, b.getMaxY() + 8, pane.getVvalue() * (high - seen), seen,
                high);
        pane.setVvalue(y / (high - seen));
    }

    /** The chosen card is brought into sight once the cards have their places. */
    private void revealSelected() {
        if (revealing) {
            return;
        }
        revealing = true;
        Platform.runLater(() -> {
            revealing = false;
            Tile t = tileOf(selected);
            if (t != null && getScene() != null) {
                applyCss();
                layout();
                reveal(t);
            }
        });
    }

    // ---- the cards -----------------------------------------------------------------------------------------------

    /** One item on the shelf. The arrow keys go from card to card; Tab stops only at the chosen one. */
    private final class Tile extends VBox {
        final Card card;
        private final StackPane window = new StackPane();
        private final ImageView picture = new ImageView();
        /** The player's row that a frame or a title has in place of a picture, or null. */
        private final StoreScenes.Sample sample;
        /** Whether the picture was made for the size it has now. */
        private boolean sharp;
        private final Label cost;
        private final Label badge = Ui.label("");
        private final HBox line;

        Tile(Card card) {
            this.card = card;
            double k = settings.get().uiScale();
            Label text = Ui.label(card.title(), "tile-name");
            text.setWrapText(true);
            cost = Ui.plain(StoreShelf.number(card.price()));
            line = new HBox(6 * k, Ui.coin(), cost, Ui.spacer(), badge);
            line.setAlignment(Pos.CENTER_LEFT);
            line.setMinHeight(24 * k);
            picture.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
            sample = isName(card.kind()) ? new StoreScenes.Sample(art, card, someone(), k) : null;
            window.getChildren().add(sample == null ? picture : new Group(sample));
            getChildren().addAll(window, text, Ui.spacer(), line);
            getStyleClass().add("store-tile");
            setPadding(new Insets(8 * k, 12 * k, 9 * k, 12 * k));
            setSpacing(3 * k);
            setAccessibleRole(AccessibleRole.RADIO_BUTTON);
            setOnMouseClicked(e -> {
                select(card);
                requestFocus();
            });
            focusedProperty().addListener((o, was, is) -> {
                if (is) {
                    reveal(this);
                }
            });
        }

        /** Its width and, from that, the size of its picture. */
        void size(double width, double shape) {
            setMinWidth(width);
            setPrefWidth(width);
            setMaxWidth(width);
            double w = Math.floor(width - getPadding().getLeft() - getPadding().getRight() - 4);
            double h = Math.floor(w * shape);
            window.setMinSize(w, h);
            window.setPrefSize(w, h);
            window.setMaxSize(w, h);
            picture.setFitWidth(w);
            picture.setFitHeight(h);
            if (sample != null) {
                sample.fit(w * 0.94, h * 0.9, 1.15);
                sharp = true;
                return;
            }
            Image ready = pictures.get(key());
            sharp = ready != null;
            if (sharp) {
                picture.setImage(ready); // otherwise the one of the old size stays until the new one is made
            }
        }

        String key() {
            return card.id() + " " + (int) picture.getFitWidth() + "x"
                    + (int) picture.getFitHeight();
        }

        void update() {
            boolean on = card.id().equals(selected);
            getStyleClass().remove("on");
            if (on) {
                getStyleClass().add("on");
            }
            setFocusTraversable(on);
            badge(badge, StoreShelf.standing(card, state));
            // what is owned has no price any more
            boolean mine = badge.isVisible();
            line.getChildren().get(0).setVisible(!mine);
            line.getChildren().get(0).setManaged(!mine);
            cost.setVisible(!mine);
            cost.setManaged(!mine);
            setAccessibleText(StoreShelf.said(card, state, on));
            notifyAccessibleAttributeChanged(AccessibleAttribute.SELECTED);
        }

        @Override
        public Object queryAccessibleAttribute(AccessibleAttribute a, Object... p) {
            return a == AccessibleAttribute.SELECTED ? (Object) card.id().equals(selected)
                    : super.queryAccessibleAttribute(a, p);
        }

        @Override
        public void executeAccessibleAction(AccessibleAction a, Object... p) {
            if (a == AccessibleAction.FIRE) {
                select(card);
            } else {
                super.executeAccessibleAction(a, p);
            }
        }
    }

    /**
     * Takes the next missing picture, one at a time so the screen opens at once: only of cards that are seen or half a
     * screenful away.
     */
    private boolean takePicture() {
        double seen = scroll.getViewportBounds().getHeight();
        double top = scroll.getVvalue() * Math.max(0, shelf.getHeight() - seen);
        Map<Tile, Double> away = new HashMap<>();
        for (Tile t : tiles) {
            if (!t.sharp && t.picture.getFitWidth() >= 8) {
                Bounds b = in(shelf, t);
                away.put(t, Math.max(0, Math.max(top - b.getMaxY(), b.getMinY() - (top + seen))));
            }
        }
        for (Tile t : tiles.stream().filter(t -> away.getOrDefault(t, seen) <= seen / 2)
                .sorted(Comparator.comparingDouble(away::get)).toList()) {
            Image done = pictures.get(t.key());
            if (done == null) {
                studio.show(showOf(t.card.kind()), t.card.style(), StoreShelf.word(t.card));
                if (!studio.isReady()) {
                    continue;
                }
                done = studio.picture(t.picture.getFitWidth(), t.picture.getFitHeight());
                pictures.put(t.key(), done);
            }
            t.picture.setImage(done);
            t.sharp = true;
            return true;
        }
        return false;
    }

    // ---- layout and time -----------------------------------------------------------------------------------------

    @Override
    protected void layoutChildren() {
        double k = settings.get().uiScale();
        double w = getWidth();
        double h = getHeight();
        double side = Math.max(14, Math.min(w * 0.035, 48));
        double pw = Math.min(w - 2 * side, 1560 * k);
        double ph = Math.min(h - 2 * Math.max(12, h * 0.03), 960 * k);
        if (sizedFor != pw * 10000 + ph) {
            sizedFor = pw * 10000 + ph;
            measure(k, pw, ph);
        }
        page.resizeRelocate(Math.round((w - pw) / 2), Math.round((h - ph) / 2), pw, ph);
    }

    private void measure(double k, double w, double h) {
        boolean tight = w < 1000 * k;
        double gap = tight ? 10 : 16 * k;
        page.setSpacing(tight ? 9 : 14 * k);
        top.setSpacing(12 * k);
        body.setSpacing(gap);
        // ten categories: they move together before they have to scroll
        double railRoom = h - 120 * k;
        boolean low = railRoom < 10 * 36 * k + 20 * k;
        side.setPadding(new Insets((low ? 6 : 10) * k, 10 * k, (low ? 6 : 10) * k, 10 * k));
        rail.setSpacing((low ? 0 : 4) * k);
        categories.forEach(b -> b.setStyle(low ? "-fx-padding: 3 12;" : ""));
        middle.setPadding(new Insets((tight ? 10 : 18) * k, (tight ? 8 : 14) * k, (tight ? 10 : 18) * k,
                (tight ? 12 : 20) * k));
        shelf.setSpacing(8 * k);
        shelf.setPadding(new Insets(3, 6, 6, 3));
        detail.setPadding(new Insets((tight ? 12 : 20) * k, (tight ? 14 : 22) * k, (tight ? 12 : 20) * k,
                (tight ? 14 : 22) * k));
        detail.setSpacing((tight ? 4 : 8) * k);
        double wide = Math.max(230 * k, Math.min(w * 0.34, 470 * k));
        detail.setMinWidth(wide);
        detail.setPrefWidth(wide);
        detail.setMaxWidth(wide);
        itemName.getStyleClass().setAll("label", tight ? "h3" : "h2");
        price.getStyleClass().setAll("label", "sum");
        priceRow.setSpacing(7 * k);
        chooser.setPadding(new Insets(0, (names.isManaged() ? 6 : 16) * k, 0, 16 * k));
        chooser.setMinHeight(38 * k);
        chooser.setSpacing(8 * k);
        purse.setSpacing(7 * k);
        purse.setPadding(new Insets(4 * k, 14 * k, 4 * k, 10 * k));
        name.setMaxWidth(170 * k);
    }

    private void sizeTiles() {
        double k = settings.get().uiScale();
        // always with room for the scroll bar: if it came and went with the cards' size, they would never settle
        if (Math.abs(scroll.getWidth() - shelfWidth) > 2 || Math.abs(scroll.getHeight() - shelfHeight) > 2) {
            shelfWidth = scroll.getWidth(); // a pixel more or less is no new size
            shelfHeight = scroll.getHeight();
        }
        double room = shelfWidth - shelf.getPadding().getLeft() - shelf.getPadding().getRight() - 10;
        if (room < 60) {
            return;
        }
        double gap = 12 * k;
        int most = StoreShelf.across(category);
        columns = Math.max(1, Math.min(most, (int) ((room + gap) / (130 * k + gap))));
        tileWidth = Math.floor(Math.min((most == 3 ? 340 : 440) * k, (room - gap * (columns - 1)) / columns));
        boolean resized = false;
        String theme = settings.get().mode() + " " + settings.get().quality() + " " + shelfWidth + "x"
                + shelfHeight + " " + k;
        if (!theme.equals(pictureTheme)) {
            pictureTheme = theme;
            pictures.clear(); // one window size is kept, or resizing would fill the memory
            settled = 0;
            resized = true;
        }
        // the pictures take the height that is left, so a large window has no empty shelf; more than two rows scroll
        int rows = category == null ? 2 : Math.min(2, (int) Math.ceil(tiles.size() / (double) columns));
        double each = (shelfHeight - 10) / Math.max(1, rows) - (category == null ? 150 : 100) * k;
        double fits = each / (tileWidth - 28 * k);
        double shape = isName(category) ? Math.max(0.38, 58 * k / (tileWidth - 28 * k))
                : Math.max(0.66, Math.min(most == 3 ? 0.95 : 0.8, fits));
        tiles.forEach(t -> t.size(tileWidth, shape));
        if (resized) {
            revealSelected();
        }
    }

    /** One frame, as {@link FrameLoop} counts them. */
    @Override
    public void tick(double now, double dt) {
        tick(dt);
    }

    public void tick(double dt) {
        if (!playing) {
            return;
        }
        settled += dt;
        if (settled >= SETTLE) {
            takePicture();
        }
        boolean waiting = !stage.isReady();
        ViewSettings s = settings.get();
        if (s.reducedMotion()) {
            if (stage.time() != StoreStage.STILL) {
                stage.at(StoreStage.STILL);
            }
            return;
        }
        owed += dt;
        if (!waiting && s.quality() == ArtKit.Quality.LOW && frames++ % 2 == 0) {
            return;
        }
        stage.at(stage.time() + owed);
        owed = 0;
    }

    /** Seconds the size has to stay the same before pictures are made for it. */
    private static final double SETTLE = 0.2;
    /** How much memory the pictures of the cards may take, in bytes; about fifty in a middle-sized window. */
    private static final long PICTURES = 64L << 20;
    private double settled;
    /** The size of the shelf that the cards were made for. */
    private double shelfWidth;
    private double shelfHeight;
    private double owed;
}
