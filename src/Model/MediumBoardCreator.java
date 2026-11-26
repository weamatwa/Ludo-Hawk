package Model;

import java.util.Random;

/**
 * Builds the Medium board (FR-04, FR-05, FR-06): the Easy cross with a 64 square ring around it, on a 17 x 17 grid.
 * 4 start squares (one per player, on the corner next to its castle), 8 arrows, 8 protected squares, 6 question
 * squares (2 of each level) and 2 surprise squares.
 */
public final class MediumBoardCreator extends BoardCreator {

    static final int EXTRA_RINGS = 1;
    static final int PROTECTED = 8;
    static final int QUESTIONS_PER_LEVEL = 2;
    static final int SURPRISES = 2;

    @Override
    public Difficulty getDifficulty() {
        return Difficulty.MEDIUM;
    }

    @Override
    protected Board createBoard(Random random) {
        Board board = ringedBoard(Difficulty.MEDIUM, EXTRA_RINGS);
        placeSpecialSquares(board, random, PROTECTED, QUESTIONS_PER_LEVEL, SURPRISES);
        return board;
    }
}
