package Model;

/** Result of one roll. On the easy level the steps are just the step die. */
public record DiceRoll(int step) {

    public DiceRoll {
        if (step < 1 || step > StepDie.FACES) {
            throw new IllegalArgumentException("step die result out of range: " + step);
        }
    }

    /** How far the chosen piece moves. */
    public int steps() {
        return step;
    }

    public boolean isSix() {
        return step == StepDie.FACES;
    }
}
