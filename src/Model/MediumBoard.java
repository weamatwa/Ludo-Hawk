package Model;

/**
 * The Medium board (FR-04 to FR-06), made by {@link MediumBoardCreator}: the Easy cross with a 64 square ring around
 * it, on a 17 x 17 grid. 4 start squares on the outer corners and 8 arrows. Every game it draws 8 protected squares,
 * 6 question squares (2 of each level) and 2 surprise squares.
 */
public final class MediumBoard extends RingedBoard {

    static final int EXTRA_RINGS = 1;
    static final int PROTECTED = 8;
    static final int QUESTIONS_PER_LEVEL = 2;
    static final int SURPRISES = 2;

    MediumBoard() {
        super(Difficulty.MEDIUM, EXTRA_RINGS);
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
