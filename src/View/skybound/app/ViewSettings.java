package View.skybound.app;

import View.skybound.art.ArtKit;

/**
 * How the Skybound screens look and move. Display only: none of these can change a game.
 *
 * @param mode day or night
 * @param quality low skips the far cloud layers and fine detail
 * @param reducedMotion fades instead of travel and lift; the sky stands still
 * @param colorBlind marks (diamond, circle, square, triangle) on every piece and lane
 * @param highContrast stronger text and outlines
 * @param speed how fast everything moves: 1, 2 or 3 times
 * @param uiScale 0.85 to 1.5, scales text and controls
 * @param sound synthesized sound on or off
 * @param opening whether the flight up to the menu plays when the game starts
 * @param solid the board as a 3D place, or flat
 * @param fullScreen without a window around it
 * @param more what helps while playing: see {@link More}
 */
public record ViewSettings(ArtKit.Mode mode, ArtKit.Quality quality, boolean reducedMotion, boolean colorBlind,
                           boolean highContrast, double speed, double uiScale, boolean sound,
                           boolean opening, boolean solid, boolean fullScreen, More more) {

    /**
     * Help while playing.
     *
     * @param language "en", "he" or "ar"
     * @param turnSeconds how long a person may think about one choice, or 0 for as long as they like
     * @param readAloud questions are read out
     * @param tips one line of help the first time something new comes up
     * @param hearChat what is written in an online room is read out
     * @param music quiet music during the game
     * @param scenes short scenes with the riders: who starts, a capture, the podium
     * @param onePress one press on a pawn moves it; otherwise the first press only shows where it lands
     */
    public record More(String language, int turnSeconds, boolean readAloud, boolean tips, boolean music,
                       boolean hearChat, boolean scenes, boolean onePress) {
        public static final More DEFAULT = new More("en", 0, false, true, false, true, true, true);
    }

    public ViewSettings(ArtKit.Mode mode, ArtKit.Quality quality, boolean reducedMotion, boolean colorBlind,
                        boolean highContrast, double speed, double uiScale, boolean sound,
                        boolean opening, boolean solid, boolean fullScreen) {
        this(mode, quality, reducedMotion, colorBlind, highContrast, speed, uiScale, sound, opening, solid, fullScreen,
                More.DEFAULT);
    }

    public ViewSettings withMore(More m) {
        return new ViewSettings(mode, quality, reducedMotion, colorBlind, highContrast, speed, uiScale, sound,
                opening, solid, fullScreen, m);
    }

    public ViewSettings withLanguage(String l) {
        return withMore(new More(l, more.turnSeconds, more.readAloud, more.tips, more.music, more.hearChat, more.scenes,
                more.onePress));
    }

    public ViewSettings withTurnSeconds(int s) {
        return withMore(new More(more.language, s, more.readAloud, more.tips, more.music, more.hearChat, more.scenes,
                more.onePress));
    }

    public ViewSettings withReadAloud(boolean on) {
        return withMore(new More(more.language, more.turnSeconds, on, more.tips, more.music, more.hearChat, more.scenes,
                more.onePress));
    }

    public ViewSettings withTips(boolean on) {
        return withMore(new More(more.language, more.turnSeconds, more.readAloud, on, more.music, more.hearChat, more.scenes,
                more.onePress));
    }

    public ViewSettings withMusic(boolean on) {
        return withMore(new More(more.language, more.turnSeconds, more.readAloud, more.tips, on, more.hearChat, more.scenes,
                more.onePress));
    }

    public ViewSettings withHearChat(boolean on) {
        return withMore(new More(more.language, more.turnSeconds, more.readAloud, more.tips, more.music, on, more.scenes,
                more.onePress));
    }

    public ViewSettings withScenes(boolean on) {
        return withMore(new More(more.language, more.turnSeconds, more.readAloud, more.tips, more.music, more.hearChat,
                on, more.onePress));
    }

    public ViewSettings withOnePress(boolean on) {
        return withMore(new More(more.language, more.turnSeconds, more.readAloud, more.tips, more.music, more.hearChat,
                more.scenes, on));
    }

    /** Whether the riders' short scenes are shown: wanted, and movement is not reduced. */
    public boolean showsScenes() {
        return more.scenes && !reducedMotion;
    }

    public static ViewSettings defaults() {
        return new ViewSettings(ArtKit.Mode.DAY, ArtKit.Quality.HIGH, false, false, false, 1.0, 1.0, true, true, true, true, More.DEFAULT);
    }

    public ViewSettings withMode(ArtKit.Mode m) {
        return new ViewSettings(m, quality, reducedMotion, colorBlind, highContrast, speed, uiScale, sound,
                opening, solid, fullScreen, more);
    }

    public ViewSettings withQuality(ArtKit.Quality q) {
        return new ViewSettings(mode, q, reducedMotion, colorBlind, highContrast, speed, uiScale, sound,
                opening, solid, fullScreen, more);
    }

    public ViewSettings withReducedMotion(boolean on) {
        return new ViewSettings(mode, quality, on, colorBlind, highContrast, speed, uiScale, sound,
                opening, solid, fullScreen, more);
    }

    public ViewSettings withColorBlind(boolean on) {
        return new ViewSettings(mode, quality, reducedMotion, on, highContrast, speed, uiScale, sound,
                opening, solid, fullScreen, more);
    }

    public ViewSettings withHighContrast(boolean on) {
        return new ViewSettings(mode, quality, reducedMotion, colorBlind, on, speed, uiScale, sound,
                opening, solid, fullScreen, more);
    }

    public ViewSettings withSpeed(double s) {
        return new ViewSettings(mode, quality, reducedMotion, colorBlind, highContrast, s, uiScale, sound,
                opening, solid, fullScreen, more);
    }

    public ViewSettings withUiScale(double s) {
        return new ViewSettings(mode, quality, reducedMotion, colorBlind, highContrast, speed,
                Math.max(0.85, Math.min(1.5, s)), sound, opening, solid, fullScreen, more);
    }

    public ViewSettings withSound(boolean on) {
        return new ViewSettings(mode, quality, reducedMotion, colorBlind, highContrast, speed, uiScale, on,
                opening, solid, fullScreen, more);
    }

    public ViewSettings withOpening(boolean on) {
        return new ViewSettings(mode, quality, reducedMotion, colorBlind, highContrast, speed, uiScale, sound, on,
                solid, fullScreen, more);
    }

    public ViewSettings withSolid(boolean on) {
        return new ViewSettings(mode, quality, reducedMotion, colorBlind, highContrast, speed, uiScale, sound,
                opening, on, fullScreen, more);
    }

    public ViewSettings withFullScreen(boolean on) {
        return new ViewSettings(mode, quality, reducedMotion, colorBlind, highContrast, speed, uiScale, sound,
                opening, solid, on, more);
    }

    /** The opening is all camera movement, so with reduced motion the game starts on the finished menu. */
    public boolean playsOpening() {
        return opening && !reducedMotion;
    }

    /** The speed as a whole number, 1 to 3 (older settings files may hold 1.75). */
    public int times() {
        return speed > 2.4 ? 3 : speed > 1.2 ? 2 : 1;
    }

    /** The next speed: 1, 2, 3 and 1 again. */
    public ViewSettings faster() {
        return withSpeed(times() % 3 + 1);
    }

    /** A duration in seconds, scaled by the speed setting. */
    public double dur(double seconds) {
        return seconds / speed;
    }
}
