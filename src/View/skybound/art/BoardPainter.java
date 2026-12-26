package View.skybound.art;

import Model.Board;
import Model.Cell;
import Model.Difficulty;
import Model.PlayerColor;
import Model.Square;
import Model.SquareType;
import java.util.Map;
import java.util.Set;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.TextAlignment;
import static View.skybound.art.SkyboundArt.BRONZE;
import static View.skybound.art.SkyboundArt.CREAM;
import static View.skybound.art.SkyboundArt.DARK;
import static View.skybound.art.SkyboundArt.GOLD;
import static View.skybound.art.SkyboundArt.INK;
import static View.skybound.art.SkyboundArt.METAL;
import static View.skybound.art.SkyboundArt.WHITE;
import static View.skybound.art.SkyboundArt.disk;
import static View.skybound.art.SkyboundArt.fade;
import static View.skybound.art.SkyboundArt.gradient;
import static View.skybound.art.SkyboundArt.hex;
import static View.skybound.art.SkyboundArt.local;
import static View.skybound.art.SkyboundArt.mark;
import static View.skybound.art.SkyboundArt.polygon;
import static View.skybound.art.SkyboundArt.ring;
import static java.lang.Math.PI;
import static java.lang.Math.atan2;
import static java.lang.Math.cos;
import static java.lang.Math.sin;
import static java.lang.Math.toDegrees;

/** Paints the static board and sanctuaries in layout coordinates. */
final class BoardPainter {
    private final SkyboundArt art;
    private final BoardLayout layout;
    private final Color face, shade, bevel, ink;

    BoardPainter(SkyboundArt art, BoardLayout layout) {
        this.art = art;
        this.layout = layout;
        face = hex(art.night ? "465D82" : "FFFCF1");
        shade = hex(art.night ? "33476A" : "E9EAEC");
        bevel = hex(art.night ? "152339" : "C9BFAB");
        ink = art.engraving();
    }

    void paint(GraphicsContext g, Set<PlayerColor> seated, Map<PlayerColor, Integer> home) {
        g.save();
        Board board = layout.board();
        surroundings(g);
        for (PlayerColor c : PlayerColor.values()) {
            opening(g, c, seated.contains(c));
        }
        for (Square square : board.getTrack()) {
            tile(g, square.getCell());
            if (square.getType() != SquareType.NORMAL) {
                glyph(g, square);
            }
            g.restore();
        }
        for (PlayerColor c : PlayerColor.values()) {
            for (Cell cell : board.getLane(c)) {
                tile(g, cell);
                inlay(g, gem(art.player(c)), GOLD);
                if (art.marks) {
                    mark(g, c, 11, fade(CREAM, .85));
                }
                g.restore();
            }
        }
        finish(g, board);
        g.restore();
    }

    private void finish(GraphicsContext g, Board board) {
        Point2D center = layout.finishCenter();
        local(g, center.getX(), center.getY(), layout.cell() / 56);
        disk(g, 3, 6, 82, fade(DARK, .34));
        disk(g, 0, 0, 80, METAL);
        disk(g, 0, 0, 77, gradient(.1, .1, .9, .9, face, shade, bevel));
        // each lane ends at an arc of its own colour
        g.setLineWidth(8);
        g.setLineCap(StrokeLineCap.BUTT);
        for (PlayerColor c : PlayerColor.values()) {
            Point2D from = layout.center(board.getLane(c).get(0)).subtract(center);
            double angle = toDegrees(atan2(-from.getY(), from.getX()));
            g.setStroke(art.player(c));
            g.strokeArc(-69, -69, 138, 138, angle - 30, 60, ArcType.OPEN);
        }
        ring(g, 73.5, ink, 1);
        disk(g, 0, 0, 63, METAL);
        disk(g, 0, 0, 60, gradient(0, 0, .45, 1, hex("344D6D"), INK, DARK));
        if (!art.low) {
            ticks(g, 72, 60);
        }
        // plain in the middle: the hawk himself sits here
        ring(g, 27, fade(GOLD, .55), 1.4);
        ring(g, 23, fade(GOLD, .3), .8);
        g.restore();
    }

