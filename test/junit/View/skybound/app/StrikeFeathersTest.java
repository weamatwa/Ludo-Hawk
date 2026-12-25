package View.skybound.app;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrikeFeathersTest {

    @Test
    @DisplayName("the same seed gives the same burst")
    void repeatable() {
        assertEquals(StrikeFeathers.burst(22, 5), StrikeFeathers.burst(22, 5));
    }

    @Test
    @DisplayName("feathers start at the cut, fly out quickly, then the air slows them")
    void flight() {
        for (StrikeFeathers.Flight f : StrikeFeathers.burst(40, 8)) {
            assertEquals(0, f.x(0), 1e-9);
            assertEquals(0, f.y(0), 1e-9);
            assertTrue(Math.abs(f.start()) <= 0.5);
            assertTrue(Math.abs(f.x(0.1)) >= Math.abs(f.x(0.6) - f.x(0.5)));
            assertTrue(Math.hypot(f.x(0.9), f.y(0.9)) < 1.6, "it stays near the band");
        }
    }

    @Test
    @DisplayName("a rolling feather never becomes a line")
    void neverALine() {
        for (StrikeFeathers.Flight f : StrikeFeathers.burst(40, 8)) {
            for (double t = 0; t < 1; t += 0.01) {
                assertTrue(Math.abs(f.broad(t)) >= 0.34 && Math.abs(f.broad(t)) <= 1);
            }
        }
    }

    @Test
    @DisplayName("the streaks of air start again without a jump")
    void windTurns() {
        assertEquals(0.25, StrikeWind.turn(3.25), 1e-9);
        assertEquals(0, StrikeWind.turn(2), 1e-9);
        assertEquals(0.75, StrikeWind.turn(-0.25), 1e-9);
    }
}
