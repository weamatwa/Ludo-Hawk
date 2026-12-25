package View.skybound.app;

import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Affine;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The feathers that fly out where the two colours meet: a quick burst that the air slows, then a soft fall. */
final class StrikeFeathers extends Group {

    /** Drawn pointing right, 100 long, the quill's end at the left. */
    private static final String UPPER = "M0 0 C14 -3 20 -13 42 -15 C66 -17 88 -9 100 0 Z";
    private static final String LOWER = "M0 0 C16 2 22 9 34 10 L37 5 L44 11 C64 12 86 8 100 0 Z";
    private static final String QUILL = "M-13 0.8 L0 -1 L84 -0.4 L84 0.4 L0 1.2 Z";

    /**
     * One feather's way. Lengths are shares of the band's height, angles in degrees, times in seconds.
     *
     * @param start where along the cut it begins, -0.5 (above) to 0.5
     */
    record Flight(double start, double angle, double speed, double size, double turn, double spin, double flip) {

        /** How far it has flown to the right after {@code age} seconds. */
        double x(double age) {
            return Math.cos(Math.toRadians(angle)) * speed * reach(age);
        }

        double y(double age) {
            return Math.sin(Math.toRadians(angle)) * speed * reach(age) + 0.16 * age * age;
        }

        /** The air stops a feather quickly. */
        private static double reach(double age) {
            return (1 - Math.exp(-5.5 * age)) / 5.5;
        }

        double rotation(double age) {
            return turn + spin * reach(age) * 3;
        }

        /** How broad it looks while it rolls around its quill; never quite a line. */
        double broad(double age) {
            double c = Math.cos(flip + age * 5);
            return Math.copySign(0.35 + 0.65 * Math.abs(c), c);
        }
    }

    private final List<Flight> flights;
    private final List<Affine> places = new ArrayList<>();

    StrikeFeathers(Color own, int count, long seed) {
        flights = burst(count, seed);
        for (int i = 0; i < count; i++) {
            Color c = own.interpolate(i % 3 == 0 ? Color.web("#FFF6DF") : own.brighter(), i % 3 == 0 ? 0.45 : 0.5);
            Affine place = new Affine();
            Group feather = new Group(part(UPPER, c), part(LOWER, c.interpolate(Color.web("#0B1424"), 0.28)),
                    part(QUILL, c.interpolate(Color.web("#FFF6DF"), 0.65)));
            feather.getTransforms().add(place);
            places.add(place);
            getChildren().add(feather);
        }
    }

    private static SVGPath part(String shape, Color c) {
        SVGPath p = new SVGPath();
        p.setContent(shape);
        p.setFill(c);
        return p;
    }

    /** The same seed always gives the same burst. Most feathers fly on with the blow, a few come back. */
    static List<Flight> burst(int count, long seed) {
        Random r = new Random(seed);
        List<Flight> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            boolean back = i % 4 == 3;
            double angle = (back ? 180 : 0) + (r.nextDouble() - 0.5) * (back ? 100 : 130);
            // straight ahead is the other rider's face: those feathers stay short of it
            double away = 0.3 + 0.7 * Math.abs(Math.sin(Math.toRadians(angle)));
            double speed = (back ? 1.6 : 2.4) + r.nextDouble() * (back ? 1.6 : 4.2 * away);
            out.add(new Flight((i + r.nextDouble()) / count - 0.5, angle, speed, 0.13 + (i % 5 == 0 ? 0.30 : 0.14) * r.nextDouble(),
                    angle + (r.nextDouble() - 0.5) * 60, (r.nextDouble() - 0.5) * 420, r.nextDouble() * Math.PI));
        }
        return out;
    }

    /** Shows the burst {@code age} seconds after the hit; nothing before it. */
    void show(StrikeLayout at, double age, double opacity) {
        setVisible(age > 0 && opacity > 0);
        if (!isVisible()) {
            return;
        }
        setOpacity(opacity);
        double h = at.tall();
        for (int i = 0; i < flights.size(); i++) {
            Flight f = flights.get(i);
            double y = f.start() * h * 0.8;
            double size = f.size() * h / 100 * (0.5 + 0.5 * Ease.clamp(age / 0.08));
            double a = Math.toRadians(f.rotation(age));
            double broad = size * f.broad(age);
            places.get(i).setToTransform(Math.cos(a) * size, -Math.sin(a) * broad, at.cut(y) + f.x(age) * h,
                    Math.sin(a) * size, Math.cos(a) * broad, y + f.y(age) * h);
        }
    }
}
