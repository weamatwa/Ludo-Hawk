package View.skybound.art.rider;

import View.skybound.art.rider.Plumes.Cut;

/** Where every feather of the wings, the tail and the crest is for a pose. */
final class Feathering {

    /** A feather of the folded wing, laid on the skin (right side of the picture). */
    private record Laid(double[] root, double[] dir, double[] up, double length, double bend) { }

    private static final int FIRST = 7;
    private static final int SECOND = 6;
    private static final int COVERTS = 8;
    private static final int SMALLS = 7;

    private final BirdShape b;
    private final Laid[] primary = new Laid[FIRST];
    private final Laid[] secondary = new Laid[SECOND];
    private final Laid[] covert = new Laid[COVERTS];
    private final Laid[] small = new Laid[SMALLS];
    private final Laid[] edge = new Laid[2];
    private final double[] shoulder;

    Feathering(BirdShape shape) {
        b = shape;
        double top = shape.shoulder;
        double end = shape.wingEnd;
        for (int i = 0; i < FIRST; i++) {
            double q = i / (FIRST - 1.0);
            primary[i] = laid(V.mix(84, 116, q), top - .22, V.mix(98, 142, q), V.mix(end + .12, end - .06, q), .012 + .004 * i);
        }
        for (int i = 0; i < SECOND; i++) {
            double q = i / (SECOND - 1.0);
            secondary[i] = laid(V.mix(64, 118, q), top - .13, V.mix(78, 136, q), V.mix(end + .27, end + .15, q), .034 + .003 * i);
        }
        for (int i = 0; i < COVERTS; i++) {
            double q = i / (COVERTS - 1.0);
            covert[i] = laid(V.mix(60, 122, q), top - .03, V.mix(68, 132, q), top - .38 - .06 * Math.sin(q * 3), .046 + .002 * (i & 1));
        }
        for (int i = 0; i < SMALLS; i++) {
            double q = i / (SMALLS - 1.0);
            small[i] = laid(V.mix(62, 122, q), top + .07 - .05 * Math.abs(q - .5), V.mix(62, 128, q), top - .18 - .03 * Math.sin(q * 3), .050 + .003 * (i & 1));
        }
        edge[0] = laid(62, top + .05, 66, top - .30, .040);
        edge[1] = laid(66, top - .16, 78, end + .30, .030);
        shoulder = V.add(shape.skin(84, top), V.of(1, 0, 0), -.05);
    }

    private Laid laid(double yaw, double y, double tipYaw, double tipY, double off) {
        double[] a = b.skin(yaw, y);
        // below the belly the skin turns in, but a wing tip goes on straight down
        double level = Math.max(tipY, b.low + .26);
        double[] c = b.skin(tipYaw, level);
        double[] m = b.skin((yaw + tipYaw) / 2, (y + level) / 2);
        double[] up = V.unit(V.add(b.normal(a), b.normal(c), 1));
        c = V.of(c[0] - .25 * (level - tipY), tipY, c[2]);
        // the root goes under the skin, so that a wing grows out of the shoulder
        a = V.add(a, up, off - .055);
        c = V.add(c, up, off);
        double[] way = V.sub(c, a);
        double length = Math.sqrt(V.dot(way, way));
        double bulge = Math.max(0, V.dot(V.sub(V.add(m, up, off), V.mix(a, c, .5)), up));
        double[] dir = V.unit(V.add(way, up, 4 * bulge));
        return new Laid(a, dir, up, length, -4 * bulge / length);
    }

    // ---- wings ---------------------------------------------------------------------------------------------------

