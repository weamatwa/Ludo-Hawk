package View.skybound.app;

/**
 * The time of day in the sky follows the race: morning while everyone is far from home, a sunset as someone comes
 * near, and gold when the last steps are left.
 *
 * @param sunset how much of the sunset is seen, 0 to 1
 * @param gold how much of the golden sky is seen over it, 0 to 1
 */
record Daylight(double sunset, double gold) {

    static final Daylight MORNING = new Daylight(0, 0);
    private static final double EVENING_FROM = 0.40;
    private static final double EVENING_TO = 0.72;
    private static final double GOLD_FROM = 0.80;
    private static final double GOLD_TO = 0.95;

    /** The sky when the leader has done {@code way} (0 to 1) of the way home. */
    static Daylight at(double way) {
        return new Daylight(ramp(way, EVENING_FROM, EVENING_TO), ramp(way, GOLD_FROM, GOLD_TO));
    }

    private static double ramp(double way, double from, double to) {
        double t = Ease.clamp((way - from) / (to - from));
        return t * t * (3 - 2 * t);
    }
}
