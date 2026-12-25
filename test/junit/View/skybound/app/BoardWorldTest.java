package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.Cell;
import Model.Difficulty;
import Model.Game;
import Model.Player;
import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.BoardLayout;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The 3D board without a screen: clicks find the square they point at, and the models are closed and well turned. */
@DisplayName("The 3D board")
class BoardWorldTest {

    private static final double W = 1366;
    private static final double H = 768;

    @Test
    @DisplayName("a click on a point's picture finds that point again, from every side and height of the camera")
    void clickFindsTheSquare() {
        OrbitCamera camera = new OrbitCamera();
        int checked = 0;
        for (int yaw = 0; yaw < 360; yaw += 35) {
            for (int pitch = 10; pitch <= 70; pitch += 15) {
                camera.place(new Point3D(40, 0, -60), yaw, pitch, 3200);
                for (double x = 60; x < BoardWorld.CANVAS; x += 233) {
                    for (double y = 60; y < BoardWorld.CANVAS; y += 233) {
                        Point2D seen = camera.project(new Point3D(x - BoardWorld.CANVAS / 2, 0,
                                BoardWorld.CANVAS / 2 - y), W, H);
                        assertNotNull(seen);
                        Point2D back = BoardWorld.onGround(camera.transform(), seen.getX() - W / 2,
                                seen.getY() - H / 2, H);
                        assertNotNull(back);
                        assertEquals(x, back.getX(), 0.01);
                        assertEquals(y, back.getY(), 0.01);
                        checked++;
                    }
                }
            }
        }
        assertTrue(checked > 1000);
    }

    @Test
    @DisplayName("a click on the sky is no square")
    void sky() {
        OrbitCamera camera = new OrbitCamera();
        camera.place(Point3D.ZERO, 0, 5, 3000);
        assertNull(BoardWorld.onGround(camera.transform(), 0, -H / 2, H));
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("every square of the track has a tile, and the four openings have none")
    void tiles(Difficulty level) {
        Game game = new Game(level, List.of(new Player("A", PlayerColor.GREEN), new Player("B", PlayerColor.RED)));
        game.start();
        var board = game.getBoard();
        BoardLayout layout = new BoardLayout(board, 0, 0, BoardWorld.SIDE);
        for (PlayerColor c : PlayerColor.values()) {
            for (int s = 0; s <= board.stepsToFinish(c); s++) {
                Cell cell = board.cellAt(c, s);
                assertTrue(!BoardWorld.inOpening(layout, cell.row(), cell.col()), c + " " + s);
            }
        }
        int open = 0;
        for (int r = 0; r < layout.grid(); r++) {
            for (int c = 0; c < layout.grid(); c++) {
                open += BoardWorld.inOpening(layout, r, c) ? 1 : 0;
            }
        }
        assertEquals(4 * 36, open);
    }

    @Test
    @DisplayName("every face of a turned figure looks outward")
    void figureFaces() {
        double[][] rings = {{0, 0}, {1, 0}, {0.6, 1}, {0.8, 1.5}, {0, 2}};
        MeshView v = Pawn3D.turned(rings, 12, false, new PhongMaterial());
        TriangleMesh m = (TriangleMesh) v.getMesh();
        for (int f = 0; f < m.getFaces().size(); f += 6) {
            Point3D a = point(m, m.getFaces().get(f));
            Point3D b = point(m, m.getFaces().get(f + 2));
            Point3D c = point(m, m.getFaces().get(f + 4));
            Point3D out = c.subtract(a).crossProduct(b.subtract(a));
            assertTrue(out.magnitude() > 1e-9, "an empty face");
            Point3D middle = a.add(b).add(c).multiply(1 / 3.0);
            assertTrue(sign(out, middle) == sign(first(m), firstMiddle(m)), "face " + f / 6);
        }
    }

    /** Away from the axis, or for the flat ends away from the figure's middle. */
    private static int sign(Point3D normal, Point3D at) {
        Point3D from = at.subtract(0, -0.75, 0);
        double side = normal.getX() * at.getX() + normal.getZ() * at.getZ();
        return (int) Math.signum(Math.abs(side) > 1e-6 ? side : normal.getY() * from.getY());
    }

    private static Point3D first(TriangleMesh m) {
        Point3D a = point(m, m.getFaces().get(0));
        return point(m, m.getFaces().get(4)).subtract(a).crossProduct(point(m, m.getFaces().get(2)).subtract(a));
    }

    private static Point3D firstMiddle(TriangleMesh m) {
        return point(m, m.getFaces().get(0)).add(point(m, m.getFaces().get(2))).add(point(m, m.getFaces().get(4)))
                .multiply(1 / 3.0);
    }

    private static Point3D point(TriangleMesh m, int i) {
        return new Point3D(m.getPoints().get(3 * i), m.getPoints().get(3 * i + 1), m.getPoints().get(3 * i + 2));
    }

    @Test
    @DisplayName("a large screen gets a limited 3D picture, a small one a full one")
    void detail() {
        assertEquals(1, BoardWorld.detail(1366, 768, ArtKit.Quality.HIGH));
        assertEquals(1_500_000, 3840 * 2160 * Math.pow(BoardWorld.detail(3840, 2160, ArtKit.Quality.HIGH), 2), 1);
        assertEquals(0.7, BoardWorld.detail(1366, 768, ArtKit.Quality.LOW));
    }

    @Test
    @DisplayName("the head of each player's figure is the player's own sign, and all four are as high")
    void signs() {
        java.util.Map<PlayerColor, Integer> corners = new java.util.EnumMap<>(PlayerColor.class);
        for (PlayerColor c : PlayerColor.values()) {
            MeshView v = Pawn3D.sign(c, new PhongMaterial());
            var points = ((TriangleMesh) v.getMesh()).getPoints();
            double top = 0;
            java.util.Set<String> different = new java.util.HashSet<>();
            for (int i = 0; i < points.size(); i += 3) {
                top = Math.max(top, -points.get(i + 1));
                different.add(Math.round(points.get(i) * 1000) + " " + Math.round(points.get(i + 1) * 1000) + " "
                        + Math.round(points.get(i + 2) * 1000));
            }
            assertEquals(Pawn3D.HEIGHT, top, 0.05, c.name());
            corners.put(c, different.size());
        }
        assertEquals(6, corners.get(PlayerColor.GREEN), "a diamond has six corners");
        assertEquals(5, corners.get(PlayerColor.YELLOW), "a pyramid: three corners, the tip, the middle of its foot");
        assertEquals(10, corners.get(PlayerColor.RED), "a cube: eight corners, the middles of its top and foot");
        assertTrue(corners.get(PlayerColor.BLUE) > 100, "a ball is round");
    }
}
