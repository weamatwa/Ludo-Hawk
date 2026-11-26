package Model;

import java.util.ArrayList;
import java.util.List;

/**
 * The Easy board (FR-04 to FR-06), made by {@link EasyBoardCreator}: the 52 square cross on a 15 x 15 grid, as on
 * the easy sample board of the project file. Every color starts on the cross and has one arrow, two squares before
 * its start square, into its lane. It draws 4 protected squares and no question or surprise squares.
 * The Medium and Hard boards are built round this same cross.
 */
public final class EasyBoard extends Board {

    /** Width of the Easy board. Every extra ring of the bigger boards adds one cell on each side. */
    static final int GRID = 15;
    /** Squares on the cross. */
    static final int CROSS_LENGTH = 52;
    static final int PROTECTED = 4;
    private static final int QUARTER = CROSS_LENGTH / 4;

    EasyBoard() {
        super(Difficulty.EASY, List.of(cross(0)), new Cell(GRID / 2, GRID / 2), GRID);
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < colors.length; i++) {
            setRoute(colors[i], new Leg(0, i * QUARTER, crossArrow(i)));
        }
        setLanes(this, 0);
    }

    @Override
    public int getProtectedCount() {
        return PROTECTED;
    }

    /** Index on the cross of the arrow into the lane of the i-th color: two squares before its Easy start square. */
    static int crossArrow(int colorIndex) {
        return Math.floorMod(colorIndex * QUARTER - 2, CROSS_LENGTH);
    }

    /**
     * The 52 square cross, moved {@code offset} cells right and down. Index 0 is the square where green starts on Easy,
     * then the track goes clockwise: green top left, yellow top right, blue bottom right, red bottom left.
     */
    static List<Square> cross(int offset) {
        List<Square> track = new ArrayList<>();
        walk(track, offset, 6, 1, 0, 1, 5);
        walk(track, offset, 5, 6, -1, 0, 6);
        walk(track, offset, 0, 7, 0, 0, 1);
        walk(track, offset, 0, 8, 1, 0, 6);
        walk(track, offset, 6, 9, 0, 1, 6);
        walk(track, offset, 7, 14, 0, 0, 1);
        walk(track, offset, 8, 14, 0, -1, 6);
        walk(track, offset, 9, 8, 1, 0, 6);
        walk(track, offset, 14, 7, 0, 0, 1);
        walk(track, offset, 14, 6, -1, 0, 6);
        walk(track, offset, 8, 5, 0, -1, 6);
        walk(track, offset, 7, 0, 0, 0, 1);
        walk(track, offset, 6, 0, 0, 0, 1);
        return track;
    }

    /** The four home lanes of the cross, moved {@code offset} cells right and down. */
    static void setLanes(Board board, int offset) {
        board.setLane(PlayerColor.GREEN, line(offset + 7, offset + 1, 0, 1));
        board.setLane(PlayerColor.YELLOW, line(offset + 1, offset + 7, 1, 0));
        board.setLane(PlayerColor.BLUE, line(offset + 7, offset + 13, 0, -1));
        board.setLane(PlayerColor.RED, line(offset + 13, offset + 7, -1, 0));
    }

    private static void walk(List<Square> track, int offset, int row, int col, int dRow, int dCol, int count) {
        for (int i = 0; i < count; i++) {
            track.add(new Square(track.size(), new Cell(offset + row + i * dRow, offset + col + i * dCol)));
        }
    }

    private static List<Cell> line(int row, int col, int dRow, int dCol) {
        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i < LANE_LENGTH; i++) {
            cells.add(new Cell(row + i * dRow, col + i * dCol));
        }
        return cells;
    }
}
