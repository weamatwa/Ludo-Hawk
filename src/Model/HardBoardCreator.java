package Model;

import java.util.Random;

/**
 * Builds the Hard board (FR-04, FR-05, FR-06): the Easy cross with a 64 square ring and a 72 square ring around it,
 * on a 19 x 19 grid. 4 start squares (one per player, on the outer corner next to its castle), 12 arrows,
 * 12 protected squares, 9 question squares (3 of each level) and 3 surprise squares.
 */
public final class HardBoardCreator extends BoardCreator {

    static final int EXTRA_RINGS = 2;
    static final int PROTECTED = 12;
    static final int QUESTIONS_PER_LEVEL = 3;
    static final int SURPRISES = 3;

    @Override
    public Difficulty getDifficulty() {
        return Difficulty.HARD;
    }

    @Override
    protected Board createBoard(Random random) {
        Board board = ringedBoard(Difficulty.HARD, EXTRA_RINGS);
        placeSpecialSquares(board, random, PROTECTED, QUESTIONS_PER_LEVEL, SURPRISES);
        return board;
    }
}
