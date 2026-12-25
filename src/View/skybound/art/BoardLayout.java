package View.skybound.art;

import Model.Board;
import Model.Cell;
import Model.PlayerColor;
import javafx.geometry.Point2D;

import java.util.EnumMap;
import java.util.Map;

/**
 * Where everything on the board is, in pixels: the one place that turns the model's cells into screen positions. The
 * painters draw with it and the screen hit-tests clicks with it, so what is drawn and what is clicked always agree.
 * <p>
 * The castles (sanctuaries) are 6 x 6 blocks placed from the finish, the middle of the board, the same on every level;
 * the bigger boards only add rings around them.
 */
public final class BoardLayout {

    /** Top left cell of each 6 x 6 sanctuary block, counted from the finish. */
    private static final Map<PlayerColor, Cell> SANCTUARY_FROM_FINISH = new EnumMap<>(Map.of(
            PlayerColor.GREEN, new Cell(-7, -7),
            PlayerColor.YELLOW, new Cell(-7, 2),
            PlayerColor.BLUE, new Cell(2, 2),
            PlayerColor.RED, new Cell(2, -7)));

    /** Distance of each socket from the sanctuary's centre, in cells, along both axes. */
    public static final double SLOT_OFFSET = 0.95;

    private final Board board;
    private final double x;
    private final double y;
    private final double cell;

    /** The board fitted into a square of side {@code size} with its top left corner at ({@code x}, {@code y}). */
    public BoardLayout(Board board, double x, double y, double size) {
        this.board = board;
        this.x = x;
        this.y = y;
        this.cell = size / board.getGridSize();
    }

    public Board board() {
        return board;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    /** Side of one cell, in pixels. */
    public double cell() {
        return cell;
    }

    /** Side of the whole board, in pixels. */
    public double size() {
        return cell * board.getGridSize();
    }

    public int grid() {
        return board.getGridSize();
    }

    /** Centre of {@code c}. */
    public Point2D center(Cell c) {
        return new Point2D(x + (c.col() + 0.5) * cell, y + (c.row() + 0.5) * cell);
    }

    /** Top left corner of {@code c}. */
    public Point2D corner(Cell c) {
        return new Point2D(x + c.col() * cell, y + c.row() * cell);
    }

    /** Top left cell of a colour's 6 x 6 sanctuary block. */
    public Cell sanctuaryCorner(PlayerColor color) {
        Cell finish = board.getFinish();
        Cell d = SANCTUARY_FROM_FINISH.get(color);
        return new Cell(finish.row() + d.row(), finish.col() + d.col());
    }

    /** Centre of a colour's sanctuary. */
    public Point2D sanctuaryCenter(PlayerColor color) {
        Cell c = sanctuaryCorner(color);
        return new Point2D(x + (c.col() + 3) * cell, y + (c.row() + 3) * cell);
    }

    /** Radius of the sanctuary platform. */
    public double sanctuaryRadius() {
        return 2.55 * cell;
    }

    /** Centre of socket {@code slot} (0 to 3) of a sanctuary: top left, top right, bottom left, bottom right. */
    public Point2D slot(PlayerColor color, int slot) {
        Point2D c = sanctuaryCenter(color);
        double dx = (slot % 2 == 0 ? -1 : 1) * SLOT_OFFSET * cell;
        double dy = (slot < 2 ? -1 : 1) * SLOT_OFFSET * cell;
        return new Point2D(c.getX() + dx, c.getY() + dy);
    }

    /** Centre of the finish. */
    public Point2D finishCenter() {
        return center(board.getFinish());
    }

    /** The cell under a point, or null outside the board. */
    public Cell cellAt(double px, double py) {
        int col = (int) Math.floor((px - x) / cell);
        int row = (int) Math.floor((py - y) / cell);
        if (row < 0 || col < 0 || row >= grid() || col >= grid()) {
            return null;
        }
        return new Cell(row, col);
    }

    /** Radius a piece is drawn with when it stands alone. */
    public double pieceRadius() {
        return cell * 0.36;
    }
}
