package View.skybound.art;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * The surfaces of the dice of the four later sets: ice, night sky, lava and carved wood. First as plain sums for the
 * texture of the 3D dice, then as a few strokes for the flat painted ones. Everything grows from the edge inward and
 * keeps away from the pips.
 */
final class DieSurface {

    private static final Color ICE_DEPTH = Color.web("#8CC9DC");
    private static final Color DEEP_ICE_DEPTH = Color.web("#041F2C");
    private static final Color DEEP_FROST = Color.web("#C9F1F8");
    private static final Color VIOLET = Color.web("#BFA3F2");
    private static final Color ROSE = Color.web("#F3BFDD");
    private static final Color DEEP_VIOLET = Color.web("#5A2FA8");
    private static final Color DEEP_ROSE = Color.web("#8E2F7E");
    private static final Color STAR = Color.web("#7A5BC4");
    private static final Color DEEP_STAR = Color.web("#E9E4FF");
    private static final Color ASH = Color.web("#B9AAA0");
    private static final Color SOOT = Color.web("#070504");
    private static final Color GLOW = Color.web("#FF9A4D");
    private static final Color CRACK = Color.web("#D9430F");
    private static final Color DEEP_GLOW = Color.web("#C4330A");
    private static final Color DEEP_CRACK = Color.web("#FF8A2B");
    private static final Color GRAIN = Color.web("#B98C50");
    private static final Color DEEP_GRAIN = Color.web("#04160D");
    private static final Color LEAF = Color.web("#3A9A66");
    private static final Color DEEP_LEAF = Color.web("#3B9A66");
    private static final Color GROOVE = Color.web("#6B4A22");

    private DieSurface() { }

    // ---- the texture of the 3D dice ------------------------------------------------------------------------------

    /** Clear ice with two cracks in it, and needles of frost that grow in from the edges. */
    static Color ice(Color c, boolean deep, int face, double x, double y, double free, double soft) {
        c = c.interpolate(deep ? DEEP_ICE_DEPTH : ICE_DEPTH, 0.45 * free * cloud(x * 1.3, y * 1.3, face));
        double bend = 0.16 * (noise(x * 3, y * 3, face + 20) - 0.5);
        double a = 0.5 + face * 1.1;
        double crack = Math.min(Math.abs(x * Math.cos(a) + y * Math.sin(a) - 0.24 + bend),
                Math.abs(x * Math.cos(a + 1.3) + y * Math.sin(a + 1.3) + 0.3 - bend));
        c = c.interpolate(Color.WHITE, (1 - DieShape.step(crack - 0.004, soft * 1.5)) * (deep ? 0.35 : 0.8) * free);
        double needles = Math.max(needles(x, y, face), needles(y, x, face + 6));
        return c.interpolate(deep ? DEEP_FROST : Color.WHITE, needles * (deep ? 0.62 : 0.95) * free);
    }

    /** Frost on the two edges where {@code y} is -1 and 1: long and short needles side by side. */
    private static double needles(double x, double y, int seed) {
        if (Math.abs(y) < 0.46) {
            return 0;
        }
        double side = y < 0 ? 0 : 50;
        double lean = x + 0.25 * (1 - Math.abs(y)) * (noise(x * 2, side, seed) - 0.5);
        double reach = 0.1 + 0.34 * Math.pow(noise(lean * 15, side, seed), 1.6) + 0.1 * noise(lean * 4, side, seed + 3);
        return DieShape.unit((reach - (1 - Math.abs(y))) / 0.13);
    }

