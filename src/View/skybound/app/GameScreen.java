package View.skybound.app;

import Model.AnswerResult;
import Model.Board;
import Model.DiceRoll;
import Model.DiceStrategy;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import View.skybound.art.rider.Mood;
import View.skybound.art.ArtKit;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * The game screen: the board as the hero, a quiet column of players on the left and the turn card with the dice on the
 * right. Cards (questions, surprises, the victory) appear over the board and leave again. The screen shows what it is
 * told and reports input; it decides nothing.
 */
public final class GameScreen extends Pane implements FrameLoop.Part {

    private final ArtKit art;
    private long frames;
    /** How far the board's clock is behind, after the scenes it stood still for. */
    private double boardLate;
    private final SoundBank sound;
    private final Supplier<ViewSettings> settings;
    private final BoardCanvas board;
    private final VBox playersBox = new VBox();
    private final VBox turnCard = new VBox();
    private final Label turnName = Ui.label("");
    private final Label turnHint = Ui.label("");
    private final Label breakdown = Ui.label("");
    private final Label lastEvent = Ui.label("");
    /** The dice's place in the turn card. The dice are a layer above the card, so a throw is never cut off. */
    private final Region diceSlot = new Region();
    private final DiceStage3D dice;
    private final Button rollButton;
    private final Button visionButton;
    private final Label visionLine = Ui.label("");
    /** The badge of each ranked player: the league from 0, and its step from 1. */
    public record Badge(int league, int step) { }

    private Map<PlayerColor, Badge> badges = Map.of();
    private final Button adviceButton = Ui.button("", "quiet", () -> this.onAdvice.run());
    private final javafx.beans.property.BooleanProperty adviceWanted =
            new javafx.beans.property.SimpleBooleanProperty();
    private Runnable onAdvice = () -> { };
    /** The Hawk Cam while it plays, or null. */
    private javafx.scene.Node cinema;
    private VictoryShow victoryShow;
    private SkyPodium podium;
    private Runnable onPodium;
    /** A short scene with the riders while it plays, or null. */
    private CutScene scene;
    private boolean held;
    private final Button visionInfo = Ui.icon(Ui.Icon.INFO, "Show the exact numbers", this::toggleVisionNumbers);
    private String visionSentence = "";
    private String visionExact = "";
    private boolean visionNumbers;
    private final HBox topBar = new HBox();
    private final Label fpsLabel = Ui.label("");
    private final StackPane overlay = new StackPane();
    private final Map<PlayerColor, PlayerRow> rows = new EnumMap<>(PlayerColor.class);
    private final Label speech = Ui.label("");
    private final Label clock = Ui.label("");
    private Board board0;

    private Runnable onRoll = () -> { };
    private Runnable onVision = () -> { };
    private Runnable onLeave = () -> { };
    private Runnable onExit = () -> { };
    private Runnable onSettings = () -> { };
    private Runnable onSpeed = () -> { };
    private final Button speedButton = Ui.button("", "link", () -> this.onSpeed.run());
    private List<Player> players = List.of();
    private DiceStrategy diceRule;

    // dice animation state
    private int multFaces;
    private double rollStart = -1;
    private double rollDur;
    private double rollHeard;
    private Runnable rollDone;
    private double now;
    private boolean showFps;
    /** Space kept free under the board (the replay timeline). */
    private double bottomReserve;
    /** Shown beside the board in place of the turn card (Fork in the Wind), or null. */
    private Region aside;

    /** One player in the left column: emblem, name, who plays them, and four progress marks. */
    private final class PlayerRow extends HBox {
        final Player player;
        final Canvas marks = new Canvas();
        final Label counts = Ui.label("");
        final Label name;
        final Label sub;
        final VBox text;
        /** The title the player wears, or null. The layout shows it where there is room. */
        Region title;
        final RiderFace face;

        PlayerRow(Player player, String who) {
            this.player = player;
            setAlignment(Pos.CENTER_LEFT);
            setSpacing(12);
            setPadding(new Insets(10, 16, 10, 12));
            this.who = who;
            name = Ui.label(player.getName(), "h3");
            name.setMaxWidth(Double.MAX_VALUE);
            setMaxWidth(Double.MAX_VALUE);
            sub = Ui.label(who, "caps");
            counts.getStyleClass().addAll("caps");
            text = new VBox(2, name, sub, marks, counts);
            hoverProperty().addListener((o, was, now) -> refresh(player == turnPlayer));
            face = new RiderFace(art, player.getColor(), 44 * settings.get().uiScale());
            getChildren().addAll(face, text);
            Badge badge = badges.get(player.getColor());
            if (badge != null) {
                getChildren().addAll(Ui.spacer(), Ui.badge(badge.league(), badge.step(),
                        34 * settings.get().uiScale()));
            }
            dress();
        }

        private void crown(boolean on) {
            if (on == (name.getGraphic() != null)) {
                return;
            }
            javafx.scene.shape.SVGPath c = new javafx.scene.shape.SVGPath();
            c.setContent("M0 3 L4 7 L8 0 L12 7 L16 3 L14 12 L2 12 Z");
            c.setFill(art.palette().gold());
            name.setGraphic(on ? c : null);
            name.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
            name.setGraphicTextGap(8);
        }

        /** The frame and the title of what the player wears. */
        void dress() {
            View.skybound.art.Look look = art.look(player.getColor());
            NamePlate.frame(this, look.frame());
            text.getChildren().remove(title);
            title = (Region) NamePlate.title(look.title());
            if (title != null) {
                showTitle(false); // until the layout has found room
                text.getChildren().add(1, title);
            }
        }

        void showTitle(boolean on) {
            if (title != null && title.isManaged() != on) {
                title.setVisible(on);
                title.setManaged(on);
            }
        }

        /** The title in its whole length, beside the emblem and the badge. */
        boolean fitsTitle(double w) {
            double beside = 0;
            for (javafx.scene.Node n : getChildren()) {
                if (n != text && n.isManaged()) {
                    beside += n.prefWidth(-1) + getSpacing();
                }
            }
            return title != null && title.prefWidth(-1) <= w - getInsets().getLeft() - getInsets().getRight() - beside;
        }

