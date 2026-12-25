package View.skybound.art;

import Model.PlayerColor;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.Map;
import java.util.Set;

/**
 * Everything the Skybound screen draws, as one interface between the screen (which knows the game) and the art (which
 * knows only shapes, light and colour). The art never reads or changes the game's state beyond the {@link Model.Board}
 * it is given for the static layer; the screen tells it where and how to draw everything else.
 * <p>
 * All methods paint into the given context in pixels, are called on the JavaFX thread, and must not keep references
 * to the context. Painting must be cheap enough for 60 frames a second on an ordinary laptop at {@link Quality#HIGH};
 * anything expensive is cached by the implementation, keyed by size and theme.
 */
public interface ArtKit {

    enum Quality { LOW, HIGH }

    enum Mode { DAY, NIGHT }

    /**
     * The sky behind everything.
     *
     * @param time seconds since the screen opened (drives clouds, birds, sun shimmer)
     * @param parallaxX -1 to 1, from the cursor; moves the far layers a few pixels only
     * @param parallaxY -1 to 1
     * @param pace 1 normal, 0.25 under Hawk Vision, 0 when reduced motion is on
     * @param clearing 0 to 1: the clouds part and light comes through (victory)
     * @param hawkPass -1 when no hawk crosses the horizon now, else 0 to 1 progress of a rare distant hawk crossing
     */
    record SkyState(double time, double parallaxX, double parallaxY, double pace, double clearing, double hawkPass) { }

    /**
     * One piece as it should look now.
     *
     * @param x centre x
     * @param y centre y of the piece's base (where its contact shadow is)
     * @param radius base radius
     * @param lift pixels above the base (selection lift, landing bounce); the shadow stays at y and softens
     * @param hover 0 to 1
     * @param selected 0 to 1
     * @param dim 0 to 1: how much it recedes (pieces that can't move while another is chosen)
     * @param movable true when this piece can move now: a quiet marker, never a blinking glow
     * @param time seconds, for the slow movable marker
     */
    record PieceLook(PlayerColor color, double x, double y, double radius, double lift, double hover,
                     double selected, double dim, boolean movable, double time) { }

    /**
     * The static board: stone tiles, bevels, engraved square marks, home lanes, the finish and the four sanctuaries.
     * Called rarely (on resize, theme change or when a piece gets home); the screen caches the result.
     *
     * @param seated the colours that are playing; empty sanctuaries are drawn quieter
     * @param home pieces home per colour; each one makes its sanctuary a little more refined
     */
    void paintBoard(GraphicsContext g, BoardLayout layout, Set<PlayerColor> seated, Map<PlayerColor, Integer> home);

    /**
     * Everything behind the board, in one call. Used for still images (the share card). The live screen composes the
     * sky from {@link #skyLayers} and {@link #paintSkyDetails} instead, so it never repaints the whole sky per frame.
     */
    void paintSky(GraphicsContext g, double width, double height, SkyState sky);

    /**
     * The sky as cached layers for the live screen, back to front. Layer 0 is the still background (gradient, sun or
     * moon, stars and constellations). Every further layer is a cloud bank exactly {@code width} wide that tiles
     * seamlessly left to right; the screen slides each bank at {@link #cloudSpeed(int)} pixels a second and moves the
     * far layers by the parallax. Built once per size, mode and quality; never per frame.
     */
    default java.util.List<javafx.scene.image.Image> skyLayers(int width, int height) {
        javafx.scene.canvas.Canvas c = new javafx.scene.canvas.Canvas(width, height);
        paintSky(c.getGraphicsContext2D(), width, height, new SkyState(0, 0, 0, 0, 0, -1));
        return java.util.List.of(c.snapshot(null, null));
    }

    /** Speed of cloud bank {@code layer} (1 is the farthest), in pixels a second at normal pace. */
    default double cloudSpeed(int layer) {
        return 2 + 2 * layer;
    }

    /**
     * The small moving details over the clouds, on a transparent canvas: distant birds, the rare hawk crossing the
     * horizon. Cheap: a few strokes, no full-size images.
     */
    default void paintSkyDetails(GraphicsContext g, double width, double height, SkyState sky) {
    }

    /** One piece with its contact shadow. */
    void paintPiece(GraphicsContext g, PieceLook piece);

    /** The league of each player's pieces, 0 for the first; who is not in it has the plain gold rim. */
    default void setLeagues(java.util.Map<PlayerColor, Integer> leagues) {
    }

    /** What each player wears; who is not in it has the plain look. */
    default void setLooks(java.util.Map<PlayerColor, Look> looks) {
    }

