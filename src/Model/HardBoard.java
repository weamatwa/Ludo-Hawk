package Model;

/**
 * The Hard board (FR-04 to FR-06), made by {@link HardBoardCreator}: the Easy cross with a 64 square ring and a
 * 72 square ring around it, on a 19 x 19 grid. 4 start squares on the outer corners and 12 arrows. Every game it
 * draws 12 protected squares, 9 question squares (3 of each level) and 3 surprise squares.
 */
public final class HardBoard extends RingedBoard {

    static final int EXTRA_RINGS = 2;
    static final int PROTECTED = 12;
    static final int QUESTIONS_PER_LEVEL = 3;
    static final int SURPRISES = 3;

    HardBoard() {
        super(Difficulty.HARD, EXTRA_RINGS);
    }

    @Override
    public int getProtectedCount() {
        return PROTECTED;
    }

    @Override
    public int getQuestionsPerLevel() {
        return QUESTIONS_PER_LEVEL;
    }

    @Override
    public int getSurpriseCount() {
        return SURPRISES;
    }
}