    /**
     * The flat board lies on the window's own canvas, so its shadow and the calmer corners are painted right here,
     * once with the board. The 3D board stands before {@code Vignette} instead, and its canvas ends at its edge.
     */
    private void surroundings(GraphicsContext g) {
        double w = g.getCanvas().getWidth();
        double h = g.getCanvas().getHeight();
        double size = layout.size();
        if (w < size * 1.2) {
            return;
        }
        Scenery.Sky sky = art.scenery == null ? null : art.scenery.sky();
        Color deep = sky == null ? hex(art.night ? "030817" : "1B4B80")
                : sky.cloudBase().deriveColor(0, 1.25, art.night ? .5 : .62, 1);
        Color under = !art.night ? deep : sky == null ? hex("7F9FD6") : sky.cloudLight();
        g.setFill(new LinearGradient(0, .5, 0, 1, true, CycleMethod.NO_CYCLE, new Stop(0, fade(deep, 0)),
                new Stop(1, fade(deep, art.night ? .5 : .32))));
        g.fillRect(0, 0, w, h);
        // light behind the players' dark names by day, dark behind their light ones at night
        Color names = art.night ? sky == null ? hex("071024") : sky.colors().get(0)
                : sky == null ? hex("FFF8E8") : sky.cloudLight().interpolate(WHITE, .5);
        double edge = layout.x();
        g.save();
        g.setFillRule(FillRule.EVEN_ODD); // a gap for the moon: nothing dark lies over it
        g.beginPath();
        g.rect(0, 0, edge, h);
        if (art.night) {
            g.arc(w * .055, h * .07, h * .046, h * .046, 0, 360);
        }
        g.clip();
        g.setFill(new LinearGradient(0, 0, edge, 0, false, CycleMethod.NO_CYCLE,
                new Stop(.55, fade(names, .7)), new Stop(1, fade(names, 0))));
        for (int y = 0; y < h; y++) { // row by row, to fade under the last name
            g.setGlobalAlpha(Math.min(1, Math.max(0, (790 - y) / 200.)));
            g.fillRect(0, y, edge, 1);
        }
        g.restore();
        if (Platform.isSupported(ConditionalFeature.SCENE3D)) {
            // the effect is only used while this still canvas is painted
            g.setEffect(new DropShadow(BlurType.THREE_PASS_BOX, fade(under, art.night ? .5 : .62),
                    Math.min(127, size * .15), .12, size * .012, size * .018));
            g.setFill(under);
            g.fillRoundRect(layout.x(), layout.y(), size, size, 20, 20);
            g.setEffect(null);
        } else {
            softShadow(g, under, art.night ? .5 : .62, Math.min(127, size * .15));
        }
        g.clearRect(layout.x() + 2, layout.y() + 2, size - 4, size - 4); // the islands are shown behind this canvas
    }

    /**
     * The same shadow without an effect. Where there is no graphics card, JavaFX puts a canvas's effects in the wrong
     * place, so it is painted as sheets that lie on each other, the largest and palest first.
     */
    private void softShadow(GraphicsContext g, Color color, double opacity, double reach) {
        double size = layout.size();
        double below = 0; // the opacity of the sheets painted so far
        for (double out = reach; out >= 0; out -= 2) {
            double wanted = shadowAt(out / reach) * opacity;
            g.setFill(fade(color, (wanted - below) / (1 - below)));
            g.fillRoundRect(layout.x() + size * .012 - out, layout.y() + size * .018 - out,
                    size + 2 * out, size + 2 * out, 20 + 2 * out, 20 + 2 * out);
            below = wanted;
        }
    }

    /** How dark a soft shadow is, from 0 at its outer end to .6 at the board's edge. */
    static double shadowAt(double distance) {
        return .6 * Math.pow(1 - Math.min(1, distance), 3);
    }

    /** Leave the origin at the tile centre for its glyph. The caller restores the transform. */
    private void tile(GraphicsContext g, Cell cell) {
        Point2D p = layout.corner(cell);
        local(g, p.getX(), p.getY(), layout.cell() / 56);
        g.translate(28, 28);
        // the sun stands on the left: the stone is warm there and cooler on the far side
        Color own = face.interpolate(shade, cell.col() / (layout.grid() - 1.));
        g.setFill(fade(DARK, art.night ? .4 : .46));
        g.fillRoundRect(-27, -26, 55, 57, 14, 14);
        g.setFill(bevel);
        g.fillRoundRect(-26, -23, 52, 51, 14, 14);
        g.setFill(gradient(.15, 0, .8, 1, own.interpolate(WHITE, art.night ? .14 : .4), own,
                own.interpolate(bevel, .5)));
        g.fillRoundRect(-26, -26, 52, 50, 14, 14);
        g.setStroke(art.night ? hex("8FA3C4") : WHITE);
        g.setLineWidth(1.4);
        g.strokeRoundRect(-25.5, -25.5, 51, 49, 13, 13);
    }

    private static Paint gem(Color c) {
        return gradient(.1, 0, .7, 1, c.interpolate(WHITE, .22), c, c.interpolate(DARK, .22));
    }

    /** The colour of a question square: green for easy, yellow for medium, red for hard (FR-28). */
    static Color levelColor(Difficulty level) {
        return switch (level) {
            case EASY -> hex("2E9E57");
            case MEDIUM -> hex("F2C230");
            case HARD -> hex("C62F2F");
        };
    }

    /** One, two or three dots under the "?", so the level can be read without its colour (NFR-08). */
    static int levelDots(Difficulty level) {
        return level.ordinal() + 1;
    }

    /** A coloured stone let into the tile: it says from afar what the square is. */
    private void inlay(GraphicsContext g, Paint stone, Color edge) {
        g.setFill(fade(DARK, .3));
        g.fillRoundRect(-22, -22.5, 44, 43, 11, 11);
        g.setFill(stone);
        g.fillRoundRect(-21, -21, 42, 41, 10, 10);
        g.setStroke(edge);
        g.setLineWidth(1.5);
        g.strokeRoundRect(-21, -21, 42, 41, 10, 10);
    }

