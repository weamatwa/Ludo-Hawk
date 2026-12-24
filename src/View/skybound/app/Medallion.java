package View.skybound.app;

import View.skybound.art.Look;
import View.skybound.art.SymbolArt;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

/** The round medallion with a bought symbol on the front of a 3D pawn. It hangs under the collar on a short arm that
 * grows out of the body, and leans back so that it looks up at the players. All share two meshes, and the painted
 * faces are kept by symbol and metal. */
final class Medallion {

    static final double RADIUS = 0.54;
    /** How far it looks up: the board is seen from 30 to 50 degrees above. */
    private static final double UP = Math.toRadians(42);
    /** Its middle: height, and distance from the pawn's axis towards the viewer. */
    private static final double HIGH = 1.03;
    private static final double FRONT = 0.94;
    /** A wide body pushes it out, towards the viewer, but never further than this. */
    static final double FURTHEST = 0.45;
    private static final double BACK = 0.08;
    private static final double FIELD = SymbolArt.FIELD * RADIUS;
    private static final int PICTURE = 128;

    /** The arm, the back and the raised rim. */
    private static final TriangleMesh RIM = (TriangleMesh) Pawn3D.turned(new double[][]{{0.09, -0.85}, {0.16, -0.40},
        {0.30, -BACK}, {RADIUS * 0.96, -0.05}, {RADIUS, 0}, {RADIUS, 0.05}, {RADIUS * 0.93, 0.09}, {FIELD, 0.05}},
            28, false, null).getMesh();
    private static final TriangleMesh FACE = face(28);

    private record Finish(String symbol, Color metal) { }

    private static final Map<Finish, PhongMaterial> FACES = new ConcurrentHashMap<>();
    private static final Map<Look.Style, Double> PUSH = new ConcurrentHashMap<>();

    private Medallion() {
    }

    /** The medallion for a pawn with this {@code body}. On the JavaFX thread: its face is painted the first time. */
    static Group of(String symbol, Color metal, PhongMaterial rim, Look.Style style, List<? extends Node> body) {
        PhongMaterial face = FACES.computeIfAbsent(new Finish(symbol, metal), f -> {
            PhongMaterial m = new PhongMaterial(Color.WHITE);
            m.setDiffuseMap(SymbolArt.picture(symbol, metal, PICTURE));
            m.setSpecularColor(Color.gray(0.08));
            return m;
        });
        return model(rim, face, PUSH.computeIfAbsent(style, s -> push(body)));
    }

    static Group model(PhongMaterial rim, PhongMaterial face, double push) {
        MeshView metal = new MeshView(RIM);
        metal.setMaterial(rim);
        MeshView picture = new MeshView(FACE);
        picture.setMaterial(face);
        Group g = new Group(metal, picture);
        g.getTransforms().addAll(new Translate(0, -HIGH - push * Math.sin(UP), -FRONT - push * Math.cos(UP)),
                new Rotate(90 - Math.toDegrees(UP), Rotate.X_AXIS));
        return g;
    }

    /** How far the medallion must stand out so that no corner of the body comes through it. */
    static double push(List<? extends Node> body) {
        double most = 0;
        for (Node n : body) {
            if (n instanceof MeshView v && v.getMesh() instanceof TriangleMesh m) {
                for (int i = 0; i < m.getPoints().size(); i += 3) {
                    double x = m.getPoints().get(i);
                    double up = -m.getPoints().get(i + 1) - HIGH;
                    double out = -m.getPoints().get(i + 2) - FRONT;
                    double along = up * Math.cos(UP) - out * Math.sin(UP);
                    if (Math.hypot(x, along) < RADIUS) {
                        most = Math.max(most, up * Math.sin(UP) + out * Math.cos(UP) + BACK);
                    }
                }
            }
        }
        return Math.min(FURTHEST, most);
    }

    /** The enamel with the picture, inside the rim. */
    private static TriangleMesh face(int around) {
        TriangleMesh m = new TriangleMesh();
        m.getPoints().addAll(0, -0.05f, 0);
        m.getTexCoords().addAll(0.5f, 0.5f);
        for (int i = 0; i < around; i++) {
            double a = 2 * Math.PI * i / around;
            m.getPoints().addAll((float) (Math.cos(a) * FIELD), -0.05f, (float) (Math.sin(a) * FIELD));
            m.getTexCoords().addAll((float) (0.5 + Math.cos(a) * SymbolArt.FIELD / 2),
                    (float) (0.5 - Math.sin(a) * SymbolArt.FIELD / 2));
        }
        for (int i = 0; i < around; i++) {
            int a = 1 + i;
            int b = 1 + (i + 1) % around;
            m.getFaces().addAll(0, 0, a, a, b, b);
            m.getFaceSmoothingGroups().addAll(0);
        }
        return m;
    }
}
