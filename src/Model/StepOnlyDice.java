package Model;

/** Easy: only the step die is rolled, and the piece moves what it shows (FR-08). */
public class StepOnlyDice implements DiceStrategy {

    private final Die stepDie;

    public StepOnlyDice(Die stepDie) {
        this.stepDie = stepDie;
    }

    @Override
    public DiceRoll roll() {
        return new DiceRoll(stepDie.roll());
    }

    @Override
    public Die stepDie() {
        return stepDie;
    }

    @Override
    public int multiplierFaces() {
        return 0;
    }

    @Override
    public String multiplierName() {
        return "";
    }
}
