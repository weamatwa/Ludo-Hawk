package View.skybound.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The shadow under the flat board on a computer without 3D graphics. */
class SoftShadowTest {

    @Test
    @DisplayName("the shadow starts at nothing and only gets darker towards the board, without a hard edge")
    void fades() {
        assertEquals(0, BoardPainter.shadowAt(1));
        assertEquals(0, BoardPainter.shadowAt(1.5));
        double before = 0;
        for (double d = 1; d >= 0; d -= .02) {
            double now = BoardPainter.shadowAt(d);
            assertTrue(now >= before && now - before < .04, "a jump at " + d);
            before = now;
        }
        assertTrue(before > .5 && before <= .6);
    }
}
