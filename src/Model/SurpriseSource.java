package Model;

import java.util.Random;

/**
 * Where a game's surprises come from. The real game draws them by chance; a test passes in the surprise it needs
 * (NFR-10), the same way it passes in a fixed {@link Die}.
 */
@FunctionalInterface
public interface SurpriseSource {

    /** The surprise for a piece that has just landed on a surprise square. Never null. */
    Surprise draw();

    /** Draws each surprise by its chance (FR-33). */
    static SurpriseSource random(Random random) {
        return () -> Surprise.forDraw(random.nextInt(Surprise.DRAWS));
    }
}