    void wing(Plumes to, int side, double open, double lift, double droop) {
        double l = b.wingLength;
        double w = b.wingWide;
        double arm = l * .40;
        double[] along = reach(side, lift * .82);
        double[] hand = reach(side, lift + 10);
        double[] from = V.of(side * shoulder[0], shoulder[1], shoulder[2] - .02);
        double[] wrist = V.add(from, along, arm);
        for (int i = 0; i < FIRST; i++) {
            double q = i / (FIRST - 1.0);
            double[] root = V.add(wrist, hand, q * l * .13);
            put(to, Cut.BROAD, Plumage.PRIMARY, primary[i], side, open, droop, root, reach(side, lift - 66 + 82 * q),
                    l * (.70 + .22 * Math.sin(Math.PI * (.12 + .72 * q))), w, .016, .004 * i);
        }
        for (int i = 0; i < SECOND; i++) {
            double q = i / (SECOND - 1.0);
            put(to, Cut.BROAD, Plumage.SECONDARY, secondary[i], side, open, droop, V.add(from, along, arm * q * 1.02),
                    reach(side, V.mix(-86, lift - 68, q)), l * V.mix(.56, .66, q), w * 1.06, .017, .030 + .003 * i);
        }
        for (int i = 0; i < COVERTS; i++) {
            double q = i / (COVERTS - 1.0);
            double[] root = q < .7 ? V.add(from, along, arm * q / .7) : V.add(wrist, hand, (q - .7) * l * .55);
            put(to, Cut.BROAD, Plumage.COVERT, covert[i], side, open, droop, root,
                    reach(side, V.mix(-80, lift + 4, Math.pow(q, 1.2))), l * V.mix(.36, .42, q), w * .92, .018, .052 + .002 * i);
        }
        for (int i = 0; i < SMALLS; i++) {
            double q = i / (SMALLS - 1.0);
            double[] root = q < .75 ? V.add(from, along, arm * (q / .75 - .06)) : V.add(wrist, hand, (q - .75) * l * .5);
            put(to, Cut.SMALL, Plumage.SMALL, small[i], side, open, droop, root,
                    reach(side, V.mix(-70, lift + 2, q)), l * .23, w * .80, .020, .070 + .002 * i);
        }
        put(to, Cut.SMALL, Plumage.SMALL, edge[0], side, open, droop, V.add(from, along, -.05), along, arm + .13,
                w * .62, .034, .066);
        put(to, Cut.SMALL, Plumage.SMALL, edge[1], side, open, droop, V.add(wrist, along, -.04), hand, l * .36,
                w * .50, .028, .060);
    }

    /** A direction of the spread wing, {@code up} degrees above level, a little towards the viewer. */
    private static double[] reach(int side, double up) {
        double a = Math.toRadians(up);
        return V.unit(V.of(side * Math.cos(a), Math.sin(a), .10 * Math.cos(a)));
    }

    private void put(Plumes to, Cut cut, int kind, Laid rest, int side, double open, double droop, double[] root,
                     double[] dir, double length, double half, double thick, double above) {
        double t = open;
        double[] face = V.unit(V.of(-.10 * side, 0, 1));
        double hang = droop * (1 - t);
        double[] a = V.of(side * (rest.root[0] + .012 * hang), rest.root[1] - .065 * hang, rest.root[2] + .035 * hang);
        double[] ad = V.unit(V.of(side * (rest.dir[0] + .10 * hang), rest.dir[1], rest.dir[2] + .16 * hang));
        double[] au = V.of(side * rest.up[0], rest.up[1], rest.up[2]);
        // over a middle direction, so that a feather swings outwards and never flips over
        double[] md = V.unit(V.of(side * .75, -.66, .05));
        double[] mu = V.of(side * .75, .1, .6);
        double p = (1 - t) * (1 - t);
        double q = 2 * t * (1 - t);
        double r = t * t;
        double[] d = V.unit(V.add(V.add(V.mix(V.of(0, 0, 0), ad, p), md, q), dir, r));
        double[] u = V.unit(V.add(V.add(V.mix(V.of(0, 0, 0), au, p), mu, q), face, r));
        double[] at = V.mix(a, V.add(root, face, above), t);
        // tired feathers close up a little; at full length they would reach into the ground
        to.put(cut, kind, at, d, u, V.mix(rest.length * (1 - .17 * hang), length, t), half * V.mix(1, 1.12, t), thick, V.mix(rest.bend, -.10, t));
    }

    // ---- tail ----------------------------------------------------------------------------------------------------

