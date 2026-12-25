package View.skybound.art.rider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The pictures of the birds. They need the JavaFX thread; on a computer without a screen these tests are skipped. */
class RiderPortraitsTest {

    private static boolean started;

    @BeforeAll
    static void start() throws InterruptedException {
        CountDownLatch ready = new CountDownLatch(1);
        try {
            Platform.startup(ready::countDown);
        } catch (IllegalStateException e) {
            Platform.runLater(ready::countDown);
        } catch (UnsupportedOperationException e) {
            return;
        }
        Platform.setImplicitExit(false);
        started = ready.await(20, TimeUnit.SECONDS);
    }

    private static void onFx(Runnable test) throws InterruptedException {
        assumeTrue(started, "no screen");
        AtomicReference<Throwable> wrong = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                test.run();
            } catch (Throwable t) {
                wrong.set(t);
            } finally {
                done.countDown();
            }
        });
        assertTrue(done.await(60, TimeUnit.SECONDS), "too slow");
        if (wrong.get() != null) {
            throw new AssertionError(wrong.get());
        }
    }

    /** How much of the picture is covered, 0 to 1. */
    private static double covered(Image i) {
        int n = 0;
        for (int y = 0; y < i.getHeight(); y++) {
            for (int x = 0; x < i.getWidth(); x++) {
                n += i.getPixelReader().getArgb(x, y) >>> 24 > 128 ? 1 : 0;
            }
        }
        return n / (i.getWidth() * i.getHeight());
    }

    @Test
    @DisplayName("a picture shows a bird on a see-through ground, and the same one is not made twice")
    void picture() throws InterruptedException {
        onFx(() -> {
            for (Rider r : Rider.values()) {
                Image i = RiderPortraits.of(r, Color.TEAL, Mood.CALM, 64);
                assertEquals(64, i.getWidth());
                assertEquals(64, i.getHeight());
                assertTrue(covered(i) > .15 && covered(i) < .85, r + ": " + covered(i));
                assertEquals(0, i.getPixelReader().getArgb(63, 0) >>> 24, r + ": corner");
                assertSame(i, RiderPortraits.of(r, Color.TEAL, Mood.CALM, 64));
            }
        });
    }

    @Test
    @DisplayName("without 3D every bird in every mood is drawn flat")
    void flat() throws InterruptedException {
        onFx(() -> {
            for (Rider r : Rider.values()) {
                for (Mood m : Mood.values()) {
                    Image i = FlatRider.paint(r, Color.TEAL, m, 64);
                    assertTrue(covered(i) > .15 && covered(i) < .95, r + " " + m + ": " + covered(i));
                    // a drawn bird has many colours, a placeholder has one or two
                    long colours = java.util.stream.IntStream.range(0, 64 * 64)
                            .map(p -> i.getPixelReader().getArgb(p % 64, p / 64)).distinct().count();
                    assertTrue(colours > 60, r + " " + m + ": " + colours);
                }
            }
        });
    }

    @Test
    @DisplayName("announced pictures are made one by one, and only the last ones are kept")
    void warmAndBound() throws InterruptedException {
        onFx(() -> {
            while (RiderPortraits.warm()) {
                // finish what another test announced
            }
            RiderPortraits.request(Rider.HOOPOE, Color.OLIVE, Mood.SAD, 20);
            RiderPortraits.request(Rider.HOOPOE, Color.OLIVE, Mood.SAD, 20);
            RiderPortraits.request(Rider.HOOPOE, Color.OLIVE, Mood.SAD, 21);
            assertTrue(RiderPortraits.warm());
            assertTrue(RiderPortraits.warm());
            assertFalse(RiderPortraits.warm());
            for (int size = 1; size <= RiderPortraits.KEPT + 4; size++) {
                RiderPortraits.of(Rider.KINGFISHER, Color.NAVY, Mood.CALM, size);
            }
            assertEquals(RiderPortraits.KEPT, RiderPortraits.kept());
        });
    }

    @Test
    @DisplayName("a wrong size, a missing value or the wrong thread never throws")
    void neverThrows() throws InterruptedException {
        onFx(() -> {
            assertEquals(1, RiderPortraits.of(Rider.CARDINAL, Color.RED, Mood.CALM, -5).getWidth());
            assertNotNull(RiderPortraits.of(null, null, null, 32));
        });
        assertEquals(33, RiderPortraits.of(Rider.CARDINAL, Color.RED, Mood.CALM, 33).getWidth());
    }
}