    /** A sky with a faint band of nebula and small stars; a larger star with four rays in a corner without a pip. */
    static Color sky(Color c, boolean deep, int face, int value, double x, double y, double free, double soft) {
        double band = Math.exp(-Math.pow((x * 0.6 + y * 0.8 + 0.5 * (noise(x * 1.7, y * 1.7, face) - 0.5)) / 0.42, 2));
        double mist = band * (0.35 + 0.65 * cloud(x * 2.2, y * 2.2, face + 9));
        double mix = cloud(x * 1.5, y * 1.5, face + 31);
        c = c.interpolate((deep ? DEEP_VIOLET : VIOLET).interpolate(deep ? DEEP_ROSE : ROSE, mix),
                mist * (deep ? 0.6 : 0.7) * free);
        // one star at most in each cell of a grid, small enough never to be taken for a pip
        int i = (int) Math.floor((x + 1) * 5);
        int j = (int) Math.floor((y + 1) * 5);
        double star = 0;
        if (hash(i, j, face + 70) < 0.5) {
            double sx = (i + 0.2 + 0.6 * hash(i, j, face + 71)) / 5 - 1;
            double sy = (j + 0.2 + 0.6 * hash(i, j, face + 72)) / 5 - 1;
            double size = 0.009 + 0.011 * hash(i, j, face + 73);
            star = (1 - DieShape.step(Math.hypot(x - sx, y - sy) - size, soft * 1.6)) * free * free;
        }
        if (freeCorner(value, x, y)) {
            star = Math.max(star, rays(Math.abs(x) - 0.52, Math.abs(y) - 0.52, 0.17, soft));
        }
        return c.interpolate(deep ? DEEP_STAR : STAR, star * 0.85);
    }

    /** A thin star with four rays. */
    private static double rays(double x, double y, double reach, double soft) {
        double root = Math.sqrt(Math.abs(x) / reach) + Math.sqrt(Math.abs(y) / reach);
        return root > 1.05 ? 0 : 1 - DieShape.step((root - 0.95) * 0.06, soft);
    }

    /** Stone broken into plates, with a glow in the cracks that is strongest near the edges of the die. */
    static Color lava(Color c, boolean deep, int face, double x, double y, double free, double soft) {
        double grit = noise(x * 13, y * 13, face) * 0.5 + cloud(x * 3, y * 3, face + 4) * 0.5;
        c = c.interpolate(deep ? SOOT : ASH, grit * (deep ? 0.6 : 0.45) * free);
        double crack = crack(x + 0.1 * (noise(x * 5, y * 5, face + 40) - 0.5),
                y + 0.1 * (noise(x * 5, y * 5, face + 41) - 0.5), face);
        double quiet = deep ? 0.3 : 0.12;
        double heat = (quiet + (1 - quiet) * DieShape.unit((Math.max(Math.abs(x), Math.abs(y)) - 0.25) / 0.5)) * free;
        c = c.interpolate(deep ? DEEP_GLOW : GLOW, Math.exp(-Math.pow(crack / 0.07, 2)) * (deep ? 0.7 : 0.5) * heat);
        double core = 1 - DieShape.step(crack - (deep ? 0.016 : 0.009), soft * 1.8);
        return c.interpolate(deep ? DEEP_CRACK : CRACK, core * heat);
    }

    /** Distance to the border between two plates; the plates lie round scattered points, about three to a side. */
    private static double crack(double x, double y, int face) {
        double u = (x + 1) * 1.45;
        double v = (y + 1) * 1.45;
        double first = 9;
        double second = 9;
        for (int i = (int) Math.floor(u) - 1; i <= Math.floor(u) + 1; i++) {
            for (int j = (int) Math.floor(v) - 1; j <= Math.floor(v) + 1; j++) {
                double d = Math.hypot(u - i - 0.15 - 0.7 * hash(i, j, face + 50),
                        v - j - 0.15 - 0.7 * hash(i, j, face + 51));
                second = Math.min(second, Math.max(first, d));
                first = Math.min(first, d);
            }
        }
        return (second - first) / 2 / 1.45;
    }

