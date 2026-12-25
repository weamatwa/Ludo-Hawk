package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.PlayerColor;
import View.skybound.art.Look;
import View.skybound.art.PieceSkin;
import View.skybound.art.SkyboundArt;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The bought pawns, without a screen: the same size as the plain ones, and still in their player's colour. */
@DisplayName("Pawn styles")
class PawnSkinTest {

    private final SkyboundArt art = new SkyboundArt();

    private static TriangleMesh mesh(Node n) {
        return (TriangleMesh) ((MeshView) n).getMesh();
    }

    private static double top(Node n) {
        double top = 0;
        for (int i = 1; i < mesh(n).getPoints().size(); i += 3) {
            top = Math.max(top, -mesh(n).getPoints().get(i));
        }
        return top;
    }

    @ParameterizedTest
    @EnumSource(Look.Style.class)
    @DisplayName("height, foot, collar and sign stay; the body ends under the collar and stays near the foot")
    void size(Look.Style style) {
        for (PlayerColor c : PlayerColor.values()) {
            Group plain = Pawn3D.of(art, c, Look.Style.PLAIN);
            Group g = Pawn3D.of(art, c, style);
            List<Node> parts = g.getChildren();
            int n = parts.size();
            assertEquals(Pawn3D.HEIGHT, parts.stream().mapToDouble(PawnSkinTest::top).max().orElse(0), 0.05);
            int[][] same = {{0, 0}, {n - 2, 2}, {n - 1, 3}};
            for (int[] s : same) {
                assertEquals(mesh(plain.getChildren().get(s[1])).getPoints().size(),
                        mesh(parts.get(s[0])).getPoints().size());
                assertEquals(top(plain.getChildren().get(s[1])), top(parts.get(s[0])), 1e-6);
            }
            for (Node body : parts.subList(1, n - 2)) {
                assertTrue(top(body) <= 1.70, "over the collar");
                for (int i = 0; i < mesh(body).getPoints().size(); i += 3) {
                    assertTrue(Math.hypot(mesh(body).getPoints().get(i), mesh(body).getPoints().get(i + 2)) < 1.3);
                }
            }
        }
    }

    @Test
    @DisplayName("the plain pawn is its four parts as before: foot, body, collar, sign")
    void plain() {
        Group g = Pawn3D.of(art, PlayerColor.RED);
        assertEquals(4, g.getChildren().size());
        assertEquals(7 * 36 * 3, mesh(g.getChildren().get(1)).getPoints().size());
    }

    @Test
    @DisplayName("pawns of a style share one model, and pawns of a colour one surface")
    void shared() {
        MeshView red = (MeshView) Pawn3D.of(art, PlayerColor.RED, Look.Style.SKYBORN).getChildren().get(1);
        MeshView too = (MeshView) Pawn3D.of(art, PlayerColor.RED, Look.Style.SKYBORN).getChildren().get(1);
        MeshView blue = (MeshView) Pawn3D.of(art, PlayerColor.BLUE, Look.Style.SKYBORN).getChildren().get(1);
        assertSame(red.getMesh(), too.getMesh());
        assertSame(red.getMesh(), blue.getMesh());
        assertSame(red.getMaterial(), too.getMaterial());
        assertNotSame(red.getMaterial(), blue.getMaterial());
    }

