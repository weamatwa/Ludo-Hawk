package View.skybound.app;

import Model.Piece;
import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.BoardLayout;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Draws what helps a player choose, on the board and over the pieces: where a piece would land, Hawk Vision with its
 * chances, and the options of a fork. {@link BoardCanvas} says what to show and where the pieces are; nothing is kept
 * here from one frame to the next.
 */
final class VisionPainter {

    /** A piece where it is drawn in this frame. */
    record Mark(Piece piece, double x, double y, double radius, boolean onTrack) { }

    /** A chance to write near a point, with the space to keep clear around it. */
    private record Odds(Point2D at, double clear, String text) { }

    /** Hawk Vision's three colours: something to capture, a danger, a safe place. */
    private static final Color GOLD_TONE = Color.web("#F2B632");
    private static final Color RED_TONE = Color.web("#D1344B");
    private static final Color GREEN_TONE = Color.web("#2E9E6B");

    private final Supplier<ViewSettings> settings;
    private final List<Odds> odds = new ArrayList<>();
    private GraphicsContext g;
    private ArtKit.Palette pal;
    private BoardLayout layout;
    private double cell;
    private double now;
    private Map<Piece, Mark> marks = Map.of();

    VisionPainter(Supplier<ViewSettings> settings) {
        this.settings = settings;
    }

    /** Begins a frame: where to draw, the time of the board's clock, and every piece where it is now. */
    void begin(GraphicsContext g, ArtKit.Palette pal, BoardLayout layout, double now, Map<Piece, Mark> marks) {
        this.g = g;
        this.pal = pal;
        this.layout = layout;
        this.cell = layout.cell();
        this.now = now;
        this.marks = marks;
        odds.clear();
    }

    /** The route and landing square of the hovered or selected piece. */
    void preview(Map<Piece, BoardCanvas.Preview> offers, Piece hovered, Piece selected, Piece keyboardFocus) {
        Piece focus = selected != null ? selected : hovered != null && offers.containsKey(hovered) ? hovered
                : keyboardFocus;
        if (focus == null || !offers.containsKey(focus)) {
            // landing squares of every movable piece, quietly
            for (BoardCanvas.Preview pv : offers.values()) {
                if (pv.target() != null) {
                    ring(layout.center(pv.target()), cell * 0.33, pal.gold().deriveColor(0, 1, 1, 0.45),
                            Math.max(1, cell * 0.03));
                }
            }
            return;
        }
        BoardCanvas.Preview pv = offers.get(focus);
        Color c = lineColor(focus.getColor());
        g.setLineCap(StrokeLineCap.ROUND);
        int n = pv.path().size();
        for (int i = 0; i < n - 1; i++) {
            Point2D p = layout.center(pv.path().get(i));
            double r = cell * 0.075;
            double a = 0.35 + 0.5 * (i + 1) / n;
            g.setFill(c.deriveColor(0, 0.8, 1, a));
            g.fillOval(p.getX() - r, p.getY() - r, 2 * r, 2 * r);
        }
        if (pv.target() != null) {
            Point2D t = layout.center(pv.target());
            ring(t, cell * 0.4, pal.gold(), Math.max(1.5, cell * 0.055));
            ring(t, cell * 0.3, c.deriveColor(0, 1, 1, 0.8), Math.max(1, cell * 0.03));
            if (focus == selected) {
                label(t.getX(), t.getY() - cell * 0.72, "move here", cell, 1);
            }
        }
    }

