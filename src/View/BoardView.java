package View;

import Model.Board;
import Model.Cell;
import Model.Difficulty;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Square;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Cursor;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.Timer;

/**
 * Draws the board from the model's {@link Board}: Easy on a 15x15 grid, Medium on 17x17 and Hard on 19x19
 * ({@link Board#getGridSize()}). The board always stays square and is scaled to fit whatever space the screen
 * gives it. The castles and the finish are placed from the board's finish square, so on the bigger boards they
 * sit inside the extra rings just as they do on Easy.
 */
public class BoardView extends JComponent {

    private static final int MARGIN = 12;
    /** Size of a finished piece, as a share of a square. Small enough that four fit in a triangle. */
    static final double FINISH_RADIUS = 0.17;
    /** Grid used before a board is set. */
    private static final int DEFAULT_GRID = 15;

    /** Top left cell of each 6x6 castle, counted from the finish (the middle of the board). */
    private static final Map<PlayerColor, Cell> CASTLE_FROM_FINISH = new EnumMap<>(Map.of(
            PlayerColor.GREEN, new Cell(-7, -7),
            PlayerColor.YELLOW, new Cell(-7, 2),
            PlayerColor.BLUE, new Cell(2, 2),
            PlayerColor.RED, new Cell(2, -7)));

    /** Question and surprise squares get their own colors, apart from the four player colors. */
    private static final Color QUESTION = new Color(0x2E4C8F);
    private static final Color QUESTION_FILL = new Color(0xE8EEFA);
    private static final Color SURPRISE = new Color(0x8E44AD);
    private static final Color SURPRISE_FILL = new Color(0xF4EAF8);

    private Board board;
    private Set<PlayerColor> playing = EnumSet.allOf(PlayerColor.class);
    private List<Player> players = List.of();
    private Set<Piece> selectable = Set.of();
    private Map<Piece, Cell> targets = Map.of();
    private Piece hovered;
    private final List<Consumer<Piece>> clickListeners = new ArrayList<>();

    private Piece moving;
    private Cell movingAt;
    private Timer moveTimer;
    /**
     * Captured pieces still drawn on the square where they were taken. The model sends a captured piece to its castle
     * at once; the screen keeps it in place until the attacker has walked there (CR-3).
     */
    private final Map<Piece, Cell> kept = new LinkedHashMap<>();

