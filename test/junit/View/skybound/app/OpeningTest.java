package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import View.skybound.art.ArtKit;
import View.skybound.art.SkyboundArt;
import javafx.application.Platform;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** What happens between the opening flight and the screen after it. */
class OpeningTest {

    private static final double STEP = 0.05;

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException running) {
            return; // another test has started it
        } catch (UnsupportedOperationException | UnsatisfiedLinkError noScreen) {
            Assumptions.abort("no JavaFX here");
        }
        Platform.setImplicitExit(false);
    }

    private final FrameLoop loop = new FrameLoop();
    private long nanos = 1;
    private Opening opening;
    private int after;

    private void begin(boolean something) {
        ArtKit art = new SkyboundArt();
        SoundBank silent = new SoundBank();
        silent.setEnabled(false);
        ViewSettings s = ViewSettings.defaults().withMode(ArtKit.Mode.DAY).withReducedMotion(false);
        MenuScreen menu = new MenuScreen(art, () -> s);
        SkyboundShell shell = new SkyboundShell(art, () -> s);
        shell.show(menu);
        opening = new Opening(art, silent, shell, menu, loop);
        if (something) {
            opening.onEnd(() -> after++);
        }
        opening.play(s);
        loop.frame(nanos);
    }

    /** Lets time pass until {@code reached}; the seconds it took. */
    private double until(BooleanSupplier reached) {
        int steps = 0;
        while (!reached.getAsBoolean()) {
            assertTrue(steps++ < 1000, "it never came");
            nanos += (long) (STEP * 1e9);
            loop.frame(nanos);
        }
        return steps * STEP;
    }

    private static void onFx(Runnable test) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                test.run();
                done.complete(null);
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        done.get(60, TimeUnit.SECONDS);
    }

    @Test
    @DisplayName("the finished menu is seen for a moment before the next screen covers it, and that comes once")
    void pause() throws Exception {
        onFx(() -> {
            begin(true);
            until(() -> opening.time() < 0);
            assertEquals(0, after, "not on the flight's last frame");
            assertTrue(opening.isPlaying(), "a click still belongs to the opening");
            assertEquals(Opening.PAUSE, until(() -> after > 0), 2 * STEP);
            assertFalse(opening.isPlaying());
            nanos += 5_000_000_000L;
            loop.frame(nanos);
            assertEquals(1, after);
            assertEquals(0, loop.size());
        });
    }

    @Test
    @DisplayName("a click during the pause goes on at once")
    void impatient() throws Exception {
        onFx(() -> {
            begin(true);
            opening.skip();
            until(() -> opening.time() < 0);
            assertEquals(0, after);
            opening.skip();
            assertEquals(1, after);
            assertFalse(opening.isPlaying());
        });
    }

    @Test
    @DisplayName("with nothing after it, the menu can be used as soon as the flight ends")
    void nothingAfter() throws Exception {
        onFx(() -> {
            begin(false);
            until(() -> opening.time() < 0);
            assertFalse(opening.isPlaying());
            assertEquals(0, loop.size());
        });
    }
}