    @Test
    @DisplayName("every body keeps its player's hue, and players differ whatever each of them wears")
    void colours() {
        record Body(PlayerColor player, Look.Style style, Color color) { }
        List<Body> all = new ArrayList<>();
        for (PlayerColor c : PlayerColor.values()) {
            Color own = art.palette().player(c);
            for (Look.Style s : Look.Style.values()) {
                Color body = PieceSkin.body(own, s);
                assertTrue(apart(own.getHue(), body.getHue()) < 8, c + " " + s);
                assertTrue(body.getSaturation() > 0.6, c + " " + s);
                all.add(new Body(c, s, body));
            }
        }
        assertEquals(art.palette().player(PlayerColor.RED), PieceSkin.body(art.palette().player(PlayerColor.RED),
                Look.Style.PLAIN));
        assertTrue(PieceSkin.body(art.palette().player(PlayerColor.YELLOW), Look.Style.ROYAL).getBrightness() > 0.7,
                "a dark yellow is brown");
        for (Body a : all) {
            for (Body b : all) {
                assertTrue(a.player == b.player || apart(a.color.getHue(), b.color.getHue()) > 30, a + " " + b);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(value = Look.Style.class, names = {"FROZEN", "CELESTIAL", "EMBER", "EMERALD"})
    @DisplayName("the later sets are one shared model with one surface each, on the board and in the Hawk Cam")
    void laterSets(Look.Style style) {
        Color own = art.palette().player(PlayerColor.BLUE);
        MeshView body = PawnSkin.body(own, style).get(0);
        assertEquals(1, PawnSkin.body(own, style).size());
        assertSame(mesh(body), mesh(PawnSkin.body(art.palette().player(PlayerColor.RED), style).get(0)));
        assertSame(body.getMaterial(), PawnSkin.body(own, style).get(0).getMaterial());
        MeshView round = PawnSkin.round(own, style).get(0);
        assertSame(mesh(round), mesh(PawnSkin.round(own, style).get(0)));
        assertSame(body.getMaterial(), round.getMaterial());
        assertEquals(PawnSkin.ROUND_HEIGHT, top(round), 0.03);
        for (TriangleMesh m : List.of(mesh(body), mesh(round))) {
            int faces = m.getFaces().size() / 6;
            assertTrue(faces < 6500, faces + " faces");
            assertEquals(faces, m.getFaceSmoothingGroups().size());
            for (int i = 0; i < m.getFaces().size(); i += 2) {
                assertTrue(m.getFaces().get(i) >= 0 && m.getFaces().get(i) < m.getPoints().size() / 3);
                assertTrue(m.getFaces().get(i + 1) >= 0 && m.getFaces().get(i + 1) < PawnForms.TONES);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(value = Look.Style.class, names = {"FROZEN", "CELESTIAL", "EMBER", "EMERALD"})
    @DisplayName("nothing sticks out in front, where a medallion may sit")
    void calmFront(Look.Style style) {
        TriangleMesh m = mesh(PawnSkin.body(art.palette().player(PlayerColor.BLUE), style).get(0));
        for (int i = 0; i < m.getPoints().size(); i += 3) {
            double height = -m.getPoints().get(i + 1);
            if (Math.abs(m.getPoints().get(i)) < 0.25 && height > 0.75 && height < 1.2) {
                assertTrue(m.getPoints().get(i + 2) > -0.80, "at " + height + ": " + m.getPoints().get(i + 2));
            }
        }
    }

    @Test
    @DisplayName("the colours of the later sets stay the player's, and no yellow in them is brown")
    void ramps() {
        for (Look.Style s : List.of(Look.Style.FROZEN, Look.Style.CELESTIAL, Look.Style.EMBER, Look.Style.EMERALD)) {
            for (PlayerColor c : PlayerColor.values()) {
                Color own = art.palette().player(c);
                Color[] ramp = PieceSkin.ramp(own, s);
                assertEquals(PawnForms.TONES, ramp.length);
                for (int i = 0; i < ramp.length; i++) {
                    boolean stone = s == Look.Style.EMBER && i < 7;
                    boolean star = s == Look.Style.CELESTIAL && i == ramp.length - 1;
                    assertTrue(stone || star || apart(own.getHue(), ramp[i].getHue()) < 12, c + " " + s + " " + i);
                }
                Color glow = PieceSkin.body(own, Look.Style.EMBER);
                assertTrue(glow.getBrightness() > 0.6, "a dull glow on " + c);
            }
            Color yellow = PieceSkin.body(art.palette().player(PlayerColor.YELLOW), s);
            assertTrue(yellow.getBrightness() > 0.7, s + " yellow is brown");
        }
    }

    private static double apart(double a, double b) {
        double d = Math.abs(a - b);
        return Math.min(d, 360 - d);
    }
}