        /** How high the row is without its title and the counts, which come and go with the pointer. */
        double plainHeight() {
            return getInsets().getTop() + getInsets().getBottom() + Math.max(face.prefHeight(-1), name.prefHeight(-1)
                    + marks.getHeight() + 2 + (sub.isManaged() ? sub.prefHeight(-1) + 2 : 0));
        }

        String who;

        void refresh(boolean current) {
            getStyleClass().setAll(current ? "glass" : "none");
            crown(player.getColor() == leader);
            // progressive disclosure: the piece counts of the current player, and of any row under the pointer
            boolean detail = current || isHover();
            counts.setVisible(detail);
            counts.setManaged(detail);
            setOpacity(player.isFinished() ? 0.6 : 1);
            face.rest(player.isFinished() ? Mood.PROUD : Mood.CALM);
            if (player.isFinished()) {
                sub.setText(Ui.ordinal(player.getPlace()) + " place");
            } else if (skipping.contains(player.getColor())) {
                sub.setText("misses the next turn");
            } else {
                sub.setText(who);
            }
            sub.setManaged(!sub.getText().isEmpty());
            if (board0 != null) {
                Model.PieceCounts c = Model.PieceCounts.of(player, board0);
                counts.setText(countText(c));
                counts.setWrapText(true);
            }
            double k = settings.get().uiScale();
            marks.setWidth(4 * 16 * k);
            marks.setHeight(10 * k);
            GraphicsContext g = marks.getGraphicsContext2D();
            g.clearRect(0, 0, marks.getWidth(), marks.getHeight());
            ArtKit.Palette p = art.palette();
            for (int i = 0; i < 4; i++) {
                Piece piece = player.getPieces().get(i);
                double x = i * 16 * k + 1;
                double w = 12 * k;
                double h = 4 * k;
                double y = 3 * k;
                g.setFill(p.mutedText().deriveColor(0, 1, 1, 0.3));
                g.fillRoundRect(x, y, w, h, h, h);
                double fill = piece.isHome() ? 1 : piece.isOnBoard() ? 0.5 : 0;
                if (fill > 0) {
                    g.setFill(piece.isHome() ? p.gold() : p.player(player.getColor()));
                    g.fillRoundRect(x, y, w * fill, h, h, h);
                }
            }
        }
    }

    /** Where the pieces are, without the places that have none. */
    static String countText(Model.PieceCounts c) {
        StringBuilder text = new StringBuilder();
        int[] n = {c.castle(), c.track(), c.lane(), c.finished()};
        String[] where = {"castle", "track", "lane", "home"};
        for (int i = 0; i < n.length; i++) {
            if (n[i] > 0) {
                text.append(text.isEmpty() ? "" : "  ·  ").append(n[i]).append(' ').append(where[i]);
            }
        }
        return text.toString();
    }