    /** Wood with its grain; leaves are let into the middle of each side and into the corners without a pip. */
    static Color wood(Color c, boolean deep, int face, int value, double x, double y, double free, double soft) {
        double flow = y + 0.22 * (noise(x * 1.1, y * 1.6, face) - 0.5) + 0.03 * noise(x * 5, y * 2, face + 5);
        double ring = 0.5 + 0.5 * Math.sin(flow * 30 + 5 * noise(0, flow * 3, face + 8));
        double fibre = noise(x * 5, flow * 55, face + 11);
        c = c.interpolate(deep ? DEEP_GRAIN : GRAIN, (0.34 * ring * ring + 0.2 * fibre) * free);
        double side = Math.max(Math.abs(x), Math.abs(y));
        double across = Math.min(Math.abs(x), Math.abs(y));
        c = leaf(c, deep, across - 0.02, side - 0.78, 0.24, 0.062, soft);
        if (freeCorner(value, x, y)) {
            c = leaf(c, deep, (Math.abs(x) + Math.abs(y)) / Math.sqrt(2) - 0.48,
                    (Math.abs(x) - Math.abs(y)) / Math.sqrt(2), 0.48, 0.08, soft);
        }
        return c;
    }

    /** A leaf from 0 to {@code length}, in a carved groove, with its veins left out. */
    private static Color leaf(Color c, boolean deep, double along, double across, double length, double half,
                              double soft) {
        double t = along / length;
        if (t < -0.1 || t > 1.1) {
            return c;
        }
        double in = DieShape.unit(t);
        double d = Math.abs(across) - half * Math.pow(Math.sin(Math.PI * Math.pow(in, 0.75)), 0.8);
        if (t != in) {
            d = Math.max(d, Math.abs(t - in) * length);
        }
        c = c.interpolate(deep ? DEEP_GRAIN : GROOVE, (1 - DieShape.step(d - 0.014, soft)) * 0.8);
        double vein = Math.abs(((along - Math.abs(across) * 0.8) / 0.085 % 1 + 1) % 1 - 0.5) * 0.085;
        double gap = Math.max(1 - DieShape.step(Math.abs(across) - 0.007, soft),
                0.5 * (1 - DieShape.step(vein - 0.004, soft)));
        return c.interpolate(deep ? DEEP_LEAF : LEAF, (1 - DieShape.step(d, soft)) * (1 - 0.7 * gap));
    }

    /** Whether the corner this point is in holds no pip; two and three use the upper right and lower left. */
    private static boolean freeCorner(int value, double x, double y) {
        return value < 2 || value < 4 && x * y > 0;
    }

    /** Soft hills and hollows from 0 to 1, always the same for the same place and seed. */
    private static double noise(double x, double y, int seed) {
        int i = (int) Math.floor(x);
        int j = (int) Math.floor(y);
        double u = x - i;
        double v = y - j;
        u = u * u * (3 - 2 * u);
        v = v * v * (3 - 2 * v);
        return (hash(i, j, seed) * (1 - u) + hash(i + 1, j, seed) * u) * (1 - v)
                + (hash(i, j + 1, seed) * (1 - u) + hash(i + 1, j + 1, seed) * u) * v;
    }

    private static double cloud(double x, double y, int seed) {
        return 0.6 * noise(x, y, seed) + 0.28 * noise(x * 2.1, y * 2.1, seed + 100)
                + 0.12 * noise(x * 4.3, y * 4.3, seed + 200);
    }