    /**
     * What Hawk Vision shows for the player whose turn it is.
     *
     * @param v       what to show, or null
     * @param a       how much of it shows now, 0 to 1
     * @param numbers whether the chances are written too
     * @param looked  the pieces somebody points at, the most important first: the first that can move is shown
     */
    void vision(VisionView v, double a, boolean numbers, PlayerColor current, List<Piece> looked) {
        if (v == null || a < 0.01) {
            return;
        }
        g.setLineCap(StrokeLineCap.ROUND);
        double dash = (now * cell * 0.6) % (cell * 0.36);
        Map<Piece, List<VisionView.Reach>> byPiece = new LinkedHashMap<>();
        for (VisionView.Reach r : v.reach()) {
            byPiece.computeIfAbsent(r.piece(), k -> new ArrayList<>()).add(r);
        }
        Piece focus = looked.stream().filter(byPiece::containsKey).findFirst().orElse(null);
        for (Map.Entry<Piece, List<VisionView.Reach>> e : byPiece.entrySet()) {
            Mark s = marks.get(e.getKey());
            if (s == null) {
                continue;
            }
            boolean on = e.getKey() == focus;
            Color c = lineColor(e.getKey().getColor());
            for (VisionView.Reach r : e.getValue()) {
                Point2D to = layout.center(r.cell());
                if (on) {
                    // the hovered piece: its flight lines, drawn slowly, with the chance at each landing square
                    Color tone = tone(r.tone(), c);
                    g.setStroke(tone.deriveColor(0, 1, 1, 0.9 * a));
                    g.setLineWidth(Math.max(1, cell * (r.captures() ? 0.05 : 0.03)));
                    g.setLineDashes(cell * 0.18, cell * 0.18);
                    g.setLineDashOffset(-dash);
                    // the line bows away from the board's centre, so it doesn't run through the squares between
                    Point2D bow = bow(new Point2D(s.x(), s.y()), to, cell * 0.9);
                    double mx = bow.getX();
                    double my = bow.getY();
                    g.beginPath();
                    g.moveTo(s.x(), s.y());
                    g.quadraticCurveTo(mx, my, to.getX(), to.getY());
                    g.stroke();
                    g.setLineDashes((double[]) null);
                    ring(to, cell * 0.24, tone.deriveColor(0, 1, 1, 0.95 * a), Math.max(1.6, cell * 0.07));
                    if (numbers) {
                        odds.add(new Odds(to, cell * 0.36, r.label()));
                    }
                } else if (focus == null) {
                    // everything else stays quiet: a small dot where each piece can land
                    double rr = cell * (r.tone() == VisionView.Tone.PLAIN ? 0.07 : 0.12);
                    g.setFill(tone(r.tone(), c).deriveColor(0, 1, 1, 0.85 * a));
                    g.fillOval(to.getX() - rr, to.getY() - rr, 2 * rr, 2 * rr);
                }
            }
        }
        for (Map.Entry<Piece, String> e : v.targets().entrySet()) {
            Mark s = marks.get(e.getKey());
            if (s != null) {
                // gold, with four marks like a sight, so it is not told by its colour alone
                double r = s.radius() * 1.45;
                ring(new Point2D(s.x(), s.y()), r, GOLD_TONE.deriveColor(0, 1, 1, a), Math.max(2, cell * 0.08));
                for (int i = 0; i < 4; i++) {
                    double t = Math.PI / 4 + i * Math.PI / 2;
                    g.strokeLine(s.x() + Math.cos(t) * r, s.y() + Math.sin(t) * r, s.x() + Math.cos(t) * r * 1.3,
                            s.y() + Math.sin(t) * r * 1.3);
                }
                if (numbers) {
                    odds.add(new Odds(new Point2D(s.x(), s.y()), s.radius() * 1.6, e.getValue()));
                }
            }
        }
        // the player's own pieces out on the board: red and dashed in danger, a quiet green when safe
        for (Mark s : marks.values()) {
            if (s.piece().getColor() != current || !s.onTrack()) {
                continue;
            }
            boolean risk = v.danger().contains(s.piece());
            if (risk) {
                g.setLineDashes(cell * 0.13, cell * 0.12);
            }
            ring(new Point2D(s.x(), s.y()), s.radius() * 1.4, (risk ? RED_TONE : GREEN_TONE).deriveColor(0, 1, 1, a),
                    Math.max(1.6, cell * (risk ? 0.08 : 0.045)));
            g.setLineDashes((double[]) null);
            String chance = v.threats().get(s.piece());
            if (numbers && chance != null) {
                odds.add(new Odds(new Point2D(s.x(), s.y()), s.radius() * 1.6, chance));
            }
        }
    }

    private static Color tone(VisionView.Tone tone, Color plain) {
        return switch (tone) {
            case CAPTURE -> GOLD_TONE;
            case DANGER -> RED_TONE;
            case SAFE -> GREEN_TONE;
            case PLAIN -> plain;
        };
    }

