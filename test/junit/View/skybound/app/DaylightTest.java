package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The time of day follows the race. */
class DaylightTest {

    @Test
    @DisplayName("morning at the start, sunset on the way, gold for the last steps")
    void times() {
        assertEquals(Daylight.MORNING, Daylight.at(0));
        assertEquals(Daylight.MORNING, Daylight.at(0.3));
        assertEquals(new Daylight(1, 0), Daylight.at(0.75));
        assertEquals(new Daylight(1, 1), Daylight.at(1));
    }

    @Test
    @DisplayName("the day only goes forward as the leader does, without jumps")
    void forward() {
        Daylight before = Daylight.at(0);
        for (double way = 0; way <= 1; way += 0.01) {
            Daylight now = Daylight.at(way);
            assertTrue(now.sunset() >= before.sunset() && now.gold() >= before.gold());
            assertTrue(now.sunset() - before.sunset() < 0.06 && now.gold() - before.gold() < 0.12, "at " + way);
            before = now;
        }
    }
}