    private static double hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        h = (h ^ h >>> 15) * 668265263;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536.0;
    }

    // ---- the flat painted dice, on a face from -40 to 40 ---------------------------------------------------------

    static void frost(GraphicsContext g, boolean deep) {
        g.setStroke(deep ? DEEP_FROST : Color.WHITE);
        double alpha = g.getGlobalAlpha();
        for (int k = 0; k < 4; k++) {
            for (int i = 0; i < 15; i++) {
                double x = -28 + i * 4;
                double reach = 3 + 8 * hash(i, k, 6);
                g.setGlobalAlpha(alpha * (deep ? 0.6 : 0.95));
                g.setLineWidth(1.6);
                g.strokeLine(x, -37, x + 1.5, -37 + reach * 0.6);
                g.setLineWidth(0.8);
                g.strokeLine(x, -37, x + 2.5, -37 + reach);
            }
            g.rotate(90);
        }
    }

    static void stars(GraphicsContext g, boolean deep, int value) {
        double alpha = g.getGlobalAlpha();
        g.setStroke(deep ? DEEP_VIOLET : VIOLET);
        for (int i = 0; i < 4; i++) {
            // the nebula: wide faint strokes over one another
            g.setGlobalAlpha(alpha * 0.16);
            g.setLineWidth(26 - i * 6);
            g.strokeLine(-25, 17, 25, -17);
        }
        g.setFill(deep ? DEEP_STAR : STAR);
        g.setGlobalAlpha(alpha * 0.85);
        for (int k = 0; k < 4; k++) {
            for (int i = 0; i < 4; i++) {
                double r = 0.6 + 0.5 * hash(i, k, 12);
                g.fillOval(-26 + i * 14 + 8 * hash(i, k, 10), -35 + 5 * hash(i, k, 11), 2 * r, 2 * r);
            }
            if (cornerFree(value, k)) {
                g.beginPath();
                g.moveTo(21, 13);
                g.quadraticCurveTo(21, 21, 29, 21);
                g.quadraticCurveTo(21, 21, 21, 29);
                g.quadraticCurveTo(21, 21, 13, 21);
                g.quadraticCurveTo(21, 21, 21, 13);
                g.fill();
            }
            g.rotate(90);
        }
    }

    /** Glowing cracks that run in from the edge and pass between the places of the pips. */
    static void cracks(GraphicsContext g, boolean deep, int value) {
        double alpha = g.getGlobalAlpha();
        double[] x = {8, 11, 6, 10, 7};
        double[] y = {-38, -31, -25, -17, -12};
        for (int pass = 0; pass < 2; pass++) {
            g.setStroke(pass == 0 ? deep ? DEEP_GLOW : GLOW : deep ? DEEP_CRACK : CRACK);
            g.setGlobalAlpha(alpha * (pass == 0 ? 0.45 : 0.95));
            g.setLineWidth(pass == 0 ? 4 : 1.3);
            for (int k = 0; k < 4; k++) {
                // a six has pips in the middle of its left and right side
                boolean taken = value == 6 && k % 2 == 1;
                g.strokePolyline(x, y, k % 2 == 0 ? 5 : taken ? 2 : 3);
                g.strokeLine(11, -31, 24, -33);
                g.strokeLine(24, -33, 29, -37);
                if (!taken) {
                    g.strokeLine(6, -25, -4, -30);
                }
                g.rotate(90);
            }
        }
    }

    static void leaves(GraphicsContext g, boolean deep, int value) {
        double alpha = g.getGlobalAlpha();
        g.setStroke(deep ? DEEP_GRAIN : GRAIN);
        g.setGlobalAlpha(alpha * 0.4);
        g.setLineWidth(1);
        for (int i = 0; i < 9; i++) {
            double y = -32 + i * 8;
            double w = Math.abs(y) > 30 ? 31 : 36;
            g.strokePolyline(new double[]{-w, -12, 12, w},
                    new double[]{y, y + 2.5 * hash(i, 0, 3), y - 2.5 * hash(i, 1, 3), y}, 4);
        }
        g.setGlobalAlpha(alpha);
        for (int k = 0; k < 4; k++) {
            leaf(g, deep, 1, 33, 10, 2.8);
            g.scale(-1, 1);
            leaf(g, deep, 1, 33, 10, 2.8);
            g.scale(-1, 1);
            if (cornerFree(value, k)) {
                g.rotate(45);
                leaf(g, deep, 18, 0, 20, 4.2);
                g.rotate(-45);
            }
            g.rotate(90);
        }
    }

    private static void leaf(GraphicsContext g, boolean deep, double x, double y, double length, double half) {
        g.beginPath();
        g.moveTo(x, y);
        g.quadraticCurveTo(x + length * 0.4, y - half * 2, x + length, y);
        g.quadraticCurveTo(x + length * 0.4, y + half * 2, x, y);
        g.setFill(deep ? DEEP_LEAF : LEAF);
        g.fill();
        g.setStroke(deep ? DEEP_GRAIN : GROOVE);
        g.setLineWidth(0.8);
        g.stroke();
        g.strokeLine(x, y, x + length * 0.8, y);
    }

    /** Corner 0 is the one at the lower right, then clockwise. */
    private static boolean cornerFree(int value, int corner) {
        return value < 2 || value < 4 && corner % 2 == 0;
    }
}
