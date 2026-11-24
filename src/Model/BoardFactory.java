package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Builds the board for a difficulty level. Only the easy board exists in iteration 1. */
public final class BoardFactory {

    static final int EASY_PROTECTED = 4;
    static final int EASY_GRID = 15;

    private BoardFactory() {
    }

    public static Board create(Difficulty difficulty) {
        return create(difficulty, new Random());
    }

    /** Same as {@link #create(Difficulty)}, with a given random source so a board can be repeated in tests. */
    public static Board create(Difficulty difficulty, Random random) {
        if (difficulty != Difficulty.EASY) {
            throw new UnsupportedOperationException(difficulty + " board comes in iteration 2");
        }
        Board board = createEasy();
        placeAtRandom(board, SquareType.PROTECTED, EASY_PROTECTED, random);
        return board;
    }

    /**
     * Marks {@code count} random normal track squares. Start and arrow squares are never picked,
     * and a square is never picked twice, so the board always gets the full amount (FR-06).
     */
    static void placeAtRandom(Board board, SquareType type, int count, Random random) {
        List<Square> free = new ArrayList<>();
        for (Square s : board.getTrack()) {
            if (s.isNormal()) {
                free.add(s);
            }
        }
        if (free.size() < count) {
            throw new IllegalStateException("not enough free squares for " + count + " " + type);
        }
        Collections.shuffle(free, random);
        for (int i = 0; i < count; i++) {
            free.get(i).mark(type, null);
        }
    }

    /**
     * 15x15 cross with a 52 square track, same layout as the easy sample board in the project file:
     * green top left, yellow top right, blue bottom right, red bottom left.
     */
    static Board createEasy() {
        List<Square> track = new ArrayList<>();
        walk(track, 6, 1, 0, 1, 5);
        walk(track, 5, 6, -1, 0, 6);
        walk(track, 0, 7, 0, 0, 1);
        walk(track, 0, 8, 1, 0, 6);
        walk(track, 6, 9, 0, 1, 6);
        walk(track, 7, 14, 0, 0, 1);
        walk(track, 8, 14, 0, -1, 6);
        walk(track, 9, 8, 1, 0, 6);
        walk(track, 14, 7, 0, 0, 1);
        walk(track, 14, 6, -1, 0, 6);
        walk(track, 8, 5, 0, -1, 6);
        walk(track, 7, 0, 0, 0, 1);
        walk(track, 6, 0, 0, 0, 1);

        Board board = new Board(Difficulty.EASY, List.of(track), new Cell(7, 7), EASY_GRID);
        int quarter = track.size() / 4;
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < colors.length; i++) {
            int start = i * quarter;
            board.setRoute(colors[i], new Board.Leg(0, start, Math.floorMod(start - 2, track.size())));
        }
        board.setLane(PlayerColor.GREEN, line(7, 1, 0, 1));
        board.setLane(PlayerColor.YELLOW, line(1, 7, 1, 0));
        board.setLane(PlayerColor.BLUE, line(7, 13, 0, -1));
        board.setLane(PlayerColor.RED, line(13, 7, -1, 0));
        return board;
    }

    private static void walk(List<Square> track, int row, int col, int dRow, int dCol, int count) {
        for (int i = 0; i < count; i++) {
            track.add(new Square(track.size(), new Cell(row + i * dRow, col + i * dCol)));
        }
    }

    private static List<Cell> line(int row, int col, int dRow, int dCol) {
        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i < Board.LANE_LENGTH; i++) {
            cells.add(new Cell(row + i * dRow, col + i * dCol));
        }
        return cells;
    }
}
