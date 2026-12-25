package View.skybound.app;

import Model.Board;
import Model.Cell;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.BoardLayout;
import View.skybound.art.EffectArt;
import View.skybound.art.Look;
import View.skybound.art.TrailPainter;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The board: a static layer (stone, sanctuaries) that is painted only when something about it changes, and a live
 * layer painted every frame (pieces, selection, Hawk Vision, the Hawk Dive). The board itself never moves.
 * <p>
 * The board shows where pieces are <em>on screen</em>. The model has usually moved on already while a walk plays, so
 * every piece's place here changes only through the animations the screen is asked to play, and
 * {@link #syncToModel()} puts every piece back where the model has it once a turn has settled.
 */
public final class BoardCanvas extends Pane implements FrameLoop.Part {

    /** Where a piece rests on screen. */
    private record Spot(int kind, Cell cell) {
        static final int CASTLE = 0;
        static final int TRACK = 1;
        static final int HOME = 2;
    }

    /** A piece as drawn now. */
    private static final class Sprite {
        final Piece piece;
        Spot spot;
        double x;
        double y;
        double lift;
        double hover;
        double selected;
        double dim;
        double alpha = 1;
        double scale = 1;
        /** 1 at the moment it lands, back to 0 as it springs up again. */
        double squash;
        boolean moving;
        final List<double[]> trail = new ArrayList<>();

        Sprite(Piece piece) {
            this.piece = piece;
        }
    }

    /** Something that plays over time. */
    private interface Anim {
        /** @return true when finished */
        boolean tick(double now, double dt);

        /** Jumps to the end (skip). */
        void finish();
    }

    /** What a move would do, for the route preview. */
    public record Preview(List<Cell> path, Cell target) { }

    /** One option of a fork: the piece, where it would go (null: it stays where it is), its letter, and its weight. */
    public record Choice(Piece piece, Cell to, String letter, boolean strong) { }

    /** One of Hawk Vision's numbers: what it belongs to, the space that needs, and the text. */
    private record Odds(Point2D at, double clear, String text) { }

    private final List<Odds> odds = new ArrayList<>();

    private final ArtKit art;
    private final SoundBank sound;
    private final Supplier<ViewSettings> settings;
    private final Canvas base = new Canvas();
    private final Canvas live = new Canvas();
    private final Map<Piece, Sprite> sprites = new LinkedHashMap<>();
    private final List<Anim> anims = new ArrayList<>();
    private final List<double[]> feathers = new ArrayList<>();
    private final Random featherRandom = new Random(3);
    /** What moving pieces with a bought trail leave behind. */
    private final TrailPool trails = new TrailPool();

    private Board board;
    private List<Player> players = List.of();
    private BoardLayout layout;
    /** The board's own time: it stands still for a moment when the hawk strikes. */
    private double now;
    private final HitStop hitStop = new HitStop();
    /** Where and when the hawk struck, for the ring and the sparks. */
    private Point2D strikeAt;
    private double strikeTime;
    /** What the capturing player bought for that moment. */
    private final CaptureBurst burst = new CaptureBurst();
    private final Canvas burstAir = CaptureBurst.air();
    private Map<Piece, Preview> offers = Map.of();
    private Set<Piece> pickable = Set.of();
    private Piece hovered;
    private Piece selected;
    private Piece keyboardFocus;
    private PlayerColor current;
    private final Map<PlayerColor, Double> glow = new EnumMap<>(PlayerColor.class);
    private VisionView vision;
    private List<Choice> choices = List.of();
    private double visionAmount;
    private boolean visionNumbers;
    /** Hawk Vision's three colours: something to capture, a danger, a safe place. */
    private static final Color GOLD_TONE = Color.web("#F2B632");
    private static final Color RED_TONE = Color.web("#D1344B");
    private static final Color GREEN_TONE = Color.web("#2E9E6B");
    /** How much of the hawk shows: it fades in with a new game. */
    private double hawkShown;
    private Consumer<Piece> onChosen = p -> { };
    private Consumer<Piece> onHover = p -> { };
    private Consumer<Piece> onSelect = p -> { };
    /** The hawk during a capture, or null. */
    private HawkState diving;
    /** Shows a picture over the whole window (the Hawk Cam), or takes it away for null. */
    private Consumer<javafx.scene.Node> cinema = n -> { };
    /** The Hawk Cam covers the board now, and has its islands. */
    private boolean covered;
    private Daylight day = Daylight.MORNING;
    /** The hawk in 3D, or null on a computer that cannot draw it; then it is painted. */
    private final HawkStage3D hawk3d = Platform.isSupported(ConditionalFeature.SCENE3D) ? new HawkStage3D() : null;
    /** The living hawk. */
    private final HawkActor hawkActor = new HawkActor();
    /** The board the hawk was placed for (it is placed again for a new game or a new size). */
    private BoardLayout hawkPlacedFor;
    private Point2D cursor;
    /** Floating islands: one holder per colour, clipped to its opening, with mist under the island. */
    private final Pane islandLayer = new Pane();
    private final Map<PlayerColor, javafx.scene.image.ImageView> islandViews = new EnumMap<>(PlayerColor.class);
    private final List<javafx.scene.image.ImageView[]> mistViews = new ArrayList<>();
    private String islandKey = "";
    /** The islands as real 3D models, when the art provides them; null otherwise. */
    private IslandStage3D stage3d;
    private double emphasis;
    private Point2D emphasisAt;
    private PlayerColor celebrating;
    /** The piece the hawk stares at, because it can be captured now. */
    private Piece prey;
    /** The board as a 3D place, or null while it is flat. */
    private BoardWorld world;
    private boolean solidWanted;
    private boolean turning;
    private boolean arriving;
    private boolean quiet;
    /** Where a drag that turns the 3D view is now, and whether the mouse went far enough to be no click. */
    private Point2D dragFrom;
    private boolean dragged;
    /** When a pawn was last chosen, on the computer's clock. */
    private long confirmedAt = System.nanoTime() - 1_000_000_000L;

    public BoardCanvas(ArtKit art, SoundBank sound, Supplier<ViewSettings> settings) {
        this.art = art;
        this.sound = sound;
        this.settings = settings;
        islandLayer.setMouseTransparent(true);
        getChildren().addAll(islandLayer, base, live);
        if (hawk3d != null) {
            getChildren().add(hawk3d.node());
        }
        getChildren().add(burstAir);
        live.setFocusTraversable(false);
        setOnMouseMoved(this::mouseMoved);
        setOnMouseExited(e -> setHovered(null));
        setOnMouseClicked(this::mouseClicked);
        setOnMousePressed(e -> {
            dragFrom = new Point2D(e.getX(), e.getY());
            dragged = false;
        });
        setOnMouseDragged(e -> {
            Point2D p = new Point2D(e.getX(), e.getY());
            if (world == null || turning || dragFrom == null || !dragged && p.distance(dragFrom) < 6) {
                return;
            }
            dragged = true;
            world.turn(p.getX() - dragFrom.getX(), p.getY() - dragFrom.getY());
            dragFrom = p;
        });
        setOnScroll(e -> {
            if (world != null && !turning && e.getDeltaY() != 0) {
                world.zoom(-Math.signum(e.getDeltaY()));
            }
        });
    }

    // ---- the 3D view ---------------------------------------------------------------------------------------------

    /** Whether this computer can show the board in 3D. */
    public static boolean canBeSolid() {
        return Platform.isSupported(ConditionalFeature.SCENE3D);
    }

    /** The board as a 3D place, or flat. It changes when nothing moves. */
    public void setSolid(boolean on) {
        solidWanted = on && canBeSolid() && art.floatingIslands();
        if (anims.isEmpty()) {
            changeView();
        }
    }

    public boolean isSolid() {
        return world != null;
    }

    /** The 3D camera goes around the board by itself (on the menu). */
    public void setTurning(boolean on) {
        turning = on;
        if (world != null) {
            world.setTurning(on);
        }
    }

    /** The 3D board comes in from afar (on the menu). */
    public void arrive() {
        arriving = true;
        if (world != null) {
            world.arrive();
        }
    }

    /** Without any sound (on the menu). */
    public void setQuiet(boolean on) {
        quiet = on;
    }

    /** The first 3D view again. */
    public void resetView() {
        if (world != null) {
            world.home(false);
        }
    }

    /** As a drag of the mouse does. */
    public void turnView(double dx, double dy) {
        if (world != null) {
            world.turn(dx, dy);
        }
    }

    private void changeView() {
        if (solidWanted == (world != null)) {
            return;
        }
        hovered = null;
        cursor = null;
        trails.clear(); // its places belong to the view before
        burst.clear();
        if (solidWanted) {
            world = new BoardWorld(art);
            getChildren().removeAll(base, live);
            world.lay(base, live);
            getChildren().add(getChildren().indexOf(burstAir), world.node());
            islandLayer.setVisible(false);
            world.setTurning(turning);
            if (arriving) {
                world.arrive();
            }
        } else {
            getChildren().remove(world.node());
            world.lay();
            world = null;
            base.setTranslateZ(0);
            live.setTranslateZ(0);
            getChildren().addAll(1, List.of(base, live));
            islandLayer.setVisible(true);
        }
        dropIslands3d();
        islandKey = "";
        rectSide = Math.nextUp(rectSide);
        layoutChildren();
        syncToModel();
        repaintBase();
    }

    private void play(SoundBank.Cue cue) {
        play(cue, 1);
    }

    private void play(SoundBank.Cue cue, double gain) {
        if (!quiet) {
            sound.play(cue, gain);
        }
    }

    private void cry() {
        if (!quiet) {
            sound.cry();
        }
    }

    // ---- setup ---------------------------------------------------------------------------------------------------

    /** Shows a new game's board and players, every piece where the model has it. */
    public void setGame(Board board, List<Player> players) {
        this.board = board;
        this.players = List.copyOf(players);
        sprites.clear();
        anims.clear();
        if (covered) {
            covered = false; // a new game while the Hawk Cam was on
            islandsBack();
        }
        cinema.accept(null);
        feathers.clear();
        trails.clear();
        burst.clear();
        diving = null;
        setPrey(null);
        hawkPlacedFor = null;
        celebrating = null;
        vision = null;
        choices = List.of();
        offers = Map.of();
        pickable = Set.of();
        selected = null;
        for (Player p : players) {
            for (Piece piece : p.getPieces()) {
                sprites.put(piece, new Sprite(piece));
            }
        }
        if (world != null) {
            world.clearPieces();
            world.focus(null);
            world.home(true);
        }
        changeView();
        layoutChildren();
        syncToModel();
        repaintBase();
    }

    private String figureLook = "";

    public BoardLayout boardLayout() {
        return layout;
    }

    /** Where the board square sits inside this pane; the rest is room for the hawk's flight. */
    private double rectX = -1;
    private double rectY;
    private double rectSide;

    public void setBoardRect(double x, double y, double side) {
        if (x != rectX || y != rectY || side != rectSide) {
            rectX = x;
            rectY = y;
            rectSide = side;
            requestLayout();
        }
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0 || board == null) {
            return;
        }
        double side = rectX < 0 ? Math.min(w, h) : rectSide;
        double bx = rectX < 0 ? (w - side) / 2 : rectX;
        double by = rectX < 0 ? (h - side) / 2 : rectY;
        BoardLayout old = layout;
        layout = world != null ? new BoardLayout(board, BoardWorld.MARGIN, BoardWorld.MARGIN, BoardWorld.SIDE)
                : new BoardLayout(board, bx, by, side);
        for (Canvas c : List.of(base, live)) {
            c.setWidth(world != null ? BoardWorld.CANVAS : w);
            c.setHeight(world != null ? BoardWorld.CANVAS : h);
        }
        if (world != null) {
            world.resize(w, h, bx + side / 2, by + side / 2, side, settings.get().quality());
        }
        if (stage3d != null) {
            stage3d.resize(w, h);
        }
        if (old == null || old.cell() != layout.cell() || old.x() != layout.x() || old.y() != layout.y()) {
            trails.clear();
            burst.clear();
            for (Sprite s : sprites.values()) {
                if (!s.moving) {
                    Point2D p = restPoint(s);
                    s.x = p.getX();
                    s.y = p.getY();
                }
            }
            repaintBase();
        }
    }

    /** Paints the static layer again (after a resize, a theme change, or a piece reaching home). */
    public void repaintBase() {
        if (layout == null) {
            return;
        }
        GraphicsContext g = base.getGraphicsContext2D();
        g.clearRect(0, 0, base.getWidth(), base.getHeight());
        Set<PlayerColor> seated = new HashSet<>();
        Map<PlayerColor, Integer> home = new EnumMap<>(PlayerColor.class);
        for (Player p : players) {
            seated.add(p.getColor());
            TrailPainter.prepare(art.look(p.getColor()).trail(), art.palette().player(p.getColor()));
            EffectArt.prepare(art.look(p.getColor()).capture(), art.look(p.getColor()).victory(),
                    art.palette().player(p.getColor()));
            home.put(p.getColor(), (int) sprites.values().stream()
                    .filter(s -> s.piece.getColor() == p.getColor() && s.spot != null && s.spot.kind() == Spot.HOME)
                    .count());
        }
        art.paintBoard(g, layout, seated, home);
        // the islands stay as they are all game: what comes home is told by the pieces and the players' rows
        rebuildIslands(seated, Map.of());
        if (world != null) {
            world.board(layout, settings.get().mode() == ArtKit.Mode.NIGHT);
            String now = settings.get().colorBlind() + "" + settings.get().mode();
            if (!now.equals(figureLook)) {
                figureLook = now;
                world.clearPieces(); // they are made again in the new look
            }
            if (getWidth() > 0 && rectSide > 0) {
                world.resize(getWidth(), getHeight(), rectX + rectSide / 2, rectY + rectSide / 2, rectSide,
                        settings.get().quality());
            }
        }
    }

    /** Puts every piece where the model has it, at once. Pieces already there don't move. */
    public void syncToModel() {
        for (Sprite s : sprites.values()) {
            Spot spot = modelSpot(s.piece);
            if (!spot.equals(s.spot) || !s.moving) {
                s.spot = spot;
            }
        }
        for (Sprite s : sprites.values()) {
            if (!s.moving && layout != null) {
                Point2D p = restPoint(s);
                s.x = p.getX();
                s.y = p.getY();
                s.alpha = 1;
                s.scale = 1;
                s.lift = 0;
            }
        }
    }

    private Spot modelSpot(Piece piece) {
        if (piece.isInCastle()) {
            return new Spot(Spot.CASTLE, null);
        }
        if (piece.isHome()) {
            return new Spot(Spot.HOME, null);
        }
        return new Spot(Spot.TRACK, board.cellAt(piece.getColor(), piece.getSteps()));
    }

    // ---- where pieces rest -----------------------------------------------------------------------------------------

    private Point2D restPoint(Sprite s) {
        Spot spot = s.spot;
        if (spot == null || layout == null) {
            return Point2D.ZERO;
        }
        if (spot.kind() == Spot.CASTLE) {
            return castlePoint(s.piece.getColor(), s.piece.getNumber() - 1);
        }
        if (spot.kind() == Spot.HOME) {
            return homePoint(s.piece);
        }
        Point2D c = layout.center(spot.cell());
        List<Sprite> together = new ArrayList<>();
        for (Sprite o : sprites.values()) {
            if (!o.moving && spot.equals(o.spot)) {
                together.add(o);
            }
        }
        if (together.size() <= 1) {
            return c;
        }
        together.sort(Comparator.comparing((Sprite o) -> o.piece.getColor()).thenComparing(o -> o.piece.getNumber()));
        int i = together.indexOf(s);
        double d = layout.cell() * 0.19;
        if (together.size() == 2) {
            return c.add(i == 0 ? -d : d, 0);
        }
        return c.add(i % 2 == 0 ? -d : d, i < 2 ? -d : d);
    }

    /** Home pieces gather on the rim of the finish, on the side of their island, clear of the hawk in the middle. */
    private Point2D homePoint(Piece piece) {
        Point2D f = layout.finishCenter();
        Point2D s = layout.sanctuaryCenter(piece.getColor());
        Point2D dir = s.subtract(f).normalize();
        double c = layout.cell();
        Point2D side = new Point2D(-dir.getY(), dir.getX());
        double spread = (piece.getNumber() - 2.5) * 0.27 * c;
        return f.add(dir.multiply(0.98 * c)).add(side.multiply(spread));
    }

    private double radiusOf(Sprite s) {
        if (layout == null) {
            return 10;
        }
        double r = layout.pieceRadius();
        if (s.spot != null && s.spot.kind() == Spot.HOME) {
            r *= 0.5;
        } else if (!s.moving && s.spot != null && s.spot.kind() == Spot.TRACK) {
            long n = sprites.values().stream().filter(o -> !o.moving && s.spot.equals(o.spot)).count();
            if (n >= 2) {
                r *= 0.72;
            }
        }
        return r * s.scale;
    }

    // ---- input ---------------------------------------------------------------------------------------------------

    public void setOnPieceChosen(Consumer<Piece> handler) {
        this.onChosen = handler;
    }

    /** Told when a piece is selected (null when the selection is dropped). */
    public void setOnPieceSelected(Consumer<Piece> handler) {
        this.onSelect = handler;
    }

    /** Told whenever the hovered piece changes (null when none), for Hawk Vision's small explanations. */
    public void setOnPieceHovered(Consumer<Piece> handler) {
        this.onHover = handler;
    }

    /** The pieces that can move now, and where; an empty map offers nothing. */
    public void offerMoves(Map<Piece, Preview> moves) {
        this.offers = Map.copyOf(moves);
        this.pickable = Set.of();
        selected = null;
        keyboardFocus = null;
    }

    /** Opponent pieces to pick from, for the surprise that moves one back. */
    public void offerPieces(Set<Piece> pieces) {
        this.pickable = Set.copyOf(pieces);
        this.offers = Map.of();
        selected = null;
        keyboardFocus = null;
    }

    public void clearOffers() {
        offers = Map.of();
        pickable = Set.of();
        selected = null;
        keyboardFocus = null;
    }

    private boolean isChoosable(Piece p) {
        return offers.containsKey(p) || pickable.contains(p);
    }

    /** The piece under a point of this pane. */
    private Piece pieceAt(double x, double y) {
        if (world != null) {
            return figureAt(x, y);
        }
        Piece best = null;
        double bestD = Double.MAX_VALUE;
        for (Sprite s : sprites.values()) {
            double r = Math.max(radiusOf(s), layout == null ? 8 : layout.cell() * 0.3) * 1.15;
            double d = Math.hypot(s.x - x, s.y - s.lift - y);
            if (d <= r && (d < bestD || isChoosable(s.piece) && (best == null || !isChoosable(best)))) {
                if (best != null && isChoosable(best) && !isChoosable(s.piece)) {
                    continue;
                }
                best = s.piece;
                bestD = d;
            }
        }
        return best;
    }

    /** The 3D figure under a point of this pane: the nearest to its middle line, the choosable ones first. */
    private Piece figureAt(double x, double y) {
        Piece best = null;
        double bestD = Double.MAX_VALUE;
        for (Sprite s : sprites.values()) {
            double r = radiusOf(s) * FIGURE;
            Point2D foot = world.toScreen(s.x, s.y, s.lift);
            Point2D head = world.toScreen(s.x, s.y, s.lift + r * Pawn3D.HEIGHT);
            Point2D side = world.toScreen(s.x + r, s.y, s.lift);
            if (foot == null || head == null || side == null) {
                continue;
            }
            double wide = Math.max(9, foot.distance(side) * 1.15);
            Point2D way = head.subtract(foot);
            double k = way.magnitude() < 1 ? 0 : Ease.clamp(new Point2D(x, y).subtract(foot).dotProduct(way)
                    / way.dotProduct(way));
            double d = foot.add(way.multiply(k)).distance(x, y) / wide + (isChoosable(s.piece) ? 0 : 1);
            if (d <= (isChoosable(s.piece) ? 1 : 2) && d < bestD) {
                best = s.piece;
                bestD = d;
            }
        }
        return best;
    }

    /** The point of the painted board under a point of this pane; far outside when it shows the sky. */
    private Point2D onBoard(double x, double y) {
        if (world == null) {
            return new Point2D(x, y);
        }
        Point2D p = world.toBoard(x, y);
        return p == null ? new Point2D(-1e6, -1e6) : p;
    }

    private void mouseMoved(MouseEvent e) {
        cursor = onBoard(e.getX(), e.getY());
        if (layout == null || turning) {
            return;
        }
        setHovered(pieceAt(e.getX(), e.getY()));
    }

    private void setHovered(Piece p) {
        if (p != hovered) {
            hovered = p;
            onHover.accept(p);
            setCursor(p != null && isChoosable(p) ? javafx.scene.Cursor.HAND : javafx.scene.Cursor.DEFAULT);
            if (p != null && isChoosable(p)) {
                play(SoundBank.Cue.SOFT);
            }
        }
    }

    private void mouseClicked(MouseEvent e) {
        if (e.getButton() != MouseButton.PRIMARY || layout == null || dragged || turning) {
            return;
        }
        Point2D at = onBoard(e.getX(), e.getY());
        boolean onBoard = at.getX() >= layout.x() - layout.cell() && at.getX() <= layout.x() + layout.size()
                + layout.cell() && at.getY() >= layout.y() - layout.cell() && at.getY() <= layout.y()
                + layout.size() + layout.cell();
        if (!onBoard && anims.isEmpty()) {
            selected = null;
            onSelect.accept(null);
            return;
        }
        boolean onePress = settings.get().more().onePress();
        if (onePress && e.getClickCount() >= 2 && System.nanoTime() - confirmedAt < PawnPress.DOUBLE_CLICK * 1e9) {
            return; // the rest of the double-click that moved a pawn: the walk is not skipped by it
        }
        if (!anims.isEmpty()) {
            skip();
            return;
        }
        Piece p = pieceAt(e.getX(), e.getY());
        if (p == null || !isChoosable(p)) {
            Piece by = PawnPress.byLanding(onePress, selected, offers, x -> offers.get(x).target(),
                    squarePressed(p, at, onePress));
            if (by != null) {
                confirm(by);
            } else {
                selected = null;
            }
            return;
        }
        PawnPress.Act act = pickable.contains(p) ? PawnPress.Act.MOVE
                : PawnPress.onLitPawn(onePress, p == selected, e.getClickCount());
        if (act == PawnPress.Act.MOVE) {
            confirm(p);
        } else if (act == PawnPress.Act.SHOW) {
            selected = p;
            onSelect.accept(p);
            play(SoundBank.Cue.TAP);
        }
    }

    /** The square a press that hit no lit pawn is on; an opponent's pawn stands for its own square. */
    private Cell squarePressed(Piece hit, Point2D at, boolean onePress) {
        if (hit == null) {
            return layout.cellAt(at.getX(), at.getY());
        }
        boolean opponent = offers.keySet().stream().noneMatch(p -> p.getColor() == hit.getColor());
        return onePress && opponent ? sprites.get(hit).spot.cell() : null;
    }

    private void confirm(Piece p) {
        confirmedAt = System.nanoTime();
        selected = null;
        play(SoundBank.Cue.TAP);
        onChosen.accept(p);
    }

    /** Keyboard: moves the focus to the next choosable piece and selects it. */
    public void focusNext(int direction) {
        List<Piece> list = new ArrayList<>(offers.isEmpty() ? pickable : offers.keySet());
        if (list.isEmpty() && vision != null) {
            for (VisionView.Reach r : vision.reach()) {
                if (!list.contains(r.piece())) {
                    list.add(r.piece());
                }
            }
        }
        if (list.isEmpty()) {
            return;
        }
        list.sort(Comparator.comparing((Piece p) -> p.getColor()).thenComparing(Piece::getNumber));
        int i = keyboardFocus == null ? (direction > 0 ? -1 : 0) : list.indexOf(keyboardFocus);
        keyboardFocus = list.get(Math.floorMod(i + direction, list.size()));
        selected = offers.containsKey(keyboardFocus) ? keyboardFocus : null;
        hovered = keyboardFocus;
        onHover.accept(keyboardFocus);
        if (selected != null) {
            onSelect.accept(selected);
        }
        play(SoundBank.Cue.SOFT);
    }

    /** Keyboard: confirms the focused piece. */
    public void confirmFocus() {
        Piece p = selected != null ? selected : keyboardFocus;
        if (p == null) {
            List<Piece> list = new ArrayList<>(offers.isEmpty() ? pickable : offers.keySet());
            if (list.size() == 1) {
                p = list.get(0);
            }
        }
        if (p != null && isChoosable(p)) {
            confirm(p);
        }
    }

    // ---- state shown ---------------------------------------------------------------------------------------------

    /** The player whose turn it is: their sanctuary lights up. */
    public void setCurrent(PlayerColor color) {
        this.current = color;
    }

    /** The hawk answers what just happened, where it sits. */
    public void react(HawkActor.Reaction r) {
        if (celebrating == null) {
            hawkActor.react(r);
        }
    }

    /** The piece that can be captured now, or null: the hawk stares at it. */
    public void setPrey(Piece piece) {
        prey = piece;
        hawkActor.setAlert(piece != null);
    }

    /** What the hawk looks at: a piece in danger, else the piece that moves, else whose turn it is. */
    private Point2D hawkLooksAt() {
        Sprite s = prey == null ? null : sprites.get(prey);
        if (s == null) {
            s = sprites.values().stream().filter(o -> o.moving).findFirst().orElse(null);
        }
        if (s != null) {
            return new Point2D(s.x, s.y);
        }
        return current == null ? null : layout.sanctuaryCenter(current);
    }

    private void flyToPerch() {
        if (layout != null && hawkActor.isPlaced()) {
            hawkActor.fly(List.of(new HawkActor.Waypoint(perchPoint(), 0, true)));
        }
    }

    /** The islands go back to where they are shown, after the Hawk Cam had them. */
    private void islandsBack() {
        if (world != null) {
            world.islands(stage3d.lend(), layout);
        } else {
            stage3d.takeBack();
        }
    }

    /** Where the hawk sits: in the middle of the board, and at the end on the winner's island. */
    private Point2D perchPoint() {
        PlayerColor host = celebrating;
        if (host == null) {
            return layout.finishCenter();
        }
        if (world != null && islands3d()) {
            Point2D c = layout.sanctuaryCenter(host);
            Point2D back = stage3d.flatSocket(host, 2, layout).midpoint(stage3d.flatSocket(host, 3, layout));
            return c.add(back.subtract(c).multiply(0.7));
        }
        Point2D p = islands3d() ? stage3d.perch(host) : null;
        return p != null ? p : layout.sanctuaryCenter(host).add(0, -layout.cell() * 0.5);
    }

    /** Shows Hawk Vision's exact chances too, or only its colours. */
    public void setVisionNumbers(boolean on) {
        visionNumbers = on;
    }

    public void setVision(VisionView vision) {
        this.vision = vision;
    }

    /** Shows what a player could have done, each option with its letter; an empty list takes it away. */
    public void setChoices(List<Choice> choices) {
        this.choices = List.copyOf(choices);
    }

    public boolean isAnimating() {
        return !anims.isEmpty();
    }

    /** Ends every animation now, each at its end state, and runs what waits for it. */
    public void skip() {
        hitStop.release();
        List<Anim> now = new ArrayList<>(anims);
        anims.clear();
        for (Anim a : now) {
            a.finish();
        }
        trails.clear();
        burst.clear();
    }

    // ---- animations ----------------------------------------------------------------------------------------------

    /** Walks {@code piece} along {@code path}, then calls {@code done}. */
    public void walk(Piece piece, List<Cell> path, boolean fromCastle, Runnable done) {
        Sprite s = sprites.get(piece);
        if (s == null || path.isEmpty() || layout == null) {
            if (s != null && !path.isEmpty()) {
                s.spot = new Spot(Spot.TRACK, path.get(path.size() - 1));
            }
            done.run();
            return;
        }
        Cell last = path.get(path.size() - 1);
        boolean toFinish = last.equals(board.getFinish());
        Spot end = toFinish ? new Spot(Spot.HOME, null) : new Spot(Spot.TRACK, last);
        List<Point2D> points = new ArrayList<>();
        points.add(new Point2D(s.x, s.y));
        for (int i = 0; i < path.size(); i++) {
            Cell c = path.get(i);
            points.add(i == path.size() - 1 && toFinish ? homePoint(piece) : layout.center(c));
        }
        ViewSettings vs = settings.get();
        double seconds = vs.dur(Math.max(0.35, Math.min(0.9, 0.16 + 0.07 * path.size())));
        if (fromCastle) {
            seconds = vs.dur(0.5);
        }
        startTravel(s, points, end, seconds, path.size() <= 14, art.look(piece.getColor()).trail(), done);
    }

    /** Sends {@code piece} back to its castle (after a capture or a surprise). */
    public void returnToCastle(Piece piece, Runnable done) {
        Sprite s = sprites.get(piece);
        if (s == null || layout == null) {
            done.run();
            return;
        }
        Point2D to = castlePoint(piece.getColor(), piece.getNumber() - 1);
        startTravel(s, List.of(new Point2D(s.x, s.y), to), new Spot(Spot.CASTLE, null),
                settings.get().dur(0.7), false, Look.Style.PLAIN, done);
    }

    /** Glides {@code piece} into the finish. */
    public void flyHome(Piece piece, Runnable done) {
        Sprite s = sprites.get(piece);
        if (s == null || layout == null) {
            done.run();
            return;
        }
        if (s.spot != null && s.spot.kind() == Spot.HOME && !s.moving) {
            done.run();
            return;
        }
        startTravel(s, List.of(new Point2D(s.x, s.y), homePoint(piece)), new Spot(Spot.HOME, null),
                settings.get().dur(0.6), false, art.look(piece.getColor()).trail(), done);
    }

    private void startTravel(Sprite s, List<Point2D> points, Spot end, double seconds, boolean hops, Look.Style trail,
                             Runnable done) {
        boolean reduced = settings.get().reducedMotion();
        Spot from = s.spot;
        s.moving = true;
        s.trail.clear();
        double[] lengths = new double[points.size()];
        for (int i = 1; i < points.size(); i++) {
            lengths[i] = lengths[i - 1] + points.get(i).distance(points.get(i - 1));
        }
        double total = Math.max(1e-6, lengths[points.size() - 1]);
        int segments = points.size() - 1;
        double start = now;
        double dur = reduced ? 0.22 : seconds;
        Anim anim = new Anim() {
            int lastSeg = -1;
            boolean ended;
            double dropped;

            @Override
            public boolean tick(double t, double dt) {
                double k = Ease.clamp((t - start) / dur);
                if (reduced) {
                    s.alpha = k < 0.5 ? 1 - 2 * k : 2 * k - 1;
                    Point2D p = k < 0.5 ? points.get(0) : points.get(points.size() - 1);
                    s.x = p.getX();
                    s.y = p.getY();
                } else {
                    double e = Ease.TRAVEL.at(k);
                    double dist = e * total;
                    int seg = 1;
                    while (seg < segments && lengths[seg] < dist) {
                        seg++;
                    }
                    double segLen = lengths[seg] - lengths[seg - 1];
                    double f = segLen <= 0 ? 1 : (dist - lengths[seg - 1]) / segLen;
                    Point2D a = points.get(seg - 1);
                    Point2D b = points.get(seg);
                    s.x = Ease.lerp(a.getX(), b.getX(), f);
                    s.y = Ease.lerp(a.getY(), b.getY(), f);
                    double hop = hops ? Math.sin(Math.PI * f) * layout.cell() * 0.16 : Math.sin(Math.PI * e)
                            * layout.cell() * 0.5;
                    s.lift = hop;
                    if (hops && seg != lastSeg && lastSeg >= 0) {
                        play(SoundBank.Cue.SOFT);
                    }
                    lastSeg = seg;
                    if (trail == Look.Style.PLAIN) {
                        s.trail.add(new double[]{s.x, s.y - s.lift, t});
                        s.trail.removeIf(p -> t - p[2] > 0.22);
                    } else {
                        leave(dist);
                    }
                }
                if (k >= 1) {
                    finish();
                    return true;
                }
                return false;
            }

            /** Particles at even distances along the way, however long a frame took. */
            private void leave(double dist) {
                ViewSettings vs = settings.get();
                double gap = TrailPool.gap(total, layout.cell(), vs.quality());
                while (dist - dropped >= gap) {
                    dropped += gap;
                    int i = 1;
                    while (i < segments && lengths[i] < dropped) {
                        i++;
                    }
                    double part = lengths[i] - lengths[i - 1];
                    Point2D p = points.get(i - 1).interpolate(points.get(i),
                            part <= 0 ? 1 : (dropped - lengths[i - 1]) / part);
                    trails.add(trail, s.piece.getColor(), p.getX(), p.getY(), layout.pieceRadius(), now, vs);
                }
            }

            @Override
            public void finish() {
                if (ended) {
                    return;
                }
                ended = true;
                s.moving = false;
                s.spot = end;
                s.lift = 0;
                s.alpha = 1;
                s.trail.clear();
                Point2D p = restPoint(s);
                s.x = p.getX();
                s.y = p.getY();
                resettle(from);
                s.squash = reduced ? 0 : 1;
                play(SoundBank.Cue.LAND);
                if (end.kind() == Spot.HOME) {
                    repaintBase();
                }
                done.run();
            }
        };
        anims.add(anim);
    }

    /** Pieces left behind on a square spread out again. */
    private void resettle(Spot spot) {
        if (spot == null) {
            return;
        }
        for (Sprite o : sprites.values()) {
            if (!o.moving && (spot.equals(o.spot) || o.spot != null && o.spot.kind() == Spot.TRACK)) {
                Point2D p = restPoint(o);
                o.x = p.getX();
                o.y = p.getY();
            }
        }
    }

    /**
     * The Hawk Dive: the hawk dives onto {@code at}, takes {@code captured} in its claws, carries it home and drops it
     * into its socket ({@link CapturePath}). About 2.8 seconds; a fade with reduced motion.
     *
     * @param by the piece that captures: what bursts at the hit is its player's
     */
    public void hawkDive(Piece captured, Piece by, Cell at, Runnable done) {
        hawkDive(captured, by, at, 0, true, done);
    }

    /** Starts what the player of {@code by} bought for a capture, if anything. */
    private void burstOf(Piece by, Point2D target) {
        burst.start(art.look(by.getColor()).capture(), art.palette().player(by.getColor()), target, now);
    }

    private boolean isLow() {
        return settings.get().quality() == ArtKit.Quality.LOW;
    }

    /** How far the race is (0 to 1), for the colour of the sky in the Hawk Cam. */
    public void setDay(double way) {
        day = Daylight.at(way);
    }

    /** Whether the Hawk Cam covers the board now. */
    public boolean isCovered() {
        return covered;
    }

    /** Where the Hawk Cam is shown: over everything else on the screen. */
    void setCinema(Consumer<javafx.scene.Node> cinema) {
        this.cinema = cinema;
    }

    /**
     * The capture for a great moment: first the flight behind the hawk ({@link HawkCamPath}), then the hawk carries the
     * piece home as always. Without 3D graphics or with reduced motion it is the ordinary Hawk Dive.
     *
     * @param title a word or two over the flight
     * @param line who takes from whom
     */
    public void hawkCam(Piece captured, Piece by, Cell at, String title, String line, Runnable done) {
        if (settings.get().reducedMotion() || !islands3d() || layout == null || sprites.get(captured) == null) {
            hawkDive(captured, by, at, done);
            return;
        }
        Point2D target = layout.center(at);
        HawkCamPath way = new HawkCamPath(layout.sanctuaryCenter(by.getColor()), target, layout.cell());
        List<HawkCam.Standing> standing = new ArrayList<>();
        for (Sprite s : sprites.values()) {
            boolean prey = s.piece == captured;
            Point2D p = new Point2D(s.x, s.y);
            if (prey) {
                p = target;
            } else if (s.piece == by) {
                p = target.add(new Point2D(target.getX(), target.getY()).subtract(layout.finishCenter()).normalize()
                        .multiply(0.95 * layout.cell()));
            } else if (s.spot != null && s.spot.kind() == Spot.CASTLE) {
                p = stage3d.flatSocket(s.piece.getColor(), s.piece.getNumber() - 1, layout);
            }
            standing.add(new HawkCam.Standing(p, new ArtKit.PieceLook(s.piece.getColor(), 0, 0, radiusOf(s), 0, 0, 0,
                    0, false, 0), prey));
        }
        Map<javafx.scene.Node, Point2D> islands = new LinkedHashMap<>();
        stage3d.lend().forEach((c, n) -> islands.put(n, layout.sanctuaryCenter(c)));
        HawkCam cam = new HawkCam(art, settings.get(), way, base, layout, islands, standing, world != null, day, title, line,
                getWidth(), getHeight());
        covered = true;
        cinema.accept(cam); // it is opaque, and the board under it stays as it is
        cry();
        play(SoundBank.Cue.WIND);
        anims.add(new Anim() {
            private double time;
            /** The first pictures load the models onto the graphics card, behind the mist. */
            private int settling = 3;
            private boolean dived;
            private boolean heard;
            private boolean struck;
            private boolean ended;

            @Override
            public boolean tick(double t, double dt) {
                if (settling > 0) {
                    settling--;
                    cam.show(0);
                    return false;
                }
                double speed = settings.get().speed(); // read every time: it can be changed during the flight
                time += Math.min(dt, 0.05) * speed;
                double k = HawkCamPath.wayAt(time);
                if (!dived && k >= HawkCamPath.STOOP) {
                    dived = true;
                    play(SoundBank.Cue.WIND);
                }
                if (!heard && time + SoundBank.LATENCY * speed >= HawkCamPath.secondsAt(HawkCamPath.GRAB)) {
                    heard = true;
                    play(SoundBank.Cue.IMPACT);
                }
                if (!struck && k >= HawkCamPath.GRAB) {
                    struck = true;
                    k = HawkCamPath.GRAB;
                    burstOf(by, target);
                    hitStop.hold(HitStop.CAPTURE);
                }
                if (k >= HawkCamPath.CLOSED) {
                    uncover();
                }
                cam.show(k);
                if (covered) {
                    cam.show(burst, now, isLow());
                }
                if (k >= 1) {
                    finish();
                    return true;
                }
                return false;
            }

            /** Behind the mist, the board gets its islands back and waits at the moment of the grab. */
            private void uncover() {
                if (covered) {
                    covered = false;
                    islandsBack();
                    tickIslands(now);
                }
            }

            @Override
            public void finish() {
                if (ended) {
                    return;
                }
                ended = true;
                uncover();
                cinema.accept(null);
                hawkDive(captured, by, at, CapturePath.GRAB, !struck, done); // a burst goes on over the board
            }
        });
    }

    /** The Hawk Dive from {@code from} (0 to 1) of its way on. {@code bursts}: the burst has not been seen yet. */
    private void hawkDive(Piece captured, Piece by, Cell at, double from, boolean bursts, Runnable done) {
        Sprite s = sprites.get(captured);
        if (s == null || layout == null) {
            done.run();
            return;
        }
        if (settings.get().reducedMotion()) {
            returnToCastle(captured, done);
            return;
        }
        Point2D target = layout.center(at);
        double cell = layout.cell();
        double dur = settings.get().dur(CapturePath.SECONDS);
        double start = now - from * dur;
        markAt = target;
        markSeconds = dur * CapturePath.GRAB;
        markUntil = start + markSeconds;
        if (world != null) {
            world.focus(target);
        }
        // the captured piece stays on its square until the claws close on it
        s.moving = true;
        s.x = target.getX();
        s.y = target.getY();
        if (!hawkActor.isPlaced()) {
            hawkActor.placeAt(perchPoint());
        }
        CapturePath path = new CapturePath(hawkActor.state(cell), target, perchPoint(), layout.finishCenter(), cell);
        hawkActor.hide();
        if (from == 0) {
            cry();
            play(SoundBank.Cue.WIND);
        } else {
            hawkShown = 1; // it was in full sight a moment ago
        }
        anims.add(new Anim() {
            boolean ended;
            boolean heard = from > 0;
            boolean struck;
            boolean touched;
            int strokes = CapturePath.strokes(from);

            @Override
            public boolean tick(double t, double dt) {
                double k = Ease.clamp((t - start) / dur);
                if (!heard && t + SoundBank.LATENCY >= start + CapturePath.GRAB * dur) {
                    heard = true;
                    play(SoundBank.Cue.IMPACT);
                }
                if (!struck && k >= CapturePath.GRAB) {
                    // this one frame, with the claws on the piece, stands still for a moment
                    struck = true;
                    k = CapturePath.GRAB;
                    strikeAt = target;
                    strikeTime = t;
                    s.squash = 1;
                    spawnFeathers(target);
                    if (bursts) {
                        burstOf(by, target);
                    }
                    hitStop.hold(HitStop.CAPTURE);
                }
                if (!touched && k >= CapturePath.TOUCH) {
                    touched = true;
                    s.squash = 1;
                    play(SoundBank.Cue.LAND);
                }
                if (CapturePath.strokes(k) > strokes) {
                    strokes = CapturePath.strokes(k);
                    play(SoundBank.Cue.WING);
                }
                emphasisAt = target;
                emphasis = Math.sin(Math.PI * Ease.clamp(k / (2 * CapturePath.GRAB)));
                show(k);
                if (k >= 1) {
                    finish();
                    return true;
                }
                return false;
            }

            private void show(double k) {
                CapturePath.Moment m = path.at(k, castlePoint(captured.getColor(), captured.getNumber() - 1));
                diving = m.hawk();
                s.x = m.pieceX();
                s.y = m.pieceY();
                s.lift = m.pieceLift();
            }

            @Override
            public void finish() {
                if (ended) {
                    return;
                }
                ended = true;
                show(1);
                HawkState h = diving;
                diving = null;
                if (world != null) {
                    world.focus(null);
                }
                emphasis = 0;
                markAt = null;
                s.moving = false;
                s.spot = new Spot(Spot.CASTLE, null);
                s.lift = 0;
                resettle(new Spot(Spot.TRACK, at));
                hawkActor.resumeAt(new Point2D(h.x(), h.y()), h.heading(),
                        Ease.clamp((h.height() / cell - HawkState.STAND) / HawkState.CRUISE),
                        List.of(new HawkActor.Waypoint(perchPoint(), 0, true)));
                done.run();
            }
        });
    }

    /** A ring and a few sparks where the hawk struck. The board itself never shakes. */
    private void paintStrike(GraphicsContext g, double cell) {
        double k = strikeAt == null ? 1 : (now - strikeTime) / 0.38;
        if (k >= 1) {
            strikeAt = null;
            return;
        }
        double out = 1 - Math.pow(1 - k, 3);
        double fade = 1 - k;
        ring(g, strikeAt, cell * (0.45 + 1.15 * out), Color.web("#FFF3D2", 0.9 * fade), cell * 0.09 * fade + 0.5);
        g.setStroke(Color.web("#E9C46F", fade));
        g.setLineWidth(Math.max(1, cell * 0.05 * fade));
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * (i + 0.5) / 8;
            double from = cell * (0.55 + 0.95 * out);
            double to = from + cell * 0.34 * fade;
            g.strokeLine(strikeAt.getX() + Math.cos(a) * from, strikeAt.getY() + Math.sin(a) * from,
                    strikeAt.getX() + Math.cos(a) * to, strikeAt.getY() + Math.sin(a) * to);
        }
    }

    /** The burst lies over everything, the hawk too; in 3D it faces the eye, wherever the camera is. */
    private void showBurst(double cell) {
        Point2D p = burst.at();
        if (world == null) {
            burst.paint(burstAir, p, cell, now, isLow());
            return;
        }
        double up = 0.3 * cell;
        Point2D middle = burst.isOn(now) ? world.toScreen(p.getX(), p.getY(), up) : null;
        Point2D right = world.toScreen(p.getX() + cell, p.getY(), up);
        Point2D front = world.toScreen(p.getX(), p.getY() + cell, up);
        burst.paint(burstAir, middle, middle == null || right == null || front == null ? 0
                : Math.max(middle.distance(right), middle.distance(front)), now, isLow());
    }

    private void spawnFeathers(Point2D at) {
        for (int i = 0; i < 5; i++) {
            double a = featherRandom.nextDouble() * Math.PI * 2;
            double speed = layout.cell() * (0.5 + featherRandom.nextDouble() * 0.6);
            // x, y, vx, vy, angle, spin, born, scale
            feathers.add(new double[]{at.getX(), at.getY(), Math.cos(a) * speed, Math.sin(a) * speed - layout.cell()
                    * 0.3, a, (featherRandom.nextDouble() - 0.5) * 2.4, now, layout.cell() / 60.0
                    * (0.8 + featherRandom.nextDouble() * 0.4)});
        }
    }

    /** A quiet pulse on a square, for a surprise or a question square. */
    public void pulse(Cell cell, Color color, Runnable done) {
        if (layout == null) {
            done.run();
            return;
        }
        Point2D c = layout.center(cell);
        double start = now;
        double dur = settings.get().dur(0.6);
        anims.add(new Anim() {
            boolean ended;

            @Override
            public boolean tick(double t, double dt) {
                double k = Ease.clamp((t - start) / dur);
                pulseAt = c;
                pulseColor = color;
                pulseK = k;
                if (k >= 1) {
                    finish();
                    return true;
                }
                return false;
            }

            @Override
            public void finish() {
                if (!ended) {
                    ended = true;
                    pulseAt = null;
                    done.run();
                }
            }
        });
    }

    /** A ruby ring on the square the hawk is about to dive on. */
    private Point2D markAt;
    private double markUntil;
    private double markSeconds = 1;
    private Point2D pulseAt;
    private Color pulseColor;
    private double pulseK;

    /** The winner's sanctuary takes the light. */
    public void celebrate(PlayerColor color) {
        this.celebrating = color;
        if (color != null && layout != null) {
            flyToPerch(); // to the winner's island
        }
    }

    /** Centre of a cell in this pane's coordinates (for cards placed near a square). */
    public Point2D cellCenter(Cell cell) {
        return layout == null ? Point2D.ZERO : onScreen(layout.center(cell));
    }

    public Point2D sanctuaryCenter(PlayerColor color) {
        return layout == null ? Point2D.ZERO : onScreen(layout.sanctuaryCenter(color));
    }

    private Point2D onScreen(Point2D p) {
        Point2D q = world == null ? p : world.toScreen(p.getX(), p.getY(), 0);
        return q == null ? new Point2D(getWidth() / 2, getHeight() / 2) : q;
    }

    // ---- frame ---------------------------------------------------------------------------------------------------

    @Override
    public void tick(double clock, double frame) {
        double dt = hitStop.pass(frame);
        now += dt;
        double t = now;
        for (Anim a : new ArrayList<>(anims)) {
            if (a.tick(t, dt)) {
                anims.remove(a);
            }
        }
        if (settings.get().reducedMotion()) {
            trails.clear();
            burst.clear();
        }
        trails.expire(now);
        if (anims.isEmpty()) {
            changeView();
        }
        if (world != null) {
            world.tick(clock, frame, settings.get().reducedMotion());
        }
        double lift = settings.get().reducedMotion() ? 0.0001 : 0.18;
        for (Sprite s : sprites.values()) {
            boolean choosable = isChoosable(s.piece);
            boolean anyChoice = !offers.isEmpty() || !pickable.isEmpty();
            s.hover = Ease.approach(s.hover, s.piece == hovered && choosable ? 1 : 0, dt, 0.12);
            s.selected = Ease.approach(s.selected, s.piece == selected || s.piece == keyboardFocus ? 1 : 0, dt, lift);
            double dimTarget = selected != null && s.piece != selected ? 0.55 : anyChoice && !choosable ? 0.3 : 0;
            s.dim = Ease.approach(s.dim, dimTarget, dt, 0.2);
            s.squash = s.squash < 0.01 ? 0 : Ease.approach(s.squash, 0, dt, 0.2);
        }
        for (PlayerColor c : PlayerColor.values()) {
            double target = c == celebrating ? 1.4 : c == current ? 1 : 0;
            glow.put(c, Ease.approach(glow.getOrDefault(c, 0.0), target, dt, 0.35));
        }
        visionAmount = Ease.approach(visionAmount, vision != null ? 1 : 0, dt, 0.3);
        if (covered) {
            return; // nothing of the board is seen, and its islands are in the other scene
        }
        tickIslands(t);
        tickHawk(dt);
        feathers.removeIf(f -> t - f[6] > 2.2);
        for (double[] f : feathers) {
            f[0] += f[2] * dt;
            f[1] += f[3] * dt;
            f[2] *= Math.pow(0.35, dt);
            f[3] = f[3] * Math.pow(0.35, dt) + 18 * dt;
            f[4] += f[5] * dt;
        }
        if (world != null && layout != null && anims.isEmpty() && trails.isEmpty() && !burst.isOn(now)
                && frames++ % 2 == 1) {
            // nothing travels: the painted ground can wait for the next frame, the figures move on
            for (Sprite s : sprites.values()) {
                show(s, layout.cell());
            }
            return;
        }
        paintLive();
    }

    private int frames;

    private void paintLive() {
        GraphicsContext g = live.getGraphicsContext2D();
        g.clearRect(0, 0, live.getWidth(), live.getHeight());
        if (layout == null) {
            return;
        }
        ArtKit.Palette pal = art.palette();
        double cell = layout.cell();

        // the current player's sanctuary: a fine gold ring of light, no glow halo
        for (Player p : players) {
            double gl = glow.getOrDefault(p.getColor(), 0.0);
            if (gl > 0.01 && islands3d() && world == null) {
                // the light follows the 3D island's own rim, just outside its gold band
                List<Point2D> rim = stage3d.rim(p.getColor(), layout.cell() * 6 * 0.445, 48);
                g.setStroke(pal.gold().deriveColor(0, 1, 1, Math.min(1, 0.9 * gl)));
                g.setLineWidth(Math.max(1.5, cell * 0.05));
                g.beginPath();
                for (int i = 0; i <= rim.size(); i++) {
                    Point2D q = rim.get(i % rim.size());
                    if (i == 0) {
                        g.moveTo(q.getX(), q.getY());
                    } else {
                        g.lineTo(q.getX(), q.getY());
                    }
                }
                g.stroke();
                continue;
            }
            if (gl > 0.01) {
                Point2D c = layout.sanctuaryCenter(p.getColor());
                double r = layout.sanctuaryRadius() + cell * 0.18;
                g.setStroke(pal.gold().deriveColor(0, 1, 1, Math.min(1, 0.85 * gl)));
                g.setLineWidth(Math.max(1.5, cell * 0.05));
                g.strokeOval(c.getX() - r, c.getY() - r, 2 * r, 2 * r);
                g.setStroke(pal.gold().deriveColor(0, 1, 1, 0.25 * Math.min(1, gl)));
                g.setLineWidth(Math.max(1, cell * 0.02));
                double r2 = r + cell * 0.14;
                g.strokeOval(c.getX() - r2, c.getY() - r2, 2 * r2, 2 * r2);
            }
        }

        // emphasis during the Hawk Dive: the board darkens gently away from the square
        if (emphasis > 0.01 && emphasisAt != null) {
            g.setFill(new javafx.scene.paint.RadialGradient(0, 0, emphasisAt.getX(), emphasisAt.getY(),
                    cell * 6, false, javafx.scene.paint.CycleMethod.NO_CYCLE,
                    new javafx.scene.paint.Stop(0, Color.TRANSPARENT),
                    new javafx.scene.paint.Stop(0.35, Color.TRANSPARENT),
                    new javafx.scene.paint.Stop(1, Color.web("#061124", 0.12 * emphasis))));
            g.fillRect(layout.x(), layout.y(), layout.size(), layout.size());
        }

        HawkState hawk = diving != null ? diving
                : hawkActor.isPlaced() && !hawkActor.isHidden() ? hawkActor.state(cell) : null;
        if (hawk != null && hawk3d != null) {
            g.setGlobalAlpha(hawkShown);
            paintHawkShadow(g, hawk, cell);
            g.setGlobalAlpha(1);
        }

        paintVision(g, pal, cell);
        paintChoices(g, pal, cell);
        paintPreview(g, pal, cell);

        if (markAt != null && now < markUntil) {
            double k = 1 - (markUntil - now) / markSeconds;
            double r = cell * (0.62 - 0.18 * Ease.LIFT.at(Ease.clamp(k * 1.6)));
            ring(g, markAt, r, Color.web("#A43249", 0.9), Math.max(1.5, cell * 0.06));
        }
        if (pulseAt != null) {
            double r = cell * (0.4 + 0.5 * pulseK);
            g.setStroke(pulseColor.deriveColor(0, 1, 1, 1 - pulseK));
            g.setLineWidth(Math.max(1.5, cell * 0.06));
            g.strokeOval(pulseAt.getX() - r, pulseAt.getY() - r, 2 * r, 2 * r);
        }

        // trails, then pieces from back to front; moving pieces on top. In 3D this is the ground, under the figures
        trails.paint(now, (style, owner, x, y, size, age, seed) ->
                TrailPainter.paint(g, style, pal.player(owner), x, y, size, age, seed));
        for (Sprite s : sprites.values()) {
            if (world != null) {
                paintGround(g, s, pal, cell);
                continue;
            }
            for (double[] p : s.trail) {
                double age = (now - p[2]) / 0.22;
                double r = radiusOf(s) * 0.42 * (1 - age);
                if (r > 0.5) {
                    g.setFill(pal.player(s.piece.getColor()).deriveColor(0, 0.7, 1.1, 0.22 * (1 - age)));
                    g.fillOval(p[0] - r, p[1] - r, 2 * r, 2 * r);
                }
            }
        }
        List<Sprite> order = new ArrayList<>(sprites.values());
        order.sort(Comparator.comparing((Sprite s) -> s.moving).thenComparingDouble(s -> s.y));
        double selectLift = settings.get().reducedMotion() ? 0 : 6 * cell / 55.0;
        for (Sprite s : order) {
            if (world != null) {
                show(s, cell);
                continue;
            }
            if (s.alpha <= 0.01) {
                continue;
            }
            g.save();
            g.setGlobalAlpha(s.alpha);
            if (s.squash > 0) {
                // pressed down onto its square, wider and lower, then up again
                double foot = s.y + radiusOf(s) * 0.7;
                g.translate(s.x, foot);
                g.scale(1 + 0.2 * s.squash, 1 - 0.26 * s.squash);
                g.translate(-s.x, -foot);
            }
            boolean movable = isChoosable(s.piece) && s.piece != selected;
            double ride = !s.moving && s.spot != null && s.spot.kind() == Spot.CASTLE ? bob(s.piece.getColor()) : 0;
            art.paintPiece(g, new ArtKit.PieceLook(s.piece.getColor(), s.x, s.y + ride, radiusOf(s),
                    s.lift + selectLift * s.selected + 2 * s.hover, s.hover, s.selected, s.dim, movable, now));
            g.restore();
            if (pickable.contains(s.piece)) {
                double r = radiusOf(s) * 1.45;
                g.setStroke(Color.web("#A43249", 0.8));
                g.setLineWidth(Math.max(1.2, cell * 0.035));
                g.setLineDashes(cell * 0.12, cell * 0.08);
                g.strokeOval(s.x - r, s.y - r, 2 * r, 2 * r);
                g.setLineDashes((double[]) null);
            }
        }

        paintOdds(g, pal, cell);
        paintStrike(g, cell);
        showBurst(cell);

        for (double[] f : feathers) {
            double age = (now - f[6]) / 2.2;
            art.paintFeather(g, f[0], f[1], f[4], f[7], Math.max(0, 1 - age) * 0.95);
        }
        if (world != null) {
            world.hawk(hawk, cell, hawkShown);
        } else if (hawk3d != null) {
            hawk3d.show(hawk, cell, hawkShown);
        } else if (hawk != null) {
            art.paintHawkPose(g, hawk.painted(cell).faded(hawkShown));
        }
    }

    /** The foot of a 3D figure against the radius of a flat piece. */
    private static final double FIGURE = 1.0;

    /** The slow pulse of the light around a piece that can be chosen, 0 to 1. */
    private double beat() {
        return settings.get().reducedMotion() ? 0.5 : 0.5 + 0.5 * Math.sin(now * 3.4);
    }

    private void show(Sprite s, double cell) {
        double up = s.lift + cell * (0.42 * s.selected + 0.1 * s.hover);
        double light = 0;
        if (!s.moving && s.spot != null && s.spot.kind() == Spot.CASTLE) {
            light = isChoosable(s.piece) ? 0.05 + 0.95 * beat() : 0;
            up += BoardWorld.floating(s.piece.getColor(), now, settings.get().reducedMotion());
        }
        world.piece(new BoardWorld.Solid(s.piece, s.x, s.y, up, radiusOf(s) * FIGURE, s.squash, s.alpha > 0.5,
                light));
    }

    /** What lies on the ground under a 3D figure: its shadow, and the light around a piece that can be chosen. */
    private void paintGround(GraphicsContext g, Sprite s, ArtKit.Palette pal, double cell) {
        double r = radiusOf(s) * FIGURE;
        double away = (s.lift + 0.42 * cell * s.selected) * 0.55;
        double soft = r * 1.55;
        double x = s.x + r * 0.42 + away;
        double y = s.y - r * 0.42 - away;
        g.setFill(new javafx.scene.paint.RadialGradient(0, 0, 0.5, 0.5, 0.5, true,
                javafx.scene.paint.CycleMethod.NO_CYCLE,
                new javafx.scene.paint.Stop(0.35, Color.web("#0B1526", 0.5 * s.alpha)),
                new javafx.scene.paint.Stop(1, Color.web("#0B1526", 0))));
        g.fillOval(x - soft, y - soft, 2 * soft, 2 * soft);
        if (isChoosable(s.piece) && !s.moving) {
            double beat = beat();
            boolean target = pickable.contains(s.piece);
            Color c = target ? Color.web("#D1344B") : pal.gold();
            double ring = r * (1.32 + 0.1 * beat);
            g.setStroke(c.deriveColor(0, 1, 1, 0.3));
            g.setLineWidth(cell * 0.2);
            g.strokeOval(s.x - ring, s.y - ring, 2 * ring, 2 * ring);
            g.setStroke(c.deriveColor(0, 1.1, 1.05, 0.75 + 0.25 * beat));
            g.setLineWidth(cell * (0.07 + 0.03 * Math.max(s.hover, s.selected)));
            g.strokeOval(s.x - ring, s.y - ring, 2 * ring, 2 * ring);
        }
    }

    /** On the ground under the hawk: its spread wings while it flies, a soft spot under its feet when it sits. */
    private void paintHawkShadow(GraphicsContext g, HawkState h, double cell) {
        double up = Ease.clamp((h.height() / cell - HawkState.STAND) / HawkState.CRUISE);
        double x = h.x() + cell * 0.5 * up;
        double y = h.y() + cell * 0.35 * up;
        double wings = 1 - h.fold();
        if (wings > 0.02) {
            art.paintHawk(g, x, y, h.scale() * HawkState.SPAN / 300 * (0.55 + 0.45 * wings), h.heading(), 0.25,
                    wings * (0.9 - 0.4 * up), true);
        }
        double r = cell * 0.55;
        g.setFill(new javafx.scene.paint.RadialGradient(0, 0, 0.5, 0.5, 0.5, true,
                javafx.scene.paint.CycleMethod.NO_CYCLE,
                new javafx.scene.paint.Stop(0, Color.web("#0B1526", 0.42 * h.fold())),
                new javafx.scene.paint.Stop(1, Color.web("#0B1526", 0))));
        g.fillOval(x - r, y - r * 0.5, 2 * r, r);
    }

    /** How far an island (and the pieces on it) floats up or down now. */
    private double bob(PlayerColor color) {
        if (layout == null || settings.get().reducedMotion() || !art.floatingIslands() || islands3d()) {
            return 0;
        }
        return Math.sin(now * 0.9 + color.ordinal() * 1.7) * layout.cell() * 0.05;
    }

    private void rebuildIslands(java.util.Set<PlayerColor> seated, Map<PlayerColor, Integer> home) {
        if (!art.floatingIslands() || layout == null) {
            dropIslands3d();
            islandLayer.getChildren().clear();
            islandViews.clear();
            mistViews.clear();
            islandKey = "";
            return;
        }
        double size = layout.cell() * 6;
        String key = size + "" + layout.x() + layout.y() + seated + home + settings.get() + art.theme();
        if (key.equals(islandKey)) {
            takeIslands();
            return;
        }
        islandKey = key;
        islandLayer.getChildren().clear();
        islandViews.clear();
        mistViews.clear();
        List<javafx.scene.image.Image> mists = art.mist(size);
        boolean use3d = buildIslands3d(seated, home);
        for (PlayerColor c : PlayerColor.values()) {
            Point2D corner = layout.corner(layout.sanctuaryCorner(c));
            Pane holder = new Pane();
            holder.relocate(corner.getX(), corner.getY());
            holder.setPrefSize(size, size);
            holder.setClip(new javafx.scene.shape.Rectangle(0, 0, size, size));
            for (int i = 0; i < mists.size(); i++) {
                javafx.scene.image.ImageView m1 = new javafx.scene.image.ImageView(mists.get(i));
                javafx.scene.image.ImageView m2 = new javafx.scene.image.ImageView(mists.get(i));
                m1.setFitWidth(2 * size);
                m1.setFitHeight(size);
                m2.setFitWidth(2 * size);
                m2.setFitHeight(size);
                holder.getChildren().addAll(m1, m2);
                mistViews.add(new javafx.scene.image.ImageView[]{m1, m2});
            }
            javafx.scene.image.Image img = use3d ? null
                    : art.island(c, size, home.getOrDefault(c, 0), seated.contains(c));
            if (img != null) {
                javafx.scene.image.ImageView v = new javafx.scene.image.ImageView(img);
                v.setFitWidth(size);
                v.setFitHeight(size);
                holder.getChildren().add(v);
                islandViews.put(c, v);
            }
            islandLayer.getChildren().add(holder);
        }
    }

    /**
     * The art keeps one model of every island, and a model stands in one scene only: the board of the menu and the
     * board of a game take the same ones from each other. Whoever is shown now takes them back.
     */
    void takeIslands() {
        if (!covered && islands3d() && layout != null) {
            islandsBack();
        }
    }

    /** How many of its 3D islands stand on this board now, for checks. */
    public long islandsShown() {
        return islands3d() ? stage3d.lend().values().stream()
                .filter(n -> n.getScene() != null && n.getScene() == getScene()).count() : 0;
    }

    /** Builds the 3D islands; false (and nothing shown in 3D) when the art has none. */
    private boolean buildIslands3d(java.util.Set<PlayerColor> seated, Map<PlayerColor, Integer> home) {
        if (hawk3d == null) {
            return false; // no 3D graphics on this computer: the painted islands
        }
        if (stage3d == null) {
            stage3d = new IslandStage3D(Math.max(1, getWidth()), Math.max(1, getHeight()));
        }
        if (!stage3d.build(art, layout, seated, home)) {
            dropIslands3d();
            return false;
        }
        if (world != null) {
            world.islands(stage3d.lend(), layout);
            return true;
        }
        if (!getChildren().contains(stage3d.node())) {
            getChildren().add(getChildren().indexOf(base), stage3d.node());
        }
        stage3d.resize(getWidth(), getHeight());
        return true;
    }

    private void dropIslands3d() {
        if (stage3d != null) {
            getChildren().remove(stage3d.node());
            stage3d = null;
        }
    }

    private boolean islands3d() {
        return stage3d != null && !stage3d.isEmpty();
    }

    /** Where a castle piece stands: on its island's socket (projected from 3D), or in its sanctuary socket. */
    private Point2D castlePoint(PlayerColor color, int slot) {
        if (islands3d() && world != null) {
            return stage3d.flatSocket(color, slot, layout);
        }
        if (islands3d()) {
            Point2D p = stage3d.socket(color, slot);
            if (p != null) {
                return p;
            }
        }
        return layout.slot(color, slot);
    }

    private void tickIslands(double t) {
        if (islands3d() && layout != null) {
            double lx = cursor == null || getWidth() <= 0 ? 0 : (cursor.getX() / getWidth() - 0.5) * 2;
            double ly = cursor == null || getHeight() <= 0 ? 0 : (cursor.getY() / getHeight() - 0.5) * 2;
            boolean still = settings.get().reducedMotion();
            stage3d.tick(t, layout, still ? 0 : lx, still ? 0 : ly, still, world != null);
            // castle pieces ride their island: they stand where its sockets are this frame
            for (Sprite sp : sprites.values()) {
                if (!sp.moving && sp.spot != null && sp.spot.kind() == Spot.CASTLE) {
                    Point2D q = castlePoint(sp.piece.getColor(), sp.piece.getNumber() - 1);
                    sp.x = q.getX();
                    sp.y = q.getY();
                }
            }
        }
        if (islandViews.isEmpty() || layout == null) {
            return;
        }
        for (Map.Entry<PlayerColor, javafx.scene.image.ImageView> e : islandViews.entrySet()) {
            e.getValue().setTranslateY(bob(e.getKey()));
        }
        double size = layout.cell() * 6;
        boolean still = settings.get().reducedMotion();
        int perHolder = Math.max(1, mistViews.size() / 4);
        for (int i = 0; i < mistViews.size(); i++) {
            int layer = i % perHolder;
            double speed = layout.cell() * (0.25 + 0.2 * layer);
            double off = still ? 0 : (t * speed + i * 37) % (2 * size);
            mistViews.get(i)[0].setTranslateX(-off);
            mistViews.get(i)[1].setTranslateX(2 * size - off);
            mistViews.get(i)[0].setTranslateY(size * (0.15 * layer));
            mistViews.get(i)[1].setTranslateY(size * (0.15 * layer));
        }
    }

    /** The hawk sits where it belongs and watches the game. */
    private void tickHawk(double dt) {
        if (layout == null) {
            return;
        }
        Point2D look = hawkLooksAt();
        Point2D me = hawkActor.position();
        if (celebrating != null) {
            hawkActor.faceLeft(perchPoint().getX() > layout.finishCenter().getX()); // toward the board
        } else if (look != null && Math.abs(look.getX() - me.getX()) > layout.cell()) {
            hawkActor.faceLeft(look.getX() < me.getX());
        }
        if (hawkPlacedFor == null || hawkPlacedFor.cell() != layout.cell() || hawkPlacedFor.x() != layout.x()) {
            hawkPlacedFor = layout;
            if (!hawkActor.isHidden()) {
                hawkActor.placeAt(perchPoint());
            }
        }
        double c = layout.cell();
        hawkActor.follow(perchPoint(), dt);
        hawkActor.tick(dt, c, look, settings.get().reducedMotion());
        hawkShown = Ease.approach(hawkShown, 1, dt, 0.12);
    }

    /** The route and landing square of the hovered or selected piece. */
    private void paintPreview(GraphicsContext g, ArtKit.Palette pal, double cell) {
        Piece focus = selected != null ? selected : hovered != null && offers.containsKey(hovered) ? hovered
                : keyboardFocus;
        if (focus == null || !offers.containsKey(focus)) {
            // landing squares of every movable piece, quietly
            for (Preview pv : offers.values()) {
                if (pv.target() != null) {
                    ring(g, layout.center(pv.target()), cell * 0.33, pal.gold().deriveColor(0, 1, 1, 0.45),
                            Math.max(1, cell * 0.03));
                }
            }
            return;
        }
        Preview pv = offers.get(focus);
        Color c = lineColor(focus.getColor(), pal);
        g.setLineCap(StrokeLineCap.ROUND);
        int n = pv.path().size();
        for (int i = 0; i < n - 1; i++) {
            Point2D p = layout.center(pv.path().get(i));
            double r = cell * 0.075;
            double a = 0.35 + 0.5 * (i + 1) / n;
            g.setFill(c.deriveColor(0, 0.8, 1, a));
            g.fillOval(p.getX() - r, p.getY() - r, 2 * r, 2 * r);
        }
        if (pv.target() != null) {
            Point2D t = layout.center(pv.target());
            ring(g, t, cell * 0.4, pal.gold(), Math.max(1.5, cell * 0.055));
            ring(g, t, cell * 0.3, c.deriveColor(0, 1, 1, 0.8), Math.max(1, cell * 0.03));
            if (focus == selected) {
                label(g, t.getX(), t.getY() - cell * 0.72, "move here", pal, cell, 1);
            }
        }
    }

    private void paintVision(GraphicsContext g, ArtKit.Palette pal, double cell) {
        if (visionAmount < 0.01 || vision == null && visionAmount < 0.02) {
            return;
        }
        VisionView v = vision;
        if (v == null) {
            return;
        }
        double a = visionAmount;
        g.setLineCap(StrokeLineCap.ROUND);
        double dash = (now * cell * 0.6) % (cell * 0.36);
        Map<Piece, List<VisionView.Reach>> byPiece = new LinkedHashMap<>();
        for (VisionView.Reach r : v.reach()) {
            byPiece.computeIfAbsent(r.piece(), k -> new ArrayList<>()).add(r);
        }
        Piece focus = hovered != null && byPiece.containsKey(hovered) ? hovered
                : keyboardFocus != null && byPiece.containsKey(keyboardFocus) ? keyboardFocus
                : selected != null && byPiece.containsKey(selected) ? selected : null;
        for (Map.Entry<Piece, List<VisionView.Reach>> e : byPiece.entrySet()) {
            Sprite s = sprites.get(e.getKey());
            if (s == null) {
                continue;
            }
            boolean on = e.getKey() == focus;
            Color c = lineColor(e.getKey().getColor(), pal);
            for (VisionView.Reach r : e.getValue()) {
                Point2D to = layout.center(r.cell());
                if (on) {
                    // the hovered piece: its flight lines, drawn slowly, with the chance at each landing square
                    Color tone = tone(r.tone(), c);
                    g.setStroke(tone.deriveColor(0, 1, 1, 0.9 * a));
                    g.setLineWidth(Math.max(1, cell * (r.captures() ? 0.05 : 0.03)));
                    g.setLineDashes(cell * 0.18, cell * 0.18);
                    g.setLineDashOffset(-dash);
                    // the line bows away from the board's centre, so it doesn't run through the squares between
                    Point2D bow = bow(new Point2D(s.x, s.y), to, cell * 0.9);
                    double mx = bow.getX();
                    double my = bow.getY();
                    g.beginPath();
                    g.moveTo(s.x, s.y);
                    g.quadraticCurveTo(mx, my, to.getX(), to.getY());
                    g.stroke();
                    g.setLineDashes((double[]) null);
                    ring(g, to, cell * 0.24, tone.deriveColor(0, 1, 1, 0.95 * a), Math.max(1.6, cell * 0.07));
                    if (visionNumbers) {
                        odds.add(new Odds(to, cell * 0.36, r.label()));
                    }
                } else if (focus == null) {
                    // everything else stays quiet: a small dot where each piece can land
                    double rr = cell * (r.tone() == VisionView.Tone.PLAIN ? 0.07 : 0.12);
                    g.setFill(tone(r.tone(), c).deriveColor(0, 1, 1, 0.85 * a));
                    g.fillOval(to.getX() - rr, to.getY() - rr, 2 * rr, 2 * rr);
                }
            }
        }
        for (Map.Entry<Piece, String> e : v.targets().entrySet()) {
            Sprite s = sprites.get(e.getKey());
            if (s != null) {
                // gold, with four marks like a sight, so it is not told by its colour alone
                double r = radiusOf(s) * 1.45;
                ring(g, new Point2D(s.x, s.y), r, GOLD_TONE.deriveColor(0, 1, 1, a), Math.max(2, cell * 0.08));
                for (int i = 0; i < 4; i++) {
                    double t = Math.PI / 4 + i * Math.PI / 2;
                    g.strokeLine(s.x + Math.cos(t) * r, s.y + Math.sin(t) * r, s.x + Math.cos(t) * r * 1.3,
                            s.y + Math.sin(t) * r * 1.3);
                }
                if (visionNumbers) {
                    odds.add(new Odds(new Point2D(s.x, s.y), radiusOf(s) * 1.6, e.getValue()));
                }
            }
        }
        // the player's own pieces out on the board: red and dashed in danger, a quiet green when safe
        for (Sprite s : sprites.values()) {
            if (s.piece.getColor() != current || s.spot == null || s.spot.kind() != Spot.TRACK) {
                continue;
            }
            boolean risk = v.danger().contains(s.piece);
            if (risk) {
                g.setLineDashes(cell * 0.13, cell * 0.12);
            }
            ring(g, new Point2D(s.x, s.y), radiusOf(s) * 1.4, (risk ? RED_TONE : GREEN_TONE).deriveColor(0, 1, 1, a),
                    Math.max(1.6, cell * (risk ? 0.08 : 0.045)));
            g.setLineDashes((double[]) null);
            String chance = v.threats().get(s.piece);
            if (visionNumbers && chance != null) {
                odds.add(new Odds(new Point2D(s.x, s.y), radiusOf(s) * 1.6, chance));
            }
        }
    }

    private static Color tone(VisionView.Tone tone, Color plain) {
        return switch (tone) {
            case CAPTURE -> GOLD_TONE;
            case DANGER -> RED_TONE;
            case SAFE -> GREEN_TONE;
            case PLAIN -> plain;
        };
    }

    /** The options of a fork: a flight line from each piece to its square, the selected one bright and moving. */
    private void paintChoices(GraphicsContext g, ArtKit.Palette pal, double cell) {
        for (Choice c : choices) {
            Sprite s = sprites.get(c.piece());
            if (s == null) {
                continue;
            }
            Color bright = settings.get().mode() == ArtKit.Mode.NIGHT ? pal.gold() : pal.text(); // seen on either board
            Color line = bright;
            if (!c.strong()) {
                // only its letter, on the square it leads to: one path at a time is easy to read
                odds.add(new Odds(c.to() == null ? new Point2D(s.x, s.y) : layout.center(c.to()), cell * 0.42,
                        c.letter()));
                continue;
            }
            ring(g, new Point2D(s.x, s.y), radiusOf(s) * 1.35, line, Math.max(1.4, cell * 0.07));
            Point2D to = new Point2D(s.x, s.y);
            if (c.to() != null) {
                to = layout.center(c.to());
                Point2D bow = bow(new Point2D(s.x, s.y), to, cell * 0.9);
                g.setLineCap(StrokeLineCap.ROUND);
                g.setStroke(line);
                g.setLineWidth(Math.max(1.4, cell * 0.075));
                g.setLineDashes(cell * 0.18, cell * 0.18);
                g.setLineDashOffset(!settings.get().reducedMotion() ? -(now * cell * 0.6) % (cell * 0.36)
                        : 0);
                g.beginPath();
                g.moveTo(s.x, s.y);
                g.quadraticCurveTo(bow.getX(), bow.getY(), to.getX(), to.getY());
                g.stroke();
                g.setLineDashes((double[]) null);
                ring(g, to, cell * 0.3, line, Math.max(1.4, cell * 0.07));
            }
            odds.add(new Odds(to, cell * 0.42, c.letter()));
        }
    }

    /** Hawk Vision's numbers, drawn over the pieces, each in the clearest place next to its square. */
    private void paintOdds(GraphicsContext g, ArtKit.Palette pal, double cell) {
        if (odds.isEmpty()) {
            return;
        }
        double letters = choices.isEmpty() ? cell : Math.max(cell * 1.5, 56); // a fork's letters are read from afar
        double size = labelSize(letters);
        List<LabelPlacer.Request> requests = new ArrayList<>();
        List<LabelPlacer.Box> obstacles = new ArrayList<>();
        for (Odds o : odds) {
            requests.add(new LabelPlacer.Request(o.at().getX(), o.at().getY(), labelWidth(o.text(), size),
                    size * 1.55, o.clear()));
            obstacles.add(new LabelPlacer.Box(o.at().getX(), o.at().getY(), cell * 0.6, cell * 0.6));
        }
        for (Sprite s : sprites.values()) {
            double d = radiusOf(s) * 2.1;
            obstacles.add(new LabelPlacer.Box(s.x, s.y, d, d));
        }
        double side = layout.size() + cell * 1.3;
        LabelPlacer.Box area = new LabelPlacer.Box(layout.x() + layout.size() / 2, layout.y() + layout.size() / 2,
                side, side);
        List<LabelPlacer.Box> boxes = LabelPlacer.place(requests, obstacles, area);
        for (int i = 0; i < boxes.size(); i++) {
            label(g, boxes.get(i).x(), boxes.get(i).y(), odds.get(i).text(), pal, letters,
                    choices.isEmpty() ? visionAmount : 1);
        }
        odds.clear();
    }

    /** The bend point of a flight line: beside its middle, on the side away from the board's centre. */
    private Point2D bow(Point2D from, Point2D to, double amount) {
        Point2D mid = from.midpoint(to);
        Point2D d = to.subtract(from);
        if (d.magnitude() < 1e-6) {
            return mid;
        }
        Point2D n = new Point2D(-d.getY(), d.getX()).normalize();
        Point2D out = mid.subtract(layout.x() + layout.size() / 2, layout.y() + layout.size() / 2);
        return mid.add(n.multiply(n.dotProduct(out) < 0 ? -amount : amount));
    }

    /** A player's colour for thin lines: lighter at night, so it stands out from the dark stone. */
    private Color lineColor(PlayerColor color, ArtKit.Palette pal) {
        Color c = pal.player(color);
        return settings.get().mode() == ArtKit.Mode.NIGHT ? c.interpolate(Color.WHITE, 0.5) : c;
    }

    private static void ring(GraphicsContext g, Point2D c, double r, Color color, double width) {
        g.setStroke(color);
        g.setLineWidth(width);
        g.strokeOval(c.getX() - r, c.getY() - r, 2 * r, 2 * r);
    }

    private static double labelSize(double cell) {
        return Math.max(11, cell * 0.27);
    }

    private static double labelWidth(String text, double size) {
        return text.length() * size * 0.56 + size * 0.9;
    }

    /** A small frosted label. */
    private void label(GraphicsContext g, double x, double y, String text, ArtKit.Palette pal, double cell, double a) {
        if (text == null || text.isEmpty()) {
            return;
        }
        double size = labelSize(cell);
        g.setFont(pal.uiStrong(size));
        double w = labelWidth(text, size);
        double h = size * 1.55;
        g.setGlobalAlpha(a);
        g.setFill(pal.glass());
        g.fillRoundRect(x - w / 2, y - h / 2, w, h, h, h);
        g.setStroke(pal.gold().deriveColor(0, 1, 1, 0.6));
        g.setLineWidth(1);
        g.strokeRoundRect(x - w / 2, y - h / 2, w, h, h, h);
        g.setFill(pal.text());
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.fillText(Words.t(text), x, y);
        g.setGlobalAlpha(1);
    }
}
