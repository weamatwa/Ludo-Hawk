package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.geometry.Point3D;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The board coming in on the menu. */
class OrbitArrivalTest {

    @Test
    @DisplayName("the board comes nearer all the time and ends exactly where it stands without an entrance")
    void arrives() {
        OrbitCamera still = new OrbitCamera();
        OrbitCamera moving = new OrbitCamera();
        for (OrbitCamera c : new OrbitCamera[]{still, moving}) {
            c.place(Point3D.ZERO, 28, 30, 4000);
        }
        double before = Double.MAX_VALUE;
        for (int i = 100; i >= 0; i--) {
            double away = moving.arrive(i / 100.0);
            moving.tick(0, 0.28, away);
            double depth = moving.depth(Point3D.ZERO);
            assertTrue(depth < before, "nearer at " + i);
            before = depth;
        }
        still.tick(0, 0.28, 0);
        assertEquals(still.depth(new Point3D(100, 5, 300)), moving.depth(new Point3D(100, 5, 300)), 1e-6);
        assertEquals(still.project(new Point3D(100, 5, 300), 800, 600), moving.project(new Point3D(100, 5, 300), 800, 600));
    }
}
