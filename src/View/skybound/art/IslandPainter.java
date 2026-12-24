package View.skybound.art;

import Model.PlayerColor;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.*;

import static View.skybound.art.SkyboundArt.*;
import static java.lang.Math.*;

/** Cached transparent scenery in six-cell squares. */
final class IslandPainter {
    private record Key(PlayerColor color, int size, int home, boolean seated, boolean night,
                       boolean marks, boolean low, String theme) {}
    private final Map<Key, Image> cache = new LinkedHashMap<>(24, .75f, true);
    private final SkyboundArt art;
    private Key mistKey;
    private List<Image> banks;

    IslandPainter(SkyboundArt art) {
        this.art = art;
    }

    void forgetTheme() {
        cache.keySet().removeIf(k -> !k.theme.isEmpty());
        mistKey = null;
        banks = null;
    }

    private static Image image(Canvas canvas) {
        SnapshotParameters options = new SnapshotParameters();
        options.setFill(Color.TRANSPARENT);
        return canvas.snapshot(options, null);
    }

    Image island(PlayerColor c, double size, int home, boolean seated) {
        Key key = new Key(c, max(1, (int) ceil(size)), home, seated, art.night, art.marks, art.low,
                art.theme());
        Image result = cache.computeIfAbsent(key, this::render);
        if (cache.size() > 20) cache.remove(cache.keySet().iterator().next());
        return result;
    }

    private Image render(Key k) {
        Canvas canvas = new Canvas(k.size, k.size);
        GraphicsContext g = canvas.getGraphicsContext2D();
        local(g, k.size / 2., k.size / 2., k.size * .425 / 140);
        Color face = hex(k.night ? "455D79" : "FFFCF3");
        Color bevel = hex(k.night ? "19283E" : "D8D3C7");
        Color ink = art.engraving();
        Color gem = art.player(k.color);
        if (!k.seated) gem = gem.interpolate(bevel, .73);
        Scenery theme = art.scenery;
        if (theme != null) {
            face = face.interpolate(theme.land().stone(), k.night ? .18 : .6);
        }
        cliff(g, k.night, theme);
        disk(g, 0, 6, 140, gradient(0, 0, 1, 0, INK, BRONZE, GOLD, BRONZE, INK));
        disk(g, 0, 0, 140, METAL);
        disk(g, 0, 0, 137, gradient(0, .1, .85, 1, face, bevel, face, bevel));
        disk(g, 0, 0, 125, gradient(0, 0, .6, 1, gem.brighter(), gem, gem.darker()));
        ring(g, 125, METAL, 2);
        disk(g, 0, 0, 110, gradient(.1, 0, .8, 1, face, face.interpolate(bevel, .55), face));
        if (!k.low) {
            marble(g, ink);
            g.setStroke(fade(ink, .75));
            for (int i = 0; i < 100; i++) {
                g.setLineWidth(i % 5 == 0 ? 1.7 : 1);
                g.strokeLine(0, -134, 0, i % 5 == 0 ? -129 : -132);
                g.rotate(3.6);
            }
        }
        for (int i = 0; i < k.home; i++) ring(g, 107 - i * 2.7, fade(ink, .74), 1.2);
        ring(g, 110, METAL, 2);
        for (int i = 0; i < 4; i++) {
            double d = BoardLayout.SLOT_OFFSET * 140 / 2.55;
            local(g, i % 2 == 0 ? -d : d, i < 2 ? -d : d, 1);
            disk(g, 0, 1, 25, face);
            disk(g, 0, 0, 24, gradient(0, 0, .2, 1, bevel.interpolate(DARK, .3), bevel, face));
            ring(g, 24, fade(ink, .52), 1);
            g.restore();
        }
        if (k.seated) art.paintEmblem(g, k.color, 0, 0, 25);
        else mark(g, k.color, 18, gem);
        if (k.marks) {
            local(g, 0, -117, 1);
            mark(g, k.color, 6, CREAM);
            g.restore();
        }
        g.restore();
        return image(canvas);
    }

