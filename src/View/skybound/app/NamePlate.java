package View.skybound.app;

import View.skybound.art.Look;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

import java.util.Set;

/** The frame around a player's name and the title under it, see {@link View.skybound.art.Look}. */
public final class NamePlate {

    private static final Set<String> FRAMES = Set.of("gold", "ice", "stars", "ember", "leaves");
    /** How far a frame may reach out of its row; rows stand a little further apart. */
    private static final double OUT = 5;

    private NamePlate() {
    }

    /**
     * Puts the frame around {@code row}, or takes any frame away for "" or an unknown one. Changes no sizes. The row
     * must be a pane (HBox, VBox, StackPane): the frame is a child of it that takes no part in the layout.
     */
    public static void frame(Region row, String frame) {
        if (!(row instanceof Pane pane)) {
            return;
        }
        String wanted = FRAMES.contains(frame) ? frame : "";
        Frame worn = null;
        for (Node n : pane.getChildren()) {
            if (n instanceof Frame f) {
                worn = f;
            }
        }
        if (worn != null && !worn.kind.equals(wanted)) {
            worn.leave();
            pane.getChildren().remove(worn);
            worn = null;
        }
        if (worn == null && !wanted.isEmpty()) {
            pane.getChildren().add(0, new Frame(pane, wanted)); // first: under the text
        }
    }

    /** The title as a small line, or null for "". */
    public static Node title(String title) {
        if (title == null || title.isBlank()) {
            return null;
        }
        Label l = Ui.label(title, "small");
        // Hebrew and Arabic have no slanted letters
        l.setStyle(Words.rightToLeft() ? "" : "-fx-font-family: \"Georgia\"; -fx-font-style: italic;");
        return l;
    }

    /** One line of a list, with the title beside it and the frame around both; {@code line} itself for a plain look. */
    public static Region place(Label line, Look look) {
        Node title = title(look.title());
        boolean framed = FRAMES.contains(look.frame());
        if (title == null && !framed) {
            return line;
        }
        HBox box = new HBox(12, line);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        line.setMinWidth(Region.USE_PREF_SIZE);
        if (title != null) {
            box.getChildren().add(title);
        }
        if (framed) {
            box.setPadding(new Insets(1, 18, 1, 18));
            frame(box, look.frame());
        }
        return box;
    }

    /** The winner's large name in its frame, with the title under it when there is {@code room} for one more line. */
    public static Region winner(Label name, Look look, boolean room) {
        Node title = room ? title(look.title()) : null;
        VBox box = new VBox(name);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        if (title != null) {
            box.getChildren().add(title);
        }
        if (FRAMES.contains(look.frame())) {
            box.setPadding(new Insets(0, 32, title == null ? 0 : 8, 32));
            frame(box, look.frame());
        }
        return box;
    }

    /** The colours of a frame, from dark to light. */
    private record Metal(Color deep, Color mid, Color light) {
        static Metal of(String kind) {
            return switch (kind) {
                case "ice" -> of("1F5F8F", "5FA9D6", "DDF4FF");
                case "stars" -> of("3A3585", "8A86DA", "F3EDFF");
                case "ember" -> of("9C2A12", "EA6A22", "FFD27A");
                case "leaves" -> of("1F6138", "55A262", "CDEBB0");
                default -> of("7C5A1C", "CF9F45", "FFEDBC");
            };
        }

        private static Metal of(String deep, String mid, String light) {
            return new Metal(Color.web(deep), Color.web(mid), Color.web(light));
        }
    }

    /**
     * The drawing: a line that is strong at the ornaments and thin between them. It never fills the row, so it can't
     * be taken for the light card of the player whose turn it is.
     */
    private static final class Frame extends Pane {
        final String kind;
        private final Pane row;
        private final Metal metal;
        private final Canvas canvas = new Canvas();
        /** Never seen: the style sheet gives it the text's size and colour, and so the frame its scale and daylight. */
        private final Label ruler = new Label();
        private final javafx.beans.InvalidationListener redraw = o -> draw();

        Frame(Pane row, String kind) {
            this.row = row;
            this.kind = kind;
            metal = Metal.of(kind);
            setManaged(false);
            setMouseTransparent(true);
            ruler.setManaged(false);
            ruler.setOpacity(0);
            getChildren().addAll(canvas, ruler);
            canvas.setManaged(false);
            canvas.relocate(-OUT, -OUT);
            row.widthProperty().addListener(redraw);
            row.heightProperty().addListener(redraw);
            ruler.fontProperty().addListener(redraw);
            ruler.textFillProperty().addListener(redraw);
            draw();
        }

