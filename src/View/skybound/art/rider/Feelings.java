package View.skybound.art.rider;

/** What every mood does to the body, as plain numbers, and the soft way from one mood to the next. Pure. */
final class Feelings {

    /** Degrees unless said otherwise; forward, down and towards the viewer's right are positive. */
    static final int LEAN = 0;
    static final int NECK = 1;
    static final int HEAD = 2;
    static final int YAW = 3;
    static final int ROLL = 4;
    /** 0 to 1: how far the chest comes out. */
    static final int CHEST = 5;
    /** How far the body sinks or, below 0, rises. */
    static final int SINK = 6;
    /** The upper and the lower lid: how far their edge is above the middle of the eye. */
    static final int LID = 7;
    static final int UNDER_LID = 8;
    /** Above 0 the lids fall towards the beak (anger), below 0 outwards (sorrow). */
    static final int FROWN = 9;
    static final int PUPIL = 10;
    static final int EYE = 11;
    static final int GAZE = 12;
    static final int BEAK = 13;
    /** Per wing (viewer's left, right): 0 folded to 1 spread, and how high it is lifted. */
    static final int LEFT = 14;
    static final int RIGHT = 15;
    static final int LEFT_LIFT = 16;
    static final int RIGHT_LIFT = 17;
    /** 0 to 1: wings hanging tired from the shoulders. */
    static final int DROOP = 18;
    /** 0 to 1: the tail opens; the peacock's train becomes a wheel. */
    static final int FAN = 19;
    static final int TAIL = 20;
    /** 0 closed to 1 open, below 0 pressed down. */
    static final int CREST = 21;
    static final int COUNT = 22;

    private static final double[][] MOODS = new double[Mood.values().length][];

    static {
        //                  lean neck head yaw roll chest sink lid under frown pupil eye gaze beak
        MOODS[Mood.CALM.ordinal()] = new double[]{0, 0, 0, 14, -3, 0, 0, 50, -52, 0, 1, 1, 0, 0,
            0, 0, 0, 0, 0, 0, 0, .12};
        MOODS[Mood.PROUD.ordinal()] = new double[]{-9, -4, -5, 10, 3, 1, -.03, 27, -30, 4, 1, 1, 6, 0,
            .10, .10, -30, -30, 0, 1, 12, .5};
        MOODS[Mood.STRIKE.ordinal()] = new double[]{20, 8, -14, 0, 0, .35, .05, 25, -34, 21, .82, 1.02, 0, 1,
            1, 1, 38, 38, 0, .5, 16, 1};
        MOODS[Mood.SHOCK.ordinal()] = new double[]{-15, -7, 8, -6, 7, .1, -.04, 82, -80, -5, .62, 1.13, 0, .8,
            .38, 1, -12, 30, 0, .3, -14, 1.15};
        MOODS[Mood.SAD.ordinal()] = new double[]{9, 15, 19, -8, -6, -.7, .07, 17, -50, -20, 1.08, 1, -14, 0,
            0, 0, 0, 0, 1, 0, -12, -.55};
    }

    private Feelings() {
    }

    /** The mood's own number. */
    static double at(Mood mood, int what) {
        return MOODS[mood.ordinal()][what];
    }

    /** Fills {@code out} with the body at {@code time} seconds. At second 0 nothing moves by itself. */
    static void blend(Mood from, Mood to, double k, double time, double[] out) {
        double[] a = MOODS[from.ordinal()];
        double[] b = MOODS[to.ordinal()];
        double way = Double.isFinite(k) ? V.clamp(k) : 1;
        // the head starts, the wings follow, the crest and the tail come last
        double head = V.soft(0, .72, way);
        double body = V.soft(.06, .84, way);
        double wings = V.soft(.14, .92, way);
        double last = V.soft(.28, 1, way);
        for (int i = 0; i < COUNT; i++) {
            double t = i >= LEFT && i <= DROOP ? wings : i >= FAN ? last
                    : i == LEAN || i == CHEST || i == SINK ? body : head;
            out[i] = V.mix(a[i], b[i], t);
        }
        double now = Double.isFinite(time) ? time : 0;
        double calm = 1 - .6 * V.mix(tense(from), tense(to), head);
        out[YAW] += calm * (7 * Math.sin(now * .53) + 4 * Math.sin(now * 1.21));
        out[HEAD] += calm * 2.2 * Math.sin(now * .83);
        out[ROLL] += calm * 2.6 * Math.sin(now * .41);
        out[LEAN] += .7 * Math.sin(now * .97);
        double shut = blink(now);
        out[LID] = V.mix(out[LID], -12, shut);
        out[UNDER_LID] = V.mix(out[UNDER_LID], -14, shut);
    }

    private static double tense(Mood m) {
        return m == Mood.STRIKE || m == Mood.SHOCK ? 1 : 0;
    }

    /** 0 open, 1 shut: a short blink about every four seconds, now and then a double one. */
    static double blink(double time) {
        if (time <= 0) {
            return 0;
        }
        long round = (long) (time / 4.1);
        double t = time - round * 4.1 - 1.9 - 1.3 * (round * 7 % 5) / 5;
        double shut = V.soft(0, .07, t) * V.soft(.22, .10, t);
        return round % 3 == 1 ? Math.max(shut, V.soft(.30, .37, t) * V.soft(.52, .40, t)) : shut;
    }

    /** The crest moves a little by itself, in degrees. */
    static double sway(double time) {
        return Double.isFinite(time) ? 1.6 * Math.sin(time * 1.7) : 0;
    }

    /** Breathing, -1 to 1. */
    static double breath(double time) {
        return Double.isFinite(time) ? Math.sin(time * 1.9) : 0;
    }
}
