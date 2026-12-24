package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The socket projection that puts the pieces on the 3D islands. */
class IslandProjectionTest {

    @Test
    @DisplayName("on the z = 0 plane the projection is one pixel per unit")
    void planeIsIdentity() {
        for (double x : new double[]{0, 300, 912}) {
            Point2D p = IslandStage3D.project(new Point3D(x, 210, 0), 1000, 700);
            assertEquals(x, p.getX(), 1e-9);
            assertEquals(210, p.getY(), 1e-9);
        }
    }

    @Test
    @DisplayName("nearer the eye a point moves away from the centre, farther away it moves toward it")
    void depth() {
        Point3D near = new Point3D(900, 600, -150);
        Point3D far = new Point3D(900, 600, 150);
        Point2D n = IslandStage3D.project(near, 1000, 700);
        Point2D f = IslandStage3D.project(far, 1000, 700);
        assertTrue(n.getX() > 900 && n.getY() > 600);
        assertTrue(f.getX() < 900 && f.getY() < 600);
        // the centre of the view never moves
        Point2D c = IslandStage3D.project(new Point3D(500, 350, -400), 1000, 700);
        assertEquals(500, c.getX(), 1e-9);
        assertEquals(350, c.getY(), 1e-9);
    }
}
