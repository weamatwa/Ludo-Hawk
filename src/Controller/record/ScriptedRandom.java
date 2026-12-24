package Controller.record;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * A seeded random source that can be told what its next draws are. Every die in the game rolls with
 * {@code nextInt(faces)}, so forcing the next draws pins the next roll to a chosen face. Without forced draws it is
 * exactly {@link java.util.Random} with that seed, so a game built twice from the same seed plays out the same way.
 * <p>
 * Only analysis copies of a game are ever forced (Hawk Vision tries every face on a copy). The live game's source is
 * never forced, so its dice stay fair.
 */
public final class ScriptedRandom extends java.util.Random {

    private static final long serialVersionUID = 1L;

    private final transient Deque<Integer> forced = new ArrayDeque<>();

    public ScriptedRandom(long seed) {
        super(seed);
    }

    /** The next {@code nextInt(bound)} calls return these values, in order, before the seeded sequence goes on. */
    public void force(int... values) {
        for (int v : values) {
            forced.addLast(v);
        }
    }

    /** True while forced draws are still waiting. */
    public boolean hasForced() {
        return !forced.isEmpty();
    }

    @Override
    public int nextInt(int bound) {
        if (forced != null && !forced.isEmpty()) {
            int value = forced.removeFirst();
            if (value < 0 || value >= bound) {
                throw new IllegalStateException("forced draw " + value + " is outside 0 to " + (bound - 1));
            }
            return value;
        }
        return super.nextInt(bound);
    }
}