    void tail(Plumes to, double fan, double raise) {
        if (b.rider == Rider.PEACOCK) {
            train(to, fan);
            return;
        }
        boolean longTail = b.rider == Rider.CARDINAL;
        int count = 9;
        double length = switch (b.rider) {
            case CARDINAL -> .86;
            case HOOPOE -> .60;
            default -> .36;
        };
        double wide = longTail ? .078 : b.rider == Rider.HOOPOE ? .072 : .066;
        double y = b.low + (longTail ? .14 : .12);
        double[] root = V.add(b.skin(180, y), V.of(0, 0, 1), .10);
        double slope = Math.toRadians((longTail ? -20 : -34) + raise);
        double open = Math.toRadians(V.mix(longTail ? 9 : 11, longTail ? 30 : 36, V.clamp(fan)));
        for (int i = 0; i < count; i++) {
            // from the outside in, so that the middle feathers lie on top
            int k = i / 2;
            int side = (i & 1) == 0 ? 1 : -1;
            double q = side * (1 - k / ((count - 1) / 2.0));
            double a = q * open;
            double[] d = V.of(Math.sin(a), Math.cos(a) * Math.sin(slope), -Math.cos(a) * Math.cos(slope));
            double[] up = V.of(q * .25, Math.cos(slope), Math.sin(slope));
            double[] at = V.add(V.add(root, V.of(q * .05, 0, 0), 1), up, .005 * i);
            to.put(Cut.BROAD, Plumage.TAIL, at, d, up, length * (1 - .10 * q * q), wide, .012, -.05);
        }
    }

    /** The peacock's train: a long folded cloak behind the bird that rises into a wheel. */
    private void train(Plumes to, double fan) {
        double open = V.clamp(fan);
        double[] base = V.of(0, V.mix(.56, .60, open), V.mix(-.36, -.24, open));
        int[] count = {15, 14, 11};
        double[] length = {1.46, 1.12, .76};
        double[] wide = {.165, .138, .125};
        for (int layer = 0; layer < 3; layer++) {
            for (int i = 0; i < count[layer]; i++) {
                double q = 2.0 * i / (count[layer] - 1) - 1;
                double a = Math.toRadians(q * V.mix(9 + 3 * layer, 106 - 5 * layer, open));
                // the middle rises first, the sides follow
                double rise = Math.toRadians(V.mix(-16 + 1.5 * layer, 80, V.clamp(open * 1.25 - .25 * Math.abs(q) * (1 - open))));
                double[] d = V.of(Math.sin(a), Math.cos(a) * Math.sin(rise), -Math.cos(a) * Math.cos(rise));
                // folded it is a round roof, open a flat wheel
                double shut = 1 - open;
                double[] up = V.unit(V.of(q * 1.1 * shut, Math.cos(rise), Math.sin(rise)));
                double[] at = V.add(V.add(base, V.of(q * V.mix(.15, .10, open), -.10 * q * q * shut, 0), 1), up,
                        .030 * layer + .006 * (i & 1));
                to.put(Cut.TRAIN, Plumage.TRAIN, at, d, up, length[layer] * (1 - .05 * q * q),
                        wide[layer] * V.mix(.62, 1, open), .012, V.mix(-.04, .06, open));
            }
        }
    }

    // ---- crest ---------------------------------------------------------------------------------------------------

    void crest(Plumes to, double value) {
        double open = Math.max(0, value);
        double down = Math.max(0, -value);
        switch (b.rider) {
            case PEACOCK -> crown(to, open, down);
            case HOOPOE -> fan(to, open, down);
            case KINGFISHER -> shag(to, open, down);
            case CARDINAL -> peak(to, open, down);
            default -> throw new IllegalStateException();
        }
    }

    private void crown(Plumes to, double open, double down) {
        double[] top = V.of(0, b.head[1] + .135, b.head[2] - .02);
        for (int i = 0; i < 7; i++) {
            double q = i / 3.0 - 1;
            double a = Math.toRadians(q * V.mix(26, 50, open) * (1 - .4 * down));
            double back = Math.toRadians(V.mix(16, 2, open) + 170 * down);
            double[] d = V.of(Math.sin(a), Math.cos(a) * Math.cos(back), -Math.cos(a) * Math.sin(back));
            double[] up = V.of(0, Math.sin(back), Math.cos(back));
            to.put(Cut.RACKET, Plumage.CREST, V.add(top, V.of(q * .035, 0, .004 * (i & 1)), 1), d, up,
                    .33 - .045 * q * q, .040, .008, V.mix(-.10, .02, open));
        }
    }

