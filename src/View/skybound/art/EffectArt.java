package View.skybound.art;

import View.skybound.art.EffectSprites.Pic;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * The bursts of captures and the celebrations of winners, see {@link Look}. Nothing for "" or an unknown one. A moment
 * depends only on the arguments. Nothing here flashes: light comes once and fades, and fireworks open
 * {@value #EVERY} seconds apart, so there are never three flashes in a second.
 */
public final class EffectArt {

    /** How long a burst lasts, in seconds. */
    public static final double BURST = 0.9;
    /** How long a celebration goes on, in seconds; it fades out at its end. */
    public static final double PARTY = 7;
    /** How far a burst reaches from its middle, in squares. */
    public static final double REACH = 3;

    /** The most pictures one frame places. */
    static final int BURST_HIGH = 34;
    static final int BURST_LOW = 16;
    static final int PARTY_HIGH = 160;
    static final int PARTY_LOW = 64;
    /** From one firework to the next, in seconds. */
    static final double EVERY = 0.45;

    private static final double FADE = 1.3;
    private static final double OPEN = 1.5;
    private static final Color GOLD = Color.web("#EBB13A");
    private static final Color CREAM = Color.web("#F3E6C8");
    private static final Color HAWK = Color.web("#D9BC8E");
    private static final Color ICE = Color.web("#9FDCF7");
    private static final Color VIOLET = Color.web("#8E7BFF");
    private static final Color FIRE = Color.web("#F2661B");
    private static final Color GREEN = Color.web("#35E0A0");
    private static final Color TEAL = Color.web("#38C6E8");
    private static final Color NIGHT = Color.web("#08132B");
    private static final Color[] SKY = {GOLD, Color.web("#FF7A66"), Color.web("#62C4FF"), Color.web("#B795FF")};

    /** Places one picture, {@code halfW} and {@code halfH} around its middle, turned by {@code angle} degrees; a negative {@code halfH} mirrors it. */
    interface Pen {
        void put(Pic pic, Color tint, double x, double y, double halfW, double halfH, double angle, double alpha);
    }

    private EffectArt() {
    }

    /**
     * One moment of a burst.
     *
     * @param size a square of the board
     * @param age 0 at the hit, 1 at the end
     */
    public static void burst(GraphicsContext g, String capture, Color own, double x, double y, double size, double age,
                             boolean low) {
        double before = g.getGlobalAlpha();
        burst(pen(g, before), capture, own, x, y, size, age, low);
        g.setGlobalAlpha(before);
    }

    /** One moment of a celebration over a whole area. @param at seconds since it began */
    public static void party(GraphicsContext g, String victory, Color own, double w, double h, double at, boolean low) {
        double shown = shown(at);
        double dark = veil(victory);
        if (shown <= 0 || dark < 0 || !(w > 0 && h > 0)) {
            return;
        }
        double before = g.getGlobalAlpha();
        if (dark > 0) { // evening falls, so that the lights show by day as well
            g.setGlobalAlpha(before * dark * shown);
            g.setFill(NIGHT);
            g.fillRect(0, 0, w, h);
        }
        party(pen(g, before), victory, own, w, h, at, low);
        g.setGlobalAlpha(before);
    }

    /** Makes the pictures of these two now, so that the first burst does not have to wait for them. */
    public static void prepare(String capture, String victory, Color own) {
        Pen maker = (pic, tint, x, y, halfW, halfH, angle, alpha) -> EffectSprites.of(pic, tint);
        for (double age = 0; age < 1; age += 0.2) {
            burst(maker, capture, own, 0, 0, 10, age, false);
        }
        for (double at = 0.1; at < PARTY; at += EVERY) {
            party(maker, victory, own, 100, 100, at, false);
        }
    }

    private static Pen pen(GraphicsContext g, double before) {
        return (pic, tint, x, y, halfW, halfH, angle, alpha) -> {
            g.save();
            g.translate(x, y);
            g.rotate(angle);
            g.setGlobalAlpha(before * Math.min(1, alpha));
            g.drawImage(EffectSprites.of(pic, tint), -halfW, -halfH, 2 * halfW, 2 * halfH);
            g.restore();
        };
    }

    // ---- bursts ----------------------------------------------------------------------------------------------------

    static void burst(Pen out, String capture, Color own, double x, double y, double size, double age, boolean low) {
        if (!(age >= 0 && age < 1) || !(size > 0) || capture == null) {
            return;
        }
        Pen pen = (pic, tint, px, py, halfW, halfH, angle, alpha) -> {
            if (alpha > 0.004 && halfW > 0 && halfH > 0) {
                out.put(pic, tint, x + size * px, y + size * py, size * halfW, size * halfH, angle, alpha);
            }
        };
        double flown = 1 - Math.pow(1 - age, 3);
        switch (capture) {
            case "feathers" -> feathers(pen, own, age, flown, low ? 9 : 18);
            case "ice" -> ice(pen, own, age, flown, low ? 7 : 13, low ? 5 : 14);
            case "stars" -> stars(pen, own, age, flown, low ? 7 : 12, low ? 5 : 14);
            case "embers" -> embers(pen, own, age, flown, low ? 9 : 20, low ? 3 : 7);
            case "lightning" -> lightning(pen, own, age, flown, low ? 3 : 6, low ? 5 : 14);
            default -> { }
        }
    }

    /** One soft light at the hit, which only fades. */
    private static void flash(Pen pen, Color tint, double age, double wide, double strong) {
        double r = wide * (0.8 + 0.35 * age);
        pen.put(Pic.GLOW, tint, 0, 0, r, r, 0, strong * Math.pow(1 - Math.min(1, age / 0.55), 1.6));
    }

    private static void feathers(Pen pen, Color own, double age, double flown, int n) {
        flash(pen, CREAM, age, 1.5, 0.85);
        for (int i = 0; i < n; i++) {
            double way = 2 * Math.PI * (i + 0.7 * part(i, 1)) / n;
            double far = 0.35 + (0.75 + 1.05 * part(i, 2)) * flown;
            double rock = Math.sin(5 * age + 6 * part(i, 3));
            double half = 0.42 + 0.16 * part(i, 4);
            Color c = i % 4 == 0 ? GOLD : i % 4 == 2 ? own : HAWK;
            pen.put(Pic.FEATHER, c, Math.cos(way) * far + 0.12 * rock * age, Math.sin(way) * far + 0.55 * age * age,
                    half, half * (0.72 + 0.28 * Math.cos(4 * age + 6 * part(i, 5))),
                    Math.toDegrees(way) + 70 * (part(i, 6) - 0.5) + 55 * rock * age, 1 - EffectSprites.smooth(0.5, 1, age));
        }
    }

    private static void ice(Pen pen, Color own, double age, double flown, int n, int grains) {
        flash(pen, ICE, age, 1.6, 0.95);
        double fade = 1 - EffectSprites.smooth(0.45, 1, age);
        for (int i = 0; i < n; i++) {
            double way = 2 * Math.PI * (i + 0.5 * part(i, 11)) / n;
            double far = 0.45 + (0.55 + 0.9 * part(i, 12)) * flown;
            double half = (0.34 + 0.24 * part(i, 13)) * (1 - 0.35 * age);
            pen.put(Pic.SHARD, i % 4 == 3 ? own.interpolate(ICE, 0.45) : ICE, Math.cos(way) * far,
                    Math.sin(way) * far + 0.4 * age * age, half, half, Math.toDegrees(way) + 60 * (part(i, 14) - 0.5) * age,
                    fade);
        }
        grains(pen, Color.web("#D9F4FF"), age, flown, grains, 1.9, 0.055, 0.35);
    }

    private static void stars(Pen pen, Color own, double age, double flown, int n, int grains) {
        flash(pen, GOLD, age, 1.5, 0.85);
        grains(pen, GOLD, age, flown, grains, 2, 0.06, 0.1);
        for (int i = 0; i < n; i++) {
            double way = 2 * Math.PI * (i + 0.5 * part(i, 21)) / n;
            double far = 0.4 + (i % 2 == 0 ? 1.35 : 0.8) * (0.85 + 0.3 * part(i, 22)) * flown;
            double half = (i % 2 == 0 ? 0.36 : 0.25) * (1 - 0.5 * age * age);
            pen.put(Pic.STAR, i % 3 == 2 ? own : GOLD, Math.cos(way) * far, Math.sin(way) * far, half, half,
                    -90 + 200 * (part(i, 23) - 0.5) * flown, 1 - EffectSprites.smooth(0.55, 1, age));
        }
    }

    private static void embers(Pen pen, Color own, double age, double flown, int n, int flames) {
        flash(pen, FIRE, age, 1.7, 0.95);
        for (int i = 0; i < flames; i++) { // a crown of flames that shoots up and burns out
            double lean = flames == 1 ? 0 : 2.0 * i / (flames - 1) - 1;
            double tall = (0.62 - 0.22 * Math.abs(lean)) * (0.75 + 0.55 * flown) * (1 - 0.4 * age);
            double way = -Math.PI / 2 + lean * 1.05 + 0.12 * Math.sin(9 * age + 2 * i);
            pen.put(Pic.FLAME, FIRE, lean * 0.35 + Math.cos(way) * tall, 0.3 + Math.sin(way) * tall, tall, tall * 0.42,
                    Math.toDegrees(way), 1 - EffectSprites.smooth(0.25, 0.8, age));
        }
        for (int i = 0; i < n; i++) {
            double way = 2 * Math.PI * (i + part(i, 31)) / n;
            double far = 0.35 + (0.6 + 1.2 * part(i, 32)) * flown;
            double half = (0.1 + 0.1 * part(i, 33)) * (1 - 0.6 * age);
            pen.put(Pic.EMBER, i % 5 == 4 ? own.interpolate(FIRE, 0.4) : FIRE,
                    Math.cos(way) * far + 0.12 * Math.sin(6 * age + i), Math.sin(way) * far * 0.8 - 0.9 * age * age,
                    half, half, 80 * part(i, 34), 1 - EffectSprites.smooth(0.55, 1, age));
        }
    }

    private static void lightning(Pen pen, Color own, double age, double flown, int arcs, int grains) {
        flash(pen, VIOLET, age, 1.7, 0.95);
        // it strikes once and fades: no flicker
        double bolt = 1 - EffectSprites.smooth(0.12, 0.5, age);
        pen.put(Pic.BOLT, VIOLET, 0.18, -1.3, 1.45, 1.05, -98, bolt);
        for (int i = 0; i < arcs; i++) {
            double way = 2 * Math.PI * (i + 0.4 * part(i, 41)) / arcs + 0.3;
            double half = 0.42 + 0.18 * part(i, 42);
            double far = 0.4 + half * 0.8 + 0.45 * flown;
            pen.put(Pic.ARC, i % 3 == 2 ? own : VIOLET, Math.cos(way) * far, Math.sin(way) * far, half, half * 0.8,
                    Math.toDegrees(way), 1 - EffectSprites.smooth(0.25, 0.7, age));
        }
        grains(pen, Color.web("#D5CCFF"), age, flown, grains, 1.9, 0.055, 0.5);
    }

    private static void grains(Pen pen, Color tint, double age, double flown, int n, double wide, double half,
                               double fall) {
        for (int i = 0; i < n; i++) {
            double way = 2 * Math.PI * part(i, 51);
            double far = 0.4 + (wide - 0.4) * (0.35 + 0.65 * part(i, 52)) * flown;
            double r = half * (0.7 + 0.8 * part(i, 53)) * (1 - 0.6 * age);
            pen.put(Pic.GRAIN, tint, Math.cos(way) * far, Math.sin(way) * far + fall * age * age, r, r, 0,
                    1 - EffectSprites.smooth(0.6, 1, age));
        }
    }

    // ---- celebrations ----------------------------------------------------------------------------------------------

    /** How dark the evening behind it gets; -1 for an unknown one. */
    private static double veil(String victory) {
        return switch (victory == null ? "" : victory) {
            case "fireworks" -> 0.64;
            case "aurora" -> 0.66;
            case "phoenix" -> 0.42;
            case "feathers" -> 0.18;
            default -> -1;
        };
    }

    /** It comes softly and fades at its end. */
    static double shown(double at) {
        return at >= 0 && at < PARTY ? EffectSprites.smooth(0, 0.6, at) * (1 - EffectSprites.smooth(PARTY - FADE, PARTY, at))
                : 0;
    }

    static void party(Pen out, String victory, Color own, double w, double h, double at, boolean low) {
        double shown = shown(at);
        if (shown <= 0 || !(w > 0 && h > 0) || victory == null) {
            return;
        }
        Pen pen = (pic, tint, x, y, halfW, halfH, angle, alpha) -> {
            double far = Math.max(halfW, Math.abs(halfH)) * 1.42;
            if (alpha * shown > 0.004 && halfW > 0 && halfH != 0 && x > -far && y > -far && x < w + far && y < h + far) {
                out.put(pic, tint, x, y, halfW, halfH, angle, alpha * shown);
            }
        };
        switch (victory) {
            case "fireworks" -> fireworks(pen, own, w, h, at, low);
            case "feathers" -> falling(pen, w, h, at, low);
            case "aurora" -> aurora(pen, w, h, at, low);
            case "phoenix" -> rising(pen, own, w, h, at, low);
            default -> { }
        }
    }

    private static void fireworks(Pen pen, Color own, double w, double h, double at, boolean low) {
        double unit = Math.min(w, h);
        int outer = low ? 13 : 24;
        int inner = low ? 0 : 10;
        for (int i = 0; ; i++) {
            double t = at - (0.5 + EVERY * i); // since it opened
            if (t < -0.5 || 0.5 + EVERY * i > PARTY - 1) {
                return;
            }
            if (t >= OPEN) {
                continue;
            }
            // to the left, to the right, and now and then over the middle, so that they surround a card
            double x = w * (i % 5 == 4 ? 0.4 + 0.2 * part(i, 61) : i % 2 == 0 ? 0.08 + 0.18 * part(i, 61)
                    : 0.74 + 0.18 * part(i, 61));
            double y = h * (i % 5 == 4 ? 0.13 : 0.17 + 0.36 * part(i, 62));
            Color tint = i % 2 == 0 ? own.interpolate(Color.WHITE, 0.12) : SKY[i / 2 % SKY.length];
            if (t < 0) {
                double k = -t / 0.5;
                pen.put(Pic.STREAK, GOLD, x + unit * 0.02 * k, y + unit * 0.5 * k * k, unit * 0.06, unit * 0.011, -90,
                        0.9 * EffectSprites.smooth(0, 0.3, 1 - k));
                continue;
            }
            double k = t / OPEN;
            double big = unit * (0.22 + 0.08 * part(i, 63));
            double flown = 1 - Math.pow(1 - k, 3.4);
            double fade = 1 - EffectSprites.smooth(0.45, 1, k);
            double soft = EffectSprites.smooth(0, 0.08, k) * Math.pow(1 - k, 2);
            pen.put(Pic.GLOW, tint, x, y, big * 1.15, big * 1.15, 0, 0.42 * soft);
            for (int s = 0; s < outer + inner; s++) {
                boolean in = s >= outer;
                int seed = 97 * i + s;
                double way = 2 * Math.PI * (in ? (s - outer + 0.5) / inner : (s + 0.35 * part(seed, 64)) / outer);
                double far = big * (in ? 0.5 : 0.88 + 0.14 * part(seed, 65)) * (0.08 + 0.92 * flown);
                double drop = 0.42 * big * k * k;
                double speed = 3.4 * Math.pow(1 - k, 2.4) * (in ? 0.5 : 1);
                double angle = Math.toDegrees(Math.atan2(Math.sin(way) * speed + 0.84 * k, Math.cos(way) * speed));
                double half = big * (0.11 + 0.075 * Math.min(2.6, speed)) * (in ? 0.8 : 1);
                pen.put(Pic.STREAK, in ? GOLD : tint, x + Math.cos(way) * far, y + Math.sin(way) * far + drop, half,
                        big * 0.062 * (1 - 0.4 * k), angle, fade);
            }
        }
    }

    private static void falling(Pen pen, double w, double h, double at, boolean low) {
        double unit = Math.min(w, h);
        int dust = low ? 18 : 60;
        for (int i = 0; i < dust; i++) {
            double way = (part(i, 71) + at * (0.07 + 0.08 * part(i, 72))) % 1;
            double r = unit * (0.003 + 0.004 * part(i, 73));
            pen.put(Pic.GRAIN, GOLD, w * (part(i, 74) + 0.012 * Math.sin(at + 6 * part(i, 75))), h * way, r, r, 0,
                    (0.55 + 0.35 * Math.sin(1.6 * at + 6 * part(i, 76))) * Math.sin(Math.PI * way));
        }
        int n = low ? 20 : 54;
        for (int i = 0; i < n; i++) {
            double near = part(i, 77); // the nearer ones are bigger and faster
            double t = at - 4.4 * (i + part(i, 78)) / n;
            if (t < 0) {
                break;
            }
            double turn = 6 * part(i, 79);
            double half = unit * (0.036 + 0.044 * near);
            double rock = Math.sin(turn + 1.9 * t);
            pen.put(Pic.FEATHER, i % 7 == 3 ? CREAM : GOLD, w * part(i, 80) + unit * 0.05 * rock,
                    -half + h * (0.19 + 0.13 * near) * t + unit * 0.012 * Math.cos(2 * (turn + 1.9 * t)), half,
                    half * (0.62 + 0.38 * Math.cos(turn + 1.3 * t)), 360 * part(i, 81) + 38 * rock, 0.7 + 0.3 * near);
        }
    }

    private static void aurora(Pen pen, double w, double h, double at, boolean low) {
        int stars = low ? 12 : 30;
        for (int i = 0; i < stars; i++) {
            double r = Math.min(w, h) * (0.0022 + 0.0026 * part(i, 91));
            pen.put(Pic.GLOW, Color.WHITE, w * part(i, 92), h * 0.75 * part(i, 93), 2 * r, 2 * r, 0,
                    0.7 + 0.3 * Math.sin(1.4 * at + 6 * part(i, 94)));
        }
        int curtains = low ? 2 : 3;
        int n = low ? 24 : 42;
        for (int c = 0; c < curtains; c++) {
            double come = EffectSprites.smooth(0.35 * c, 0.35 * c + 1.6, at);
            for (int i = 0; i < n; i++) {
                double k = (i + 0.5) / n;
                double wave = 0.6 * Math.sin(5.2 * k + 0.55 * at + 2.1 * c) + 0.4 * Math.sin(11.7 * k - 0.8 * at + 1.3 * c);
                double foot = h * (0.36 + 0.14 * c + 0.075 * wave);
                double tall = h * (0.4 + 0.1 * Math.sin(8.3 * k + 0.7 * at + c)) * (0.4 + 0.6 * come);
                double light = 0.62 + 0.38 * Math.sin(17 * k + 1.5 * c - 1.1 * at) * Math.sin(6.1 * k + 0.5 * at);
                pen.put(Pic.CURTAIN, c == 1 ? TEAL : GREEN, w * (k + 0.012 * wave), foot - tall / 2, w * 1.5 / n, tall / 2,
                        5 * wave, come * light * (c == 1 ? 0.7 : 0.85));
            }
        }
    }

    /** The phoenix, seen from the front: it climbs from below with slow strokes, and its wings reach past a card. */
    private static void rising(Pen pen, Color own, double w, double h, double at, boolean low) {
        double s = Math.min(w * 0.5, h * 0.8);
        double climb = 1 - Math.pow(1 - Math.min(1, at / 3), 3);
        double x = w / 2;
        double y = h * (1.35 - 0.83 * climb - 0.03 * Math.max(0, at - 3));
        double stroke = Math.sin(2 * Math.PI * 0.5 * at);
        pen.put(Pic.GLOW, FIRE, x, y - 0.1 * s, 1.15 * s, 0.95 * s, 0, 0.4);
        int embers = low ? 12 : 40;
        for (int i = 0; i < embers; i++) {
            double way = (part(i, 101) + at * (0.22 + 0.16 * part(i, 102))) % 1;
            double r = s * (0.008 + 0.012 * part(i, 103)) * (1 - 0.6 * way);
            pen.put(Pic.EMBER, i % 6 == 5 ? own.interpolate(FIRE, 0.4) : FIRE,
                    x + 1.9 * s * (part(i, 104) - 0.5) + 0.05 * s * Math.sin(2 * at + i), y + s * (0.9 - 1.7 * way), r, r, 0,
                    Math.sin(Math.PI * way));
        }
        int tail = low ? 5 : 9;
        for (int i = 0; i < tail; i++) {
            double lean = 2.0 * i / (tail - 1) - 1;
            double way = Math.PI / 2 - 0.62 * lean + 0.07 * Math.sin(1.8 * at + 2 * lean);
            double half = s * (0.44 - 0.12 * Math.abs(lean));
            plume(pen, x - 0.03 * s * lean, y + 0.2 * s, way, half, half * 0.2, 0.95);
        }
        for (int side = -1; side <= 1; side += 2) {
            wing(pen, x, y, s, side, stroke, low ? 8 : 15, 1, 0.95);
            wing(pen, x, y, s, side, stroke, low ? 4 : 8, 0.56, 1);
        }
        for (int i = 0; i < 3; i++) { // the crest
            plume(pen, x - 0.005 * s, y - 0.27 * s, -2.0 - 0.3 * i + 0.05 * stroke, s * (0.085 - 0.012 * i), s * 0.022, 1);
        }
        pen.put(Pic.PHOENIX, FIRE, x, y, 0.36 * s, 0.36 * s, 0, 1);
    }

    /** One row of feathers along a raised wing, from the body out to its tip. */
    private static void wing(Pen pen, double x, double y, double s, int side, double stroke, int n, double length,
                             double alpha) {
        for (int i = 0; i < n; i++) {
            double k = i / (n - 1.0);
            double lift = (0.06 + 0.2 * k) * stroke; // the tip bends most
            double ax = 0.04 + 0.44 * k;
            double ay = -0.02 - 0.3 * Math.sin(k * 1.35) - 0.4 * ax * lift;
            // the innermost hangs down, the outermost points out and up
            double way = 1.25 - 1.95 * Math.pow(k, 0.85) - lift;
            double half = s * length * (0.17 + 0.14 * Math.sin(Math.PI * (0.15 + 0.7 * k)));
            double turned = side > 0 ? way : Math.PI - way;
            plume(pen, x + side * ax * s, y + ay * s, turned, half, side * half * 0.24, alpha);
        }
    }

    /** A feather of fire that grows from (x, y); a negative width mirrors its bend. */
    private static void plume(Pen pen, double x, double y, double way, double half, double wide, double alpha) {
        pen.put(Pic.FLAME, FIRE, x + Math.cos(way) * half * 0.94, y + Math.sin(way) * half * 0.94, half, wide,
                Math.toDegrees(way), alpha);
    }

    /** A number from 0 to 1 that depends only on the seed and on what it is for. */
    private static double part(int seed, int use) {
        return TrailPainter.part(seed, use);
    }
}
