package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.Look;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The particles behind a moving piece, checked without a window. */
class TrailPoolTest {

    private static final PlayerColor WHO = PlayerColor.values()[0];

    private final TrailPool pool = new TrailPool();

    private static ViewSettings settings(ArtKit.Quality quality, boolean still) {
        return new ViewSettings(ArtKit.Mode.DAY, quality, still, false, false, 1, 1, false, false, true, false);
    }

    private void add(Look.Style style, double x, double now, ViewSettings s) {
        pool.add(style, WHO, x, 0, 20, now, s);
    }

    private List<Double> places(double now) {
        List<Double> xs = new ArrayList<>();
        pool.paint(now, (style, owner, x, y, size, age, seed) -> xs.add(x));
        return xs;
    }

    @Test
    @DisplayName("the pool never holds more than the quality allows, and keeps the newest")
    void cap() {
        for (int i = 0; i < 200; i++) {
            add(Look.Style.SKYBORN, i, 0, settings(ArtKit.Quality.HIGH, false));
        }
        assertEquals(TrailPool.HIGH, pool.size());
        assertEquals(140, places(0.1).get(0));
        add(Look.Style.SKYBORN, 200, 0, settings(ArtKit.Quality.LOW, false));
        assertEquals(TrailPool.LOW, pool.size(), "a lower quality takes effect at once");
        assertEquals(200, places(0.1).get(TrailPool.LOW - 1));
    }

    @Test
    @DisplayName("each particle lives 0.6 to 0.9 seconds, then the pool is empty again")
    void expiry() {
        for (int i = 0; i < 12; i++) {
            add(Look.Style.ROYAL, i, 5, settings(ArtKit.Quality.HIGH, false));
        }
        pool.expire(5.6);
        assertEquals(12, places(5.6).size());
        pool.expire(5.91);
        assertTrue(pool.isEmpty());
        assertTrue(places(5.91).isEmpty());
    }

    @Test
    @DisplayName("reduced motion and the plain look leave nothing behind")
    void none() {
        for (Look.Style style : Look.Style.values()) {
            add(style, 0, 0, settings(ArtKit.Quality.HIGH, true));
        }
        add(Look.Style.PLAIN, 0, 0, settings(ArtKit.Quality.HIGH, false));
        assertTrue(pool.isEmpty());
    }

    @Test
    @DisplayName("a particle keeps its seed and only grows older, while others come and go")
    void seeds() {
        Map<Double, Integer> seeds = new HashMap<>();
        Map<Double, Double> ages = new HashMap<>();
        for (int i = 0; i < 300; i++) {
            double now = i / 60.0;
            add(Look.Style.SKYBORN, i, now, settings(ArtKit.Quality.HIGH, false));
            pool.expire(now);
            pool.paint(now, (style, owner, x, y, size, age, seed) -> {
                assertEquals(seeds.computeIfAbsent(x, k -> seed), seed);
                Double before = ages.put(x, age);
                assertTrue(age >= 0 && age < 1 && (before == null || age > before));
            });
        }
        assertEquals(300, seeds.values().stream().distinct().count());
    }

    @Test
    @DisplayName("a whole way fits in the pool, and clearing empties it")
    void wayFits() {
        for (ArtKit.Quality q : ArtKit.Quality.values()) {
            for (double cells : new double[]{1, 6, 14, 80}) {
                double gap = TrailPool.gap(cells * 50, 50, q);
                assertTrue(cells * 50 / gap <= TrailPool.cap(q), cells + " cells on " + q);
            }
        }
        add(Look.Style.ROYAL, 0, 0, settings(ArtKit.Quality.HIGH, false));
        pool.clear();
        assertTrue(pool.isEmpty());
    }
}