        void leave() {
            row.widthProperty().removeListener(redraw);
            row.heightProperty().removeListener(redraw);
        }

        private void draw() {
            double w = row.getWidth();
            double h = row.getHeight();
            canvas.setWidth(w <= 0 ? 0 : w + 2 * OUT);
            canvas.setHeight(h <= 0 ? 0 : h + 2 * OUT);
            GraphicsContext g = canvas.getGraphicsContext2D();
            g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
            if (w < 24 || h < 12) {
                return;
            }
            double k = ruler.getFont().getSize() / 15; // Styles: the text is 15 at 100 %
            boolean night = ruler.getTextFill() instanceof Color c && c.getBrightness() > 0.6;
            // ornaments stay in the empty edge of the row, which does not grow with the text
            double u = Math.min(1, k) * Math.max(0.62, Math.min(1, h / (60 * k)));
            double r = Math.min(24 * k - 1, h / 2 - 1);
            Pen pen = new Pen(g, metal, night, u, r);
            g.save();
            g.translate(OUT + 1, OUT + 1);
            w -= 2;
            h -= 2;
            Color line = night ? metal.mid.interpolate(metal.light, 0.35) : metal.deep.interpolate(metal.mid, 0.4);
            Color faint = line.deriveColor(0, 1, 1, 0.42);
            g.setStroke(new LinearGradient(0, 0, w, 0, false, CycleMethod.NO_CYCLE, new Stop(0, line),
                    new Stop(0.3, faint), new Stop(0.7, faint), new Stop(1, line)));
            g.setLineWidth(1.5 * u);
            g.strokeRoundRect(0, 0, w, h, 2 * r, 2 * r);
            boolean flames = kind.equals("ember"); // they rise, so they stand on both upper corners
            corner(pen, 0, 0, 1, 1, true);
            corner(pen, w, 0, -1, 1, flames);
            corner(pen, w, h, -1, -1, !flames);
            corner(pen, 0, h, 1, -1, false);
            g.restore();
        }

        private void corner(Pen pen, double x, double y, double sx, double sy, boolean large) {
            pen.g.save();
            pen.g.translate(x, y);
            pen.g.scale(sx, sy);
            if (!large) {
                pen.dot(0, 1.7);
                pen.dot(7, 1);
                pen.dot(-7, 1);
            } else {
                switch (kind) {
                    case "ice" -> ice(pen);
                    case "stars" -> stars(pen);
                    case "ember" -> embers(pen);
                    case "leaves" -> leaves(pen);
                    default -> gold(pen);
                }
            }
            pen.g.restore();
        }

        private static void gold(Pen p) {
            p.inner(3.4, 15);
            p.star(0, 5.4, 0.42);
            for (int side = -1; side <= 1; side += 2) {
                p.dot(side * 9, 1.9);
                p.leaf(side * 13, side > 0 ? 0 : 180, 8, 1.5);
            }
        }