    // Offset the broken strata toward the shaded side so the tip clears the circular rim.
    private static void cliff(GraphicsContext g, boolean night, Scenery theme) {
        Color slate = theme != null ? theme.land().rock().get(0) : hex(night ? "0E192D" : "433C40");
        Color sand = theme != null ? theme.land().rock().get(1) : hex(night ? "7186A2" : "C19D72");
        for (int i = 0; i < 15; i++) disk(g, 10, 13, 136 + i, fade(DARK, .018));
        Random rng = new Random(19);
        for (int layer = 3; layer >= 0; layer--) {
            double depth = 8 + 10 * layer;
            double prevX = -136, prevY = 0;
            for (int i = 1; i <= 30; i++) {
                double a = PI * i / 30;
                double t = max(0, 1 - abs(a - 2.26) / 1.09);
                double r = 137 + t * (depth + rng.nextDouble() * 8);
                double x = -cos(a) * r;
                double y = min(sin(a) * r, 151 - abs(x - 97) * .075 + rng.nextDouble() * 1.6);
                Color rock = slate.interpolate(sand, (.15 + .72 * rng.nextDouble()) * (1 - layer * .13));
                polygon(g, rock, 0, 0, prevX - 1, prevY, x, y);
                polygon(g, rock.darker(), prevX, prevY, x, y, x * .92, y * .92);
                prevX = x;
                prevY = y;
            }
        }
        if (theme != null) { // grass, snow or glowing moss hangs over the edge
            Color cap = theme.land().cap().get(1);
            for (int i = 0; i <= 44; i++) {
                double a = PI * i / 44;
                double r = 7 + 5 * rng.nextDouble();
                disk(g, 139 * cos(a), 139 * sin(a), r, theme.land().cap().get(0).interpolate(cap,
                        .45 + .55 * rng.nextDouble()));
            }
        }
        polygon(g, GOLD, 99, 91, 109, 111, 103, 116, 116, 132, 106, 116, 112, 111);
        for (int i = 0; i < 8; i++) disk(g, 1, 6, 141 + i, fade(DARK, .06));
    }

    private static void marble(GraphicsContext g, Color ink) {
        g.save();
        g.beginPath();
        g.arc(0, 0, 137, 137, 0, 360);
        g.clip();
        g.setLineWidth(.9);
        for (int i = 0; i < 26; i++) {
            g.setStroke(fade(i % 2 == 0 ? WHITE : ink, .085));
            g.beginPath();
            for (int x = -140; x <= 140; x += 3) {
                double y = i * 13 - 175 - x * .52 + 28 * SkyPainter.noise(x * .023, i)
                        + 7 * SkyPainter.noise(x * .14, i);
                if (x == -140) g.moveTo(x, y);
                else g.lineTo(x, y);
            }
            g.stroke();
        }
        g.restore();
    }

    List<Image> mist(double size) {
        Key key = new Key(null, max(1, (int) ceil(size)), 0, false, art.night, false, art.low, art.theme());
        if (!key.equals(mistKey)) {
            banks = List.of(bank(key, 0, art.scenery), bank(key, 1, art.scenery));
            mistKey = key;
        }
        return banks;
    }

    private static Image bank(Key k, int layer, Scenery theme) {
        Canvas canvas = new Canvas(2 * k.size, k.size);
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.scale(k.size / 300., k.size / 300.);
        Random random = new Random(42 + layer);
        Color cloud = theme != null ? theme.sky().mist() : k.night ? hex("9BB5DC") : WHITE;
        g.setFill(new RadialGradient(0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE,
                new Stop(0, fade(cloud, .19)), new Stop(1, fade(cloud, 0))));
        for (int i = 0; i < 48; i++) {
            double x = random.nextDouble() * 600;
            double y = 72 + 129 * layer + 28 * sin(x * PI / 150 + layer) + random.nextDouble() * 46;
            double r = 32 + random.nextDouble() * 86;
            for (int dx = -600; dx <= 600; dx += 600)
                g.fillOval(x + dx - r, y - r * .45, r * 2, r * .9);
        }
        return image(canvas);
    }
}
