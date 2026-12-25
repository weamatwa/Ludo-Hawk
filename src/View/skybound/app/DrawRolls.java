package View.skybound.app;

import java.util.Random;

/**
 * The dice of the opening draw. The model has already chosen who starts; these values only tell it, so the starter
 * always has the single highest one.
 */
public final class DrawRolls {

    private static final int FACES = 6;

    private DrawRolls() {
    }

    /**
     * One value from 1 to 6 for each player; the same input always gives the same values.
     *
     * @param starter the place of the player who starts, from 0
     */
    public static int[] of(int players, int starter, long seed) {
        if (players < 1 || starter < 0 || starter >= players) {
            throw new IllegalArgumentException("starter " + starter + " of " + players);
        }
        Random dice = new Random(seed);
        int[] values = new int[players];
        int best;
        do {
            for (int i = 0; i < players; i++) {
                values[i] = 1 + dice.nextInt(FACES);
            }
            best = single(values);
        } while (best < 0);
        int highest = values[best];
        values[best] = values[starter];
        values[starter] = highest;
        return values;
    }

    /** The place of the highest value, or -1 when two players share it. */
    private static int single(int[] values) {
        int best = 0;
        boolean shared = false;
        for (int i = 1; i < values.length; i++) {
            if (values[i] > values[best]) {
                best = i;
                shared = false;
            } else if (values[i] == values[best]) {
                shared = true;
            }
        }
        return shared ? -1 : best;
    }
}
