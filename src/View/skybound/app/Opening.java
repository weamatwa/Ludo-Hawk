package View.skybound.app;

import View.skybound.art.ArtKit;

/**
 * Plays the opening over the menu: puts the flight behind it, brings the menu in, and takes everything away again when
 * the flight ends or is skipped. When something comes after it, the finished menu is seen for a moment first.
 */
public final class Opening {

    /** Seconds the finished menu stays before {@link #onEnd} covers it. */
    static final double PAUSE = 2;

    private final ArtKit art;
    private final SoundBank sound;
    private final SkyboundShell shell;
    private final MenuScreen menu;
    private Runnable onEnd;
    private final FrameLoop loop;
    private AscentView view;
    private FrameLoop.Part pause;
    private double left;

    public Opening(ArtKit art, SoundBank sound, SkyboundShell shell, MenuScreen menu, FrameLoop loop) {
        this.art = art;
        this.sound = sound;
        this.shell = shell;
        this.menu = menu;
        this.loop = loop;
    }

    /** Starts the opening; the menu must be the current screen. */
    public void play(ViewSettings settings) {
        if (isPlaying()) {
            return;
        }
        view = new AscentView(art, sound, settings, f -> {
            shell.setGaze(f.gaze());
            menu.reveal(f.logo(), f.items());
        }, this::end);
        shell.setBackdrop(view);
        loop.add(view);
    }

    private void end() {
        loop.remove(view);
        shell.setBackdrop(null);
        shell.setGaze(0);
        menu.reveal(1, 1);
        view = null;
        if (onEnd != null) {
            left = PAUSE;
            pause = (now, dt) -> {
                left -= dt;
                if (left <= 0) {
                    goOn();
                }
            };
            loop.add(pause);
        }
    }

    private void goOn() {
        loop.remove(pause);
        pause = null;
        onEnd.run();
    }

    /** What comes after the opening and the pause; without it the menu can be used at once. */
    public void onEnd(Runnable r) {
        onEnd = r;
    }

    /** Ends the flight early; during the pause after it, goes on at once. */
    public void skip() {
        if (view != null) {
            view.skip();
        } else if (pause != null) {
            goOn();
        }
    }

    /** Whether the flight or the pause after it is still going on. */
    public boolean isPlaying() {
        return view != null || pause != null;
    }

    /** Seconds since the flight began, or -1 when it is not playing. */
    public double time() {
        return view == null ? -1 : view.time();
    }
}
