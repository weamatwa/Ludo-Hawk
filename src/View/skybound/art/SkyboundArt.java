package View.skybound.art;

import Model.PlayerColor;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ArcType;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import static java.lang.Math.max;
import static java.lang.Math.min;
import static java.lang.Math.toDegrees;

/** Shared materials and drawing entry points. Local coordinates are in design pixels. */
public final class SkyboundArt implements ArtKit, ArtKit.Palette {
    static final Color INK = hex("11233B"), CREAM = hex("FFF6DF"), GOLD = hex("D9B875"), BRONZE = hex("835324"),
            DARK = hex("061124"), WHITE = Color.WHITE;
    static final Paint METAL = gradient(0, 0, 1, .35, BRONZE, GOLD, CREAM, GOLD, BRONZE, GOLD);
    private static final Map<PlayerColor, Color> GEMS = Map.of(PlayerColor.GREEN, hex("08765E"), PlayerColor.BLUE,
            hex("2558A5"), PlayerColor.RED, hex("A43249"), PlayerColor.YELLOW, hex("B6690D"));
    private Map<PlayerColor, Integer> leagues = Map.of();
    private Map<PlayerColor, Look> looks = Map.of();
    private final SkyPainter sky = new SkyPainter();
    private final IslandPainter islands = new IslandPainter(this);
    private final IslandSculptor sculptor = new IslandSculptor();
    boolean night, low, marks;
    private String theme = "";
    /** The theme's colours in this mode, or null for the usual look. */
    Scenery scenery;

    @Override
    public boolean floatingIslands() {
        return true;
    }

    @Override
    public List<javafx.scene.LightBase> islandLights(double width, double height) {
        Scenery.Light t = scenery == null ? null : scenery.light();
        var sun = new javafx.scene.DirectionalLight(t != null ? t.sun() : hex(night ? "C9D4E8" : "C8AF92"));
        sun.setDirection(new javafx.geometry.Point3D(.72,.86,.66));
        var rim = new javafx.scene.DirectionalLight(t != null ? t.rim() : hex(night ? "48576D" : "69859D"));
        rim.setDirection(new javafx.geometry.Point3D(-.95,.2,-.72));
        return List.of(sun, new javafx.scene.AmbientLight(t != null ? t.ambient() : hex(night ? "242934" : "687383")),
                rim);
    }

    @Override
    public Island3D island3D(PlayerColor color, double size, int homeCount, boolean seated) {
        return sculptor.get(color, size, homeCount, seated, night, player(color), scenery);
    }

    @Override
    public Image island(PlayerColor color, double size, int homeCount, boolean seated) {
        return islands.island(color, size, homeCount, seated);
    }

    @Override
    public List<Image> mist(double size) {
        return islands.mist(size);
    }

    @Override
    public void paintHawkPose(GraphicsContext g, HawkPose pose) {
        HawkPainter.paint(g, pose);
    }

    public SkyboundArt() {
    }

    @Override
    public void setMode(Mode mode) {
        night = mode == Mode.NIGHT;
        scenery = Scenery.of(theme, night);
    }

    @Override
    public void setTheme(String name) {
        String next = ThemeArt.isTheme(name) ? name : "";
        if (next.equals(theme)) {
            return;
        }
        theme = next;
        scenery = Scenery.of(theme, night);
        // only the usual look and one theme are ever kept
        sky.forgetTheme();
        islands.forgetTheme();
        sculptor.forgetTheme(scenery);
    }

    @Override
    public void prepareTheme(String name) {
        Scenery next = Scenery.of(name, night);
        if (next != null) {
            sculptor.prepare(next);
        }
    }

    @Override
    public boolean isSkyReady(int width, int height) {
        return scenery == null || sky.ready(width, height, low, scenery);
    }

    @Override
    public String theme() {
        return theme;
    }

    @Override
    public Scenery scenery() {
        return scenery;
    }