    public BoardView() {
        setPreferredSize(new Dimension(640, 640));
        setMinimumSize(new Dimension(420, 420));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                Piece p = pieceAt(e.getPoint());
                if (p != null && selectable.contains(p)) {
                    clickListeners.forEach(l -> l.accept(p));
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                Piece p = pieceAt(e.getPoint());
                boolean hand = p != null && selectable.contains(p);
                setCursor(Cursor.getPredefinedCursor(hand ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                setHovered(hand ? p : null);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                setHovered(null);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        setToolTipText("");
    }

    /** Names the square under the mouse, so a special square can be read without knowing its symbol. */
    @Override
    public String getToolTipText(MouseEvent e) {
        Square sq = squareAt(e.getPoint());
        return sq == null ? null : describe(sq);
    }

    /** The track square drawn under a point, or null. */
    public Square squareAt(Point point) {
        if (board == null) {
            return null;
        }
        for (Square sq : board.getTrack()) {
            if (cellBounds(sq.getCell()).contains(point)) {
                return sq;
            }
        }
        return null;
    }

    /** What the tooltip says about a square, or null for a plain square. */
    public static String describe(Square sq) {
        return switch (sq.getType()) {
            case START -> "Start square, " + sq.getOwner().name().toLowerCase();
            case ARROW -> "Arrow, " + sq.getOwner().name().toLowerCase();
            case PROTECTED -> "Protected square";
            case QUESTION -> "Question square, " + sq.getQuestionLevel().toString().toLowerCase() + " question";
            case SURPRISE -> "Surprise square";
            default -> null;
        };
    }

    public void setBoard(Board board, List<Player> players) {
        this.board = board;
        this.players = List.copyOf(players);
        this.playing = EnumSet.noneOf(PlayerColor.class);
        players.forEach(p -> playing.add(p.getColor()));
        this.selectable = Set.of();
        kept.clear();
        repaint();
    }

    /** Keeps drawing {@code piece} on {@code cell}, wherever the model has put it, until it is released. */
    public void keepOnSquare(Piece piece, Cell cell) {
        kept.put(piece, cell);
        repaint();
    }

    /** Draws {@code piece} where the model has it again, for example in its castle after a capture. */
    public void releaseKept(Piece piece) {
        if (kept.remove(piece) != null) {
            repaint();
        }
    }

    /** Releases every piece kept by {@link #keepOnSquare}. */
    public void releaseAllKept() {
        if (!kept.isEmpty()) {
            kept.clear();
            repaint();
        }
    }

    /** The square a piece is kept on, or null when it is drawn where the model has it. */
    public Cell getKeptSquare(Piece piece) {
        return kept.get(piece);
    }

    /** Pieces the current player may pick get a ring and react to clicks. */
    public void setSelectable(Set<Piece> pieces) {
        this.selectable = new HashSet<>(pieces);
        if (!selectable.contains(hovered)) {
            hovered = null;
        }
        repaint();
    }

    /** Where each selectable piece would land, shown while the mouse is over it. */
    public void setTargets(Map<Piece, Cell> targets) {
        this.targets = Map.copyOf(targets);
        repaint();
    }

    /** Marks a piece as if the mouse were over it, so its landing square shows. */
    public void setHovered(Piece piece) {
        if (piece != hovered) {
            hovered = piece;
            repaint();
        }
    }

    public Cell getShownTarget() {
        return hovered == null ? null : targets.get(hovered);
    }

    /**
     * Middle of the landing ring for the hovered piece. A move into the finish points at the spot the
     * piece will take in its own triangle, not at the middle of the board.
     */
    public Point2D getShownTargetCenter() {
        Cell target = getShownTarget();
        if (target == null) {
            return null;
        }
        if (target.equals(board.getFinish())) {
            return finishSlot(hovered.getColor(), countHome(hovered.getColor()));
        }
        Rectangle2D r = cellBounds(target);
        return new Point2D.Double(r.getCenterX(), r.getCenterY());
    }

    private int countHome(PlayerColor color) {
        for (Player p : players) {
            if (p.getColor() == color) {
                return p.countHome();
            }
        }
        return 0;
    }

    /**
     * Walks a piece along {@code path} one square at a time, then calls {@code done}.
     * The model has already moved the piece; this only shows the way it went.
     */
    public void animateMove(Piece piece, List<Cell> path, int stepMs, Runnable done) {
        stopAnimation();
        if (stepMs <= 0 || path.size() < 2) {
            done.run();
            return;
        }
        int[] index = {0};
        moving = piece;
        movingAt = path.get(0);
        repaint();
        Timer timer = new Timer(stepMs, null);
        timer.addActionListener(e -> {
            if (moveTimer != timer) {
                return; // a step already queued when this walk was stopped or replaced
            }
            index[0]++;
            if (index[0] < path.size()) {
                movingAt = path.get(index[0]);
                repaint();
            } else {
                stopAnimation();
                done.run();
            }
        });
        moveTimer = timer;
        timer.start();
    }

    public boolean isAnimating() {
        return moving != null;
    }

    /** Ends the walk on screen, if one is running. Its {@code done} callback is never called. */
    public void stopAnimation() {
        if (moveTimer != null) {
            moveTimer.stop();
            moveTimer = null;
        }
        moving = null;
        movingAt = null;
        repaint();
    }

    public void onPieceClicked(Consumer<Piece> listener) {
        clickListeners.add(listener);
    }

    public Board getBoard() {
        return board;
    }

    public Set<Piece> getSelectable() {
        return Set.copyOf(selectable);
    }

    /** Cells across the board: 15 on Easy, 17 on Medium, 19 on Hard. */
    public int gridSize() {
        return board == null ? DEFAULT_GRID : board.getGridSize();
    }

    /** Side length of one grid cell in pixels for the current size. */
    public double cellSize() {
        return Math.max(0, Math.min(getWidth(), getHeight()) - 2 * MARGIN) / (double) gridSize();
    }

    /** The whole board area inside this component. */
    public Rectangle2D boardBounds() {
        double size = cellSize() * gridSize();
        return new Rectangle2D.Double((getWidth() - size) / 2, (getHeight() - size) / 2, size, size);
    }

    public Rectangle2D cellBounds(Cell cell) {
        return cellBounds(cell.row(), cell.col(), 1, 1);
    }

    private Rectangle2D cellBounds(double row, double col, double rows, double cols) {
        Rectangle2D b = boardBounds();
        double s = cellSize();
        return new Rectangle2D.Double(b.getX() + col * s, b.getY() + row * s, cols * s, rows * s);
    }

    /** Top left cell of a color's 6x6 castle. */
    public Cell castleCorner(PlayerColor color) {
        Cell finish = board.getFinish();
        Cell d = CASTLE_FROM_FINISH.get(color);
        return new Cell(finish.row() + d.row(), finish.col() + d.col());
    }

    /** The 3x3 middle of the board that holds the four finish triangles. */
    public Rectangle2D centerBounds() {
        Cell finish = board.getFinish();
        return cellBounds(finish.row() - 1, finish.col() - 1, 3, 3);
    }

    /** Centre of a castle's parking spot, 0 to 3. */
    public Point2D castleSlot(PlayerColor color, int slot) {
        Cell c = castleCorner(color);
        double row = c.row() + (slot < 2 ? 2 : 4);
        double col = c.col() + (slot % 2 == 0 ? 2 : 4);
        Rectangle2D b = boardBounds();
        return new Point2D.Double(b.getX() + col * cellSize(), b.getY() + row * cellSize());
    }

    /** Where each piece is drawn right now. Pieces that share a spot are drawn smaller, side by side. */
    public Map<Piece, Ellipse2D> pieceShapes() {
        Map<Piece, Ellipse2D> shapes = new LinkedHashMap<>();
        if (board == null) {
            return shapes;
        }
        Map<String, List<Piece>> groups = new LinkedHashMap<>();
        Map<String, Point2D> centers = new LinkedHashMap<>();
        for (Player player : players) {
            for (Piece piece : player.getPieces()) {
                String key;
                Point2D center;
                if (piece == moving && movingAt != null && !movingAt.equals(board.getFinish())) {
                    key = "moving";
                    Rectangle2D r = cellBounds(movingAt);
                    center = new Point2D.Double(r.getCenterX(), r.getCenterY());
                } else if (kept.containsKey(piece)) {
                    Cell cell = kept.get(piece);
                    key = "cell" + cell;
                    Rectangle2D r = cellBounds(cell);
                    center = new Point2D.Double(r.getCenterX(), r.getCenterY());
                } else if (piece.isInCastle()) {
                    key = "castle" + piece.getColor() + piece.getNumber();
                    center = castleSlot(piece.getColor(), piece.getNumber() - 1);
                } else if (piece.isHome() || piece == moving) {
                    key = "home" + piece.getColor() + piece.getNumber();
                    center = finishSlot(piece.getColor(), homeIndex(player, piece));
                } else {
                    Cell cell = board.cellAt(piece.getColor(), piece.getSteps());
                    key = "cell" + cell;
                    Rectangle2D r = cellBounds(cell);
                    center = new Point2D.Double(r.getCenterX(), r.getCenterY());
                }
                groups.computeIfAbsent(key, k -> new ArrayList<>()).add(piece);
                centers.put(key, center);
            }
        }
        double s = cellSize();
        for (var entry : groups.entrySet()) {
            List<Piece> group = entry.getValue();
            Point2D c = centers.get(entry.getKey());
            if (entry.getKey().startsWith("home")) {
                double r = s * FINISH_RADIUS;
                shapes.put(group.get(0), new Ellipse2D.Double(c.getX() - r, c.getY() - r, 2 * r, 2 * r));
                continue;
            }
            if (group.size() == 1) {
                double r = s * (entry.getKey().startsWith("castle") ? 0.42 : 0.36);
                shapes.put(group.get(0), new Ellipse2D.Double(c.getX() - r, c.getY() - r, 2 * r, 2 * r));
                continue;
            }
            double r = s * 0.2;
            double off = s * 0.22;
            for (int i = 0; i < group.size(); i++) {
                double dx = i % 2 == 0 ? -off : off;
                double dy = group.size() == 2 ? 0 : (i < 2 ? -off : off);
                shapes.put(group.get(i), new Ellipse2D.Double(c.getX() + dx - r, c.getY() + dy - r, 2 * r, 2 * r));
            }
        }
        return shapes;
    }

    /** The piece drawn under a point, or null. */
    public Piece pieceAt(Point point) {
        Piece hit = null;
        for (var e : pieceShapes().entrySet()) {
            if (e.getValue().contains(point)) {
                hit = e.getKey();
            }
        }
        return hit;
    }

    /**
     * The colored triangle in the middle that belongs to {@code color}: its outer side faces the color's
     * lane and its tip is the middle of the board.
     */
    public Path2D finishTriangle(PlayerColor color) {
        Rectangle2D area = centerBounds();
        double[] u = outward(color);
        double half = area.getWidth() / 2;
        double cx = area.getCenterX();
        double cy = area.getCenterY();
        double bx = cx + u[0] * half;
        double by = cy + u[1] * half;
        Path2D t = new Path2D.Double();
        t.moveTo(bx - u[1] * half, by + u[0] * half);
        t.lineTo(bx + u[1] * half, by - u[0] * half);
        t.lineTo(cx, cy);
        t.closePath();
        return t;
    }

    /**
     * Centre of a finished piece's spot (0 to 3) in its own triangle. Measured from the triangle's outer
     * side: two spots near the outer corners, two further in, all beside the middle of the triangle.
     */
    public Point2D finishSlot(PlayerColor color, int slot) {
        double[][] spots = {{0.22, -0.95}, {0.22, 0.95}, {0.60, -0.62}, {0.60, 0.62}};
        double[] spot = spots[Math.max(0, Math.min(3, slot))];
        double s = cellSize();
        double[] u = outward(color);
        Rectangle2D f = cellBounds(board.getFinish());
        double baseX = f.getCenterX() + u[0] * 1.5 * s;
        double baseY = f.getCenterY() + u[1] * 1.5 * s;
        return new Point2D.Double(baseX - u[0] * spot[0] * s - u[1] * spot[1] * s,
                baseY - u[1] * spot[0] * s + u[0] * spot[1] * s);
    }

    /** Which finish spot a finished piece takes: pieces fill the spots in the order of their number. */
    private int homeIndex(Player player, Piece piece) {
        int index = 0;
        for (Piece p : player.getPieces()) {
            if (p == piece) {
                return index;
            }
            if (p.isHome() || p == moving) {
                index++;
            }
        }
        return index;
    }

    /** Unit step from the middle of the board towards this color's lane. */
    private double[] outward(PlayerColor color) {
        Cell finish = board.getFinish();
        Cell last = board.getLane(color).get(board.getLane(color).size() - 1);
        return new double[] {Integer.signum(last.col() - finish.col()), Integer.signum(last.row() - finish.row())};
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (board == null || cellSize() < 4) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        paintFrame(g2);
        for (PlayerColor c : PlayerColor.values()) {
            paintCastle(g2, c);
        }
        for (Square sq : board.getTrack()) {
            paintSquare(g2, sq);
        }
        for (PlayerColor c : PlayerColor.values()) {
            paintLane(g2, c);
        }
        paintCenter(g2);
        paintTarget(g2);
        for (var e : pieceShapes().entrySet()) {
            paintPiece(g2, e.getKey(), e.getValue());
        }
        g2.dispose();
    }

    /** Dashed ring on the square the hovered piece would land on. */
    private void paintTarget(Graphics2D g2) {
        Point2D center = getShownTargetCenter();
        if (center == null) {
            return;
        }
        boolean finish = getShownTarget().equals(board.getFinish());
        double radius = cellSize() * (finish ? FINISH_RADIUS * 1.35 : 0.4);
        Ellipse2D ring = new Ellipse2D.Double(center.getX() - radius, center.getY() - radius, 2 * radius, 2 * radius);
        Color c = Theme.of(hovered.getColor());
        g2.setColor(finish ? new Color(255, 255, 255, 150) : new Color(c.getRed(), c.getGreen(), c.getBlue(), 60));
        g2.fill(ring);
        g2.setColor(finish ? Color.WHITE : Theme.darker(c, 0.15));
        float w = (float) Math.max(1.5, cellSize() * (finish ? 0.05 : 0.07));
        g2.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] {w * 1.6f, w * 1.6f}, 0f));
        g2.draw(ring);
    }

