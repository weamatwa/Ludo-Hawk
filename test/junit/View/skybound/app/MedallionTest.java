package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.PlayerColor;
import View.skybound.art.Look;
import View.skybound.art.SkyboundArt;
import java.util.List;
import javafx.geometry.Point3D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The medallion on the front of a pawn, without a screen. */
@DisplayName("Medallion")
class MedallionTest {

    private final SkyboundArt art = new SkyboundArt();

    /** The scene's points of one part of a medallion; the viewer is at negative z, up is negative y. */
    private static List<Point3D> points(Group medallion, int part) {
        TriangleMesh m = (TriangleMesh) ((MeshView) medallion.getChildren().get(part)).getMesh();
        return java.util.stream.IntStream.range(0, m.getPoints().size() / 3).mapToObj(i -> medallion.localToParent(
                new Point3D(m.getPoints().get(3 * i), m.getPoints().get(3 * i + 1), m.getPoints().get(3 * i + 2))))
                .toList();
    }

    private static Group model(double push) {
        return Medallion.model(new PhongMaterial(Color.GOLD), new PhongMaterial(Color.WHITE), push);
    }

    @Test
    @DisplayName("it faces the viewer and up, under the sign and over the ground, however far it is pushed out")
    void place() {
        for (double push : new double[]{0, Medallion.FURTHEST}) {
            List<Point3D> face = points(model(push), 1);
            Point3D normal = face.get(1).subtract(face.get(0)).crossProduct(face.get(8).subtract(face.get(0)));
            assertTrue(normal.getZ() * Math.signum(normal.getY()) > 0, "leans back");
            assertTrue(face.get(0).getZ() < -0.9, "on the front");
            assertEquals(0, face.get(0).getX(), 1e-6);
            for (Point3D p : face) {
                assertTrue(-p.getY() > 0.3 && -p.getY() < 1.75, "between the foot and the sign: " + p);
            }
        }
    }

    @Test
    @DisplayName("its arm starts inside the body, so it never floats")
    void attached() {
        for (double push : new double[]{0, Medallion.FURTHEST}) {
            Point3D root = points(model(push), 0).get(0);
            assertTrue(Math.hypot(root.getX(), root.getZ()) < 0.75 && -root.getY() > 0.2, root.toString());
        }
    }

    @ParameterizedTest
    @EnumSource(value = Look.Style.class, names = "PLAIN", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("a wide body pushes it out, but only a little")
    void push(Look.Style style) {
        double push = Medallion.push(PawnSkin.body(art.palette().player(PlayerColor.RED), style));
        assertTrue(push >= 0 && push < Medallion.FURTHEST, style + " " + push);
        MeshView spike = Pawn3D.turned(new double[][]{{1.2, 0.5}, {1.2, 1.2}}, 36, false, null);
        assertTrue(Medallion.push(List.of(spike)) > 0.1);
    }

    @Test
    @DisplayName("without a symbol, or with one that is unknown, the pawn is as before; the models are shared")
    void none() {
        for (String s : new String[]{"", "hat"}) {
            List<Node> parts = Pawn3D.of(art, PlayerColor.RED, Look.Style.PLAIN, s).getChildren();
            assertEquals(4, parts.size());
        }
        for (int part = 0; part < 2; part++) {
            assertSame(((MeshView) model(0).getChildren().get(part)).getMesh(),
                    ((MeshView) model(0.2).getChildren().get(part)).getMesh());
        }
    }
}
