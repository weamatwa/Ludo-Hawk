package View.skybound.art;

import View.skybound.art.IslandSculptor.Mesh;
import javafx.scene.Group;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;

import java.util.ArrayList;
import java.util.List;

import static View.skybound.art.IslandSculptor.TAU;
import static View.skybound.art.IslandSculptor.UNIT;
import static java.lang.Math.*;

/**
 * What lives on an island of the podium. In the game the islands stay as they are. Every piece that comes home adds to it: first trees, then lanterns, then the player's
 * banner, and with the fourth the whole island shines in gold. One look at the board tells who is how far.
 */
final class IslandGarden {

    /** How long new things take to grow, in seconds. */
    static final double GROWING = 1.1;
    /** Where trees stand: x, z, height, and how round they are (0 a cypress, 1 a broad crown). */
    private static final double[][] TREES = {
            {-.335, .05, .185, 1}, {.03, .335, .09, 1}, {.265, .215, .11, 0},
            {-.255, .235, .12, 0}, {-.075, .33, .08, 0}, {.10, .325, .075, 0}};
    /** Where lanterns stand: on the rim, as angles in degrees (90 is the back). */
    private static final double[] LANTERNS = {-62, -118, 22, 128, -20, -152};
    private static final double FLAG = .125;
    private static final int FOLDS = 9;

    private static Mesh crown;
    private static Mesh cypress;
    private static Mesh trunk;
    private static Mesh post;
    private static Mesh lamp;
    private static Mesh pole;
    private static Mesh halo;
    private static Image pool;
    private static Image rim;

    private final Group root = new Group();
    private final Scale growth = new Scale(1, 1, 1);
    private final List<Rotate> sways = new ArrayList<>();
    private final Mesh cloth = new Mesh();
    private boolean growing;
    private double since = Double.NaN;

    IslandGarden(int homes, boolean seated, boolean night, Color gold, Color gem, IslandTextures maps, int seed,
                 Scenery theme) {
        shapes();
        // the newest things are in a group of their own, which can grow
        Group[] stages = new Group[4];
        for (int i = 0; i < 4; i++) {
            stages[i] = new Group();
        }
        boolean all = homes >= 4;
        if (homes >= 1) {
            Color fresh = theme != null ? theme.land().leaves() : Color.web(night ? "#8FC48F" : "#B4E07C");
            // gold leaves tell that all four are home, in every theme
            PhongMaterial leaves = leaves(all ? Color.web("#FFC94A") : fresh,
                    all ? .42 : theme != null ? .4 : .2);
            for (int i = 0; i < TREES.length; i++) {
                double[] t = TREES[i];
                stages[i < 3 ? 0 : 1].getChildren().add(tree(t, leaves, maps, i + seed));
            }
        }
        if (homes >= 2) {
            PhongMaterial light = shining(Color.web("#FFD98A"), 1);
            PhongMaterial iron = new PhongMaterial(gold.deriveColor(0, 1, .7, 1));
            for (int i = 0; i < LANTERNS.length; i++) {
                stages[i < 4 ? 1 : 2].getChildren().add(lantern(toRadians(LANTERNS[i]), iron, light, night));
            }
        }
        if (homes >= 3) {
            stages[2].getChildren().add(banner(gold, gem));
        }
        if (all) {
            MeshView ring = halo.view(shining(Color.web("#D98F22"), .6));
            stages[3].getChildren().addAll(ring, light(0, 0, .39, night ? .8 : .7));
        }
        for (int i = 0; i < min(homes, 4); i++) {
            if (i == homes - 1) {
                stages[i].getTransforms().add(growth);
            }
            root.getChildren().add(stages[i]);
        }
        if (!seated) {
            root.setVisible(false);
        }
    }

    Group node() {
        return root;
    }

    /** The newest things are not there yet: they come up in the next second. */
    void grow() {
        growing = true;
    }

    /** One frame; time 0 is a still picture (reduced motion) with everything grown. */
    void animate(double t) {
        if (growing) {
            if (t == 0) {
                growing = false;
            } else if (Double.isNaN(since)) {
                since = t;
            }
        }
        double s = growing ? grown((t - since) / GROWING) : 1;
        if (growing && t - since >= GROWING) {
            growing = false;
        }
        if (growth.getX() != s) {
            growth.setX(s);
            growth.setY(s);
            growth.setZ(s);
        }
        for (int i = 0; i < sways.size(); i++) {
            sways.get(i).setAngle(1.6 * sin(1.1 * t + i * 1.3));
        }
        if (cloth.mesh.getPoints().size() > 0) {
            wave(t);
        }
    }

    /** The size of something growing at {@code k} (0 to 1): up quickly, a little too far, and back. */
    static double grown(double k) {
        k = max(0, min(1, k));
        double r = k - 1;
        return max(.001, 1 + 2.4 * r * r * r + 1.4 * r * r);
    }

    // ---- the parts -----------------------------------------------------------------------------------------------