    private void paintPiece(Graphics2D g2, Piece piece, Ellipse2D shape) {
        Color base = Theme.of(piece.getColor());
        double x = shape.getX();
        double y = shape.getY();
        double d = shape.getWidth();
        if (selectable.contains(piece)) {
            double ring = d * 0.22;
            Ellipse2D halo = new Ellipse2D.Double(x - ring, y - ring, d + 2 * ring, d + 2 * ring);
            g2.setColor(new Color(255, 255, 255, 235));
            g2.fill(halo);
            g2.setColor(Theme.TEXT);
            g2.setStroke(new BasicStroke((float) Math.max(1.5, d * 0.08)));
            g2.draw(halo);
        }
        g2.setColor(new Color(0, 0, 0, 45));
        g2.fill(new Ellipse2D.Double(x + d * 0.06, y + d * 0.1, d, d));
        double edge = d * 0.09;
        g2.setColor(Color.WHITE);
        g2.fill(new Ellipse2D.Double(x - edge, y - edge, d + 2 * edge, d + 2 * edge));
        g2.setColor(base);
        g2.fill(shape);
        g2.setColor(Theme.darker(base, 0.3));
        g2.setStroke(new BasicStroke((float) Math.max(1, d * 0.08)));
        g2.draw(shape);
        double inner = d * 0.46;
        g2.setColor(Theme.lighter(base, 0.35));
        g2.fill(new Ellipse2D.Double(x + (d - inner) / 2, y + (d - inner) / 2, inner, inner));
        g2.setColor(new Color(255, 255, 255, 120));
        g2.fill(new Ellipse2D.Double(x + d * 0.22, y + d * 0.14, d * 0.3, d * 0.2));
    }

