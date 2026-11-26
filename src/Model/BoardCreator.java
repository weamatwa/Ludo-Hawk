package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Factory Method (T2.2): the creator of a game board. Every level has its own creator, and each one decides how its
 * board is built: {@link EasyBoardCreator}, {@link MediumBoardCreator} and {@link HardBoardCreator}.
 * {@link #createBoard(Random)} is the factory method. The rest of the game asks {@link BoardFactory} for a level's
 * board and never needs to know how that board is laid out.
 * <p>
 * The geometry all levels share lives here: the 52 square cross of the Easy board, the rings Medium and Hard put around
 * it, the home lanes, and the special squares drawn at random every game (FR-05, FR-06).
 */
public abstract class BoardCreator {

    /** Width of the Easy board. Every extra ring adds one cell on each side. */
    static final int CROSS_GRID = 15;
    /** Squares on the cross, ring 0. */
    static final int CROSS_LENGTH = 52;
    private static final int QUARTER = CROSS_LENGTH / 4;

    /**
     * Where a color leaves an outer ring. For green it is 7 squares before the ring gets back to its top left corner,
     * which is the square on the ring's left side just above the row of green's lane. The other colors are the same
     * square turned a quarter of the board at a time.
     */
    private static final int ARROW_BEFORE_CORNER = 7;

    /** The factory method: builds a new board of this creator's level, drawing its special squares from {@code random}. */
    protected abstract Board createBoard(Random random);

    /** The level this creator builds boards for. */
    public abstract Difficulty getDifficulty();

    /** Builds a new board, with its special squares drawn from {@code random} so a board can be repeated in tests. */
    public final Board newBoard(Random random) {
        Board board = createBoard(Objects.requireNonNull(random, "random"));
        if (board.getDifficulty() != getDifficulty()) {
            throw new IllegalStateException(getClass().getSimpleName() + " built a " + board.getDifficulty() + " board");
        }
        return board;
    }

    /**
     * Medium and Hard: the Easy cross in the middle and {@code extraRings} rings around it. Each ring adds a cell on
     * every side, so the cross is moved {@code extraRings} cells right and down.
     * <p>
     * Each color starts on the corner of the outermost ring next to its castle (one start square per player) and walks
     * clockwise to its arrow on that ring. The arrow points at the next ring in, where the piece carries on clockwise,
     * all the way round to that ring's arrow, which sits right next to the square it came in on. The arrow on the cross
     * leads into the home lane. One color's arrows form a diagonal staircase towards its lane, as on the Medium and Hard
     * sample boards of the project file (FR-04, FR-17, answers 39 and 57).
     */
    static Board ringedBoard(Difficulty difficulty, int extraRings) {
        List<List<Square>> rings = new ArrayList<>();
        rings.add(cross(extraRings));
        for (int r = 1; r <= extraRings; r++) {
            rings.add(perimeter(r, extraRings - r, side(r)));
        }
        int grid = CROSS_GRID + 2 * extraRings;
        Board board = new Board(difficulty, rings, new Cell(grid / 2, grid / 2), grid);

        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < colors.length; i++) {
            List<Board.Leg> legs = new ArrayList<>();
            for (int r = extraRings; r >= 1; r--) {
                int side = side(r);
                int length = 4 * side;
                int arrow = Math.floorMod(length - ARROW_BEFORE_CORNER + i * side, length);
                int from = r == extraRings ? i * side : Math.floorMod(arrow + 1, length);
                legs.add(new Board.Leg(r, from, arrow));
            }
            int crossArrow = Math.floorMod(i * QUARTER - 2, CROSS_LENGTH);
            legs.add(new Board.Leg(0, Math.floorMod(crossArrow + 1, CROSS_LENGTH), crossArrow));
            board.setRoute(colors[i], legs.toArray(new Board.Leg[0]));
        }
        setLanes(board, extraRings);
        return board;
    }

    /** Side of ring {@code ring} in squares: 16 for ring 1 (64 squares round) and 18 for ring 2 (72 squares round). */
    static int side(int ring) {
        return CROSS_GRID - 1 + 2 * ring;
    }

    /**
     * The 52 square cross of the Easy board, moved {@code offset} cells right and down. Index 0 is the square where
     * green starts on Easy, then the track goes clockwise: green top left, yellow top right, blue bottom right,
     * red bottom left, as on the easy sample board of the project file.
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

    /**
     * Ring {@code ring}: the border of a square whose top left corner is at ({@code offset}, {@code offset}) and whose
     * sides are {@code side} squares long. Index 0 is that corner, then clockwise along the top, down the right side,
     * back along the bottom and up the left side: 4 x side squares.
     */
    static List<Square> perimeter(int ring, int offset, int side) {
        List<Square> squares = new ArrayList<>();
        int far = offset + side;
        for (int k = 0; k < side; k++) {
            squares.add(new Square(ring, squares.size(), new Cell(offset, offset + k)));
        }
        for (int k = 0; k < side; k++) {
            squares.add(new Square(ring, squares.size(), new Cell(offset + k, far)));
        }
        for (int k = 0; k < side; k++) {
            squares.add(new Square(ring, squares.size(), new Cell(far, far - k)));
        }
        for (int k = 0; k < side; k++) {
            squares.add(new Square(ring, squares.size(), new Cell(far - k, offset)));
        }
        return squares;
    }

    /** The four home lanes of the Easy board, moved {@code offset} cells right and down. */
    static void setLanes(Board board, int offset) {
        board.setLane(PlayerColor.GREEN, line(offset + 7, offset + 1, 0, 1));
        board.setLane(PlayerColor.YELLOW, line(offset + 1, offset + 7, 1, 0));
        board.setLane(PlayerColor.BLUE, line(offset + 7, offset + 13, 0, -1));
        board.setLane(PlayerColor.RED, line(offset + 13, offset + 7, -1, 0));
    }

    /**
     * Draws all the special squares of a board at once: {@code protectedCount} protected squares,
     * {@code questionsPerLevel} question squares of each question level and {@code surprises} surprise squares.
     * They go on normal track squares only, never on a start or arrow square (the lanes aren't track squares), and
     * never two on one square, so the board always gets the full amount (FR-05, FR-06, answers 25, 92 and 124).
     */
    static void placeSpecialSquares(Board board, Random random, int protectedCount, int questionsPerLevel, int surprises) {
        Difficulty[] levels = Difficulty.values();
        int total = protectedCount + questionsPerLevel * levels.length + surprises;
        List<Square> free = shuffledFreeSquares(board, total, random);
        int next = 0;
        for (int i = 0; i < protectedCount; i++) {
            free.get(next++).mark(SquareType.PROTECTED, null);
        }
        for (Difficulty level : levels) {
            for (int i = 0; i < questionsPerLevel; i++) {
                free.get(next++).markQuestion(level);
            }
        }
        for (int i = 0; i < surprises; i++) {
            free.get(next++).mark(SquareType.SURPRISE, null);
        }
    }

    /** Marks {@code count} random normal track squares as {@code type}. */
    static void placeAtRandom(Board board, SquareType type, int count, Random random) {
        List<Square> free = shuffledFreeSquares(board, count, random);
        for (int i = 0; i < count; i++) {
            free.get(i).mark(type, null);
        }
    }

    private static List<Square> shuffledFreeSquares(Board board, int needed, Random random) {
        List<Square> free = new ArrayList<>();
        for (Square s : board.getTrack()) {
            if (s.isNormal()) {
                free.add(s);
            }
        }
        if (free.size() < needed) {
            throw new IllegalStateException("not enough free squares for " + needed + " special squares");
        }
        Collections.shuffle(free, random);
        return free;
    }

    private static void walk(List<Square> track, int offset, int row, int col, int dRow, int dCol, int count) {
        for (int i = 0; i < count; i++) {
            track.add(new Square(track.size(), new Cell(offset + row + i * dRow, offset + col + i * dCol)));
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
