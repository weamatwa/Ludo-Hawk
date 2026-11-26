package Model;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Medium and Hard boards share: the Easy cross in the middle and one or more rings around it (FR-04).
 * Each ring adds a cell on every side, so the cross is moved one cell right and down for every ring.
 * <p>
 * Each color starts on the corner of the outermost ring next to its castle (one start square per player) and walks
 * clockwise to its arrow on that ring. The arrow points at the next ring in, where the piece carries on clockwise,
 * all the way round to that ring's arrow, which sits right next to the square it came in on. The arrow on the cross
 * leads into the home lane. One color's arrows form a diagonal staircase towards its lane, as on the Medium and Hard
 * sample boards of the project file, whose arrow positions are fixed (FR-05, FR-17, answer 39).
 */
abstract class RingedBoard extends Board {

    /**
     * Where a color leaves a ring. For green it is 7 squares before the ring gets back to its top left corner, which is
     * the square on the ring's left side just above the row of green's lane. The other colors have the same square
     * turned a quarter of the board at a time.
     */
    private static final int ARROW_BEFORE_CORNER = 7;

    RingedBoard(Difficulty difficulty, int extraRings) {
        super(difficulty, rings(extraRings), new Cell(grid(extraRings) / 2, grid(extraRings) / 2), grid(extraRings));
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < colors.length; i++) {
            List<Leg> legs = new ArrayList<>();
            for (int r = extraRings; r >= 1; r--) {
                int side = side(r);
                int length = 4 * side;
                int arrow = Math.floorMod(length - ARROW_BEFORE_CORNER + i * side, length);
                int from = r == extraRings ? i * side : Math.floorMod(arrow + 1, length);
                legs.add(new Leg(r, from, arrow));
            }
            int crossArrow = EasyBoard.crossArrow(i);
            legs.add(new Leg(0, Math.floorMod(crossArrow + 1, EasyBoard.CROSS_LENGTH), crossArrow));
            setRoute(colors[i], legs.toArray(new Leg[0]));
        }
        EasyBoard.setLanes(this, extraRings);
    }

    /** Width of a board with {@code extraRings} rings round the cross: 17 for Medium, 19 for Hard. */
    static int grid(int extraRings) {
        return EasyBoard.GRID + 2 * extraRings;
    }

    /** Side of ring {@code ring} in squares: 16 for ring 1 (64 squares round) and 18 for ring 2 (72 squares round). */
    static int side(int ring) {
        return EasyBoard.GRID - 1 + 2 * ring;
    }

    private static List<List<Square>> rings(int extraRings) {
        List<List<Square>> rings = new ArrayList<>();
        rings.add(EasyBoard.cross(extraRings));
        for (int r = 1; r <= extraRings; r++) {
            rings.add(perimeter(r, extraRings - r, side(r)));
        }
        return rings;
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
}
