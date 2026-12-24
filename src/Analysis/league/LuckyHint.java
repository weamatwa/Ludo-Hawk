package Analysis.league;

import Model.Question;

/** Picks the wrong answer a Lucky Hint takes away. */
public final class LuckyHint {

    private LuckyHint() {
    }

    /** One of the wrong answers' places; the same one every time for the same question and seed. */
    public static int wrongAnswer(Question q, long seed) {
        int n = q.answers().size();
        int skip = (int) Math.floorMod(seed * 0x9E3779B97F4A7C15L >>> 32, (long) (n - 1));
        return (q.correctAnswer() + 1 + skip) % n;
    }
}
