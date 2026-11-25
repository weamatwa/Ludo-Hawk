package Model;

import java.util.Random;

/** A die showing a whole number from 1 to {@code faces}, each equally likely. Used for the step, Boost and UltraBoost dice. */
public class FairDie implements Die {

    private final int faces;
    private final Random random;

    public FairDie(int faces, Random random) {
        if (faces < 1) {
            throw new IllegalArgumentException("a die needs at least one face, got " + faces);
        }
        this.faces = faces;
        this.random = random;
    }

    @Override
    public int roll() {
        return random.nextInt(faces) + 1;
    }

    @Override
    public int faces() {
        return faces;
    }
}