    @Override
    public void setQuality(Quality quality) {
        low = quality == Quality.LOW;
    }

    @Override
    public void setColorBlind(boolean on) {
        marks = on;
    }

    @Override
    public Palette palette() {
        return this;
    }

    @Override
    public Color text() {
        return night ? CREAM : INK;
    }

    @Override
    public Color mutedText() {
        return hex(night ? "A3B3C9" : "4C5B72"); // readable on the sky and on glass
    }

    @Override
    public Color gold() {
        return GOLD;
    }

    @Override
    public Color glass() {
        return fade(night ? INK : hex("FAF3E3"), .88);
    }

    @Override
    public Color engraving() {
        return hex(night ? "F5D398" : "816033");
    }

    @Override
    public Color player(PlayerColor c) {
        return GEMS.get(c);
    }

    @Override
    public Font display(double size) {
        return Font.font("Georgia", FontWeight.NORMAL, size);
    }

    @Override
    public Font ui(double size) {
        return Font.font("Segoe UI", FontWeight.NORMAL, size);
    }

    @Override
    public Font uiStrong(double size) {
        return Font.font("Segoe UI", FontWeight.SEMI_BOLD, size);
    }

    static Color hex(String s) {
        return Color.web("#" + s);
    }

    static Color fade(Color c, double a) {
        return c.deriveColor(0, 1, 1, a);
    }

    /** Distribute colour stops evenly along a proportional axis. */
    static LinearGradient gradient(double x, double y, double u, double v, Color... colors) {
        Stop[] stops = new Stop[colors.length];
        for (int i = 0; i < colors.length; i++) {
            stops[i] = new Stop(i / (colors.length - 1.), colors[i]);
        }
        return new LinearGradient(x, y, u, v, true, CycleMethod.NO_CYCLE, stops);
    }

    /** Save the current transform and enter local drawing coordinates. The caller restores it. */
    static void local(GraphicsContext g, double x, double y, double scale) {
        g.save();
        g.translate(x, y);
        g.scale(scale, scale);
    }

    static void disk(GraphicsContext g, double x, double y, double r, Paint p) {
        g.setFill(p);
        g.fillOval(x - r, y - r, r * 2, r * 2);
    }

    static void ring(GraphicsContext g, double r, Paint p, double w) {
        g.setStroke(p);
        g.setLineWidth(w);
        g.strokeOval(-r, -r, r * 2, r * 2);
    }

