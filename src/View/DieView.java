package View;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;

/** A die face with pips. 0 shows an empty face, before the first roll. */
public class DieView extends JComponent {

    /** Pip positions on a 3x3 grid for each value. */
    private static final int[][][] PIPS = {
        {},
        {{1, 1}},
        {{0, 0}, {2, 2}},
        {{0, 0}, {1, 1}, {2, 2}},
        {{0, 0}, {0, 2}, {2, 0}, {2, 2}},
        {{0, 0}, {0, 2}, {1, 1}, {2, 0}, {2, 2}},
        {{0, 0}, {0, 2}, {1, 0}, {1, 2}, {2, 0}, {2, 2}},
    };

    private int value;
    private Color pipColor = Theme.TEXT;

    public DieView() {
        setPreferredSize(new Dimension(76, 76));
        setMinimumSize(new Dimension(56, 56));
        setToolTipText("Not rolled yet");
    }

    public void setValue(int value) {
        this.value = Math.max(0, Math.min(6, value));
        setToolTipText(value == 0 ? "Not rolled yet" : "Die shows " + value);
        repaint();
    }

    public int getValue() {
        return value;
    }

    /** Pips take the current player's color. */
    public void setPipColor(Color color) {
        this.pipColor = color;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double size = Math.min(getWidth(), getHeight()) - 6;
        double x = (getWidth() - size) / 2;
        double y = (getHeight() - size) / 2;
        double arc = size * 0.24;

        g2.setColor(new Color(0, 0, 0, 30));
        g2.fill(new RoundRectangle2D.Double(x + 1, y + 3, size, size, arc, arc));
        g2.setColor(Color.WHITE);
        g2.fill(new RoundRectangle2D.Double(x, y, size, size, arc, arc));
        g2.setColor(Theme.BORDER);
        g2.setStroke(new BasicStroke(1.5f));
        g2.draw(new RoundRectangle2D.Double(x, y, size, size, arc, arc));

        if (value == 0) {
            g2.setColor(Theme.BORDER);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] {4f, 5f}, 0f));
            double in = size * 0.22;
            g2.draw(new RoundRectangle2D.Double(x + in, y + in, size - 2 * in, size - 2 * in, arc / 2, arc / 2));
        } else {
            double step = size / 4;
            double pip = size * 0.17;
            g2.setColor(pipColor);
            for (int[] p : PIPS[value]) {
                double cx = x + step * (p[1] + 1);
                double cy = y + step * (p[0] + 1);
                g2.fill(new Ellipse2D.Double(cx - pip / 2, cy - pip / 2, pip, pip));
            }
        }
        g2.dispose();
    }
}
