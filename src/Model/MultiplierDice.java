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

    @Override
    public DiceRoll roll() {
        return new DiceRoll(stepDie.roll(), multiplierDie.roll());
    }

    @Override
    public final int multiplierFaces() {
        return faces;
    }
}
