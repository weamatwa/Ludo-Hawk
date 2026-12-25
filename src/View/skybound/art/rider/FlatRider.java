package View.skybound.art.rider;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;

/** The birds as drawn pictures, for computers without 3D. The bird looks to the right; its picture is 100 wide. */
final class FlatRider {

    private static final Color INK = Color.web("#1C1B24");
    private static final Color CREAM = Color.web("#FBEBD0");

    private final GraphicsContext g;
    private final Rider rider;
    private final Mood mood;
    private final Color own;
    private final Color light;
    private final Color deep;
    /** The middle of the head and its radius. */
    private final double x = 47;
    private double y = 46;
    private double r;

    private FlatRider(GraphicsContext g, Rider rider, Color own, Mood mood) {
        this.g = g;
        this.rider = rider;
        this.mood = mood;
        Plumage p = new Plumage(rider, own);
        this.own = Plumage.color(p.own);
        light = Plumage.color(p.light);
        deep = Plumage.color(p.deep);
    }

    static Image paint(Rider rider, Color own, Mood mood, int size) {
        Canvas c = new Canvas(size, size);
        GraphicsContext g = c.getGraphicsContext2D();
        g.scale(size / 100.0, size / 100.0);
        new FlatRider(g, rider, own, mood).paint();
        SnapshotParameters see = new SnapshotParameters();
        see.setFill(Color.TRANSPARENT);
        return c.snapshot(see, null);
    }

    private void paint() {
        r = switch (rider) {
            case PEACOCK -> 14;
            case HOOPOE -> 16;
            case KINGFISHER -> 23;
            case CARDINAL -> 20;
        };
        y += mood == Mood.SAD ? 7 : mood == Mood.PROUD ? -2 : 0;
        if (rider == Rider.PEACOCK && mood == Mood.PROUD) {
            wheel();
        }
        body();
        crest();
        g.setFill(shaded(y - r, y + r, light, own));
        g.fillOval(x - r, y - r, 2 * r, 2 * r * .96);
        marks();
        beak();
        eye(x + r * .30, y - r * .08, r * .40);
    }

    private static LinearGradient shaded(double top, double end, Color a, Color b) {
        return new LinearGradient(0, top, 0, end, false, CycleMethod.NO_CYCLE, new Stop(0, a), new Stop(1, b));
    }

    /** Shoulders that run out of the picture, the neck, and the collar with its medallion. */
    private void body() {
        double neck = rider == Rider.PEACOCK ? 9 : r * .78;
        double wide = rider == Rider.PEACOCK || rider == Rider.HOOPOE ? 24 : 31;
        Color chest = rider == Rider.KINGFISHER ? Color.web("#E58A3A") : own;
        g.setFill(shaded(y, 100, chest, rider == Rider.HOOPOE ? CREAM : rider == Rider.KINGFISHER ? chest.darker() : deep));
        g.beginPath();
        g.moveTo(x - neck, y);
        g.bezierCurveTo(x - neck, 74, x - wide, 72, x - wide, 101);
        g.lineTo(x + wide, 101);
        g.bezierCurveTo(x + wide, 72, x + neck, 74, x + neck, y);
        g.closePath();
        g.fill();
        // the near wing
        g.setFill(shaded(74, 100, rider == Rider.HOOPOE ? own : light, rider == Rider.HOOPOE ? INK : own));
        g.beginPath();
        g.moveTo(x - neck - 3, 74);
        g.bezierCurveTo(x - wide - 3, 74, x - wide - 4, 88, x - wide - 3, 101);
        g.lineTo(x - wide * .35, 101);
        g.bezierCurveTo(x - wide * .3, 88, x - wide * .4, 78, x - neck - 3, 74);
        g.fill();
        double at = 71;
        g.setStroke(Plumage.color(Plumage.GOLD));
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineWidth(2.2);
        double half = neck + 3;
        g.strokeArc(x - half, at - 8, 2 * half, 13, 190, 160, ArcType.OPEN);
        g.setFill(Plumage.color(Plumage.GOLD));
        g.fillOval(x - 3.5, at + 4, 9, 9);
        g.setFill(Color.web("#F0CF86"));
        g.fillOval(x - 1.6, at + 5.8, 5.2, 5.2);
    }

