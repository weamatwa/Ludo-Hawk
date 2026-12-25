package View.skybound.app;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds a free spot for each small label on the board. A label prefers to sit right next to its square; when a piece,
 * another square's mark or an earlier label is in the way, it moves to the clearest side. The result depends only on
 * the input, so labels never jump while nothing moves.
 */
final class LabelPlacer {

    /** A rectangle given by its centre. */
    record Box(double x, double y, double w, double h) {
        double overlap(Box o) {
            double dx = Math.min(x + w / 2, o.x + o.w / 2) - Math.max(x - w / 2, o.x - o.w / 2);
            double dy = Math.min(y + h / 2, o.y + o.h / 2) - Math.max(y - h / 2, o.y - o.h / 2);
            return dx > 0 && dy > 0 ? dx * dy : 0;
        }
    }

    /** A label of size {@code w} x {@code h} for the thing at (x, y), which needs {@code clear} around its centre. */
    record Request(double x, double y, double w, double h, double clear) { }

    /** Directions in order of preference: above, below, left, right, then the corners. */
    private static final double[][] SIDES = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
    private static final double[] REACH = {1, 1.7};

    private LabelPlacer() {
    }

    /** One box per request, in the same order. {@code bounds} is the area labels must stay in. */
    static List<Box> place(List<Request> requests, List<Box> obstacles, Box bounds) {
        List<Box> placed = new ArrayList<>();
        for (Request r : requests) {
            Box best = null;
            double bestCost = Double.MAX_VALUE;
            for (int d = 0; d < REACH.length; d++) {
                for (int i = 0; i < SIDES.length; i++) {
                    double dx = SIDES[i][0] * (r.clear() + r.w() / 2) * REACH[d];
                    double dy = SIDES[i][1] * (r.clear() + r.h() / 2) * REACH[d];
                    Box b = new Box(r.x() + dx, r.y() + dy, r.w(), r.h());
                    double cost = cost(b, placed, obstacles, bounds) + 0.01 * i + 0.1 * d;
                    if (cost < bestCost) {
                        bestCost = cost;
                        best = b;
                    }
                }
            }
            placed.add(best);
        }
        return placed;
    }

    private static double cost(Box b, List<Box> placed, List<Box> obstacles, Box bounds) {
        double area = b.w() * b.h();
        double hidden = 0;
        for (Box o : obstacles) {
            hidden += b.overlap(o);
        }
        for (Box p : placed) {
            hidden += 2 * b.overlap(p);
        }
        double outside = area - b.overlap(bounds);
        return (hidden * 5 + outside * 20) / area;
    }
}
