package View.skybound.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** How new things on an island grow. */
class IslandGardenTest {

    @Test
    @DisplayName("it starts at almost nothing, goes a little too far, and ends at exactly full size")
    void grows() {
        assertTrue(IslandGarden.grown(0) < 0.01 && IslandGarden.grown(0) > 0, "never zero: a flat model has no inverse");
        double most = 0;
        double before = 0;
        for (double k = 0; k <= 1; k += 0.01) {
            double s = IslandGarden.grown(k);
            assertTrue(Math.abs(s - before) < 0.06, "no jump at " + k);
            most = Math.max(most, s);
            before = s;
        }
        assertTrue(most > 1.02 && most < 1.2, "" + most);
        assertEquals(1, IslandGarden.grown(1), 1e-9);
        assertEquals(1, IslandGarden.grown(5), 1e-9);
    }
}