    /** One feather from a point outwards; the angle is clockwise from straight up. */
    private void feather(double fx, double fy, double angle, double length, double half, Color c) {
        g.save();
        g.translate(fx, fy);
        g.rotate(angle);
        g.setFill(c);
        g.beginPath();
        g.moveTo(-half * .3, 0);
        g.bezierCurveTo(-half * 1.3, -length * .6, -half, -length * .9, 0, -length);
        g.bezierCurveTo(half, -length * .9, half * 1.3, -length * .6, half * .3, 0);
        g.closePath();
        g.fill();
        g.restore();
    }

    private void crest() {
        double open = switch (mood) {
            case CALM -> .2;
            case PROUD -> .5;
            case STRIKE, SHOCK -> 1;
            case SAD -> -.6;
        };
        double top = y - r * .8;
        switch (rider) {
            case PEACOCK -> {
                for (int i = -2; i <= 2; i++) {
                    double a = (open < 0 ? -70 : -8) + i * (9 + 8 * Math.max(0, open));
                    double tx = x + 15 * Math.sin(Math.toRadians(a));
                    double ty = top - 15 * Math.cos(Math.toRadians(a));
                    g.setStroke(deep);
                    g.setLineWidth(1);
                    g.strokeLine(x, top, tx, ty);
                    g.setFill(light);
                    g.fillOval(tx - 2.6, ty - 2.6, 5.2, 5.2);
                    g.setFill(Plumage.color(Plumage.GOLD));
                    g.fillOval(tx - 1, ty - 1, 2, 2);
                }
            }
            case HOOPOE -> {
                for (int i = 0; i < 7; i++) {
                    double q = i / 6.0;
                    double a = open < 0 ? -100 - 6 * q : V.mix(V.mix(-62, -22, q), V.mix(-100, 48, q), open);
                    double fx = x + r * .7 * Math.sin(Math.toRadians(V.mix(-60, 25, q)));
                    double fy = y - r * .7 * Math.cos(Math.toRadians(V.mix(-60, 25, q)));
                    feather(fx, fy, a, 34, 3.6, INK);
                    feather(fx, fy, a, 27, 3.8, CREAM);
                    feather(fx, fy, a, 23, 3.8, i % 2 == 0 ? own : light);
                }
            }
            case KINGFISHER -> {
                for (int i = 0; i < 5; i++) {
                    double a = (open < 0 ? -105 : V.mix(-78, -38, open)) + i * V.mix(9, 17, Math.max(0, open));
                    feather(x - r * .55 + i * 2.6, y - r * .45 - i * 1.6, a, 20, 4, i % 2 == 0 ? own : light);
                }
            }
            case CARDINAL -> {
                // one peak whose front runs down to the beak
                double a = Math.toRadians(open < 0 ? -84 : V.mix(-26, -6, open));
                double tx = x + 2 + 41 * Math.sin(a);
                double ty = y - 41 * Math.cos(a);
                for (int i = 0; i < 3; i++) {
                    g.setFill(i == 0 ? deep : i == 1 ? own : light);
                    g.beginPath();
                    g.moveTo(x - r * .97 + i * 4, y + (open < 0 ? r * .3 : 0));
                    g.quadraticCurveTo(x - r * .75 + i * 4, y - r * 1.0, tx + i * 2.5, ty + i * 5);
                    g.quadraticCurveTo(x + r * .35, y - r * 1.15, x + r * .86, y - r * .35);
                    g.closePath();
                    g.fill();
                }
            }
        }
    }

    private void marks() {
        switch (rider) {
            case PEACOCK -> {
                g.setFill(Color.web("#FFF9EC"));
                g.fillOval(x - 5, y - 11, 15, 7);
                g.fillOval(x - 5, y + 3, 15, 7);
                g.setFill(INK);
                g.fillRoundRect(x - 9, y - 2.4, 22, 3, 3, 3);
            }
            case HOOPOE -> {
                g.setFill(CREAM.deriveColor(0, 1, 1, .7));
                g.fillOval(x - 5, y + 4, 17, 9);
            }
            case KINGFISHER -> {
                g.setFill(Color.web("#FFF8EA"));
                g.fillArc(x - r * .88, y - r * .9, r * 1.8, r * 1.8, 205, 130, ArcType.CHORD);
                g.setFill(Color.web("#E58A3A"));
                g.fillOval(x - r * .85, y + r * .05, r * .5, r * .36);
                g.setFill(light);
                for (int i = 0; i < 9; i++) {
                    g.fillOval(x - 12 + i % 5 * 5 + (i / 5) * 2.5, y - r * .78 + (i / 5) * 4.5, 1.9, 1.9);
                }
            }
            case CARDINAL -> {
                g.setFill(INK);
                g.fillOval(x + r * .10, y - r * .20, r * .92, r * 1.02);
            }
        }
    }