    private void paintFrame(Graphics2D g2) {
        Rectangle2D b = boardBounds();
        double r = cellSize() * 0.6;
        g2.setColor(new Color(0, 0, 0, 22));
        g2.fill(new RoundRectangle2D.Double(b.getX() + 2, b.getY() + 4, b.getWidth(), b.getHeight(), r, r));
        g2.setColor(Color.WHITE);
        g2.fill(new RoundRectangle2D.Double(b.getX(), b.getY(), b.getWidth(), b.getHeight(), r, r));
    }

    private void paintCastle(Graphics2D g2, PlayerColor color) {
        Cell c = castleCorner(color);
        Color base = tone(color);
        double s = cellSize();
        Rectangle2D outer = cellBounds(c.row(), c.col(), 6, 6);
        double pad = s * 0.18;
        g2.setColor(base);
        g2.fill(new RoundRectangle2D.Double(outer.getX() + pad, outer.getY() + pad,
                outer.getWidth() - 2 * pad, outer.getHeight() - 2 * pad, s * 0.7, s * 0.7));

        Rectangle2D inner = cellBounds(c.row() + 1, c.col() + 1, 4, 4);
        g2.setColor(Color.WHITE);
        g2.fill(new RoundRectangle2D.Double(inner.getX(), inner.getY(), inner.getWidth(), inner.getHeight(),
                s * 0.6, s * 0.6));

        double slot = s * 1.15;
        for (int i = 0; i < 4; i++) {
            Point2D p = castleSlot(color, i);
            g2.setColor(Theme.lighter(base, 0.78));
            g2.fill(new Ellipse2D.Double(p.getX() - slot / 2, p.getY() - slot / 2, slot, slot));
            g2.setColor(Theme.lighter(base, 0.45));
            g2.setStroke(new BasicStroke((float) Math.max(1, s * 0.05)));
            g2.draw(new Ellipse2D.Double(p.getX() - slot / 2, p.getY() - slot / 2, slot, slot));
        }
    }

