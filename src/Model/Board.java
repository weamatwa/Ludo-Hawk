package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The board of one game: one or more tracks (rings) plus a home lane for every color.
 * Ring 0 is the shared 52 square track in the middle. Medium adds a 64 square ring around it and Hard adds
 * a 72 square ring around that (FR-04).
 * <p>
 * Every color has a route: the squares it walks from its start square to the arrow that sends it into its lane.
 * On Easy that is part of ring 0. On the bigger boards the route starts on the outermost ring and steps one ring
 * inward at each of the color's arrows (FR-17). A piece's steps (see {@link Piece}) map onto the route like this:
 * 0 is its start square, then the route up to its last arrow, then the 6 lane squares, then the finish.
 */
public class Board {

    public static final int LANE_LENGTH = 6;

    /**
     * Part of a route: walk ring {@code ring} clockwise from square {@code from} to square {@code to}, both included.
     * {@code to} may be a smaller index than {@code from}; the walk then wraps round the ring.
     */
    record Leg(int ring, int from, int to) { }

    private final Difficulty difficulty;
    private final List<List<Square>> rings;
    private final int gridSize;
    private final Map<PlayerColor, List<Square>> routes = new EnumMap<>(PlayerColor.class);
    private final Map<PlayerColor, List<Square>> arrows = new EnumMap<>(PlayerColor.class);
    private final Map<PlayerColor, List<Cell>> lanes = new EnumMap<>(PlayerColor.class);
    private final Cell finish;

    /**
     * {@code rings} is innermost first; ring i must hold the squares whose {@link Square#getRing()} is i.
     * Easy passes a single ring.
     */
    Board(Difficulty difficulty, List<List<Square>> rings, Cell finish, int gridSize) {
        if (rings.isEmpty()) {
            throw new IllegalArgumentException("a board needs at least one track");
        }
        List<List<Square>> copy = new ArrayList<>();
        for (int r = 0; r < rings.size(); r++) {
            for (Square s : rings.get(r)) {
                if (s.getRing() != r) {
                    throw new IllegalArgumentException(s + " is listed on ring " + r);
                }
            }
            copy.add(List.copyOf(rings.get(r)));
        }
        this.difficulty = difficulty;
        this.rings = List.copyOf(copy);
        this.finish = finish;
        this.gridSize = gridSize;
    }

    /**
     * Sets a color's route from one leg per ring, outermost first. The first square of the first leg becomes the
     * color's start square, and the last square of every leg becomes one of its arrows.
     */
    void setRoute(PlayerColor color, Leg... legs) {
        if (legs.length == 0) {
            throw new IllegalArgumentException("a route needs at least one leg");
        }
        List<Square> route = new ArrayList<>();
        List<Square> colorArrows = new ArrayList<>();
        for (Leg leg : legs) {
            List<Square> ring = getRing(leg.ring());
            int length = Math.floorMod(leg.to() - leg.from(), ring.size()) + 1;
            for (int i = 0; i < length; i++) {
                route.add(ring.get(Math.floorMod(leg.from() + i, ring.size())));
            }
            colorArrows.add(ring.get(Math.floorMod(leg.to(), ring.size())));
        }
        route.get(0).mark(SquareType.START, color);
        colorArrows.forEach(a -> a.mark(SquareType.ARROW, color));
        routes.put(color, List.copyOf(route));
        arrows.put(color, List.copyOf(colorArrows));
    }

    void setLane(PlayerColor color, List<Cell> cells) {
        lanes.put(color, List.copyOf(cells));
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    /** The board is drawn on a square grid this many cells wide: 15 for Easy, more for the bigger boards. */
    public int getGridSize() {
        return gridSize;
    }

    /** How many tracks the board has: 1 on Easy, 2 on Medium, 3 on Hard. */
    public int getRingCount() {
        return rings.size();
    }

    /** The squares of one track in clockwise order. Ring 0 is the shared track in the middle. */
    public List<Square> getRing(int ring) {
        if (ring < 0 || ring >= rings.size()) {
            throw new IllegalArgumentException("no ring " + ring + " on a board with " + rings.size());
        }
        return rings.get(ring);
    }

    /** Number of squares on all tracks together. 52 on Easy. */
    public int getTrackLength() {
        int total = 0;
        for (List<Square> ring : rings) {
            total += ring.size();
        }
        return total;
    }

    /** Every square on every track, ring 0 first. On Easy this is the shared track in clockwise order. */
    public List<Square> getTrack() {
        List<Square> all = new ArrayList<>();
        rings.forEach(all::addAll);
        return Collections.unmodifiableList(all);
    }

    /** A square of the shared track (ring 0); the index wraps round. */
    public Square getSquare(int index) {
        List<Square> track = rings.get(0);
        return track.get(Math.floorMod(index, track.size()));
    }

    public Square getStartSquare(PlayerColor color) {
        return route(color).get(0);
    }

    /** The color's last arrow: the square that sends its pieces into the home lane. */
    public Square getArrowSquare(PlayerColor color) {
        List<Square> route = route(color);
        return route.get(route.size() - 1);
    }

    /** All of a color's arrows in the order its pieces reach them. Only the last one leads into the lane. */
    public List<Square> getArrowSquares(PlayerColor color) {
        route(color);
        return arrows.get(color);
    }

    /** Every track square of the color's route, from its start square to its last arrow. */
    public List<Square> getRoute(PlayerColor color) {
        return route(color);
    }

    public List<Cell> getLane(PlayerColor color) {
        return lanes.get(color);
    }

    public Cell getFinish() {
        return finish;
    }

    /** Steps from the start square to the last arrow, where the piece turns into its lane. */
    public int stepsToArrow(PlayerColor color) {
        return route(color).size() - 1;
    }

    /** Steps from the start square to the finish. */
    public int stepsToFinish(PlayerColor color) {
        return stepsToArrow(color) + LANE_LENGTH + 1;
    }

    /** The track square a piece is on, or null once it's in its lane. */
    public Square squareAt(PlayerColor color, int steps) {
        List<Square> route = route(color);
        if (steps < 0 || steps >= route.size()) {
            return null;
        }
        return route.get(steps);
    }

    /** Every square a piece passes through going from {@code from} to {@code to}, ending on the target. */
    public List<Cell> path(PlayerColor color, int from, int to) {
        List<Cell> cells = new ArrayList<>();
        for (int s = Math.max(from + 1, 0); s <= to; s++) {
            cells.add(cellAt(color, s));
        }
        return cells;
    }

    /** Last step a piece can stand on before the finish: the end of its lane. */
    public int lastLaneStep(PlayerColor color) {
        return stepsToFinish(color) - 1;
    }

    /** Where to draw a piece that has walked {@code steps}. */
    public Cell cellAt(PlayerColor color, int steps) {
        int arrow = stepsToArrow(color);
        if (steps <= arrow) {
            return squareAt(color, steps).getCell();
        }
        int lane = steps - arrow - 1;
        if (lane < LANE_LENGTH) {
            return lanes.get(color).get(lane);
        }
        return finish;
    }

    private List<Square> route(PlayerColor color) {
        List<Square> route = routes.get(color);
        if (route == null) {
            throw new IllegalStateException("no route set for " + color);
        }
        return route;
    }
}
