package View.skybound.app;

import View.skybound.art.Look;
import View.skybound.art.PieceSkin;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;

/** The bought bodies of the 3D pieces, between the foot and the collar of {@link Pawn3D}: Skyborn is a cut crystal
 * with a pair of small wings, Royal Hawk is lacquer in a cup of gold feathers, and the other sets have the shapes of
 * {@link PawnForms}. All figures share the same few meshes, and the
 * materials are kept by colour: a player's colours never change, so there are only a handful. */
final class PawnSkin {

    /** Tones of a crystal, side by side in its picture: its own colour, light, very light, deep. */
    private static final int TONES = 4;
    private static final int TONE_SIZE = 4;

    private static final TriangleMesh CRYSTAL = crystal(8, new double[][]{{1.04, 0.20}, {0.90, 0.40}, {0.50, 0.70},
        {0.68, 1.06}, {0.40, 1.53}});
    private static final TriangleMesh WINGS = wings();
    private static final double[][] LACQUER_RINGS = {{0.98, 0.26}, {0.92, 0.33}, {0.74, 0.50}, {0.60, 0.76},
        {0.51, 1.06}, {0.44, 1.34}, {0.41, 1.53}};
    private static final TriangleMesh LACQUER = (TriangleMesh) Pawn3D.turned(LACQUER_RINGS, 36, false, null).getMesh();
    private static final TriangleMesh FEATHERS = feathers();

    /** The same two for the side of a round piece of radius 1 in the Hawk Cam. */
    static final double ROUND_HEIGHT = 0.55;
    private static final TriangleMesh ROUND_CRYSTAL = crystal(16, new double[][]{{0.99, 0}, {0.97, ROUND_HEIGHT}});
    private static final TriangleMesh ROUND_FEATHERS = roundFeathers();

    /** A pale gold with a dark edge, so that it also shows on the yellow player's amber. It hardly shines: the light of
     * the board comes from above and would turn a glossy feather white. */
    private static final PhongMaterial GOLD = shiny(Color.WHITE, 0.15, 24);

    static {
        GOLD.setDiffuseMap(tones(PieceSkin.FEATHER_SOLID, PieceSkin.FEATHER_SOLID, PieceSkin.FEATHER_SOLID,
                PieceSkin.FEATHER_EDGE));
    }

    private static final Map<Look.Style, TriangleMesh> FORMS = Map.of(Look.Style.FROZEN, PawnForms.ice(),
            Look.Style.CELESTIAL, PawnForms.globe(), Look.Style.EMBER, PawnForms.stone(),
            Look.Style.EMERALD, PawnForms.trunk());
    private static final Map<Look.Style, TriangleMesh> ROUND_FORMS = Map.of(
            Look.Style.FROZEN, PawnForms.roundIce(ROUND_HEIGHT),
            Look.Style.CELESTIAL, PawnForms.roundGlobe(ROUND_HEIGHT),
            Look.Style.EMBER, PawnForms.roundStone(ROUND_HEIGHT),
            Look.Style.EMERALD, PawnForms.roundTrunk(ROUND_HEIGHT));

    private record Finish(Look.Style style, Color own) { }

    private static final Map<Finish, PhongMaterial> FINISHES = new ConcurrentHashMap<>();

    private PawnSkin() {
    }

    /** The parts that take the place of the plain body. */
    static List<MeshView> body(Color own, Look.Style style) {
        PhongMaterial finish = finish(own, style);
        if (FORMS.containsKey(style)) {
            return List.of(view(FORMS.get(style), finish));
        }
        return style == Look.Style.ROYAL ? List.of(view(LACQUER, finish), view(FEATHERS, GOLD))
                : List.of(view(CRYSTAL, finish), view(WINGS, finish));
    }

    /** The side of a round piece of radius 1 standing on y = 0, without its top. */
    static List<MeshView> round(Color own, Look.Style style) {
        PhongMaterial finish = finish(own, style);
        if (ROUND_FORMS.containsKey(style)) {
            return List.of(view(ROUND_FORMS.get(style), finish));
        }
        return style == Look.Style.ROYAL ? List.of(Pawn3D.turned(new double[][]{{0.97, 0}, {0.97, ROUND_HEIGHT}}, 36,
                false, finish), view(ROUND_FEATHERS, GOLD)) : List.of(view(ROUND_CRYSTAL, finish));
    }

