package View.skybound.art;

import Model.Board;
import Model.Cell;
import Model.PlayerColor;
import Model.Square;
import Model.SquareType;
import java.util.Map;
import java.util.Set;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.text.TextAlignment;
import static View.skybound.art.SkyboundArt.BRONZE;
import static View.skybound.art.SkyboundArt.CREAM;
import static View.skybound.art.SkyboundArt.DARK;
import static View.skybound.art.SkyboundArt.GOLD;
import static View.skybound.art.SkyboundArt.INK;
import static View.skybound.art.SkyboundArt.METAL;
import static View.skybound.art.SkyboundArt.WHITE;
import static View.skybound.art.SkyboundArt.crest;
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
    private final Color face, bevel, ink;
    private final Paint stone;

    BoardPainter(SkyboundArt art, BoardLayout layout) {
        this.art = art;
        this.layout = layout;
        face = hex(art.night ? "364961" : "FFFCF3");
        bevel = hex(art.night ? "152339" : "D8D3C7");
        ink = art.engraving();
        stone = gradient(.25, 0, .7, 1, face.interpolate(WHITE, .12), face, face.interpolate(bevel, .55));
    }

    void paint(GraphicsContext g, Set<PlayerColor> seated, Map<PlayerColor, Integer> home) {
        g.save();
        Board board = layout.board();
        for (PlayerColor c : PlayerColor.values()) {
            opening(g, c);
        }
        for (Square square : board.getTrack()) {
            tile(g, square.getCell());
            if (square.getType() != SquareType.NORMAL) {
                g.translate(0, 1.5);
                glyph(g, square, art.night ? DARK : WHITE);
                g.translate(0, -1.5);
                glyph(g, square, ink);
            }
            g.restore();
        }
        for (PlayerColor c : PlayerColor.values()) {
            for (Cell cell : board.getLane(c)) {
                tile(g, cell);
                Color p = art.player(c);
                g.setFill(gradient(0, 0, 0, 1, p.darker(), p, p.brighter()));
                g.fillRoundRect(-19, -11.2, 38, 22.4, 8, 8);
                g.setStroke(GOLD);
                g.setLineWidth(1);
                g.strokeRoundRect(-19, -11.2, 38, 22.4, 8, 8);
                if (art.marks) {
                    mark(g, c, 6.5, fade(CREAM, .62));
                }
                g.restore();
            }
        }
        Point2D center = layout.finishCenter();
        local(g, center.getX(), center.getY(), layout.cell() / 56);
        disk(g, 0, 4, 80, fade(DARK, .26));
        disk(g, 0, 0, 80, METAL);
        disk(g, 0, 0, 77, stone);
        ring(g, 72, ink, 1);
        disk(g, 0, 0, 61, METAL);
        disk(g, 0, 0, 58, gradient(0, 0, .45, 1, hex("344D6D"), INK, DARK));
        if (!art.low) {
            ticks(g, 69, 60);
        }
        g.scale(.88, .88);
        crest(g, GOLD);
        g.restore();
        g.restore();
    }

    /** Leave the origin at the tile centre for its glyph. The caller restores the transform. */
    private void tile(GraphicsContext g, Cell cell) {
        Point2D p = layout.corner(cell);
        local(g, p.getX(), p.getY(), layout.cell() / 56);
        g.translate(28, 28);
        g.setFill(fade(DARK, art.night ? .28 : .34));
        g.fillRoundRect(-27, -26, 54, 57, 14, 14);
        g.setFill(bevel);
        g.fillRoundRect(-26, -23, 52, 51, 14, 14);
        g.setFill(stone);
        g.fillRoundRect(-26, -26, 52, 50, 14, 14);
        g.setStroke(art.night ? hex("8394AA") : WHITE);
        g.setLineWidth(1.4);
        g.strokeRoundRect(-25.5, -25.5, 51, 49, 13, 13);
    }

    /** Draw the square symbol in tile coordinates, pointing lane arrows towards the finish. */
    private void glyph(GraphicsContext g, Square sq, Color color) {
        g.setFill(color);
        switch (sq.getType()) {
        case START -> art.paintEmblem(g, sq.getOwner(), 0, 0, 18);
        case ARROW -> {
            Point2D pos = layout.center(sq.getCell());
            Point2D delta = layout.finishCenter().subtract(pos);
            g.save();
            g.rotate(toDegrees(atan2(delta.getY(), delta.getX())));
            Color p = art.player(sq.getOwner());
            if (art.night) {
                p = p.interpolate(WHITE, .48);
            }
            polygon(g, p, -12, -16, -2, -16, 13, 0, -2, 16, -12, 16, 3, 0);
            g.restore();
        }
        case QUESTION -> {
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);
            g.setFont(art.display(37));
            g.fillText("?", 0, -2);
        }
        case PROTECTED -> {
            g.beginPath();
            for (int i = 0; i < 10; i++) {
                double r = i % 2 == 0 ? 17 : 7.8;
                double a = i * PI / 5;
                g.lineTo(sin(a) * r, -cos(a) * r);
            }
            g.closePath();
            g.fill();
        }
        case SURPRISE -> {
            // Leave the ribbon in relief between the two halves of the parcel.
            polygon(g, color, 0, -8, -8, -18, -14, -14, -10, -8);
            polygon(g, color, 0, -8, 8, -18, 14, -14, 10, -8);
            g.fillRoundRect(-17, -7, 34, 6, 2, 2);
            g.fillRoundRect(-15, 2, 12, 14, 2, 2);
            g.fillRoundRect(3, 2, 12, 14, 2, 2);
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

    private void opening(GraphicsContext g, PlayerColor c) {
        Point2D p = layout.corner(layout.sanctuaryCorner(c));
        local(g, p.getX(), p.getY(), layout.cell() / 56);
        g.setStroke(gradient(.25, 0, .7, 1, bevel, face, bevel));
        g.setLineWidth(10);
        g.strokeRoundRect(3, 3, 330, 330, 32, 32);
        g.setStroke(gradient(0, 0, .2, 1, bevel.interpolate(DARK, .65), bevel, face));
        g.setLineWidth(6);
        g.strokeRoundRect(8, 8, 320, 320, 26, 26);
        g.setStroke(METAL);
        g.setLineWidth(1.4);
        g.strokeRoundRect(4, 4, 328, 328, 30, 30);
        g.restore();
    }
}