    public GameScreen(ArtKit art, SoundBank sound, Supplier<ViewSettings> settings) {
        this.art = art;
        dice = new DiceStage3D(art);
        this.sound = sound;
        this.settings = settings;
        this.board = new BoardCanvas(art, sound, settings);

        playersBox.setSpacing(6);
        clock.getStyleClass().add("caps");
        playersBox.getChildren().add(clock);
        turnName.getStyleClass().add("h2");
        turnHint.getStyleClass().add("muted");
        turnHint.setWrapText(true);
        breakdown.getStyleClass().add("small");
        breakdown.setWrapText(true); // a second line where the font is wider than ours
        breakdown.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        lastEvent.getStyleClass().addAll("small", "muted");
        lastEvent.setWrapText(true);
        lastEvent.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        rollButton = Ui.button("Roll", "primary", () -> onRoll.run());
        rollButton.setMaxWidth(Double.MAX_VALUE);
        turnCard.getChildren().addAll(turnName, turnHint, diceSlot, breakdown, rollButton, lastEvent);
        turnCard.setSpacing(10);
        turnCard.setAlignment(Pos.TOP_CENTER);
        turnCard.getStyleClass().add("glass");
        turnCard.setPadding(new Insets(20, 22, 22, 22));

        visionButton = Ui.button("Hawk Vision", "quiet", () -> onVision.run());
        visionButton.setWrapText(true);
        visionButton.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        visionButton.setMaxWidth(Double.MAX_VALUE);
        visionLine.setWrapText(true);
        Button settingsButton = Ui.button("Settings", "link", () -> onSettings.run());
        Button leaveButton = Ui.button("Main menu", "quiet", () -> onLeave.run());
        Button exitButton = Ui.button("Exit game", "quiet", () -> onExit.run());
        Ui.tip(leaveButton, "Stop this game and go to the main menu; you can save it first");
        Ui.tip(exitButton, "Close HAWK Skybound; you can save the game first");
        showSpeed();
        Ui.tip(speedButton, "How fast the game moves  (F)");
        showView();
        Ui.tip(viewButton, "3D or flat board  (B).  In 3D: drag to turn, wheel to come nearer, C for the first view");
        Ui.tip(fullButton, "Full screen or a window  (F11)");
        topBar.getChildren().addAll(viewButton, fullButton, speedButton, settingsButton, leaveButton, exitButton);
        topBar.setSpacing(6);
        topBar.setPickOnBounds(false);
        topBar.setAlignment(Pos.CENTER_RIGHT);

        tipText.setWrapText(true);
        tipCard.getStyleClass().add("glass");
        tipCard.setPadding(new Insets(12, 16, 14, 16));
        tipCard.setVisible(false);
        tipCard.setMouseTransparent(true);
        speech.getStyleClass().add("bubble");
        speech.setVisible(false);
        speech.setMouseTransparent(true);
        fpsLabel.getStyleClass().add("caps");
        fpsLabel.setVisible(false);
        overlay.setPickOnBounds(false);

        // the dice come and go with their card
        dice.visibleProperty().bind(turnCard.visibleProperty());
        dice.opacityProperty().bind(turnCard.opacityProperty());
        visionInfo.setVisible(false);
        adviceButton.setMaxWidth(Double.MAX_VALUE);
        // it comes and goes with Hawk Vision's button, and only a player who has it sees it
        adviceButton.visibleProperty().bind(visionButton.visibleProperty().and(adviceWanted));
        adviceButton.opacityProperty().bind(visionButton.opacityProperty());
        adviceWanted.addListener((o, was, is) -> requestLayout());
        getChildren().addAll(board, playersBox, turnCard, dice, visionButton, visionLine, visionInfo, topBar, tipCard, speech, fpsLabel,
                overlay);
        getChildren().add(getChildren().indexOf(overlay), adviceButton);
        board.setCinema(this::showCinema);
        sceneProperty().addListener((o, was, is) -> {
            if (is == null) {
                showPodium(null, null); // another screen is shown now
            }
        });
        addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
            if (hasScene() && e.getTarget() instanceof javafx.scene.Node n && !isIn(n, topBar) && !isIn(n, overlay)
                    && (chat == null || !isIn(n, chat))) {
                skipShown();
                e.consume();
                return;
            }
            if (chat != null && chat.isWriting() && !chat.holds(e.getTarget())) {
                chat.requestFocus(); // a click on the board gives the keys back to the game
            }
        });
    }

    private static boolean isIn(javafx.scene.Node n, javafx.scene.Node parent) {
        for (javafx.scene.Node at = n; at != null; at = at.getParent()) {
            if (at == parent) {
                return true;
            }
        }
        return false;
    }

    private ChatPanel chat;

    /** Shows the chat of an online room under the players; null takes it away. */
    public void setChat(ChatPanel panel) {
        if (chat != null) {
            getChildren().remove(chat);
        }
        chat = panel;
        if (panel != null) {
            panel.place(true);
            getChildren().add(getChildren().indexOf(tipCard), panel);
        }
        requestLayout();
    }

    private void showCinema(javafx.scene.Node film) {
        getChildren().remove(cinema);
        cinema = film;
        if (film != null) {
            // it only shows: clicks and keys still reach the game, where they skip it
            film.setMouseTransparent(true);
            getChildren().add(getChildren().indexOf(overlay), film);
        }
    }

    /**
     * Plays a short scene over the board. It is taken away when it ends or is skipped, before its {@code done} runs a
     * second scene could start.
     */
    public void playScene(java.util.function.Function<Runnable, CutScene> make, Runnable done) {
        skipScene();
        CutScene[] own = new CutScene[1];
        own[0] = make.apply(() -> {
            if (scene == own[0]) {
                scene = null;
                showCinema(null);
            }
            done.run();
        });
        scene = own[0];
        scene.resizeRelocate(0, 0, getWidth(), getHeight());
        showCinema(scene);
    }

    /** What draws this screen; the scenes over it use the same. */
    public ArtKit art() {
        return art;
    }

    /** Stops the scene's clock while a sheet lies over the game. */
    public void setHeld(boolean on) {
        held = on;
    }

    /** A player's rider shows a feeling for a moment. */
    public void react(PlayerColor color, Mood mood) {
        PlayerRow row = rows.get(color);
        if (row != null) {
            row.face.react(mood);
        }
    }

    public boolean hasScene() {
        return scene != null || podium != null && !podium.isSettled();
    }

    /** Ends the scene that is playing, or lets everyone on the podium stand at once. @return false when there is none */
    public boolean skipShown() {
        if (skipScene()) {
            return true;
        }
        if (podium != null && !podium.isSettled()) {
            podium.skip();
            return true;
        }
        return false;
    }

    /**
     * Shows who won over the board, behind the victory card; null takes it away and frees it.
     *
     * @param settled runs once when everyone stands, also after a skip
     */
    public void showPodium(SkyPodium next, Runnable settled) {
        if (podium != null) {
            getChildren().remove(podium);
            podium.end();
            podium = null;
            onPodium = null;
            board.setVisible(true);
        }
        if (next != null) {
            podium = next;
            onPodium = settled;
            next.resizeRelocate(0, 0, getWidth(), getHeight());
            getChildren().add(getChildren().indexOf(overlay), next);
            if (chat != null) { // friends still talk after the game
                getChildren().remove(chat);
                getChildren().add(getChildren().indexOf(overlay), chat);
            }
        }
    }

    public SkyPodium podium() {
        return podium;
    }

    private void tickPodium(double t, double dt) {
        podium.tick(t, dt);
        if (podium.isCovering() && board.isVisible()) {
            board.setVisible(false); // nobody can see it, so it isn't drawn
        }
        if (podium.isSettled() && onPodium != null) {
            Runnable then = onPodium;
            onPodium = null;
            then.run();
        }
    }

    /** Ends the scene that is playing. @return false when there is none */
    public boolean skipScene() {
        if (scene == null) {
            return false;
        }
        scene.skip();
        return true;
    }

    /** Plays a winner's celebration over the board, behind the victory card; null ends it. */
    public void showVictory(VictoryShow show) {
        VictoryShow before = victoryShow;
        victoryShow = null;
        if (before != null) {
            getChildren().remove(before);
            before.end();
        }
        if (show != null) {
            victoryShow = show;
            show.setManaged(false);
            show.resizeRelocate(0, 0, getWidth(), getHeight());
            getChildren().add(getChildren().indexOf(overlay), show);
        }
    }

    public BoardCanvas board() {
        return board;
    }

    public void onRoll(Runnable r) {
        this.onRoll = r;
    }

    public void onVision(Runnable r) {
        this.onVision = r;
    }

    public void onAdvice(Runnable r) {
        this.onAdvice = r;
    }

    /** Hawk's Advice: how often it is left, or -1 when this player does not have it. */
    public void setAdvice(int left, boolean available) {
        adviceWanted.set(left >= 0);
        adviceButton.setText("Hawk's Advice  ·  " + Math.max(0, left));
        adviceButton.setDisable(!available || left <= 0);
    }

    /** The ranks to show in the next game, by colour; computer players have none. */
    public void setBadges(Map<PlayerColor, Badge> badges) {
        this.badges = Map.copyOf(badges);
        Map<PlayerColor, Integer> leagues = new java.util.EnumMap<>(PlayerColor.class);
        badges.forEach((c, b) -> leagues.put(c, b.league()));
        art.setLeagues(leagues);
    }

    /** What each player wears in the next game, by colour. */
    public void setLooks(Map<PlayerColor, View.skybound.art.Look> looks) {
        art.setLooks(looks);
        rows.values().forEach(PlayerRow::dress);
        dressDice();
        requestLayout();
    }

    /**
     * The board and sky of the next game: "sunset", "frost", "stars", or "" for the usual look. Call it when a game
     * starts, and with "" when the menu comes back: the menu's board and sky are painted by the same art.
     */
    public void setTheme(String theme) {
        wantedTheme = theme == null ? "" : theme;
        applyTheme();
    }

    /** Optional: works out {@code theme}'s textures in the background, for instance when a lobby opens. */
    public void prepareTheme(String theme) {
        art.prepareTheme(theme);
    }

    /** High contrast wins over a theme: while it is on, the usual board is shown. */
    private void applyTheme() {
        String shown = settings.get().highContrast() ? "" : wantedTheme;
        String before = art.theme();
        art.setTheme(shown);
        if (!before.equals(art.theme())) {
            board.repaintBase();
        }
    }

    private String wantedTheme = "";

    /** The dice in the style of the player whose turn it is; plain while there is none. */
    private void dressDice() {
        dice.setStyle(turnPlayer == null ? View.skybound.art.Look.Style.PLAIN
                : art.look(turnPlayer.getColor()).dice());
    }

    public void onExit(Runnable r) {
        this.onExit = r;
    }

    public void onLeave(Runnable r) {
        this.onLeave = r;
    }

    public void onSpeed(Runnable r) {
        this.onSpeed = r;
    }

    private final Button viewButton = Ui.button("", "link", () -> this.onView.run());
    private final Button fullButton = Ui.button("", "link", () -> this.onFull.run());
    private Runnable onView = () -> { };
    private Runnable onFull = () -> { };

    public void onView(Runnable r) {
        onView = r;
    }

    public void onFullScreen(Runnable r) {
        onFull = r;
    }

    /** Follows the settings: the board flat or in 3D, and the names of the two buttons. */
    public void showView() {
        board.setSolid(settings.get().solid());
        viewButton.setText(settings.get().solid() ? "Flat board" : "3D board");
        viewButton.setVisible(BoardCanvas.canBeSolid());
        fullButton.setText(settings.get().fullScreen() ? "Window" : "Full screen");
    }

    /** Writes the speed on its button. */
    public void showSpeed() {
        speedButton.setText("Speed ×" + settings.get().times());
    }

    public void onSettings(Runnable r) {
        this.onSettings = r;
    }

    /** The level and the game time, for example "MEDIUM  ·  00:03:12". */
    public void setClock(String text) {
        clock.setText(text);
    }

    /** Keeps {@code px} free under the board, for a bar placed there. */
    public void setBottomReserve(double px) {
        bottomReserve = px;
        requestLayout();
    }

    /** Shows {@code panel} beside the board in place of the turn card; null brings the turn card back. */
    public void setAside(Region panel) {
        if (aside != null) {
            getChildren().remove(aside);
        }
        aside = panel;
        for (javafx.scene.Node n : List.of(turnCard, visionButton, visionLine, visionInfo)) {
            n.setVisible(panel == null && (n != visionInfo || !visionExact.isEmpty()));
            n.setOpacity(1);
        }
        if (panel != null) {
            getChildren().add(getChildren().indexOf(overlay), panel);
            Ui.enter(panel, settings.get(), 16);
        }
        requestLayout();
    }

    public void toggleFps() {
        showFps = !showFps;
        fpsLabel.setVisible(showFps);
    }

    // ---- layout --------------------------------------------------------------------------------------------------

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        double k = settings.get().uiScale();
        double colW = Math.max(180, Math.min(270 * k, w * 0.2));
        double cardW = Math.max(190, Math.min(290 * k, w * 0.21));
        double side = Math.min((h - bottomReserve) * 0.9, w - 2 * Math.max(colW, cardW) - 72);
        double bx = (w - side) / 2;
        double by = (h - bottomReserve - side) / 2;
        board.resizeRelocate(0, 0, w, h);
        board.setBoardRect(bx, by, side);
        boardRight = bx + side * NEAR_CORNER;

        double left = Math.max(16, (bx - colW) / 2);
        layoutTitles(colW, by + side * 0.08);
        double tipH = tipCard.prefHeight(colW);
        double listH = playersBox.prefHeight(colW);
        playersBox.resizeRelocate(left, tipCard.isVisible()
                ? listTop(by + side * 0.08, listH, h - bottomReserve - tipH - 14) : by + side * 0.08, colW, listH);

        tipCard.resizeRelocate(left, Math.min(playersBox.getLayoutY() + playersBox.prefHeight(colW) + 18,
                h - bottomReserve - tipH - 14), colW, tipH);

        if (chat != null) {
            double end = h - bottomReserve - 14;
            double free = end - playersBox.getLayoutY() - playersBox.prefHeight(colW) - 14
                    - (tipCard.isVisible() ? tipH + 12 : 0);
            double chatH = chat.isOpen() ? Math.max(190 * k, Math.min(360 * k, free)) : chat.prefHeight(colW);
            // a little to the left: the near corner of the 3D board reaches out here
            chat.resizeRelocate(Math.max(10, left - 16), end - chatH, colW - 4, chatH);
        }

        double right = bx + side + Math.max(16, (w - bx - side - cardW) / 2);
        double diceSize = Math.min(64 * k, cardW * 0.26);
        diceSlot.setMinHeight(diceSize * 1.6);
        diceSlot.setPrefHeight(diceSize * 1.6);
        double cardH = turnCard.prefHeight(cardW);
        double cardY = by + side * 0.08;
        turnCard.resizeRelocate(right, cardY, cardW, cardH);
        turnCard.layout();
        dice.fit(right + cardW / 2, cardY + diceSlot.getLayoutY() + diceSlot.getHeight() / 2, cardW, diceSize * 0.94);
        double vy = cardY + cardH + 18;
        visionButton.resizeRelocate(right, vy, cardW, visionButton.prefHeight(cardW));
        double below = vy + visionButton.prefHeight(cardW);
        if (adviceWanted.get()) {
            adviceButton.resizeRelocate(right, below + 8, cardW, adviceButton.prefHeight(cardW));
            below += 8 + adviceButton.prefHeight(cardW);
        }
        visionLine.resizeRelocate(right + 8, below + 6, cardW - 46, visionLine.prefHeight(cardW - 46));
        visionInfo.autosize();
        visionInfo.relocate(right + cardW - visionInfo.getWidth(), below + 2);
        topBar.resizeRelocate(w - 640 * k - 16, 10, 640 * k, topBar.prefHeight(-1));
        if (aside != null) {
            double room = w - bx - side;
            double asideW = Math.min(350 * k, room - 28);
            double top = 10 + topBar.prefHeight(-1) + 6;
            double asideH = Math.min(aside.prefHeight(asideW), h - bottomReserve - top - 10);
            aside.resizeRelocate(bx + side + (room - asideW) / 2, Math.max(top, Math.min(cardY,
                    h - bottomReserve - 10 - asideH)), asideW, asideH);
        }
        fpsLabel.resizeRelocate(16, h - 26, 260, 20);
        overlay.resizeRelocate(0, 0, w, h);
        if (victoryShow != null) {
            victoryShow.resizeRelocate(0, 0, w, h);
        }
        if (scene != null) {
            scene.resizeRelocate(0, 0, w, h);
        }
        if (podium != null) {
            podium.resizeRelocate(0, 0, w, h);
        }
        speech.autosize();
    }

    /** Shows the players' titles when the list has room for all of them above the tip and the chat, else none. */
    private void layoutTitles(double colW, double top) {
        double k = settings.get().uiScale();
        double bottom = getHeight() - bottomReserve - 14;
        if (tipCard.isVisible()) {
            bottom -= tipCard.prefHeight(colW) + 18;
        }
        if (chat != null) {
            bottom -= 14 + (chat.isOpen() ? 190 * k : chat.prefHeight(colW));
        }
        double need = clock.prefHeight(-1);
        for (PlayerRow row : rows.values()) {
            need += playersBox.getSpacing() + row.plainHeight()
                    + (row.fitsTitle(colW) ? row.title.prefHeight(-1) + 2 : 0);
        }
        // the counts of two rows, the current one and the one under the pointer, may take three lines each
        need += 6 * clock.prefHeight(-1) + 4;
        boolean room = top + need <= bottom;
        for (PlayerRow row : rows.values()) {
            row.showTitle(room && row.fitsTitle(colW));
        }
    }

    // ---- what the controller shows -------------------------------------------------------------------------------

    /** A new game: its board, its players and who plays each one. */
    public void showGame(Board b, List<Player> players, Map<PlayerColor, String> who, DiceStrategy dice) {
        this.players = List.copyOf(players);
        showVictory(null);
        showPodium(null, null);
        board.setGame(b, players);
        playersBox.getChildren().setAll(clock);
        rows.clear();
        board0 = b;
        for (Player p : players) {
            PlayerRow row = new PlayerRow(p, who.getOrDefault(p.getColor(), "Player"));
            rows.put(p.getColor(), row);
            playersBox.getChildren().add(row);
        }
        setAside(null);
        overlay.getChildren().clear();
        readOn = null;
        // a game left in the middle of a question leaves no card behind
        questionCard = null;
        questionAnswer = null;
        hintButton = null;
        bottomReserve = 0;
        lastEvent.setText("");
        setVisionLine("");
        for (javafx.scene.Node n : List.of(playersBox, turnCard, visionButton, visionLine, visionInfo)) {
            n.setVisible(n != visionInfo || !visionExact.isEmpty());
            n.setOpacity(1);
        }
        speech.setVisible(false);
        tipCard.setVisible(false);
        setDiceRule(dice);
        turnPlayer = null;
        this.dice.clear();
        dressDice();
        breakdown.setText("");
        refreshPlayers(null);
        requestLayout();
    }

    /** Changes who plays each seat, when a bird takes over for a person or the person is back. */
    public void setWho(Map<PlayerColor, String> who) {
        for (PlayerRow row : rows.values()) {
            row.who = who.getOrDefault(row.player.getColor(), "Player");
            row.refresh(row.player == turnPlayer);
        }
    }

    public void setDiceRule(DiceStrategy dice) {
        this.diceRule = dice;
        this.multFaces = dice.multiplierFaces();
        this.dice.showDice(dice.hasMultiplier());
    }

    public void refreshPlayers(Player current) {
        for (PlayerRow row : rows.values()) {
            row.refresh(row.player == current);
        }
    }

    /** Whose turn it is and what they do next. */
    public void setTurn(Player player, String hint) {
        turnPlayer = player;
        turnName.setText(player.getName());
        turnName.setStyle("-fx-text-fill: " + Styles.rgb(readable(art.palette().player(player.getColor()))) + ";");
        turnHint.setText(hint);
        board.setCurrent(player.getColor());
        dressDice();
        refreshPlayers(player);
    }

    /** A player colour that reads well as text on the current card (lighter at night). */
    /** A player's colour, light enough to be read as text at night. */
    public javafx.scene.paint.Color readable(javafx.scene.paint.Color c) {
        return settings.get().mode() == ArtKit.Mode.NIGHT ? c.interpolate(javafx.scene.paint.Color.WHITE, 0.45) : c;
    }

    /** The dice show nothing until the next roll; the last result never lingers into another player's turn. */
    public void clearDice() {
        dice.clear();
        breakdown.setText("");
    }

    /** One line saying what just happened, kept under the dice until something else happens. */
    public void setLastEvent(String text) {
        lastEvent.setText(text == null ? "" : text);
    }

    /** Hides the live controls (at the end of a game) or shows them again. */
    public void setHudVisible(boolean on) {
        for (javafx.scene.Node n : List.of(playersBox, turnCard, visionButton, visionLine, visionInfo)) {
            if (on) {
                n.setVisible(n != visionInfo || !visionExact.isEmpty());
                Ui.enter(n, settings.get(), 0);
            } else {
                Ui.exit(n, settings.get(), () -> n.setVisible(false));
            }
        }
    }

    private Player turnPlayer;
    private java.util.Set<PlayerColor> skipping = java.util.Set.of();

    private PlayerColor leader;

    /** The player who is ahead wears a small crown; null for nobody. */
    public void setLeader(PlayerColor color) {
        leader = color;
        refreshPlayers(turnPlayer);
    }

    /** The players who will miss their next turn (a surprise), shown on their rows until it is used up. */
    public void setSkipping(java.util.Set<PlayerColor> colors) {
        skipping = java.util.Set.copyOf(colors);
        refreshPlayers(turnPlayer);
    }

    /** Applies the current theme to the turn card again (after a settings change). */
    public void restyle() {
        rows.values().forEach(r -> r.face.restyle());
        applyTheme();
        showSpeed();
        if (turnPlayer != null) {
            turnName.setStyle("-fx-text-fill: " + Styles.rgb(readable(art.palette().player(turnPlayer.getColor())))
                    + ";");
        }
        refreshPlayers(turnPlayer);
    }

    public void setHint(String hint) {
        turnHint.setText(hint);
    }

    public void setRollEnabled(boolean on) {
        rollButton.setDisable(!on);
        rollButton.setVisible(on);
        if (on && !Ui.isWriting(this)) {
            rollButton.requestFocus();
        }
    }

    public boolean isRollEnabled() {
        return !rollButton.isDisabled();
    }

    /** Rolls the dice on screen; they settle on the model's {@code roll}, then {@code done} runs. */
    public void rollDice(DiceRoll roll, Runnable done) {
        multFaces = roll.hasMultiplier() ? (roll.multiplier() > 3 || multFaces == 6 ? 6 : Math.max(3, multFaces))
                : 0;
        breakdown.setText("");
        dice.showDice(roll.hasMultiplier());
        dressDice();
        dice.start(roll, multFaces);
        rollStart = now;
        rollHeard = 0;
        rollDur = settings.get().reducedMotion() ? 0.15 : settings.get().dur(0.95);
        rollDone = () -> {
            breakdown.setText(breakdownText(roll));
            done.run();
        };
    }

    /** Shows a roll that was made before the screen opened, as it lies after the throw: a saved game that goes on. */
    public void showRoll(DiceRoll roll) {
        rollDice(roll, () -> { });
        skipDice();
    }

    /** The roll the dice show, or null when they are blank. */
    public DiceRoll shownRoll() {
        return dice.shown();
    }

    /** "4 × (3 − 1) = 8 steps", or "Step 4" on Easy. */
    public static String breakdownText(DiceRoll roll) {
        if (!roll.hasMultiplier()) {
            return "Step " + roll.step();
        }
        int steps = roll.steps();
        return roll.step() + " × (" + roll.multiplier() + " − 1) = " + steps + (steps == 1 ? " step"
                : " steps");
    }

    /**
     * The same line after a 6 that can bring a piece out of the castle. The steps don't count for that piece, so they
     * are left out when no other piece can move.
     */
    public static String castleText(DiceRoll roll, boolean onlyFromCastle) {
        return onlyFromCastle ? "A 6 brings a piece out" : breakdownText(roll) + ", or a piece out";
    }

    /** Puts {@link #castleText} under the dice. */
    public void showCastleMove(DiceRoll roll, boolean onlyFromCastle) {
        breakdown.setText(castleText(roll, onlyFromCastle));
    }

    /** How far the near right corner of the 3D board reaches, in board widths from its left edge, with a small gap. */
    static final double NEAR_CORNER = 1.095;
    /** The space between a news card and the edge of the window. */
    static final double NEWS_EDGE = 12;
    private double boardRight;

    /** How much of the turn card shows while the hawk dives: the board comes closer then, and is under it. */
    static final double STEPPED_BACK = .12;

    /** Fades what stands to the right of the board, so nothing covers a capture, and brings it back after. */
    public void stepBack(boolean away) {
        double to = away ? STEPPED_BACK : 1; // the dice and the advice button follow these by themselves
        Timeline fade = new Timeline();
        for (javafx.scene.Node n : List.of(turnCard, visionButton, visionLine, visionInfo)) {
            fade.getKeyFrames().add(new KeyFrame(Duration.seconds(settings.get().dur(.25)),
                    new KeyValue(n.opacityProperty(), to)));
        }
        fade.play();
    }

    /** Ends the dice roll at once (skip). */
    public void skipDice() {
        if (rollStart >= 0) {
            rollStart = -1;
            dice.place(1);
            Runnable d = rollDone;
            rollDone = null;
            if (d != null) {
                d.run();
            }
        }
    }

    /** Shows a short line in the turn card for a moment, then runs {@code done}. */
    public void notice(String text, double seconds, Runnable done) {
        turnHint.setText(text);
        PauseTransition p = new PauseTransition(Duration.seconds(settings.get().dur(seconds)));
        p.setOnFinished(e -> done.run());
        p.play();
    }

    /**
     * How wide a news card may be so that it stands beside the board. The near corner of the 3D board reaches out under
     * the turn card, so on a small window the card is a little narrower than the turn card, but never under 4/5 of it.
     */
    static double newsWidth(double window, double boardRight, double turnCardWidth) {
        return Math.max(turnCardWidth * .8, Math.min(turnCardWidth, window - NEWS_EDGE - boardRight));
    }

    /** Where the list of players begins: a little higher than usual when the tip below would cover its last player. */
    static double listTop(double usual, double listHeight, double tipTop) {
        return Math.max(NEWS_EDGE, Math.min(usual, tipTop - 18 - listHeight));
    }

    /** Where a news card begins: under the turn card, or higher when its whole text would not fit there. */
    static double newsTop(double window, double under, double cardHeight) {
        return Math.max(NEWS_EDGE, Math.min(under, window - NEWS_EDGE - cardHeight));
    }

    /**
     * A restrained card over the board: a title, a line, and a mark drawn by {@code glyph}. Near {@code at} when given.
     */
    public void announce(String caps, String title, String text, PlayerColor accent, Point2D at, double seconds,
                         Runnable done) {
        VBox card = new VBox(6);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(18, 26, 20, 26));
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(380 * settings.get().uiScale());
        card.setMaxHeight(Region.USE_PREF_SIZE);
        Label c = Ui.label(caps, "caps");
        Label t = Ui.label(title, "h2");
        t.setWrapText(true);
        t.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        if (accent != null) {
            t.setStyle("-fx-text-fill: " + Styles.rgb(art.palette().player(accent)) + ";");
        }
        Label l = Ui.label(text, "muted");
        l.setWrapText(true);
        l.setAlignment(Pos.CENTER);
        l.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        card.getChildren().addAll(c, t, l);
        card.setMouseTransparent(true);
        overlay.getChildren().add(card);
        StackPane.setAlignment(card, Pos.TOP_LEFT);
        double cardW = newsWidth(getWidth(), boardRight, turnCard.getWidth());
        double cardX = Math.max(turnCard.getLayoutX(), getWidth() - NEWS_EDGE - cardW);
        card.setMaxWidth(cardW);
        card.setPrefWidth(cardW);
        // a margin, not a translation: the entrance animation moves translateY
        card.applyCss(); // the fonts decide how high the text is
        double cardH = card.prefHeight(cardW);
        card.setMinHeight(cardH);
        double under = visionLine.getLayoutY() + visionLine.getHeight() + 18;
        StackPane.setMargin(card, new Insets(newsTop(getHeight(), under, cardH), 0, 0, cardX));
        Ui.enter(card, settings.get(), 14);
        PauseTransition p = new PauseTransition(Duration.seconds(settings.get().dur(seconds)));
        p.setOnFinished(e -> Ui.exit(card, settings.get(), () -> {
            overlay.getChildren().remove(card);
            done.run();
        }));
        p.play();
    }

    /** The question card. Hebrew text is laid out right to left. Keys 1 to 4 answer too. */
    public void askQuestion(Player player, Question q, String levelName, boolean byBot, IntConsumer answer) {
        VBox card = new VBox(12);
        card.getStyleClass().add("card");
        double k = settings.get().uiScale();
        card.setPadding(new Insets(24, 28, 26, 28));
        card.setMaxWidth(620 * k);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        Label caps = Ui.label(levelName.toUpperCase() + " QUESTION  ·  " + player.getName().toUpperCase(),
                "caps");
        Label text = Ui.auto(q.text(), "h3");
        text.setWrapText(true);
        text.setMaxWidth(Double.MAX_VALUE);
        VBox reading = new VBox(12, caps, text);
        text.setMinHeight(Region.USE_PREF_SIZE);
        AnswerList answers = new AnswerList(q, !byBot, i -> {
            sound.play(SoundBank.Cue.TAP);
            answer.accept(i);
        });
        reading.getChildren().add(answers);
        // in a low window a long question scrolls, and the line with the button stays in view
        FitScroll scroll = new FitScroll(reading, () -> overlay.getHeight() - 130 * settings.get().uiScale());
        card.getChildren().add(scroll);
        if (Ui.isHebrew(q.text())) {
            card.setNodeOrientation(javafx.geometry.NodeOrientation.RIGHT_TO_LEFT);
            caps.setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        }
        Label footer = Ui.label(byBot ? "Thinking…" : "Choose an answer  ·  keys 1–4", "caps");
        footer.setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        questionFoot = footer;
        card.getChildren().add(footer);
        hintButton = null;
        questionCard = card;
        questionAnswers = answers;
        questionReading = reading;
        questionScroll = scroll;
        questionFooter = footer;
        questionAnswer = byBot ? null : answer;
        overlay.getChildren().add(card);
        StackPane.setAlignment(card, Pos.CENTER);
        Ui.enter(card, settings.get(), 18);
        if (!byBot) {
            answers.focusFirst();
        }
    }

    /**
     * Puts the Lucky Hint on the open question card. {@code use} says which wrong answer goes away; one hint is enough
     * for a question.
     */
    public void offerHint(int left, java.util.function.IntSupplier use) {
        if (questionCard == null || questionAnswer == null || left <= 0) {
            return;
        }
        VBox card = questionCard;
        AnswerList answers = questionAnswers;
        hintButton = Ui.button("Lucky Hint  ·  " + left, "quiet", () -> {
            hintButton.setVisible(false);
            sound.play(SoundBank.Cue.CHIME);
            answers.takeAway(use.getAsInt());
        });
        Ui.tip(hintButton, "Takes one wrong answer away (H)");
        card.getChildren().remove(questionFooter);
        HBox row = new HBox(10, questionFooter, Ui.spacer(), hintButton);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        questionFoot = row;
        card.getChildren().add(row);
    }

    /** The H key: a Lucky Hint on a question, otherwise Hawk's Advice. */
    public void help() {
        if (questionCard != null) {
            if (hintButton != null && hintButton.isVisible()) {
                hintButton.fire();
            }
        } else if (adviceButton.isVisible()) {
            adviceButton.fire();
        }
    }

    private Button hintButton;
    /** The last line of the question card: the footer, or a row with it. */
    private javafx.scene.Node questionFoot;
    private VBox questionCard;
    private AnswerList questionAnswers;
    private Label questionFooter;
    private VBox questionReading;
    private FitScroll questionScroll;
    /** Closes the answered question card, while a person is reading its insight. */
    private Runnable readOn;
    private double readFrom;
    private IntConsumer questionAnswer;

    /** Writes how long is left to answer on the open question card. */
    public void setAnswerTime(int seconds) {
        if (questionFooter != null && questionCard != null) {
            questionFooter.setText("Choose an answer  ·  keys 1–4  ·  " + seconds + " s");
        }
    }

    /** Writes how long somebody at another computer has left, on the question card that shows their question. */
    public void setThinkingTime(String seconds) {
        if (questionFooter != null && questionCard != null && questionAnswer == null) {
            questionFooter.setText("Thinking…" + seconds);
        }
    }

    /** Keyboard answer for the open question card. */
    public boolean answerKey(int index) {
        return questionCard != null && questionAnswer != null && questionAnswers.choose(index);
    }

    /**
     * Marks the right answer (and the chosen wrong one), says how far the piece goes, then closes the card. With an
     * {@code insight} the card waits until the reader goes on; without one it closes by itself.
     */
    public void showAnswer(AnswerResult result, InsightBox.Text insight, Runnable done) {
        VBox card = questionCard;
        questionCard = null;
        questionAnswer = null;
        if (card == null) {
            done.run();
            return;
        }
        if (hintButton != null) {
            hintButton.setVisible(false);
        }
        questionAnswers.mark(result.question().correctAnswer(), result.chosen());
        sound.play(result.correct() ? SoundBank.Cue.CHIME : SoundBank.Cue.SOFT);
        int moved = result.moved();
        String how = result.correct() ? "Correct" : "Not quite";
        String steps = moved == 0 ? "the piece stays" : (result.correct() ? "forward " : "back ") + Math.abs(moved)
                + (Math.abs(moved) == 1 ? " square" : " squares");
        questionFooter.setText(how + "  ·  " + steps);
        questionFooter.getStyleClass().setAll("label", result.correct() ? "good" : "bad");
        Runnable close = () -> Ui.exit(card, settings.get(), () -> {
            overlay.getChildren().remove(card);
            done.run();
        });
        if (insight == null) {
            PauseTransition p = new PauseTransition(Duration.seconds(settings.get().dur(1.5)));
            p.setOnFinished(e -> close.run());
            p.play();
            return;
        }
        readOn = close;
        readFrom = now;
        Button go = Ui.button("Continue", "primary", this::finishReading);
        HBox row = new HBox(10, questionFooter, Ui.spacer(), go);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        card.getChildren().remove(questionFoot);
        card.getChildren().add(row);
        questionReading.getChildren().add(new InsightBox(insight));
        FitScroll scroll = questionScroll;
        javafx.application.Platform.runLater(scroll::toEnd);
    }

    private void finishReading() {
        Runnable close = readOn;
        readOn = null;
        if (close != null) {
            close.run();
        }
    }

    /**
     * Space, Enter or S while an insight is open: goes on with the game. Returns false when there is none. A key
     * still held down from the answer does not close the card before it was seen.
     */
    public boolean readOn() {
        if (readOn == null) {
            return false;
        }
        if (now - readFrom > 0.4) {
            finishReading();
        }
        return true;
    }

    /** One line of help under the players, or null to take it away. */
    public void showTip(String text) {
        tipCard.setVisible(text != null);
        if (text != null) {
            tipText.setText(text);
            Ui.enter(tipCard, settings.get(), 10);
        }
        requestLayout();
    }

    private final Label tipText = Ui.label("");
    private final VBox tipCard = Words.turns(new VBox(4, Ui.label("TIP", "caps"), tipText));

    /** A short line from a bot, beside its row. */
    public void speak(Player player, String line) {
        PlayerRow row = rows.get(player.getColor());
        if (row == null || line == null || line.isBlank()) {
            return;
        }
        speech.setText(line);
        speech.autosize();
        Point2D p = row.localToScene(row.getWidth() + 8, row.getHeight() / 2);
        Point2D local = sceneToLocal(p);
        speech.relocate(local.getX(), local.getY() - speech.prefHeight(-1) / 2);
        speech.setVisible(true);
        Ui.enter(speech, settings.get(), 0);
        PauseTransition t = new PauseTransition(Duration.seconds(2.4));
        t.setOnFinished(e -> {
            if (Words.written(speech).equals(line)) {
                Ui.exit(speech, settings.get(), () -> speech.setVisible(false));
            }
        });
        t.play();
    }

    /** Hawk Vision's button: uses left, and whether it is on. */
    public void setVision(int usesLeft, boolean on, boolean available) {
        visionButton.setText(on ? "Hawk Vision  ·  on" : "Hawk Vision  ·  " + usesLeft);
        Ui.tip(visionButton, usesLeft + (usesLeft == 1 ? " use" : " uses") + " left this game");
        visionButton.setDisable(!available && !on);
    }

    public void setVisionLine(String text) {
        setVisionText(text == null ? "" : text, "");
    }

    /** Hawk Vision's sentence, and the numbers behind the small "i" (none hides it). */
    public void setVisionText(String sentence, String exact) {
        visionExact = exact;
        visionInfo.setVisible(!exact.isEmpty());
        if (exact.isEmpty()) {
            visionNumbers = false;
        }
        board.setVisionNumbers(visionNumbers);
        visionSentence = sentence;
        visionLine.setText(visionNumbers ? sentence + "\n" + exact : sentence);
        requestLayout();
    }

    /** The small "i": exact chances on the board and under the sentence, or away again. */
    public void toggleVisionNumbers() {
        visionNumbers = !visionNumbers;
        setVisionText(visionSentence, visionExact);
    }

    /** Puts a full-screen card (pause, settings, victory) over the game. */
    public void showOverlay(Region node) {
        overlay.getChildren().add(node);
        StackPane.setAlignment(node, Pos.CENTER);
        Ui.enter(node, settings.get(), 16);
    }

    public void closeOverlay(Region node) {
        Ui.exit(node, settings.get(), () -> overlay.getChildren().remove(node));
    }

    public boolean hasOverlay() {
        return !overlay.getChildren().isEmpty();
    }

    // ---- frame ---------------------------------------------------------------------------------------------------

    @Override
    public void tick(double t, double dt) {
        now = t;
        if (podium != null) {
            tickPodium(t, dt);
        }
        if (scene != null) {
            boardLate += dt; // the board holds its breath: a still 3D picture behind a scene costs nothing
        } else if (board.isVisible()) {
            board.tick(t - boardLate, dt);
        }
        if (scene != null && !held) {
            scene.tick(t, dt);
        }
        for (PlayerRow row : rows.values()) {
            row.face.tick(dt);
        }
        if (scene == null && ++frames % 12 == 0) {
            View.skybound.art.rider.RiderPortraits.warm(); // the faces' other moods, one at a time
        }
        if (victoryShow != null) {
            victoryShow.tick(t, dt);
        }
        moveDice(t);
        if (showFps) {
            fpsLabel.setText("");
        }
    }

    public void showFrameStats(String text) {
        fpsLabel.setText(text);
    }

    private void moveDice(double t) {
        if (rollStart < 0) {
            return;
        }
        double u = Ease.clamp((t - rollStart) / rollDur);
        if (settings.get().reducedMotion()) {
            // no tumbling: the result is simply there, with one quiet touch
            dice.place(1);
            if (rollHeard == 0) {
                sound.play(SoundBank.Cue.DICE, 0.5);
                rollHeard = 1;
            }
        } else {
            dice.place(u);
            // asked for a little early, because the sound card answers a little late
            double heard = Ease.clamp((t + SoundBank.LATENCY - rollStart) / rollDur);
            dice.contacts(rollHeard, heard, force -> sound.play(SoundBank.Cue.DICE, force));
            rollHeard = heard;
        }
        if (u >= 1) {
            skipDice();
        }
    }
}
