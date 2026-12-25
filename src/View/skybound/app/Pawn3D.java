package View.skybound.app;

import View.skybound.art.ArtKit;
import View.skybound.art.Look;
import View.skybound.art.SymbolArt;
import Model.PlayerColor;
import java.util.List;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;

/** A playing piece as a turned 3D figure: a metal foot, a coloured body, a metal collar and the player's
 * own sign on top as a cut stone: green a diamond, orange a pyramid, blue a ball, red a cube. The flat pieces and the
 * islands show the same signs (diamond, triangle, circle, square). */
final class Pawn3D {

    /** Height of the whole figure for a foot of radius 1. */
    static final double HEIGHT = 2.72;

    /** Radius and height of every ring, from the foot up. */
    private static final double[][] FOOT = {{0, 0}, {1.02, 0}, {1.06, 0.06}, {1.06, 0.18}, {0.98, 0.26}};
    private static final double[][] BODY = {{0.98, 0.26}, {0.90, 0.34}, {0.70, 0.52}, {0.52, 0.80}, {0.41, 1.12},
        {0.37, 1.40}, {0.40, 1.52}};
    private static final double[][] COLLAR = {{0.40, 1.52}, {0.62, 1.56}, {0.66, 1.63}, {0.62, 1.70}, {0.40, 1.74}};

    private Pawn3D() {
    }

    /** The figure standing on y = 0 with a foot of radius 1. */
    static Group of(ArtKit art, PlayerColor color) {
        return of(art, color, art.look(color).pawns(), art.look(color).symbol());
    }

    /** The same in the given style. */
    static Group of(ArtKit art, PlayerColor color, Look.Style style) {
        return of(art, color, style, "");
    }

    /** The same with a symbol on the front, see {@link Look#symbol}; the medallion is the figure's last part. */
    static Group of(ArtKit art, PlayerColor color, Look.Style style, String symbol) {
        Color own = art.palette().player(color);
        PhongMaterial metal = shiny(art.rim(color), 0.55, 30);
        Group figure = new Group(turned(FOOT, 36, false, metal));
        List<MeshView> body = style == Look.Style.PLAIN ? List.of(turned(BODY, 36, false, shiny(own, 0.2, 26)))
                : PawnSkin.body(own, style);
        figure.getChildren().addAll(body);
        figure.getChildren().addAll(turned(COLLAR, 36, false, metal),
                sign(color, shiny(own.interpolate(Color.WHITE, 0.05), 0.12, 40)));
        if (SymbolArt.known(symbol)) {
            figure.getChildren().add(Medallion.of(symbol, art.rim(color), metal, style, body));
        }
        return figure;
    }

    /** The player's sign as a solid, upright and facing as the painted one does. */
    static MeshView sign(PlayerColor color, PhongMaterial stone) {
        return switch (color) {
            case GREEN -> turned(new double[][]{{0, 1.66}, {0.70, 2.19}, {0, HEIGHT}}, 4, true, stone);
            case YELLOW -> facing(-90, turned(new double[][]{{0, 1.76}, {0.88, 1.76}, {0, HEIGHT}}, 3, true, stone));
            case RED -> facing(45, turned(new double[][]{{0, 1.74}, {0.68, 1.74}, {0.68, HEIGHT - 0.04},
                {0, HEIGHT - 0.04}}, 4, true, stone));
            case BLUE -> {
                double[][] ball = new double[13][];
                double r = (HEIGHT - 1.68) / 2;
                for (int i = 0; i < ball.length; i++) {
                    double a = Math.PI * i / (ball.length - 1);
                    ball[i] = new double[]{i == 0 || i == ball.length - 1 ? 0 : r * Math.sin(a),
                        1.68 + r - r * Math.cos(a)};
                }
                yield turned(ball, 24, false, stone);
            }
        };
    }

    private static MeshView facing(double degrees, MeshView v) {
        v.getTransforms().add(new Rotate(degrees, Rotate.Y_AXIS));
        return v;
    }

    private static PhongMaterial shiny(Color c, double light, double power) {
        PhongMaterial m = new PhongMaterial(c);
        m.setSpecularColor(Color.gray(light));
        m.setSpecularPower(power);
        return m;
    }

    /** A shape turned on a lathe. {@code cut} leaves its faces flat, like a cut stone. */
    static MeshView turned(double[][] rings, int around, boolean cut, PhongMaterial material) {
        TriangleMesh m = new TriangleMesh();
        m.getTexCoords().addAll(0, 0);
        for (double[] ring : rings) {
            for (int i = 0; i < around; i++) {
                double a = 2 * Math.PI * i / around;
                m.getPoints().addAll((float) (Math.cos(a) * ring[0]), (float) -ring[1], (float) (Math.sin(a) * ring[0]));
            }
        }
        for (int r = 0; r + 1 < rings.length; r++) {
            for (int i = 0; i < around; i++) {
                int a = r * around + i;
                int b = r * around + (i + 1) % around;
                int up = a + around;
                int upB = b + around;
                if (rings[r][0] > 0) {
                    m.getFaces().addAll(a, 0, b, 0, upB, 0);
                }
                if (rings[r + 1][0] > 0) {
                    m.getFaces().addAll(a, 0, upB, 0, up, 0);
                } else if (rings[r][0] <= 0) {
                    throw new IllegalArgumentException("two points in a row");
                }
            }
        }
        int[] groups = new int[m.getFaces().size() / 6];
        java.util.Arrays.fill(groups, cut ? 0 : 1);
        m.getFaceSmoothingGroups().addAll(groups);
        MeshView v = new MeshView(m);
        v.setMaterial(material);
        return v;
    }
}
