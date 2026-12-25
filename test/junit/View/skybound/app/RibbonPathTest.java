package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The ribbon's shape and the camera around it. */
class RibbonPathTest {

    private static List<Integer> rolls(RibbonPath p) {
        return p.knots().stream().map(RibbonPath.Knot::roll).toList();
    }

    @Test
    @DisplayName("a capture stays a sharp drop: the values just before and just after it are both kept")
    void sharpDrop() {
        RibbonPath p = new RibbonPath(List.of(0.0, 0.2, 0.2, 0.5, 0.5, 0.5, 0.1, 0.1), 8, -1);
        assertTrue(rolls(p).containsAll(List.of(5, 6)), rolls(p).toString());
        assertEquals(0.5, p.value(5));
        assertEquals(0.1, p.value(6));
    }

    @Test
    @DisplayName("a long wait stays flat instead of turning into a slow climb")
    void waitIsFlat() {
        List<Double> v = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            v.add(i < 30 ? 0.0 : 0.3);
        }
        RibbonPath p = new RibbonPath(v, 8, -1);
        assertEquals(0, p.value(20), 1e-12);
        assertEquals(0.3, p.value(30), 1e-12);
    }

    @Test
    @DisplayName("the first and last rolls and the wanted roll always have a point; empty and tiny games don't fail")
    void edges() {
        RibbonPath p = new RibbonPath(List.of(0.0, 0.1, 0.2, 0.2, 0.2, 0.3, 0.3), 8, 4);
        assertTrue(rolls(p).containsAll(List.of(0, 4, 6)));
        assertEquals(-RibbonPath.LENGTH / 2, p.x(0), 1e-9);
        assertEquals(RibbonPath.LENGTH / 2, p.x(6), 1e-9);
        assertEquals(1, new RibbonPath(List.of(0.4), 8, 0).knots().size());
        assertEquals(0, new RibbonPath(List.of(), 8, -1).knots().size());
    }

    @Test
    @DisplayName("the camera shows its target in the middle, higher things higher, and later rolls to the right")
    void camera() {
        OrbitCamera c = new OrbitCamera();
        c.place(new Point3D(10, -20, 30), -28, 16, 3000);
        Point2D mid = c.project(new Point3D(10, -20, 30), 1000, 600);
        assertEquals(500, mid.getX(), 1e-6);
        assertEquals(300, mid.getY(), 1e-6);
        assertTrue(c.project(new Point3D(10, -220, 30), 1000, 600).getY() < 300);
        assertTrue(c.project(new Point3D(210, -20, 30), 1000, 600).getX() > 500);
        // seen from above: what is farther away stands higher in the picture
        assertTrue(c.project(new Point3D(10, -20, 430), 1000, 600).getY() < 300);
        assertEquals(null, c.project(new Point3D(10, -20, -9000), 1000, 600), "behind the viewer");
    }

    @Test
    @DisplayName("the camera never goes under the sky, over the top, too near or too far")
    void limits() {
        OrbitCamera c = new OrbitCamera();
        c.turn(5000, 5000);
        c.zoom(1000);
        assertTrue(c.wantedPitch() <= OrbitCamera.HIGHEST && c.wantedDistance() <= OrbitCamera.FARTHEST);
        c.turn(0, -9000);
        c.zoom(-1000);
        assertTrue(c.wantedPitch() >= OrbitCamera.LOWEST && c.wantedDistance() >= OrbitCamera.NEAREST);
    }
}
