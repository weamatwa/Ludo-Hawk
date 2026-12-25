package View.skybound.app;

import View.skybound.art.ArtKit;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.List;

/**
 * The air around the {@link SkyPodium}: the first or the last gold light of the day, cloud banks that pass at different
 * speeds, the light that falls on the winner, the sea of clouds the islands rise from, and a few gold feathers. All of
 * it is pictures that are painted once and then only moved.
 */
final class PodiumSky {

    /** How far the view drifts to each side, in pixels, for something as near as the islands. */
    private static final double DRIFT = 5;
    /** The sea, the far clouds first: middle x (of the width) and y (of the card's part), width, opacity, nearness. */
    private static final double[][] SEA = {
            {0.10, 0.10, 0.55, 0.70, 1.2}, {0.47, 0.17, 0.42, 0.62, 1.3}, {0.80, 0.08, 0.60, 0.70, 1.2},
            {0.29, 0.36, 0.66, 0.9, 1.6}, {0.71, 0.40, 0.74, 0.9, 1.7}, {-0.02, 0.48, 0.52, 0.95, 1.7},
            {1.02, 0.50, 0.50, 0.95, 1.8}, {0.47, 0.64, 0.80, 1, 2.0}, {0.13, 0.76, 0.76, 1, 2.2},
            {0.84, 0.78, 0.82, 1, 2.3}, {0.45, 0.98, 1.05, 1, 2.6}};
    /** Clouds behind the islands, y as a share of the part above the card. */
    private static final double[][] FAR = {{0.27, 0.80, 0.50, 0.55, 0.7}, {0.66, 0.70, 0.44, 0.45, 0.6},
            {0.93, 0.86, 0.46, 0.55, 0.7}};
    private static final int FEATHERS = 7;

    /** A cloud bank: two pictures side by side that go round. */
    private record Bank(ImageView left, ImageView right, double speed, double near) { }

    private record Puff(ImageView view, double x, double y, double near, double phase) { }

    private final Group back = new Group();
    private final Group front = new Group();
    private final List<Bank> banks = new ArrayList<>();
    private final List<Puff> puffs = new ArrayList<>();
    private final List<ImageView> feathers = new ArrayList<>();
    private final ImageView halo;
    private final ImageView beam;
    private final PodiumPlan plan;
    private final double width;
    private final double feathered;

    PodiumSky(ArtKit art, PodiumPlan plan, double width, double height, boolean night, boolean low) {
        this.plan = plan;
        this.width = width;
        int w = (int) Math.ceil(width);
        int h = (int) Math.ceil(height);
        Image light = art.eveningSky(w, h, true);
        List<Image> layers = art.skyLayers(w, h);
        ImageView far = view(light != null ? light : layers.get(0), width * 1.32, height * 1.2, 1);
        // its own low sun stays outside: here the sun comes up beside the winner
        far.relocate(-0.26 * width, -0.14 * height);
        // one picture for all that never moves: the graphics card has to fill the window only once
        SnapshotParameters whole = new SnapshotParameters();
        whole.setViewport(new Rectangle2D(0, 0, w, h));
        back.getChildren().add(new ImageView(new Group(far, depth(night), sunrise(night)).snapshot(whole, null)));
        for (int i = 1; i < Math.min(low ? 2 : 3, layers.size()); i++) {
            double share = night ? 0.75 : 0.6;
            ImageView a = view(layers.get(i), width, height, share);
            ImageView b = view(layers.get(i), width, height, share);
            banks.add(new Bank(a, b, 3.5 * i, 0.3 + 0.25 * i));
            back.getChildren().addAll(a, b);
        }
        PodiumPlan.Spot first = plan.spots().get(0);
        halo = view(glow(night ? Color.web("#FFD69A") : Color.web("#FFF3CC")), first.size() * 3, first.size() * 2.4, 1);
        halo.relocate(plan.middle() - first.size() * 1.5, first.deck() - first.size() * 1.35);
        double across = plan.middle() - first.x();
        double reach = 1.25 * first.size() + 2 * Math.abs(across);
        beam = view(beam(Color.web(night ? "#FFE2AE" : "#FFF8DE")), reach, first.deck() + first.size() * 0.12, 1);
        beam.relocate(plan.middle() - reach / 2, 0);
        back.getChildren().addAll(halo, beam);

        Color air = Color.web(night ? "#E39A66" : "#FFD98F");
        List<Image> clouds = art.cloudPictures().stream().map(c -> tinted(c, air, night)).toList();
        double edge = plan.free().getMinY();
        puffs(clouds, FAR, 0, edge, back);
        front.getChildren().add(mist(night));
        puffs(clouds, SEA, edge, plan.free().getHeight(), front);
        Image feather = feather(art);
        feathered = Math.max(20, Math.min(40, first.size() * 0.085));
        for (int i = 0; i < FEATHERS; i++) {
            ImageView v = view(feather, feathered, feathered, 1);
            feathers.add(v);
            front.getChildren().add(v);
        }
    }

