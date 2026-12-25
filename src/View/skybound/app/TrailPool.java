package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.Look;

/**
 * The particles that moving pieces leave behind. There are never more than {@link #HIGH}; when it is full, a new one
 * takes the place of the oldest. Nothing is created while a game runs.
 */
final class TrailPool {

    static final int HIGH = 60;
    static final int LOW = 20;

    /** Draws one particle; {@code age} goes from 0 to 1. */
    interface Painter {
        void paint(Look.Style style, PlayerColor owner, double x, double y, double size, double age, int seed);
    }

    private static final class Particle {
        Look.Style style;
        PlayerColor owner;
        double x;
        double y;
        double size;
        double born;
        double life;
        int seed;
    }

    /** A ring: the oldest is at {@link #first}. */
    private final Particle[] ring = new Particle[HIGH];
    private int first;
    private int count;
    private int made;

    TrailPool() {
        for (int i = 0; i < ring.length; i++) {
            ring[i] = new Particle();
        }
    }

    static int cap(ArtKit.Quality quality) {
        return quality == ArtKit.Quality.LOW ? LOW : HIGH;
    }

    /** How far a piece moves between two particles, so that a whole way of {@code total} fits in the pool. */
    static double gap(double total, double cell, ArtKit.Quality quality) {
        return Math.max(cell * (quality == ArtKit.Quality.LOW ? 0.5 : 0.2), total / (cap(quality) - 2));
    }

    /** Adds one, unless the style leaves nothing behind or nothing should move. */
    void add(Look.Style style, PlayerColor owner, double x, double y, double size, double now, ViewSettings settings) {
        if (style == Look.Style.PLAIN || settings.reducedMotion()) {
            return;
        }
        while (count >= cap(settings.quality())) {
            dropOldest();
        }
        Particle p = ring[(first + count++) % ring.length];
        p.style = style;
        p.owner = owner;
        p.x = x;
        p.y = y;
        p.size = size;
        p.born = now;
        p.seed = made++;
        p.life = 0.65 + 0.05 * Math.floorMod(p.seed * 5, 6); // 0.65 to 0.9 seconds
    }

    /** Forgets those whose time is over; the others live on. */
    void expire(double now) {
        while (count > 0 && now - ring[first].born >= ring[first].life) {
            dropOldest();
        }
    }

    private void dropOldest() {
        first = (first + 1) % ring.length;
        count--;
    }

    void clear() {
        count = 0;
    }

    boolean isEmpty() {
        return count == 0;
    }

    int size() {
        return count;
    }

    /** The oldest first, so that the newest lies on top. */
    void paint(double now, Painter painter) {
        for (int i = 0; i < count; i++) {
            Particle p = ring[(first + i) % ring.length];
            double age = (now - p.born) / p.life;
            if (age < 1) {
                painter.paint(p.style, p.owner, p.x, p.y, p.size, Math.max(0, age), p.seed);
            }
        }
    }
}
