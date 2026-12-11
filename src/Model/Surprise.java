package Model;

/** The six events a surprise square can give, each with its chance in percent (FR-33). */
public enum Surprise {
    /** The piece goes straight to the finish (FR-34). */
    GO_TO_FINISH(10),
    /** The player picks an opponent's piece, which goes back half a step die roll (FR-35). */
    MOVE_OPPONENT_BACK(10),
    /** The piece goes back to its castle. */
    BACK_TO_CASTLE(10),
    /** The piece goes back 3 squares. */
    BACK_THREE(30),
    /** The player loses a turn (FR-36). */
    LOSE_TURN(30),
    /** The player rolls the step die and the UltraBoost die at once (FR-37). */
    ULTRA_BOOST_ROLL(10);

    /** A draw is a number from 0 to one less than this. */
    static final int DRAWS = 100;

    private final int chance;

    Surprise(int chance) {
        this.chance = chance;
    }

    /** Out of 100 draws, how many give this surprise. */
    public int chance() {
        return chance;
    }

    /**
     * The surprise for a drawn number. The numbers 0 to 99 are shared out in the order above: 0 to 9 is the finish,
     * 10 to 19 moves an opponent, and so on.
     *
     * @throws IllegalArgumentException if {@code draw} isn't 0 to 99
     */
    static Surprise forDraw(int draw) {
        if (draw >= 0) {
            int end = 0;
            for (Surprise s : values()) {
                end += s.chance;
                if (draw < end) {
                    return s;
                }
            }
        }
        throw new IllegalArgumentException("a draw is 0 to " + (DRAWS - 1) + ", got " + draw);
    }

    /**
     * Half of a step die roll, rounded up: 5 gives 3 squares (FR-35).
     *
     * @throws IllegalArgumentException if {@code rolled} isn't on the step die
     */
    static int halfOf(int rolled) {
        if (rolled < 1 || rolled > StepDie.FACES) {
            throw new IllegalArgumentException("the step die shows 1 to " + StepDie.FACES + ", got " + rolled);
        }
        return (rolled + 1) / 2;
    }
}