    /** Draw the square's stone and symbol in tile coordinates, pointing lane arrows towards the finish. */
    private void glyph(GraphicsContext g, Square sq) {
        switch (sq.getType()) {
        case START -> {
            inlay(g, gem(art.player(sq.getOwner())), GOLD);
            // the "#" of the assignment, with the owner's sign beside it for players who can't tell the colours apart
            g.setFill(CREAM);
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);
            g.setFont(art.uiStrong(31));
            g.fillText("#", -7.5, -2);
            g.save();
            g.translate(11, 0);
            mark(g, sq.getOwner(), 6.5, CREAM);
            g.restore();
        }
        case ARROW -> {
            Color p = art.player(sq.getOwner());
            inlay(g, face.interpolate(p, art.night ? .5 : .26), p);
            Point2D pos = layout.center(sq.getCell());
            Point2D delta = layout.finishCenter().subtract(pos);
            g.save();
            g.translate(0, -.5);
            g.rotate(toDegrees(atan2(delta.getY(), delta.getX())));
            polygon(g, art.night ? p.interpolate(WHITE, .62) : p, -13, -17, -2, -17, 14, 0, -2, 17, -13, 17, 3, 0);
            g.restore();
        }
        case QUESTION -> {
            Difficulty level = sq.getQuestionLevel();
            inlay(g, gem(levelColor(level)), GOLD);
            g.setFill(level == Difficulty.MEDIUM ? INK : CREAM);
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);
            g.setFont(art.display(33));
            g.fillText("?", 0, -6);
            int dots = levelDots(level);
            for (int i = 0; i < dots; i++) {
                g.fillOval((i - (dots - 1) / 2.) * 9 - 2.6, 11.4, 5.2, 5.2);
            }
        }
        case PROTECTED -> {
            inlay(g, art.night ? gradient(0, 0, .5, 1, hex("2C3F63"), hex("1B2A47"))
                    : gradient(0, 0, .5, 1, hex("DDE8F3"), hex("B4C8DE")), art.night ? GOLD : hex("7F98B5"));
            g.setFill(art.night ? hex("FFE3A6") : INK);
            g.beginPath();
            for (int i = 0; i < 10; i++) {
                double r = i % 2 == 0 ? 18 : 8.2;
                double a = i * PI / 5;
                g.lineTo(sin(a) * r, -cos(a) * r);
            }
            g.closePath();
            g.fill();
        }
        case SURPRISE -> {
            inlay(g, gradient(.1, 0, .7, 1, hex("FBE7B4"), hex("E9C36B"), hex("C99A45")), BRONZE);
            // Leave the ribbon in relief between the two halves of the parcel.
            polygon(g, INK, 0, -8, -8, -17, -14, -13, -10, -8);
            polygon(g, INK, 0, -8, 8, -17, 14, -13, 10, -8);
            g.fillRoundRect(-16, -7, 32, 6, 2, 2);
            g.fillRoundRect(-14, 1, 12, 14, 2, 2);
            g.fillRoundRect(2, 1, 12, 14, 2, 2);
        }
        default -> {
        }
        }
    }

    /** Space engraved divisions around the current origin, emphasising every fifth mark. */
    private void ticks(GraphicsContext g, double radius, int count) {
        g.save();
        g.setStroke(fade(ink, .75));
        for (int i = 0; i < count; i++) {
            g.setLineWidth(i % 5 == 0 ? 1.7 : 1);
            g.strokeLine(0, -radius, 0, -radius + (i % 5 == 0 ? 5 : 2));
            g.rotate(360. / count);
        }
        g.restore();
    }

    /** The frame around an island, with a band of its player's colour; pale when nobody plays it. */
    private void opening(GraphicsContext g, PlayerColor c, boolean seated) {
        Point2D at = layout.corner(layout.sanctuaryCorner(c));
        local(g, at.getX(), at.getY(), layout.cell() / 56);
        g.setStroke(gradient(.25, 0, .7, 1, bevel, face, bevel));
        g.setLineWidth(10);
        g.strokeRoundRect(3, 3, 330, 330, 32, 32);
        Color p = seated ? art.player(c) : art.player(c).interpolate(bevel, .73);
        g.setStroke(gradient(0, 0, .3, 1, p.interpolate(DARK, .3), p, p.interpolate(WHITE, .18)));
        g.setLineWidth(8);
        g.strokeRoundRect(10, 10, 316, 316, 25, 25);
        g.setStroke(GOLD);
        g.setLineWidth(1.2);
        g.strokeRoundRect(14.5, 14.5, 307, 307, 22, 22);
        g.setStroke(METAL);
        g.setLineWidth(1.4);
        g.strokeRoundRect(4, 4, 328, 328, 30, 30);
        g.restore();
    }
}