    /** The options of a fork: a flight line from each piece to its square, the selected one bright and moving. */
    void choices(List<BoardCanvas.Choice> choices) {
        for (BoardCanvas.Choice c : choices) {
            Mark s = marks.get(c.piece());
            if (s == null) {
                continue;
            }
            Color bright = settings.get().mode() == ArtKit.Mode.NIGHT ? pal.gold() : pal.text(); // seen on either board
            Color line = bright;
            if (!c.strong()) {
                // only its letter, on the square it leads to: one path at a time is easy to read
                odds.add(new Odds(c.to() == null ? new Point2D(s.x(), s.y()) : layout.center(c.to()), cell * 0.42,
                        c.letter()));
                continue;
            }
            ring(new Point2D(s.x(), s.y()), s.radius() * 1.35, line, Math.max(1.4, cell * 0.07));
            Point2D to = new Point2D(s.x(), s.y());
            if (c.to() != null) {
                to = layout.center(c.to());
                Point2D bow = bow(new Point2D(s.x(), s.y()), to, cell * 0.9);
                g.setLineCap(StrokeLineCap.ROUND);
                g.setStroke(line);
                g.setLineWidth(Math.max(1.4, cell * 0.075));
                g.setLineDashes(cell * 0.18, cell * 0.18);
                g.setLineDashOffset(!settings.get().reducedMotion() ? -(now * cell * 0.6) % (cell * 0.36)
                        : 0);
                g.beginPath();
                g.moveTo(s.x(), s.y());
                g.quadraticCurveTo(bow.getX(), bow.getY(), to.getX(), to.getY());
                g.stroke();
                g.setLineDashes((double[]) null);
                ring(to, cell * 0.3, line, Math.max(1.4, cell * 0.07));
            }
            odds.add(new Odds(to, cell * 0.42, c.letter()));
        }
    }

    /** Hawk Vision's numbers, drawn over the pieces, each in the clearest place next to its square. */
    void numbers(boolean fork, double amount) {
        if (odds.isEmpty()) {
            return;
        }
        double letters = fork ? Math.max(cell * 1.5, 56) : cell; // a fork's letters are read from afar
        double size = labelSize(letters);
        List<LabelPlacer.Request> requests = new ArrayList<>();
        List<LabelPlacer.Box> obstacles = new ArrayList<>();
        for (Odds o : odds) {
            requests.add(new LabelPlacer.Request(o.at().getX(), o.at().getY(), labelWidth(o.text(), size),
                    size * 1.55, o.clear()));
            obstacles.add(new LabelPlacer.Box(o.at().getX(), o.at().getY(), cell * 0.6, cell * 0.6));
        }
        for (Mark s : marks.values()) {
            double d = s.radius() * 2.1;
            obstacles.add(new LabelPlacer.Box(s.x(), s.y(), d, d));
        }
        double side = layout.size() + cell * 1.3;
        LabelPlacer.Box area = new LabelPlacer.Box(layout.x() + layout.size() / 2, layout.y() + layout.size() / 2,
                side, side);
        List<LabelPlacer.Box> boxes = LabelPlacer.place(requests, obstacles, area);
        for (int i = 0; i < boxes.size(); i++) {
            label(boxes.get(i).x(), boxes.get(i).y(), odds.get(i).text(), letters,
                    fork ? 1 : amount);
        }
        odds.clear();
    }

    /** The bend point of a flight line: beside its middle, on the side away from the board's centre. */
    private Point2D bow(Point2D from, Point2D to, double amount) {
        Point2D mid = from.midpoint(to);
        Point2D d = to.subtract(from);
        if (d.magnitude() < 1e-6) {
            return mid;
        }
        Point2D n = new Point2D(-d.getY(), d.getX()).normalize();
        Point2D out = mid.subtract(layout.x() + layout.size() / 2, layout.y() + layout.size() / 2);
        return mid.add(n.multiply(n.dotProduct(out) < 0 ? -amount : amount));
    }

    /** A player's colour for thin lines: lighter at night, so it stands out from the dark stone. */
    private Color lineColor(PlayerColor color) {
        Color c = pal.player(color);
        return settings.get().mode() == ArtKit.Mode.NIGHT ? c.interpolate(Color.WHITE, 0.5) : c;
    }

    private void ring(Point2D c, double r, Color color, double width) {
        g.setStroke(color);
        g.setLineWidth(width);
        g.strokeOval(c.getX() - r, c.getY() - r, 2 * r, 2 * r);
    }

    private static double labelSize(double cell) {
        return Math.max(11, cell * 0.27);
    }

    private static double labelWidth(String text, double size) {
        return text.length() * size * 0.56 + size * 0.9;
    }

    /** A small frosted label. */
    private void label(double x, double y, String text, double letters, double a) {
        if (text == null || text.isEmpty()) {
            return;
        }
        double size = labelSize(letters);
        g.setFont(pal.uiStrong(size));
        double w = labelWidth(text, size);
        double h = size * 1.55;
        g.setGlobalAlpha(a);
        g.setFill(pal.glass());
        g.fillRoundRect(x - w / 2, y - h / 2, w, h, h, h);
        g.setStroke(pal.gold().deriveColor(0, 1, 1, 0.6));
        g.setLineWidth(1);
        g.strokeRoundRect(x - w / 2, y - h / 2, w, h, h, h);
        g.setFill(pal.text());
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.fillText(Words.t(text), x, y);
        g.setGlobalAlpha(1);
    }
}
