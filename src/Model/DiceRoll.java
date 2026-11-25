package Model;

/**
 * Result of one roll: the step die, plus the Boost or UltraBoost die on Medium and Hard.
 * {@code multiplier} is {@link #NO_MULTIPLIER} on Easy, where only the step die is rolled.
 */
public record DiceRoll(int step, int multiplier) {

    /** Easy rolls no multiplier die. */
    public static final int NO_MULTIPLIER = 0;

    /** The biggest multiplier die is UltraBoost, 1 to 6. */
    public static final int MAX_MULTIPLIER = UltraBoostDice.FACES;

    public DiceRoll {
        if (step < 1 || step > StepDie.FACES) {
            throw new IllegalArgumentException("step die result out of range: " + step);
        }
        if (multiplier < NO_MULTIPLIER || multiplier > MAX_MULTIPLIER) {
            throw new IllegalArgumentException("multiplier die result out of range: " + multiplier);
        }
    }

    /** A roll of the step die only, as on Easy. */
    public DiceRoll(int step) {
        this(step, NO_MULTIPLIER);
    }

    public boolean hasMultiplier() {
        return multiplier != NO_MULTIPLIER;
    }

    /**
     * How far the chosen piece moves. With a multiplier die showing N the piece moves the step die times N - 1
     * (FR-09): a 4 with Boost 3 is 8 steps, and a multiplier of 1 gives 0 steps, so no piece can walk.
     */
    public int steps() {
        return hasMultiplier() ? step * (multiplier - 1) : step;
    }

    /**
     * Only the step die counts for a 6: it brings a piece out of the castle, gives another roll and counts towards
     * three 6s in a row, whatever the multiplier die shows (FR-10, FR-11; course answers 45 and 97).
     */
    public boolean isSix() {
        return step == StepDie.FACES;
    }
}
