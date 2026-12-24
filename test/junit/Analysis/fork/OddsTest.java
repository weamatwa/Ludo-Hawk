package Analysis.fork;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The tally: chances, margins, and when a difference is big enough to name. */
class OddsTest {

    /** {@code both} futures won by both options, {@code first} only by option 0, {@code second} only by option 1. */
    private static Odds of(int both, int first, int second, int neither) {
        Odds o = Odds.empty(2);
        o = add(o, both, true, true);
        o = add(o, first, true, false);
        o = add(o, second, false, true);
        return add(o, neither, false, false);
    }

    private static Odds add(Odds o, int times, boolean a, boolean b) {
        for (int i = 0; i < times; i++) {
            o = o.plus(new boolean[]{a, b});
        }
        return o;
    }

    @Test
    @DisplayName("chance, margin and difference follow the counts")
    void numbers() {
        Odds o = of(20, 10, 30, 40);
        assertEquals(100, o.games());
        assertEquals(0.30, o.chance(0), 1e-12);
        assertEquals(0.50, o.chance(1), 1e-12);
        assertEquals(0.20, o.gain(1), 1e-12);
        assertEquals(0.0, o.gain(0), 1e-12);
        // 1.96 * sqrt(p(1-p)/n) for p = 0.5, n = 100
        assertEquals(0.098, o.margin(1), 1e-3);
    }

    @Test
    @DisplayName("a clear better option is named, a clear worse one makes the real choice the best")
    void clear() {
        assertEquals(1, of(200, 50, 150, 600).best());
        assertEquals(0, of(200, 150, 50, 600).best());
    }

    @Test
    @DisplayName("a difference that chance explains names nobody")
    void tooClose() {
        assertEquals(-1, of(200, 95, 105, 600).best());
        assertEquals(-1, of(0, 0, 3, 7).best(), "three lucky games out of ten prove nothing");
        assertEquals(-1, Odds.empty(2).best());
    }

    @Test
    @DisplayName("no games yet: every number is defined")
    void empty() {
        Odds o = Odds.empty(3);
        for (int i = 0; i < 3; i++) {
            assertEquals(0, o.chance(i));
            assertEquals(0, o.gain(i));
            assertTrue(Double.isFinite(o.margin(i)));
        }
    }
}
