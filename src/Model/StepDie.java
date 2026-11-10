package Model;

import java.util.Random;

/** The regular step die: a whole number from 1 to 6, each equally likely (FR-08). */
public class StepDie implements Die {

    public static final int FACES = 6;

    private final Random random;

    public StepDie() {
        this(new Random());
    }

    public StepDie(Random random) {
        this.random = random;
    }

    @Override
    public int roll() {
        return random.nextInt(FACES) + 1;
    }

    @Override
    public int faces() {
        return FACES;
    }
}
