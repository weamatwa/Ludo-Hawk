package View.skybound.app;

import View.skybound.art.ArtKit;

/**
 * Everything needed to draw the hawk in one frame, in 3D or painted.
 *
 * @param x the point on the board under the hawk
 * @param y the same, down the screen
 * @param height how far above that point its body is, in pixels up the screen
 * @param scale pixels for one unit of the model (about the length of its body)
 * @param heading where it looks on the screen, in radians
 * @param pitch how far its body is raised, in degrees; negative in a dive
 * @param bank -1 to 1, the right wing down when positive
 * @param beat the wing beat, 0 to 1
 * @param effort how far the wings beat, 0 gliding to 1
 * @param fold 0 wings spread, 1 against the body
 * @param reach the legs, 0 tucked in to 1 stretched
 * @param grip the claws, 0 open to 1 closed
 * @param tail 0 narrow to 1 a wide fan
 * @param headTurn -1 to 1
 * @param raise 0 to 1, how much higher than usual the wings beat (while it carries a piece)
 */
record HawkState(double x, double y, double height, double scale, double heading, double pitch, double bank,
                 double beat, double effort, double fold, double reach, double grip, double tail, double headTurn,
                 double raise) {

    /** Wingspan of the spread model, in its own units. */
    static final double SPAN = 2.7;
    /** The size of the hawk at rest and in flight, in cells for one unit of the model. */
    static final double PERCHED_SCALE = 1.8;
    static final double FLYING_SCALE = 4.5 / SPAN;
    /** How upright it sits, in degrees. */
    static final double SITTING = 60;
    /** How far above its feet the body of the sitting hawk is, in cells. */
    static final double STAND = 0.46 * PERCHED_SCALE * Math.cos(Math.toRadians(HawkStage3D.TILT));
    /** How high it flies, in cells above {@link #STAND}. */
    static final double CRUISE = 2.0;

    /** The same moment for the painted hawk, used on computers without 3D graphics. */
    ArtKit.HawkPose painted(double cell) {
        return new ArtKit.HawkPose(x, y - height, scale * SPAN / 300, heading, beat, bank, fold,
                fold > 0.85 && reach > 0.9, headTurn, Ease.clamp((height / cell - STAND) / CRUISE), 1);
    }
}
