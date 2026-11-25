package Model;

import java.util.Random;

/** The regular step die: a whole number from 1 to 6, each equally likely (FR-08). Every level rolls it. */
public class StepDie extends FairDie {

    public static final int FACES = 6;

    public StepDie() {
        this(new Random());
    }

    public StepDie(Random random) {
        super(FACES, random);
    }
}