    /** The surface of a body. A crystal starts from the player's own colour: the light of the board brightens it. */
    static PhongMaterial finish(Color own, Look.Style style) {
        return FINISHES.computeIfAbsent(new Finish(style, own), f -> {
            if (FORMS.containsKey(style)) {
                return surface(own, style);
            }
            if (style != Look.Style.SKYBORN) {
                return shiny(PieceSkin.body(own, style), 0.4, 60);
            }
            PhongMaterial m = shiny(Color.WHITE, 0.2, 40);
            m.setDiffuseMap(tones(own, own.interpolate(Color.WHITE, 0.10), own.interpolate(Color.WHITE, 0.22),
                    own.interpolate(Color.BLACK, 0.28)));
            return m;
        });
    }

    /** The ramps of a later set. What glows has little colour of its own, so that light and glow together stay below
     * white; it looks the same by day and by night. */
    private static PhongMaterial surface(Color own, Look.Style style) {
        PhongMaterial m = switch (style) {
            case FROZEN -> shiny(Color.WHITE, 0.25, 50);
            case CELESTIAL -> shiny(Color.WHITE, 0.15, 40);
            case EMBER -> shiny(Color.WHITE, 0.08, 12);
            default -> shiny(Color.WHITE, 0.12, 18);
        };
        Color[] ramp = PieceSkin.ramp(own, style);
        if (style == Look.Style.CELESTIAL || style == Look.Style.EMBER) {
            int from = style == Look.Style.EMBER ? 7 : 12;
            Color[] glow = new Color[ramp.length];
            for (int i = 0; i < ramp.length; i++) {
                glow[i] = i < from ? Color.BLACK : ramp[i].interpolate(Color.BLACK, 0.3);
                ramp[i] = i < from ? ramp[i] : ramp[i].interpolate(Color.BLACK, 0.7);
            }
            m.setSelfIlluminationMap(ramp(glow));
        }
        m.setDiffuseMap(ramp(ramp));
        return m;
    }

    /** The colours side by side, melting into each other. */
    private static WritableImage ramp(Color... tones) {
        int step = 16;
        WritableImage out = new WritableImage(tones.length * step, TONE_SIZE);
        for (int x = 0; x < tones.length * step; x++) {
            double at = Math.max(0, Math.min(tones.length - 1, (x + 0.5) / step - 0.5));
            int i = (int) Math.min(tones.length - 2, at);
            for (int y = 0; y < TONE_SIZE; y++) {
                out.getPixelWriter().setColor(x, y, tones[i].interpolate(tones[i + 1], at - i));
            }
        }
        return out;
    }

    private static WritableImage tones(Color... tones) {
        WritableImage out = new WritableImage(TONES * TONE_SIZE, TONE_SIZE);
        for (int x = 0; x < TONES * TONE_SIZE; x++) {
            for (int y = 0; y < TONE_SIZE; y++) {
                out.getPixelWriter().setColor(x, y, tones[x / TONE_SIZE]);
            }
        }
        return out;
    }

    private static PhongMaterial shiny(Color c, double light, double power) {
        PhongMaterial m = new PhongMaterial(c);
        m.setSpecularColor(Color.gray(light));
        m.setSpecularPower(power);
        return m;
    }

    private static MeshView view(TriangleMesh mesh, PhongMaterial material) {
        MeshView v = new MeshView(mesh);
        v.setMaterial(material);
        return v;
    }

    private static TriangleMesh toned() {
        TriangleMesh m = new TriangleMesh();
        for (int i = 0; i < TONES; i++) {
            m.getTexCoords().addAll((i + 0.5f) / TONES, 0.5f);
        }
        return m;
    }

    /** Leaves every face flat. */
    private static TriangleMesh cut(TriangleMesh m) {
        m.getFaceSmoothingGroups().addAll(new int[m.getFaces().size() / 6]);
        return m;
    }

    /** A stone cut into triangles: every ring of corners stands half a step from the one below it. */
    static TriangleMesh crystal(int around, double[][] rings) {
        TriangleMesh m = toned();
        for (int r = 0; r < rings.length; r++) {
            for (int i = 0; i < around; i++) {
                point(m, 2 * Math.PI * (i + r % 2 * 0.5) / around, rings[r][0], rings[r][1], 0);
            }
        }
        for (int r = 0; r + 1 < rings.length; r++) {
            for (int i = 0; i < around; i++) {
                int a = r * around + i;
                int b = r * around + (i + 1) % around;
                int up = a + around;
                int upB = b + around;
                int one = (i + r) % 2 == 0 ? 0 : 1;
                int two = (i + r) % 3 == 0 ? 2 : (i + r) % 3 == 1 ? 3 : 0;
                if (r % 2 == 0) {
                    face(m, one, a, b, up);
                    face(m, two, b, upB, up);
                } else {
                    face(m, one, a, b, upB);
                    face(m, two, a, upB, up);
                }
            }
        }
        return cut(m);
    }