    private Group tree(double[] t, PhongMaterial leaves, IslandTextures maps, int turn) {
        double h = t[2];
        boolean round = t[3] == 1;
        MeshView stem = trunk.view(maps.bark);
        stem.getTransforms().add(new Scale(h, h * (round ? .5 : .25), h));
        Group g = new Group(stem);
        if (round) {
            // three lumps make one crown
            double[][] lumps = {{0, -.68, 0, .31}, {-.20, -.50, .05, .23}, {.19, -.52, -.07, .24}};
            for (double[] l : lumps) {
                MeshView v = crown.view(leaves);
                v.getTransforms().addAll(new Translate(UNIT * h * l[0], UNIT * h * l[1], UNIT * h * l[2]),
                        new Rotate(70 * turn + 100 * l[0], Rotate.Y_AXIS), new Scale(h * l[3], h * l[3], h * l[3]));
                g.getChildren().add(v);
            }
        } else {
            MeshView v = cypress.view(leaves);
            v.getTransforms().addAll(new Rotate(50 * turn, Rotate.Y_AXIS), new Scale(h, h, h));
            g.getChildren().add(v);
        }
        Rotate sway = new Rotate(0, Rotate.Z_AXIS);
        sways.add(sway);
        g.getTransforms().addAll(new Translate(UNIT * t[0], 0, UNIT * t[1]), sway);
        return g;
    }

    private static Group lantern(double angle, PhongMaterial iron, PhongMaterial light, boolean night) {
        double x = .352 * cos(angle);
        double z = .352 * sin(angle);
        Group g = new Group(light(0, 0, .085, night ? .9 : .55), post.view(iron), lamp.view(light));
        g.getTransforms().add(new Translate(UNIT * x, 0, UNIT * z));
        return g;
    }

    /** A pool of warm light on the marble. */
    private static MeshView light(double x, double z, double r, double strength) {
        Mesh m = new Mesh();
        double y = r > .2 ? -.017 : -.009; // just over the marble, which rises toward the middle
        int a = m.point(x - r, y, z - r, 0, 0);
        int b = m.point(x + r, y, z - r, 1, 0);
        int c = m.point(x + r, y, z + r, 1, 1);
        int d = m.point(x - r, y, z + r, 0, 1);
        m.face(a, b, c);
        m.face(a, c, d);
        PhongMaterial p = new PhongMaterial(Color.color(1, 1, 1, strength));
        // the island's own gold comes from its rim and leaves the middle clear; a lantern's from its foot
        Image picture = r > .2 ? rim : pool;
        p.setDiffuseMap(picture);
        if (picture == pool) {
            p.setSelfIlluminationMap(picture);
        }
        MeshView v = m.view(p);
        v.setCullFace(CullFace.NONE);
        return v;
    }

    private Group banner(Color gold, Color gem) {
        for (int row = 0; row < 2; row++) {
            for (int i = 0; i <= FOLDS; i++) {
                cloth.point(0, 0, 0, (double) i / FOLDS, row);
            }
        }
        for (int i = 0; i < FOLDS; i++) {
            cloth.face(i, i + 1, FOLDS + 2 + i);
            cloth.face(i, FOLDS + 2 + i, FOLDS + 1 + i);
        }
        wave(0);
        Canvas c = new Canvas(192, 128);
        var g = c.getGraphicsContext2D();
        g.setFill(gem);
        g.fillRect(0, 0, 192, 128);
        g.setStroke(gold.brighter());
        g.setLineWidth(9);
        g.strokeRect(9, 9, 174, 110);
        g.setFill(Color.web("#FFF6E2"));
        g.fillOval(72, 40, 48, 48);
        Image picture = c.snapshot(new SnapshotParameters(), null);
        PhongMaterial silk = new PhongMaterial(Color.WHITE);
        silk.setDiffuseMap(picture);
        c.setOpacity(.35);
        SnapshotParameters black = new SnapshotParameters();
        black.setFill(Color.BLACK);
        silk.setSelfIlluminationMap(new Group(c).snapshot(black, null));
        MeshView flag = cloth.view(silk);
        flag.setCullFace(CullFace.NONE);
        PhongMaterial metal = new PhongMaterial(gold);
        metal.setSpecularColor(Color.web("#BF9952"));
        metal.setSpecularPower(40);
        Group out = new Group(pole.view(metal), flag);
        out.getTransforms().add(new Translate(UNIT * .325, 0, UNIT * .075));
        return out;
    }

    /** The banner in the wind: fixed at the pole, waving more toward its free end. */
    private void wave(double t) {
        float[] p = new float[(FOLDS + 1) * 6];
        for (int row = 0; row < 2; row++) {
            for (int i = 0; i <= FOLDS; i++) {
                double k = (double) i / FOLDS;
                int at = 3 * (row * (FOLDS + 1) + i);
                p[at] = (float) (UNIT * FLAG * k * .96);
                p[at + 1] = (float) (UNIT * (-.238 + .078 * row + .010 * k * sin(2.3 * t - 3 * k)));
                p[at + 2] = (float) (UNIT * .020 * k * sin(3.1 * t - 6.5 * k + .5 * row));
            }
        }
        cloth.mesh.getPoints().setAll(p);
    }

