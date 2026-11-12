package Model;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The board of one game: the shared track plus a home lane for every color.
 * A piece's steps (see {@link Piece}) map onto it like this:
 * 0 is its start square, the track runs up to its arrow square, then the 6 lane squares, then the finish.
 */
public class Board {

    public static final int LANE_LENGTH = 6;

    private final Difficulty difficulty;
    private final List<Square> track;
    private final Map<PlayerColor, Integer> startIndex = new EnumMap<>(PlayerColor.class);
    private final Map<PlayerColor, Integer> arrowIndex = new EnumMap<>(PlayerColor.class);
    private final Map<PlayerColor, List<Cell>> lanes = new EnumMap<>(PlayerColor.class);
    private final Cell finish;

    Board(Difficulty difficulty, List<Square> track, Cell finish) {
        this.difficulty = difficulty;
        this.track = List.copyOf(track);
        this.finish = finish;
    }

    void setStart(PlayerColor color, int index) {
        startIndex.put(color, index);
        track.get(index).mark(SquareType.START, color);
    }

    void setArrow(PlayerColor color, int index) {
        arrowIndex.put(color, index);
        track.get(index).mark(SquareType.ARROW, color);
    }

    void setLane(PlayerColor color, List<Cell> cells) {
        lanes.put(color, List.copyOf(cells));
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public int getTrackLength() {
        return track.size();
    }

    public List<Square> getTrack() {
        return Collections.unmodifiableList(track);
    }

    public Square getSquare(int index) {
        return track.get(Math.floorMod(index, track.size()));
    }

    public Square getStartSquare(PlayerColor color) {
        return track.get(startIndex.get(color));
    }

    public Square getArrowSquare(PlayerColor color) {
        return track.get(arrowIndex.get(color));
    }

    public List<Cell> getLane(PlayerColor color) {
        return lanes.get(color);
    }

    public Cell getFinish() {
        return finish;
    }

    /** Steps from the start square to the arrow square, where the piece turns into its lane. */
    public int stepsToArrow(PlayerColor color) {
        return Math.floorMod(arrowIndex.get(color) - startIndex.get(color), track.size());
    }

    /** Steps from the start square to the finish. */
    public int stepsToFinish(PlayerColor color) {
        return stepsToArrow(color) + LANE_LENGTH + 1;
    }

    /** The track square a piece is on, or null once it's in its lane. */
    public Square squareAt(PlayerColor color, int steps) {
        if (steps < 0 || steps > stepsToArrow(color)) {
            return null;
        }
        return getSquare(startIndex.get(color) + steps);
    }

    /** Every square a piece passes through going from {@code from} to {@code to}, ending on the target. */
    public List<Cell> path(PlayerColor color, int from, int to) {
        List<Cell> cells = new java.util.ArrayList<>();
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
}