    /** Fill a closed path from alternating x and y coordinates. */
    static void polygon(GraphicsContext g, Paint p, double... points) {
        g.beginPath();
        g.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            g.lineTo(points[i], points[i + 1]);
        }
        g.closePath();
        g.setFill(p);
        g.fill();
    }

    /** Draw the shape identifying a player independently of gem colour. */
    static void mark(GraphicsContext g, PlayerColor c, double r, Paint p) {
        g.setFill(p);
        switch (c) {
        case GREEN -> polygon(g, p, 0, -r, r, 0, 0, r, -r, 0);
        case BLUE -> disk(g, 0, 0, .85 * r, p);
        case RED -> g.fillRoundRect(-.76 * r, -.76 * r, 1.52 * r, 1.52 * r, .23 * r, .23 * r);
        case YELLOW -> polygon(g, p, 0, -r, r, .8 * r, -r, .8 * r);
        }
    }

    @Override
    public void paintEmblem(GraphicsContext g, PlayerColor c, double x, double y, double radius) {
        local(g, x, y, radius / 20);
        disk(g, 0, 0, 20, METAL);
        disk(g, 0, 0, 18, gradient(0, 0, .4, 1, player(c).brighter(), player(c), player(c).darker()));
        mark(g, c, 10, CREAM);
        g.restore();
    }

    @Override
    public void paintBoard(GraphicsContext g, BoardLayout l, Set<PlayerColor> seated,
            Map<PlayerColor, Integer> home) {
        HawkPainter.prepare();
        new BoardPainter(this, l).paint(g, seated, home);
    }

    @Override
    public void paintSky(GraphicsContext g, double w, double h, SkyState state) {
        if (w > 0 && h > 0) {
            sky.paint(g, w, h, state, night, low, scenery);
        }
    }

    @Override
    public List<Image> skyLayers(int width, int height) {
        return sky.layers(width, height, night, low, scenery);
    }

    @Override
    public Image eveningSky(int width, int height, boolean gold) {
        return sky.evening(width, height, night, gold, scenery);
    }

    @Override
    public double cloudSpeed(int layer) {
        return sky.cloudSpeed(layer);
    }

    @Override
    public List<Image> cloudPictures() {
        return sky.pictures(night);
    }

    @Override
    public void paintSkyDetails(GraphicsContext g, double w, double h, SkyState state) {
        sky.details(g, w, h, state, night, low, scenery);
    }

    @Override
    public void setLeagues(Map<PlayerColor, Integer> leagues) {
        this.leagues = Map.copyOf(leagues);
    }

    @Override
    public void setLooks(Map<PlayerColor, Look> looks) {
        this.looks = Map.copyOf(looks);
    }

    @Override
    public Look look(PlayerColor color) {
        return looks.getOrDefault(color, Look.PLAIN);
    }

    @Override
    public Color rim(PlayerColor color) {
        return leagues.containsKey(color) ? LeagueBadge.color(leagues.get(color)) : palette().gold();
    }

    @Override
    public void paintPiece(GraphicsContext g, PieceLook piece) {
        double r = piece.radius();
        if (r <= 0) {
            return;
        }
        double softness = max(0, piece.lift()) / r;
        local(g, piece.x(), piece.y(), 1);
        g.setGlobalAlpha(g.getGlobalAlpha() * (1 - .45 * piece.dim()));
        double spread = r + 6 + piece.lift() * .35;
        g.setFill(new RadialGradient(0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE,
                new Stop(0, fade(DARK, .24 / (1 + softness))), new Stop(1, fade(DARK, 0))));
        g.fillOval(-spread, 4 - spread, 2 * spread, 2 * spread);
        g.translate(0, -piece.lift());
        g.scale(r / 21, r / 21);
        if (piece.movable() && piece.selected() < 1) {
            g.save();
            g.setGlobalAlpha(g.getGlobalAlpha() * (1 - piece.selected()));
            g.rotate(piece.time() * 16);
            ring(g, 25, fade(BRONZE, .55), 1);
            g.setStroke(GOLD);
            g.setLineWidth(2.6);
            for (int i = 0; i < 8; i++) {
                g.strokeArc(-25, -25, 50, 50, 45 * i, 14, ArcType.OPEN);
            }
            g.restore();
        }
        if (piece.selected() > 0) {
            ring(g, 24, fade(BRONZE, piece.selected()), 6);
            ring(g, 24, fade(GOLD.interpolate(CREAM, .55), piece.selected()), 3.5);
        }
        int league = leagues.getOrDefault(piece.color(), -1);
        if (league == LeagueBadge.UNREAL) {
            // a slow light around the highest pieces
            double pulse = .5 + .5 * Math.sin(piece.time() * 1.7);
            g.setFill(new RadialGradient(0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE,
                    new Stop(.55, fade(hex("B08CFF"), .55 + .3 * pulse)), new Stop(1, fade(hex("FF5FC8"), 0))));
            g.fillOval(-32, -32, 64, 64);
        }
        disk(g, 0, 2, 21, league < 0 ? BRONZE : LeagueBadge.color(league).interpolate(DARK, .55));
        disk(g, 0, 0, 21, league < 0 ? METAL : LeagueBadge.metal(league));
        ring(g, 19.5, CREAM, league < 0 ? 1 : 2); // keeps the player's own colour apart from the league's
        g.translate(0, -3);
        Color c = player(piece.color()).deriveColor(0, 1 - .77 * piece.dim(), 1 + .19 * piece.hover(), 1);
        Look.Style style = look(piece.color()).pawns();
        if (style == Look.Style.PLAIN) {
            disk(g, 0, 0, 18, gradient(.2, 0, .7, 1, c.interpolate(WHITE, .54), c, c.interpolate(DARK, .65)));
        } else {
            PieceSkin.paint(g, style, c, low, piece.dim());
        }
        if (!low && style == Look.Style.PLAIN) {
            for (int i = 0; i < 12; i++) {
                polygon(g, fade(i % 3 == 1 ? INK : WHITE, .12 + .055 * (i % 4)), -4.6, -17, 4.6, -17, 0, -10);
                g.rotate(30);
            }
        }
        ring(g, 18, fade(INK, .65), 1);
        g.setStroke(fade(WHITE, .84));
        g.setLineWidth(2);
        g.strokeArc(-14, -14, 28, 28, 105, 44, ArcType.OPEN);
        String symbol = look(piece.color()).symbol();
        boolean medallion = SymbolArt.known(symbol);
        g.translate(0, medallion ? -2 : 0); // the sign makes room for the medallion under it
        mark(g, piece.color(), r < 12 ? 11 : 9, CREAM); // always: the same sign as on the island and the 3D figure
        g.translate(0, medallion ? 2 : 0);
        if (medallion) {
            SymbolArt.paint(g, symbol, 0, 15.5, 18, rim(piece.color()));
        }
        if (league >= LeagueBadge.CROWNED) {
            g.translate(0, -13);
            LeagueBadge.crown(g, 20);
        }
        g.restore();
    }

    @Override
    public void paintDie(GraphicsContext g, double x, double y, double size, int value, int faces, double tumble,
            double angle, boolean multiplier) {
        paintDie(g, x, y, size, value, faces, tumble, angle, multiplier, Look.Style.PLAIN);
    }

    @Override
    public void paintDie(GraphicsContext g, double x, double y, double size, int value, int faces, double tumble,
            double angle, boolean multiplier, Look.Style style) {
        boolean plain = style == Look.Style.PLAIN;
        DieSkins.Paint p = plain ? null : DieSkins.paint(style, multiplier);
        local(g, x, y, size / 80);
        g.rotate(toDegrees(angle) + tumble * 13);
        g.scale(1, 1 - .14 * tumble);
        // without a graphics card JavaFX puts a canvas's effects in the wrong place
        if (tumble > 0 && Platform.isSupported(ConditionalFeature.SCENE3D)) {
            g.setEffect(new GaussianBlur(3 * tumble));
        }
        g.setFill(fade(DARK, .22));
        g.fillRoundRect(-41, -34, 82, 82, 30, 30);
        g.setFill(!plain ? p.rim().interpolate(DARK, multiplier ? .5 : .3) : multiplier ? DARK : hex("B5A381"));
        g.fillRoundRect(-40, -36, 80, 80, 30, 30);
        g.setFill(!plain ? gradient(0, 0, .5, 1, p.body().interpolate(WHITE, .12), p.body(), p.rim())
                : multiplier ? gradient(0, 0, .5, 1, hex("344D6D"), INK, DARK)
                : gradient(0, 0, .5, 1, WHITE, hex("FFFCF3"), hex("DED4BF")));
        g.fillRoundRect(-40, -40, 80, 80, 30, 30);
        if (!plain) {
            DieSkins.engrave(g, style, multiplier, value);
        }
        g.setStroke(!plain ? p.line() : multiplier ? GOLD : WHITE);
        g.setLineWidth(plain ? 1.2 : 1.8);
        g.strokeRoundRect(-38, -38, 76, 76, 28, 28);
        if (value == 0) {
            g.restore();
            return;
        }
        int n = max(1, min(faces, value));
        Paint pip = !plain ? p.pip() : multiplier ? gradient(0, 0, 0, 1, BRONZE, GOLD, CREAM)
                : gradient(0, 0, 0, 1, DARK, hex("39506A"));
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                if (i == 0 ? j == 0 && n % 2 == 1 : j == 0 ? n == 6 : n >= 4 || n >= 2 && i == -j) {
                    if (style == Look.Style.ROYAL && !multiplier) {
                        disk(g, i * 21, j * 21, 7.8, p.line());
                    } else {
                        disk(g, i * 21, j * 21 + 1, 6, fade(WHITE, .45));
                    }
                    disk(g, i * 21, j * 21, 6, pip);
                }
            }
        }
        g.restore();
    }

    @Override
    public void paintHawk(GraphicsContext g, double x, double y, double scale, double heading, double phase,
            double alpha, boolean shadowOnly) {
        HawkPainter.bird(g, x, y, scale, heading, phase, alpha, shadowOnly);
    }

    @Override
    public void paintFeather(GraphicsContext g, double x, double y, double angle, double scale, double alpha) {
        local(g, x, y, scale);
        g.rotate(toDegrees(angle));
        g.setGlobalAlpha(alpha * g.getGlobalAlpha());
        g.setFill(METAL);
        g.beginPath();
        g.moveTo(-4, 15);
        g.quadraticCurveTo(-15, -7, 8, -23);
        g.quadraticCurveTo(12, -9, 3, -2);
        g.lineTo(8, -4);
        g.quadraticCurveTo(6, 10, -4, 15);
        g.fill();
        g.setStroke(CREAM);
        g.setLineWidth(1);
        g.beginPath();
        g.moveTo(-5, 22);
        g.quadraticCurveTo(-3, -5, 7, -20);
        g.stroke();
        g.restore();
    }

    /** Mirror one wing around the origin, then add the head. */
    static void crest(GraphicsContext g, Paint p) {
        for (int side = 0; side < 2; side++) {
            polygon(g, p, -57, -21, -15, -12, -3, -4, 0, 17, -13, 5, -33, 1, -39, -4, -17, -2, -44, -8, -49, -13, -22,
                    -8, -53, -16);
            polygon(g, p, -2, 11, -9, 25, 0, 21, 0, 10);
            g.scale(-1, 1);
        }
        polygon(g, p, -5, -2, -5, -13, 0, -18, 8, -16, 12, -11, 5, -12, 3, 1);
    }

    @Override
    public List<Image> icons() {
        return java.util.stream.Stream.of(16, 32, 48, 64, 128, 256).map(k -> picture("icon" + k))
                .filter(java.util.Objects::nonNull).toList();
    }

    /** One of the pictures made by {@code logo/build_emblem.py}, or null. */
    private static Image picture(String name) {
        try (var in = SkyboundArt.class.getResourceAsStream("logo/" + name + ".png")) {
            return in == null ? null : new Image(in);
        } catch (java.io.IOException e) {
            return null;
        }
    }

    @Override
    public void paintLogo(GraphicsContext g, double x, double y, double width) {
        local(g, x, y, width / 300);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(javafx.geometry.VPos.CENTER);
        g.setFill(text());
        g.setFont(display(76));
        for (int i = 0; i < 4; i++) {
            g.fillText("HAWK".substring(i, i + 1), (i - 1.5) * 75, 9);
        }
        g.setFont(uiStrong(16));
        for (int i = 0; i < 8; i++) {
            g.fillText("SKYBOUND".substring(i, i + 1), (i - 3.5) * 23, 64);
        }
        g.setStroke(engraving());
        g.setLineWidth(1);
        g.strokeLine(-141, 65, -102, 65);
        g.strokeLine(102, 65, 141, 65);
        g.translate(0, -61);
        crest(g, night ? GOLD : text());
        g.restore();
    }
}