    private static PhongMaterial leaves(Color c, double shine) {
        PhongMaterial m = new PhongMaterial(Color.WHITE);
        Canvas canvas = new Canvas(128, 128);
        var g = canvas.getGraphicsContext2D();
        g.setFill(c.deriveColor(0, 1.1, .62, 1));
        g.fillRect(0, 0, 128, 128);
        java.util.Random random = new java.util.Random(5);
        for (int i = 0; i < 520; i++) {
            g.setFill(c.deriveColor(random.nextDouble() * 16 - 8, 1, .7 + .5 * random.nextDouble(), 1));
            double x = random.nextDouble() * 128;
            double y = random.nextDouble() * 128;
            g.fillOval(x, y, 7, 5);
            g.fillOval(x - 128, y, 7, 5);
        }
        m.setDiffuseMap(canvas.snapshot(new SnapshotParameters(), null));
        m.setSelfIlluminationMap(plain(c.deriveColor(0, 1, shine, 1)));
        return m;
    }

    private static PhongMaterial shining(Color c, double share) {
        PhongMaterial m = new PhongMaterial(c);
        m.setSelfIlluminationMap(plain(c.deriveColor(0, 1, share, 1)));
        return m;
    }

    private static Image plain(Color c) {
        WritableImage i = new WritableImage(4, 4);
        for (int n = 0; n < 16; n++) {
            i.getPixelWriter().setColor(n % 4, n / 4, c);
        }
        return i;
    }

    // ---- the shapes, one of each for all islands -----------------------------------------------------------------

    private static void shapes() {
        if (crown != null) {
            return;
        }
        crown = ball(16, 11, .20);
        cypress = ball(14, 16, .10);
        // a slim flame on a short stem
        float[] p = cypress.mesh.getPoints().toArray(null);
        for (int i = 0; i < p.length; i += 3) {
            double up = .5 - p[i + 1] / UNIT / 2;
            double wide = .16 * (1.12 - .75 * max(0, min(1, up)));
            p[i] *= (float) wide;
            p[i + 2] *= (float) wide;
            p[i + 1] = (float) (UNIT * (-.56) + p[i + 1] * .44);
        }
        cypress.mesh.getPoints().setAll(p);
        trunk = new Mesh();
        IslandSculptor.lathe(trunk, .03, -1, .04, -.5, .06, 0);
        post = new Mesh();
        IslandSculptor.lathe(post, .001, -.050, .0045, -.049, .0035, -.010, .010, 0);
        IslandSculptor.lathe(post, .001, -.086, .013, -.073, .001, -.072);
        lamp = new Mesh();
        IslandSculptor.lathe(lamp, .001, -.074, .0105, -.070, .0115, -.060, .008, -.050, .001, -.049);
        pole = new Mesh();
        IslandSculptor.lathe(pole, .001, -.262, .008, -.256, .008, -.248, .0035, -.242, .0045, 0);
        halo = new Mesh();
        IslandSculptor.lathe(halo, .383, .003, .388, -.006, .396, -.006, .402, .004);
        pool = glow(new Stop(0, Color.web("#FFD583", .85)), new Stop(.35, Color.web("#FFCB6B", .42)),
                new Stop(1, Color.web("#FFC45C", 0)));
        rim = glow(new Stop(0, Color.web("#FFC45C", 0)), new Stop(.45, Color.web("#FFB648", .05)),
                new Stop(.97, Color.web("#F5A52E", .75)), new Stop(1, Color.web("#F5A52E", 0)));
    }

    private static Image glow(Stop... stops) {
        Canvas c = new Canvas(256, 256);
        var g = c.getGraphicsContext2D();
        g.setFill(new RadialGradient(0, 0, 128, 128, 128, false, CycleMethod.NO_CYCLE, stops));
        g.fillRect(0, 0, 256, 256);
        SnapshotParameters clear = new SnapshotParameters();
        clear.setFill(Color.TRANSPARENT);
        return c.snapshot(clear, null);
    }

    /** A lumpy ball of radius 1. */
    private static Mesh ball(int around, int rows, double lumps) {
        Mesh m = new Mesh();
        int[] prev = null;
        for (int j = 0; j <= rows; j++) {
            double v = (double) j / rows;
            int[] row = new int[around + 1];
            for (int i = 0; i <= around; i++) {
                double u = (double) i / around;
                double edge = sin(PI * v);
                double r = 1 + lumps * edge * (IslandTextures.noise(u * 5, v * 4 + 3, 5)
                        + .5 * IslandTextures.noise(u * 10, v * 8 + 9, 10));
                row[i] = m.point(r * edge * cos(TAU * u), -r * cos(PI * v), r * edge * sin(TAU * u), u * 2, v);
            }
            m.strip(prev, row);
            prev = row;
        }
        return m;
    }
}
