package Model;

import java.util.List;
import java.util.Random;

/**
 * Builds the Easy board (FR-04, FR-06): the 52 square cross on a 15 x 15 grid, a start square for each color on the
 * cross, one arrow per color into its lane, and 4 protected squares. No question or surprise squares.
 */
public final class EasyBoardCreator extends BoardCreator {

    static final int PROTECTED = 4;

    @Override
    public Difficulty getDifficulty() {
        return Difficulty.EASY;
    }

    @Override
    protected Board createBoard(Random random) {
        List<Square> track = cross(0);
        Board board = new Board(Difficulty.EASY, List.of(track), new Cell(7, 7), CROSS_GRID);
        int quarter = track.size() / 4;
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < colors.length; i++) {
            int start = i * quarter;
            board.setRoute(colors[i], new Board.Leg(0, start, Math.floorMod(start - 2, track.size())));
        }
        setLanes(board, 0);
        placeSpecialSquares(board, random, PROTECTED, 0, 0);
        return board;
    }
}
