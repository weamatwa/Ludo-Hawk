package Model;

/**
 * Medium and Hard: the step die is rolled together with a multiplier die (FR-09). The two levels differ only in how
 * many faces the multiplier die has, so the rolling lives here and {@link BoostDice} and {@link UltraBoostDice}
 * just fix the die.
 */
public abstract class MultiplierDice implements DiceStrategy {

    private final Die stepDie;
    private final Die multiplierDie;
    private final int faces;

    protected MultiplierDice(Die stepDie, Die multiplierDie, int faces) {
        if (multiplierDie.faces() != faces) {
            throw new IllegalArgumentException(getClass().getSimpleName() + " needs a die with " + faces
                    + " faces, got " + multiplierDie.faces());
        }
        this.stepDie = stepDie;
        this.multiplierDie = multiplierDie;
        this.faces = faces;
    }

    /**
     * Rolls the step die and the multiplier die. The multiplier must be one of this die's own faces (1 to 3 for
     * Boost, 1 to 6 for UltraBoost, FR-09). A fair die always is; anything else is refused, so a 3-sided Boost die
     * can't hand out a 5, and a 0 can't pass for the "no multiplier" of Easy.
     *
     * @throws IllegalArgumentException if the multiplier die shows a value outside 1 to its faces
     */
    @Override
    public DiceRoll roll() {
        int step = stepDie.roll();
        int multiplier = multiplierDie.roll();
        if (multiplier < 1 || multiplier > faces) {
            throw new IllegalArgumentException(getClass().getSimpleName() + " die result out of range 1 to " + faces
                    + ": " + multiplier);
        }
        return new DiceRoll(step, multiplier);
    }

    @Override
    public final Die stepDie() {
        return stepDie;
    }

    @Override
    public final int multiplierFaces() {
        return faces;
    }
}
