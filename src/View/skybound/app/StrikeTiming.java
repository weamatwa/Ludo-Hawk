package View.skybound.app;

/**
 * When everything in the {@link StrikeCutIn} happens. Pure functions of the scene's time; shares go from 0 to 1.
 *
 * @param seconds the whole scene
 * @param open the band has opened
 * @param wind the attacker starts to strike
 * @param slide the other colour starts to come in from the right
 * @param hit the two colours meet; it happens once
 * @param close the band starts to close
 */
record StrikeTiming(double seconds, double open, double wind, double slide, double hit, double close) {

    static final StrikeTiming FULL = new StrikeTiming(1.7, 0.24, 0.30, 0.42, 0.74, 1.40);
    static final StrikeTiming BRIEF = new StrikeTiming(0.9, 0.16, 0.14, 0.24, 0.40, 0.68);

    /** The brightest moment of the flash. It must stay gentle: well under 60% white. */
    static final double FLASH = 0.5;
    private static final double FLASH_UP = 0.035;
    private static final double FLASH_DOWN = 0.26;
    private static final double SHAKE = 0.30;
    /** The gold line is drawn this long before the band opens, and leaves this long after it has closed. */
    private static final double LINE = 0.09;

    /** Quick from the first moment, but still a movement one can see at 60 pictures a second. */
    private static final Ease OPEN = new Ease(0.25, 0.5, 0.15, 1);

    static StrikeTiming of(boolean brief) {
        return brief ? BRIEF : FULL;
    }

    private static double part(double t, double from, double to) {
        return Ease.clamp((t - from) / (to - from));
    }

    /** How much of the gold line is drawn: from nothing, whole during the scene, to nothing. */
    double line(double t) {
        return Math.min(Ease.TRAVEL.at(part(t, 0, LINE)), 1 - Ease.TRAVEL.at(part(t, seconds - LINE, seconds)));
    }

    /** How far the band is open. */
    double band(double t) {
        double shut = 1 - part(t, close, seconds - LINE * 0.6);
        return Math.min(OPEN.at(part(t, LINE * 0.6, open + 0.1)), 1 - Math.pow(1 - shut, 3));
    }

    /** The attacker's way in from the left. */
    double enter(double t) {
        return OPEN.at(part(t, LINE * 0.6, open + 0.22));
    }

    /** From calm to strike; it is complete at the hit and quickest just before it. */
    double strike(double t) {
        double x = part(t, wind, hit);
        return x * x * (3 - 2 * x) * 0.4 + x * x * x * 0.6;
    }

    /** The attacker's body: a little back first (below 0), then forward to 1 at the hit, where it stays. */
    double lunge(double t) {
        double x = part(t, wind, hit);
        return x * x * x * x - 0.9 * x * (1 - x) * (1 - x);
    }

    /** The other colour's way in: it gets faster until it meets the attacker's at the hit. */
    double meet(double t) {
        double x = part(t, slide, hit);
        return x * x * (0.25 + 0.75 * x);
    }

    /** From calm to shock. */
    double shock(double t) {
        return Ease.LIFT.at(part(t, hit, hit + 0.16));
    }

    /** From shock to sad, while the band closes. */
    double sad(double t) {
        return Ease.TRAVEL.at(part(t, close - 0.28, close + 0.14));
    }

    /** The white-gold light at the hit, 0 to {@link #FLASH}; none at all in high contrast. */
    double flash(double t, boolean highContrast) {
        if (highContrast || t < hit - FLASH_UP || t > hit + FLASH_DOWN) {
            return 0;
        }
        double down = 1 - part(t, hit, hit + FLASH_DOWN);
        return FLASH * part(t, hit - FLASH_UP, hit) * down * down;
    }

    /** How the band trembles after the hit, -1 to 1; still before it and soon after. */
    double shake(double t) {
        if (t <= hit || t >= hit + SHAKE) {
            return 0;
        }
        double x = (t - hit) / SHAKE;
        return Math.sin(x * Math.PI * 5) * (1 - x) * (1 - x);
    }

    /** The spark that runs along the cut and out of the band at the hit, 1 at its brightest. */
    double spark(double t) {
        double x = part(t, hit, hit + 0.34);
        return t < hit ? 0 : (1 - x) * (1 - x);
    }

    /** Seconds since the hit, below 0 before it. */
    double since(double t) {
        return t - hit;
    }

    /** How clearly the words stand there. */
    double words(double t) {
        return Math.min(part(t, open - 0.06, open + 0.1), 1 - part(t, close - 0.10, close + 0.02));
    }

    /** Whether the sound of the hit has to be asked for by now; {@code early} is in the scene's own seconds. */
    boolean sounds(double t, double early) {
        return t + early >= hit;
    }
}