    /** Deeper colours for the whole height: cool above, glowing where the clouds begin. */
    private Rectangle depth(boolean night) {
        double line = plan.free().getMinY() / plan.free().getMaxY();
        Rectangle r = new Rectangle(width, plan.free().getMaxY());
        r.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web(night ? "#0B1638" : "#3F6EA8", night ? 0.55 : 0.62)),
                new Stop(line * 0.45, Color.web(night ? "#3A2F5E" : "#9DB2C4", night ? 0.30 : 0.30)),
                new Stop(line * 0.95, Color.web(night ? "#E8924E" : "#F0A443", night ? 0.30 : 0.50)),
                new Stop(1, Color.web(night ? "#2A2748" : "#D99A5B", 0.5))));
        return r;
    }

    /** The sun, still half in the clouds, in the gap beside the winner. */
    private Group sunrise(boolean night) {
        double edge = plan.free().getMinY();
        double x = plan.sunX();
        double y = edge + plan.free().getHeight() * 0.03;
        double r = plan.free().getMaxY() * 0.042;
        ImageView wide = view(glow(Color.web(night ? "#FFB066" : "#FFE28A")), width * 1.3, edge * 1.7, night ? 0.8 : 1);
        wide.relocate(x - width * 0.65, y - edge * 0.85);
        ImageView near = view(glow(Color.web(night ? "#FFE0AE" : "#FFFBE6")), r * 11, r * 11, 0.95);
        near.relocate(x - r * 5.5, y - r * 5.5);
        Circle sun = new Circle(x, y, r, Color.web(night ? "#FFE9C4" : "#FFFDF2"));
        return new Group(wide, near, sun);
    }

    /** Dense mist under the sea: the islands come out of it, and the card lies on it. */
    private Rectangle mist(boolean night) {
        Color c = Color.web(night ? "#4C4562" : "#EBCBA6");
        double part = plan.free().getHeight();
        Rectangle r = new Rectangle(0, plan.free().getMinY(), width, part);
        r.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0.05, Color.color(c.getRed(), c.getGreen(), c.getBlue(), 0)),
                new Stop(0.32, Color.color(c.getRed(), c.getGreen(), c.getBlue(), 0.72)), new Stop(0.55, c)));
        return r;
    }

    private void puffs(List<Image> clouds, double[][] places, double top, double part, Group to) {
        for (int i = 0; !clouds.isEmpty() && i < places.length; i++) {
            double[] c = places[i];
            double cw = Math.max(c[2] * width, 420);
            double ch = Math.min(cw * 0.46, plan.free().getHeight() * 1.25);
            ImageView v = view(clouds.get(i % clouds.size()), cw, ch, c[3]);
            puffs.add(new Puff(v, c[0] * width - cw / 2, top + c[1] * part - ch / 2, c[4], i * 1.9));
            to.getChildren().add(v);
        }
    }

    /** What lies behind the islands. */
    Group back() {
        return back;
    }

    /** What passes in front of them. */
    Group front() {
        return front;
    }

    /** How far the view has drifted for something {@code near}: 0 the sky, 1 the islands. */
    static double drift(double life, double near) {
        return Math.sin(life * 0.21) * DRIFT * near;
    }

    /** @param t the time of the entrance; @param life seconds of quiet movement, 0 for a still picture */
    void show(double t, double life) {
        for (Bank b : banks) {
            double x = (life * b.speed() + 0.37 * width * b.near()) % width;
            b.left().setTranslateX(x + drift(life, b.near()));
            b.right().setTranslateX(x - width + drift(life, b.near()));
        }
        double warm = plan.warm(t);
        halo.setOpacity(0.25 + warm * (0.62 + 0.05 * Math.sin(life * 0.8)));
        beam.setOpacity(warm * (0.60 + 0.06 * Math.sin(life * 0.6 + 1)));
        for (Puff p : puffs) {
            p.view().setTranslateX(p.x() + drift(life, p.near() * 2) + Math.sin(life * 0.11 + p.phase()) * 14 * p.near());
            p.view().setTranslateY(p.y() + Math.sin(life * 0.37 + p.phase()) * 2);
        }
        PodiumPlan.Spot first = plan.spots().get(0);
        double low = plan.free().getMinY();
        for (int i = 0; i < feathers.size(); i++) {
            double fall = ((i * 0.381 + 0.12) % 1 + life * (0.030 + 0.004 * (i % 3))) % 1;
            double side = (i * 0.618 + 0.21) % 1 * 2 - 1;
            double sway = life * 0.9 + i * 2.1;
            ImageView v = feathers.get(i);
            v.setTranslateX(plan.middle() + side * first.size() * 1.5 + Math.sin(sway) * 16 - feathered / 2);
            v.setTranslateY(fall * low - feathered / 2);
            v.setRotate(side * 120 + Math.cos(sway) * 26);
            v.setOpacity(warm * Math.min(1, Math.min(fall, 1 - fall) * 6) * 0.9);
        }
    }

    void release() {
        back.getChildren().clear();
        front.getChildren().clear();
        banks.clear();
        puffs.clear();
        feathers.clear();
    }

    private static ImageView view(Image picture, double w, double h, double share) {
        ImageView v = new ImageView(picture);
        v.setFitWidth(w);
        v.setFitHeight(h);
        v.setOpacity(share);
        return v;
    }

    /** The cloud in the light of this hour: warm above, in soft violet shade below. */
    private static Image tinted(Image cloud, Color light, boolean night) {
        Canvas c = new Canvas(cloud.getWidth(), cloud.getHeight());
        GraphicsContext g = c.getGraphicsContext2D();
        g.drawImage(cloud, 0, 0);
        g.setGlobalBlendMode(BlendMode.SRC_ATOP);
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0.15, Color.color(light.getRed(), light.getGreen(), light.getBlue(), night ? 0.38 : 0.36)),
                new Stop(0.8, Color.web(night ? "#3B3258" : "#C08F8A", night ? 0.45 : 0.42))));
        g.fillRect(0, 0, c.getWidth(), c.getHeight());
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.TRANSPARENT);
        return c.snapshot(sp, null);
    }

    private static Image feather(ArtKit art) {
        Canvas c = new Canvas(68, 68);
        art.paintFeather(c.getGraphicsContext2D(), 34, 34, 0.5, 1.5, 1);
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.TRANSPARENT);
        return c.snapshot(sp, null);
    }

    /** A soft round light. */
    static Image glow(Color c) {
        return picture(128, 128, c, (u, v) -> Math.pow(Math.max(0, 1 - Math.hypot(u * 2 - 1, v * 2 - 1)), 1.7));
    }

    /** Light from above: narrow at the top, wider and fading toward the ground, with a few brighter rays. */
    private static Image beam(Color c) {
        return picture(160, 160, c, (u, v) -> {
            double half = 0.20 + 0.27 * v;
            double off = (u - 0.5) / half;
            double side = Math.max(0, 1 - off * off);
            double rays = 0.82 + 0.18 * Math.sin(off * 7 + 0.6) * Math.sin(off * 3.1 + 2);
            return side * side * rays * (1 - 0.35 * v) * Math.min(1, (1 - v) * 7);
        });
    }

    private interface Shade {
        double at(double u, double v);
    }

    private static Image picture(int w, int h, Color c, Shade shade) {
        int[] p = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double a = Ease.clamp(shade.at((x + 0.5) / w, (y + 0.5) / h)) * 255;
                p[y * w + x] = (int) a << 24 | (int) (c.getRed() * a) << 16 | (int) (c.getGreen() * a) << 8
                        | (int) (c.getBlue() * a);
            }
        }
        WritableImage out = new WritableImage(w, h);
        out.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getIntArgbPreInstance(), p, 0, w);
        return out;
    }
}
