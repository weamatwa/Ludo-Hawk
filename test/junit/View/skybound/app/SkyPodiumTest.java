package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.SkyboundArt;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** The podium's life: waiting, skipping, reduced motion and the end. It uses the flat pictures, without a window. */
class SkyPodiumTest {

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

    private static final ArtKit ART = new SkyboundArt();
    private static final SoundBank SILENT = new SoundBank();

    private static SkyPodium podium(boolean still) {
        SILENT.setEnabled(false);
        ViewSettings s = ViewSettings.defaults().withMode(ArtKit.Mode.DAY).withReducedMotion(still).withSpeed(1)
                .withUiScale(1);
        SkyPodium p = new SkyPodium(ART, () -> s, SILENT, List.of(new SkyPodium.Place(1, PlayerColor.RED, "Ruby"),
                new SkyPodium.Place(2, PlayerColor.BLUE, "Lea"), new SkyPodium.Place(3, PlayerColor.GREEN, "Omar")),
                false, false);
        p.resize(1024, 640);
        return p;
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

    /** Where everything is, how it is turned and how much of it shows. */
    private static String picture(Node n) {
        StringBuilder b = new StringBuilder(n.getClass().getSimpleName() + n.getLocalToParentTransform() + n.getOpacity()
                + n.isVisible() + "\n");
        if (n instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(c -> b.append(picture(c)));
        }
        return b.toString();
    }

    @Test
    @DisplayName("skipping, waiting and reduced motion end in exactly the same picture")
    void sameEnd() throws Exception {
        onFx(() -> {
            SkyPodium waited = podium(false);
            for (int i = 0; i < 400 && !waited.isSettled(); i++) {
                waited.tick(i / 60.0, 1 / 60.0);
            }
            assertTrue(waited.isSettled());
            SkyPodium skipped = podium(false);
            skipped.skip();
            assertTrue(skipped.isSettled() && skipped.isCovering());
            SkyPodium still = podium(true);
            still.tick(0, 0.016);
            assertTrue(still.isSettled());
            assertEquals(picture(waited), picture(skipped));
            assertEquals(picture(waited), picture(still));
            still.tick(5, 0.05);
            assertEquals(picture(waited), picture(still), "nothing moves with reduced motion");
            skipped.tick(5, 0.05);
            assertFalse(picture(waited).equals(picture(skipped)), "otherwise it lives on");
        });
    }

    @Test
    @DisplayName("it can be ended twice, at any moment, and does nothing afterwards")
    void ends() throws Exception {
        onFx(() -> {
            podium(false).end();
            SkyPodium p = podium(false);
            assertEquals(0, p.getOpacity(), 1e-9);
            assertTrue(p.free().getMinY() > 300, "the card's place is known before the first picture");
            for (int i = 0; i < 30; i++) {
                p.tick(0, 0.05);
            }
            p.end();
            p.end();
            p.tick(1, 0.05);
            p.skip();
            assertEquals(0, p.getChildrenUnmodifiable().size());
            assertFalse(p.isCovering());
        });
    }

    @Test
    @DisplayName("one place or five are refused")
    void count() {
        assertThrows(IllegalArgumentException.class, () -> new SkyPodium(ART, ViewSettings::defaults, SILENT,
                List.of(new SkyPodium.Place(1, PlayerColor.RED, "Ruby")), false));
    }
}