    /** The board and sky of this screen: "sunset", "frost", "stars", or "" for the usual one. */
    default void setTheme(String theme) {
    }

    /** The theme shown now: "sunset", "frost", "stars", or "" for the usual look. */
    default String theme() {
        return "";
    }

    /** Works out the pictures of {@code theme} in the background, so that {@link #setTheme} finds them ready. */
    default void prepareTheme(String theme) {
    }

    /**
     * Whether {@link #skyLayers} of this size can be had without a pause. Asking starts the work in the background;
     * until it is done the screen goes on showing the sky it has.
     */
    default boolean isSkyReady(int width, int height) {
        return true;
    }

    /** The colours of the theme shown now, in the current mode; null for the usual look. */
    default Scenery scenery() {
        return null;
    }

    default Look look(PlayerColor color) {
        return Look.PLAIN;
    }

    /** The colour of the rim of {@code color}'s pieces. */
    default Color rim(PlayerColor color) {
        return palette().gold();
    }

    /**
     * One die.
     *
     * @param value the face to show (the model's value once settled)
     * @param faces 6 for the step die, 3 for Boost, 6 for UltraBoost
     * @param tumble 0 when settled, up to 1 while rolling (blur and tilt)
     * @param angle radians of rotation in the plane
     * @param multiplier true for the multiplier die (navy with gold pips), false for the step die (ivory)
     */
    void paintDie(GraphicsContext g, double cx, double cy, double size, int value, int faces, double tumble,
                  double angle, boolean multiplier);

    /** One die in the style its player wears; the look of the plain one is {@link #paintDie} without a style. */
    default void paintDie(GraphicsContext g, double cx, double cy, double size, int value, int faces, double tumble,
                          double angle, boolean multiplier, Look.Style style) {
        paintDie(g, cx, cy, size, value, faces, tumble, angle, multiplier);
    }

    /**
     * The hawk, seen from above, for the Hawk Dive and the victory.
     *
     * @param heading radians, the direction it flies
     * @param wingPhase 0 to 1, one full wing beat
     * @param shadowOnly true to draw only its soft shadow on the board
     */
    void paintHawk(GraphicsContext g, double x, double y, double scale, double heading, double wingPhase,
                   double alpha, boolean shadowOnly);

    /**
     * The living hawk's pose for one frame. The screen moves the bird; the art draws it.
     *
     * @param x centre x of the bird (its body, not its shadow)
     * @param y centre y
     * @param scale 1 is a wingspan of about 300 px fully spread
     * @param heading radians, the direction the head points
     * @param wingPhase 0 to 1 through one wing beat; held still while gliding
     * @param bank -1 to 1: rolling into a turn, left wing down (negative) or right wing down (positive); the lower
     *     wing looks shorter and darker, the upper wing longer and lit
     * @param fold 0 wings fully spread, 1 wings folded against the body (perched or in the steep part of a dive)
     * @param perched true when standing on a surface: folded wings, tail down, legs and talons visible, head may turn
     * @param headTurn -1 to 1, the head turned left or right while perched (0 straight)
     * @param altitude 0 on the board, 1 high above it: the shadow falls further from the bird, larger and softer
     * @param alpha 0 to 1
     */
    record HawkPose(double x, double y, double scale, double heading, double wingPhase, double bank, double fold,
                    boolean perched, double headTurn, double altitude, double alpha) {
        /** The same pose, shown only by {@code share} (0 to 1). */
        public HawkPose faded(double share) {
            return new HawkPose(x, y, scale, heading, wingPhase, bank, fold, perched, headTurn, altitude, alpha * share);
        }
    }

    /**
     * The living hawk: its shadow on the board (offset by altitude, from a light at the upper left) and the bird.
     * Defaults to the simpler {@link #paintHawk}.
     */
    default void paintHawkPose(GraphicsContext g, HawkPose p) {
        double off = 12 + 70 * p.altitude();
        paintHawk(g, p.x() + off, p.y() + off * 1.3, p.scale() * (1 + 0.2 * p.altitude()), p.heading(),
                p.wingPhase(), p.alpha() * (0.55 - 0.3 * p.altitude()), true);
        paintHawk(g, p.x(), p.y(), p.scale(), p.heading(), p.wingPhase(), p.alpha(), false);
    }

    /**
     * Whether the sanctuaries are floating islands. When true, {@link #paintBoard} leaves each colour's 6 x 6
     * sanctuary block open (transparent), so the sky shows through, and the screen places {@link #island} images in
     * those openings, with {@link #mist} drifting underneath. When false, the board paints its sanctuary discs as before.
     */
    default boolean floatingIslands() {
        return false;
    }