    /** A wing on each side, of three crystal feathers swept up. */
    private static TriangleMesh wings() {
        TriangleMesh m = toned();
        for (int i = 0; i < 2; i++) {
            double a = i * Math.PI;
            double back = i == 0 ? 1 : -1; // both lean the same way
            blade(m, a, back, 0.50, 0.50, 1.08, 0.82, 0.46, 1.08);
            blade(m, a, back, 0.50, 0.72, 1.22, 1.20, 0.42, 1.30);
            blade(m, a, back, 0.48, 0.96, 1.24, 1.66, 0.36, 1.50);
        }
        return cut(m);
    }

    /** A thin crystal blade standing away from the axis: low root, tip and high root as radius and height.
     * It leans to the side {@code lean}, so it also shows from above. */
    private static void blade(TriangleMesh m, double angle, double lean, double... at) {
        int first = m.getPoints().size() / 3;
        for (int i = 0; i < 6; i += 2) {
            point(m, angle, at[i], at[i + 1], lean * (i - 2) * 0.13);
        }
        double r = (at[0] + at[2] + at[4]) / 3;
        double y = (at[1] + at[3] + at[5]) / 3;
        point(m, angle, r, y, -0.10);
        point(m, angle, r, y, 0.10);
        for (int i = 0; i < 3; i++) {
            int a = first + i;
            int b = first + (i + 1) % 3;
            int tone = i == 0 ? 1 : 2;
            face(m, tone, a, b, first + 3);
            face(m, tone, b, a, first + 4);
        }
    }

    /** A cup of gold feathers rising from the foot. */
    private static TriangleMesh feathers() {
        TriangleMesh m = toned();
        for (int i = 0; i < 9; i++) {
            feather(m, 2 * Math.PI * i / 9, 1.00, 0.24, 0.80, 0.62, 0.22, 0.74, 1.20);
        }
        return cut(m);
    }

    private static TriangleMesh roundFeathers() {
        TriangleMesh m = toned();
        for (int i = 0; i < 12; i++) {
            feather(m, 2 * Math.PI * i / 12, 1.0, 0.08, 0.95, 0.30, 0.20, 0.99, 0.52);
        }
        return cut(m);
    }

    /** One feather with a raised rib: root, widest place with its half width, and tip, each as radius and height. */
    private static void feather(TriangleMesh m, double angle, double rootR, double rootY, double midR, double midY,
            double half, double tipR, double tipY) {
        int root = m.getPoints().size() / 3;
        point(m, angle, rootR, rootY, -half * 0.6);
        point(m, angle, rootR, rootY, half * 0.6);
        point(m, angle, midR, midY, -half);
        point(m, angle, midR, midY, half);
        point(m, angle, midR + 0.09, midY, 0);
        point(m, angle, tipR, tipY, 0);
        int left = root + 2;
        int right = root + 3;
        int rib = root + 4;
        int tip = root + 5;
        face(m, 0, root, root + 1, rib);
        face(m, 0, root + 1, right, rib);
        face(m, 0, root, rib, left);
        face(m, 0, rib, right, tip);
        face(m, 0, rib, tip, left);
        face(m, 0, root, left, right);
        face(m, 0, root, right, root + 1);
        face(m, 0, left, tip, right);
        // the dark edge: the same shape a little larger, just behind the gold
        int edge = m.getPoints().size() / 3;
        point(m, angle, rootR - 0.03, rootY, -half * 0.6 - 0.05);
        point(m, angle, rootR - 0.03, rootY, half * 0.6 + 0.05);
        point(m, angle, midR - 0.03, midY, -half - 0.05);
        point(m, angle, midR - 0.03, midY, half + 0.05);
        point(m, angle, tipR - 0.03, tipY + (tipY - midY) * 0.14, 0);
        face(m, 3, edge, edge + 1, edge + 3);
        face(m, 3, edge, edge + 3, edge + 2);
        face(m, 3, edge + 2, edge + 3, edge + 4);
    }

    /** A point at a distance from the axis and a height, moved {@code aside} at right angles to it. */
    static void point(TriangleMesh m, double angle, double r, double y, double aside) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        m.getPoints().addAll((float) (cos * r - sin * aside), (float) -y, (float) (sin * r + cos * aside));
    }

    private static void face(TriangleMesh m, int tone, int a, int b, int c) {
        m.getFaces().addAll(a, tone, b, tone, c, tone);
    }
}
