package View.skybound.app;

import View.skybound.art.ArtKit;

/**
 * Plays the opening over the menu: puts the flight behind it, brings the menu in, and takes everything away again when
 * the flight ends or is skipped.
 */
public final class Opening {

    private final ArtKit art;
    private final SoundBank sound;
    private final SkyboundShell shell;
    private final MenuScreen menu;
    private Runnable onEnd = () -> { };
    private final FrameLoop loop;
    private AscentView view;

    public Opening(ArtKit art, SoundBank sound, SkyboundShell shell, MenuScreen menu, FrameLoop loop) {
        this.art = art;
        this.sound = sound;
        this.shell = shell;
        this.menu = menu;
        this.loop = loop;
    }

    /** Starts the opening; the menu must be the current screen. */
    public void play(ViewSettings settings) {
        if (view != null) {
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
        onEnd.run();
    }

    /** What comes after the opening. */
    public void onEnd(Runnable r) {
        onEnd = r;
    }

    public void skip() {
        if (view != null) {
            view.skip();
        }
    }

    public boolean isPlaying() {
        return view != null;
    }

    /** Seconds since the flight began, or -1 when it is not playing. */
    public double time() {
        return view == null ? -1 : view.time();
    }
}