    private void beak() {
        double[] size = switch (rider) {
            case PEACOCK -> new double[]{12, 3.6, 5};
            case HOOPOE -> new double[]{37, 2.6, 15};
            case KINGFISHER -> new double[]{42, 4.4, 3};
            case CARDINAL -> new double[]{15, 6.5, 6};
        };
        int[] c = new Plumage(rider, own).beak();
        double bx = x + r * (rider == Rider.CARDINAL ? .62 : .84);
        double by = y + r * .22;
        double open = mood == Mood.STRIKE ? 20 : mood == Mood.SHOCK ? 16 : 0;
        double tilt = mood == Mood.SAD ? 18 : mood == Mood.PROUD ? -9 : 0;
        for (int half = 1; half >= 0; half--) {
            g.save();
            g.translate(bx, by);
            g.rotate(tilt + (half == 1 ? open : -open * .4));
            g.setFill(Plumage.color(half == 1 ? c[2] : c[rider == Rider.CARDINAL ? 0 : 1]));
            int way = half == 1 ? 1 : -1;
            double l = half == 1 ? size[0] * .93 : size[0];
            g.beginPath();
            g.moveTo(-4, 0);
            g.quadraticCurveTo(l * .55, size[2] * .1, l, size[2]);
            g.quadraticCurveTo(l * .5, way * size[1] * (half == 1 ? .8 : 1.1), -4, way * size[1]);
            g.closePath();
            g.fill();
            g.restore();
        }
    }

    private void eye(double ex, double ey, double er) {
        double wide = mood == Mood.SHOCK ? 1.12 : 1;
        double e = er * wide;
        g.setFill(INK);
        g.fillOval(ex - e * 1.1, ey - e * 1.1, 2.2 * e, 2.2 * e);
        g.setFill(Color.WHITE);
        g.fillOval(ex - e, ey - e, 2 * e, 2 * e);
        double iris = e * (mood == Mood.SHOCK ? .48 : .64);
        double look = mood == Mood.SAD ? e * .25 : 0;
        g.setFill(Plumage.color(new Plumage(rider, own).iris()));
        g.fillOval(ex + e * .12 - iris, ey + look - iris, 2 * iris, 2 * iris);
        g.setFill(Color.BLACK);
        g.fillOval(ex + e * .12 - iris * .58, ey + look - iris * .58, iris * 1.16, iris * 1.16);
        g.setFill(Color.WHITE);
        g.fillOval(ex - iris * .45, ey + look - iris * .75, iris * .5, iris * .5);
        double shut = switch (mood) {
            case CALM -> .09;
            case PROUD -> .36;
            case STRIKE -> .36;
            case SHOCK -> 0;
            case SAD -> .50;
        };
        if (shut > 0) {
            double tilt = mood == Mood.STRIKE ? 20 : mood == Mood.SAD ? -16 : 0;
            double cut = Math.toDegrees(Math.asin(1 - 2 * shut));
            g.setFill(Plumage.color(new Plumage(rider, own).lid()));
            g.fillArc(ex - e * 1.12, ey - e * 1.12, 2.24 * e, 2.24 * e, cut - tilt, 180 - 2 * cut, ArcType.CHORD);
            g.setStroke(INK);
            g.setLineWidth(e * .16);
            double a = Math.toRadians(cut - tilt);
            double b = Math.toRadians(180 - cut - tilt);
            g.strokeLine(ex + e * 1.1 * Math.cos(a), ey - e * 1.1 * Math.sin(a), ex + e * 1.1 * Math.cos(b),
                    ey - e * 1.1 * Math.sin(b));
        }
    }

    private void wheel() {
        for (int i = 0; i < 11; i++) {
            double a = -100 + 20 * i;
            feather(x, 72, a, 62, 8.5, i % 2 == 0 ? own : light);
            double tx = x + 53 * Math.sin(Math.toRadians(a));
            double ty = 72 - 53 * Math.cos(Math.toRadians(a));
            g.setFill(Plumage.color(Plumage.GOLD));
            g.fillOval(tx - 4.4, ty - 4.4, 8.8, 8.8);
            g.setFill(Color.web("#1B2468"));
            g.fillOval(tx - 2.7, ty - 2.7, 5.4, 5.4);
        }
    }
}