    /**
     * A floating island for one colour, seen from above with a slight tilt, as a square image of side {@code size}
     * (six cells). Its top surface is a circle centred in the image with radius {@code 0.425 * size}: the four
     * sockets sit at {@link BoardLayout#slot} positions on it, the emblem in the middle. Below the top, the underside
     * rock shows as a crescent of strata toward the bottom of the image, with a soft shadow; the rest of the image is
     * transparent. Each piece home adds a fine engraved ring, as on the sanctuaries. Cached by the implementation.
     */
    default javafx.scene.image.Image island(PlayerColor color, double size, int homeCount, boolean seated) {
        return null;
    }

    /**
     * Mist banks that drift through the opening under the islands, as images of width {@code 2 * size} and height
     * {@code size} that tile left to right. Back to front. Cached.
     */
    default java.util.List<javafx.scene.image.Image> mist(double size) {
        return java.util.List.of();
    }

    /**
     * A floating island as a real 3D model (JavaFX 3D), the full island: top, rim and the rocky underside.
     * <p>
     * Model units are pixels. The top surface lies in the X-Z plane at y = 0 (JavaFX y points down), centred on the
     * origin, a roughly circular platform of radius about {@code 0.40 * size}; the underside hangs below it (positive
     * y) down to about {@code 0.85 * size}. The screen places the group, tilts it toward the viewer, bobs and sways
     * it, and lights the scene; the model brings its own materials. {@link #socket} gives the four sockets on the top
     * surface where the pieces stand (the screen projects them every frame).
     */
    interface Island3D {
        /** The id of the see-through spray at the foot of the waterfall. */
        String SPRAY = "spray";

        /** The model. */
        javafx.scene.Group node();

        /** Socket {@code i} (0 to 3) on the top surface, in model coordinates. */
        javafx.geometry.Point3D socket(int i);

        /** Small life in the model itself (drifting pebbles, a thin waterfall), {@code time} in seconds. */
        default void animate(double time) {
        }
    }

    /**
     * The lights of the 3D island scene (sun, sky fill, rim, ambient), for a view of {@code width} x {@code height}
     * pixels. Empty means the screen's own simple lighting. The art owns the lighting so its previews and the game
     * look the same.
     */
    default java.util.List<javafx.scene.LightBase> islandLights(double width, double height) {
        return java.util.List.of();
    }

    /** A 3D island for one colour, or null when the art draws no 3D islands. {@code size} is six cells in pixels. */
    default Island3D island3D(PlayerColor color, double size, int homeCount, boolean seated) {
        return null;
    }

    /**
     * The background of the sky later in the game, in the colours of the current mode: a sunset, or all gold for the
     * last steps. Null means the sky does not change.
     */
    default javafx.scene.image.Image eveningSky(int width, int height, boolean gold) {
        return null;
    }

    /**
     * Single clouds with soft edges, twice as wide as high, for flying past them in 3D. In the colours of the current
     * mode. Cached. Empty means the art draws none.
     */
    default java.util.List<javafx.scene.image.Image> cloudPictures() {
        return java.util.List.of();
    }

    /** One drifting gold feather. */
    void paintFeather(GraphicsContext g, double x, double y, double angle, double scale, double alpha);

    /** The HAWK wordmark with its emblem, centred at ({@code cx}, {@code cy}). */
    void paintLogo(GraphicsContext g, double cx, double cy, double width);

    /** The program's icon in several sizes, for the window and the taskbar; empty when the pictures are missing. */
    default java.util.List<javafx.scene.image.Image> icons() {
        return java.util.List.of();
    }

    /** A player's emblem: gem colour plus the colour-blind mark (diamond, circle, square, triangle). */
    void paintEmblem(GraphicsContext g, PlayerColor color, double cx, double cy, double radius);

    /** The design tokens of the current mode. */
    Palette palette();

    void setMode(Mode mode);

    void setQuality(Quality quality);

    /** Colour-blind mode: marks on every piece, lane and start square. */
    void setColorBlind(boolean on);

    /** The colours and fonts the screen uses for its own text and controls. */
    interface Palette {
        Color text();

        Color mutedText();

        Color gold();

        Color glass();

        Color engraving();

        Color player(PlayerColor color);

        /** The display family (Georgia). */
        Font display(double size);

        /** The UI family (Segoe UI), also used for Hebrew. */
        Font ui(double size);

        /** The UI family, semibold. */
        Font uiStrong(double size);
    }
}