    private void paintSquare(Graphics2D g2, Square sq) {
        Rectangle2D r = cellBounds(sq.getCell());
        Color fill = switch (sq.getType()) {
            case START -> tone(sq.getOwner());
            case QUESTION -> questionFill(sq.getQuestionLevel());
            case SURPRISE -> SURPRISE_FILL;
            default -> Color.WHITE;
        };
        g2.setColor(fill);
        g2.fill(r);
        outline(g2, r);

        switch (sq.getType()) {
            case START -> drawGlyph(g2, r, "#", Color.WHITE);
            case PROTECTED -> drawStar(g2, r);
            case ARROW -> drawArrow(g2, r, sq);
            case QUESTION -> drawQuestion(g2, r, sq.getQuestionLevel());
            case SURPRISE -> drawGift(g2, r);
            default -> { }
        }
    }

    private void paintLane(Graphics2D g2, PlayerColor color) {
        Color tint = Theme.lighter(tone(color), 0.35);
        var lane = board.getLane(color);
        for (int i = 0; i < lane.size(); i++) {
            Rectangle2D r = cellBounds(lane.get(i));
            g2.setColor(tint);
            g2.fill(r);
            outline(g2, r);
        }
    }

    /** Four triangles, one per color, pointing at the finish. A piece is only drawn in its triangle once it is home. */
    private void paintCenter(Graphics2D g2) {
        Rectangle2D area = centerBounds();
        double x0 = area.getX();
        double y0 = area.getY();
        double x1 = area.getMaxX();
        double y1 = area.getMaxY();
        double cx = area.getCenterX();
        double cy = area.getCenterY();
        Cell finish = board.getFinish();

        for (PlayerColor color : PlayerColor.values()) {
            Cell last = board.getLane(color).get(board.getLane(color).size() - 1);
            int dr = last.row() - finish.row();
            int dc = last.col() - finish.col();
            Path2D t = new Path2D.Double();
            if (dc < 0) {
                t.moveTo(x0, y0);
                t.lineTo(x0, y1);
            } else if (dc > 0) {
                t.moveTo(x1, y0);
                t.lineTo(x1, y1);
            } else if (dr < 0) {
                t.moveTo(x0, y0);
                t.lineTo(x1, y0);
            } else {
                t.moveTo(x0, y1);
                t.lineTo(x1, y1);
            }
            t.lineTo(cx, cy);
            t.closePath();
            g2.setColor(tone(color));
            g2.fill(t);
        }
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke((float) Math.max(1.2, cellSize() * 0.06)));
        g2.draw(new java.awt.geom.Line2D.Double(x0, y0, x1, y1));
        g2.draw(new java.awt.geom.Line2D.Double(x1, y0, x0, y1));