    private void fan(Plumes to, double open, double down) {
        for (int row = 0; row < 5; row++) {
            double side = row == 0 ? 0 : (row & 1) == 0 ? .5 * ((row + 1) / 2) : -.5 * ((row + 1) / 2);
            int count = 7 - Math.min(2, row / 2);
            for (int i = 0; i < count; i++) {
                double q = i / (count - 1.0);
                double at = V.mix(58, 140, q);
                double[] root = b.surface(V.add(b.head, V.of(side * .05, 0, 0), 1), V.of(side * .22,
                        Math.sin(Math.toRadians(at)), Math.cos(Math.toRadians(at))));
                // pressed down it follows the curve of the head
                double shut = V.mix(V.mix(124, 138, q), at + 112, V.clamp(down / .5));
                double a = Math.toRadians(V.mix(shut, V.mix(42, 168, q), open));
                double splay = side * V.mix(.06, .62, open);
                double[] d = V.unit(V.of(splay, Math.sin(a), Math.cos(a)));
                double[] up = side == 0 ? V.of(1, 0, .35) : V.unit(V.of(side > 0 ? .7 : -.7, 0, .8));
                to.put(Cut.LEAF, Plumage.CREST, V.add(root, d, -.04), d, up,
                        V.mix(.58, .40, Math.abs(q - .35) * 1.1) * (1 - .12 * Math.abs(side)) * (1 - .5 * down), .064, .011,
                        V.mix(.02, -.04, open));
            }
        }
    }

    private void shag(Plumes to, double open, double down) {
        for (int i = 0; i < 13; i++) {
            int row = i < 5 ? 0 : i < 10 ? 1 : 2;
            double q = row == 2 ? (i - 11) * .7 : (i % 5) / 2.0 - 1;
            double yaw = 180 + q * (row == 0 ? 62 : 48);
            double[] way = V.aim(yaw, row == 0 ? 70 : row == 1 ? 46 : 22);
            double[] root = b.surface(b.head, way);
            double[] n = b.normal(root);
            double[] flat = V.unit(V.of(q * .22, V.mix(.66, 1.1, open) - 1.35 * down - .22 * row, -1 + .62 * open));
            double[] d = V.unit(V.mix(V.add(flat, n, .04 + .60 * open), pressed(n), V.clamp(down / .5)));
            // raised, they show their broad side to the front
            double[] up = V.mix(n, V.of(q * .25, .1, -1), .85 * V.clamp(open));
            to.put(Cut.POINTED, Plumage.CREST, V.add(root, d, -.07), d, up, row == 0 ? .44 : row == 1 ? .38 : .30,
                    .084, .018,
                    V.mix(-.08, .05, open) - .24 * down);
        }
    }

    private void peak(Plumes to, double open, double down) {
        double[] top = V.of(0, 1.97 + .10 * open, -.34 + .30 * open);
        for (int i = 0; i < 17; i++) {
            int row = i < 8 ? 0 : i < 14 ? 1 : 2;
            int n = row == 0 ? 8 : row == 1 ? 6 : 3;
            int k = row == 0 ? i : row == 1 ? i - 8 : i - 14;
            double yaw = 360.0 * (k + (row & 1) * .5) / n;
            double[] root = b.surface(b.head, V.aim(yaw, row == 0 ? 46 : row == 1 ? 62 : 74));
            double[] up = b.normal(root);
            double fall = bow(root[1], down);
            root = V.of(root[0], root[1] - fall * .75, root[2] - fall);
            double lying = V.clamp(down / .5);
            // no two tips meet: the peak ends in a few loose points
            double[] apex = V.add(top, V.of(.05 * Math.sin(i * 2.4), -.05 * (i % 3), .06 * Math.cos(i * 2.4)), 1);
            double[] way = V.sub(apex, root);
            double far = Math.sqrt(V.dot(way, way));
            double[] d = V.unit(V.mix(V.add(V.unit(way), up, .12 + .26 * open), pressed(up), lying));
            double[] from = V.add(V.add(root, d, -.10), up, -.030 + .05 * down);
            to.put(Cut.POINTED, Plumage.CREST, from, d, up,
                    V.mix(far * (row == 0 ? .66 : row == 1 ? .88 : 1.0) + .10, .44, lying),
                    row == 0 ? .092 : .072, .020, V.mix(-.10 - .10 * open, -.26, lying));
        }
    }

    /** The way a wet feather lies on the head: back and down, along the skin. */
    private static double[] pressed(double[] normal) {
        double[] back = V.of(0, -.55, -.83);
        return V.unit(V.add(back, normal, -V.dot(back, normal)));
    }

    /** How far the cardinal's own peak falls back when its crest lies down. */
    static double bow(double y, double down) {
        return Math.max(0, y - 1.48) * 2.0 * down;
    }
}