        private static void ice(Pen p) {
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 3; i++) {
                    p.leaf(side * (10 + 5 * i), 90, 6.5 - 1.6 * i, 1.3);
                }
            }
            p.flake(0, 6.2);
        }

        private static void stars(Pen p) {
            p.star(0, 7, 0.26);
            p.star(13, 4.2, 0.28);
            p.star(-12, 3.4, 0.28);
            p.dot(20, 1.4);
            p.dot(-18, 1.2);
            p.dot(25, 0.9);
        }

        private static void embers(Pen p) {
            p.flame(-7, 6.5);
            p.flame(12, 4.6);
            p.flame(6, 6.4);
            p.flame(-0.5, 9);
            p.dot(19, 1.3);
            p.dot(24, 0.9);
            p.dot(-14, 1.2);
        }

        private static void leaves(Pen p) {
            for (int side = -1; side <= 1; side += 2) {
                double along = side > 0 ? 0 : 180;
                p.leaf(side * 2, along - side * 38, 8.5, 2.1);
                p.leaf(side * 7, along + side * 36, 7.5, 1.9);
                p.leaf(side * 13, along - side * 32, 6, 1.6);
                p.leaf(side * 18, along + side * 30, 5, 1.4);
            }
            p.dot(0, 1.8);
        }
    }

    /** Draws at places on the outline of the upper left corner: {@code s} from its middle, along the top or down. */
    private record Pen(GraphicsContext g, Metal metal, boolean night, double u, double r) {

        /** Moves to the place {@code s}, turned along the line; run {@code drawing} there. */
        private void at(double s, Runnable drawing) {
            double way = s * u;
            double arc = r * Math.PI / 4;
            double turn = Math.max(-arc, Math.min(arc, way)) / r - Math.PI / 4;
            double x = r + r * Math.sin(turn) + Math.max(0, way - arc);
            double y = r - r * Math.cos(turn) + Math.max(0, -way - arc);
            g.save();
            g.translate(x, y);
            g.rotate(Math.toDegrees(turn));
            drawing.run();
            g.restore();
        }

        private void paint() {
            g.setFill(new LinearGradient(0, 0, 0.6, 1, true, CycleMethod.NO_CYCLE, new Stop(0, metal.light),
                    new Stop(night ? 0.8 : 0.55, metal.mid)));
            g.setStroke(metal.deep.deriveColor(0, 1, night ? 0.75 : 1, 0.9));
            g.setLineWidth(0.7 * u);
            g.fill();
            g.stroke();
        }

        void dot(double s, double size) {
            at(s, () -> {
                double q = size * u;
                g.beginPath();
                g.arc(0, 0, q, q, 0, 360);
                g.closePath();
                paint();
            });
        }

        /** Four points; {@code waist} is how thick it is between them. */
        void star(double s, double size, double waist) {
            at(s, () -> {
                g.beginPath();
                for (int i = 0; i < 8; i++) {
                    double q = size * u * (i % 2 == 0 ? 1 : waist);
                    double a = i * Math.PI / 4;
                    g.lineTo(q * Math.cos(a), q * Math.sin(a));
                }
                g.closePath();
                paint();
            });
        }

        /** A leaf, a crystal or a tip: from the line, turned by {@code angle} (90 is into the row). */
        void leaf(double s, double angle, double length, double half) {
            at(s, () -> {
                double l = length * u;
                double b = 1.33 * half * u;
                g.rotate(angle);
                g.beginPath();
                g.moveTo(0, 0);
                g.bezierCurveTo(l * 0.3, -b, l * 0.65, -b, l, 0);
                g.bezierCurveTo(l * 0.65, b, l * 0.3, b, 0, 0);
                g.closePath();
                paint();
            });
        }

        void flame(double s, double height) {
            at(s, () -> {
                double way = Math.max(-r * Math.PI / 4, Math.min(r * Math.PI / 4, s * u));
                g.rotate(45 - Math.toDegrees(way / r)); // always upright
                double h = height * u;
                g.beginPath();
                g.moveTo(0, 1.5 * u);
                g.bezierCurveTo(-h * 0.55, h * 0.05, -h * 0.25, -h * 0.4, h * 0.12, -h);
                g.bezierCurveTo(h * 0.08, -h * 0.55, h * 0.55, -h * 0.25, 0, 1.5 * u);
                g.closePath();
                g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE, new Stop(0, metal.mid),
                        new Stop(1, metal.light)));
                g.setStroke(metal.deep);
                g.setLineWidth(0.7 * u);
                g.fill();
                g.stroke();
            });
        }

        void flake(double s, double size) {
            at(s, () -> {
                for (int pass = 0; pass < 2; pass++) {
                    g.setStroke(pass == 0 ? metal.deep : night ? metal.light : metal.light.interpolate(metal.mid, 0.25));
                    g.setLineWidth((pass == 0 ? 2.5 : 1.1) * u);
                    for (int i = 0; i < 6; i++) {
                        g.save();
                        g.rotate(i * 60);
                        double q = size * u;
                        g.strokeLine(0, 0, q, 0);
                        g.strokeLine(q * 0.55, 0, q * 0.82, q * 0.27);
                        g.strokeLine(q * 0.55, 0, q * 0.82, -q * 0.27);
                        g.restore();
                    }
                }
            });
        }

        /** A second fine line inside the first, {@code reach} to both sides. */
        void inner(double gap, double reach) {
            double q = Math.max(1, r - gap * u);
            double sweep = Math.min(90, Math.toDegrees(2 * reach * u / r));
            g.setStroke(metal.mid);
            g.setLineWidth(0.9 * u);
            g.strokeArc(r - q, r - q, 2 * q, 2 * q, 135 - sweep / 2, sweep, javafx.scene.shape.ArcType.OPEN);
        }
    }
}