        double d = cellSize() * 0.22;
        g2.setColor(Color.WHITE);
        g2.fill(new Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d));
    }

    private void outline(Graphics2D g2, Rectangle2D r) {
        g2.setColor(Theme.BOARD_LINE);
        g2.setStroke(new BasicStroke((float) Math.max(1, cellSize() * 0.035)));
        g2.draw(r);
    }

    private void drawGlyph(Graphics2D g2, Rectangle2D r, String text, Color color) {
        Font f = Theme.bold((float) (cellSize() * 0.62));
        g2.setFont(f);
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(color);
        float x = (float) (r.getCenterX() - fm.stringWidth(text) / 2.0);
        float y = (float) (r.getCenterY() + (fm.getAscent() - fm.getDescent()) / 2.0);
        g2.drawString(text, x, y);
    }

    private void drawStar(Graphics2D g2, Rectangle2D r) {
        double cx = r.getCenterX();
        double cy = r.getCenterY();
        double outer = r.getWidth() * 0.36;
        double inner = outer * 0.45;
        Path2D star = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double rad = i % 2 == 0 ? outer : inner;
            double a = -Math.PI / 2 + i * Math.PI / 5;
            double x = cx + Math.cos(a) * rad;
            double y = cy + Math.sin(a) * rad;
            if (i == 0) {
                star.moveTo(x, y);
            } else {
                star.lineTo(x, y);
            }
        }
        star.closePath();
        g2.setColor(Theme.STAR);
        g2.fill(star);
        g2.setColor(Theme.darker(Theme.STAR, 0.25));
        g2.setStroke(new BasicStroke((float) Math.max(1, cellSize() * 0.03)));
        g2.draw(star);
    }

    /**
     * Where an arrow sends its owner's pieces: the first square of the next ring in, or the first lane square
     * for the owner's last arrow.
     */
    public Cell arrowTarget(Square arrow) {
        PlayerColor owner = arrow.getOwner();
        List<Square> route = board.getRoute(owner);
        int at = route.indexOf(arrow);
        if (at < 0) {
            throw new IllegalArgumentException(arrow + " isn't on the route of " + owner);
        }
        return at + 1 < route.size() ? route.get(at + 1).getCell() : board.getLane(owner).get(0);
    }

    /** Arrow pointing from the arrow square to the square its owner's pieces go on to. */
    private void drawArrow(Graphics2D g2, Rectangle2D r, Square arrow) {
        PlayerColor owner = arrow.getOwner();
        Cell from = arrow.getCell();
        Cell to = arrowTarget(arrow);
        double angle = Math.atan2(to.row() - from.row(), to.col() - from.col());
        double len = r.getWidth() * 0.32;
        double cx = r.getCenterX();
        double cy = r.getCenterY();

        Path2D a = new Path2D.Double();
        a.moveTo(len, 0);
        a.lineTo(-len * 0.1, -len * 0.75);
        a.lineTo(-len * 0.1, -len * 0.3);
        a.lineTo(-len, -len * 0.3);
        a.lineTo(-len, len * 0.3);
        a.lineTo(-len * 0.1, len * 0.3);
        a.lineTo(-len * 0.1, len * 0.75);
        a.closePath();

        Graphics2D t = (Graphics2D) g2.create();
        t.translate(cx, cy);
        t.rotate(angle);
        t.setColor(tone(owner));
        t.fill(a);
        t.dispose();
    }

    /**
     * The fill of a question square: green for easy, yellow for medium, red for hard, the same colors as the question
     * window's band (spec "Question squares", FR-28). A square with no level yet keeps the neutral fill.
     */
    static Color questionFill(Difficulty level) {
        return level == null ? QUESTION_FILL : QuestionWindow.levelColor(level);
    }

    /** The "?" and the dots on a question square: white or dark, whichever reads better on the fill. */
    static Color questionInk(Difficulty level) {
        return level == null ? QUESTION : QuestionWindow.textOn(questionFill(level));
    }

    /**
     * A question mark with one, two or three dots under it for an easy, medium or hard question, so the level
     * can be read without relying on color (NFR-08).
     */
    private void drawQuestion(Graphics2D g2, Rectangle2D r, Difficulty level) {
        Font f = Theme.bold((float) (cellSize() * 0.56));
        g2.setFont(f);
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(questionInk(level));
        float x = (float) (r.getCenterX() - fm.stringWidth("?") / 2.0);
        float y = (float) (r.getCenterY() - r.getHeight() * 0.1 + (fm.getAscent() - fm.getDescent()) / 2.0);
        g2.drawString("?", x, y);
        int dots = level == null ? 0 : level.ordinal() + 1;
        double d = r.getWidth() * 0.11;
        double gap = r.getWidth() * 0.17;
        double cy = r.getY() + r.getHeight() * 0.82;
        double first = r.getCenterX() - gap * (dots - 1) / 2.0;
        for (int i = 0; i < dots; i++) {
            double cx = first + i * gap;
            g2.fill(new Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d));
        }
    }

    /** A small gift box with a ribbon and a bow for a surprise square. */
    private void drawGift(Graphics2D g2, Rectangle2D r) {
        double w = r.getWidth();
        double cx = r.getCenterX();
        double box = w * 0.5;
        double lid = w * 0.14;
        double top = r.getCenterY() - box * 0.3;
        double left = cx - box / 2;
        double body = box * 0.62;
        g2.setColor(SURPRISE);
        g2.fill(new RoundRectangle2D.Double(left + w * 0.03, top + lid, box - w * 0.06, body, w * 0.06, w * 0.06));
        g2.fill(new RoundRectangle2D.Double(left, top, box, lid, w * 0.05, w * 0.05));
        double band = w * 0.08;
        g2.setColor(Color.WHITE);
        g2.fill(new Rectangle2D.Double(cx - band / 2, top, band, lid + body));
        double bow = w * 0.11;
        g2.setColor(SURPRISE);
        g2.setStroke(new BasicStroke((float) Math.max(1, w * 0.06), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Ellipse2D.Double(cx - bow * 1.6, top - bow * 0.9, bow * 1.4, bow));
        g2.draw(new Ellipse2D.Double(cx + bow * 0.2, top - bow * 0.9, bow * 1.4, bow));
    }

    /** Player color, faded for colors nobody is playing this game. */
    private Color tone(PlayerColor color) {
        Color c = Theme.of(color);
        return playing.contains(color) ? c : Theme.lighter(c, 0.55);
    }
}
