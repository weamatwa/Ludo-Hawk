package View;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;

/** A row of joined toggle buttons where exactly one option is selected. */
public class SegmentedControl<T> extends JPanel {

    private final List<T> values = new ArrayList<>();
    private final List<JButton> buttons = new ArrayList<>();
    private final List<Consumer<T>> listeners = new ArrayList<>();
    private int selected;

    public SegmentedControl(List<T> options) {
        super(new GridLayout(1, options.size(), 4, 0));
        setOpaque(false);
        for (T option : options) {
            JButton b = new Segment(option.toString());
            int index = values.size();
            b.addActionListener(e -> select(index, true));
            values.add(option);
            buttons.add(b);
            add(b);
        }
        select(0, false);
    }

    public T getSelected() {
        return values.get(selected);
    }

    public void setSelected(T value) {
        int index = values.indexOf(value);
        if (index >= 0) {
            select(index, false);
        }
    }

    /** Greys out one option. A disabled option can't be picked. */
    public void setOptionEnabled(T value, boolean enabled, String tooltip) {
        JButton b = buttons.get(values.indexOf(value));
        b.setEnabled(enabled);
        b.setToolTipText(tooltip);
    }

    public void onChange(Consumer<T> listener) {
        listeners.add(listener);
    }

    private void select(int index, boolean notify) {
        selected = index;
        buttons.forEach(JButton::repaint);
        if (notify) {
            listeners.forEach(l -> l.accept(values.get(index)));
        }
    }

    private class Segment extends JButton {

        Segment(String text) {
            super(text);
            setFont(Theme.bold(14));
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(90, 38));
        }

        private boolean isChosen() {
            return buttons.indexOf(this) == selected;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth() - 1;
            int h = getHeight() - 1;
            if (isChosen()) {
                g2.setColor(Theme.ACCENT);
                g2.fillRoundRect(0, 0, w, h, 10, 10);
                setForeground(Color.WHITE);
            } else {
                g2.setColor(isEnabled() ? Theme.SURFACE : Theme.BACKGROUND);
                g2.fillRoundRect(0, 0, w, h, 10, 10);
                g2.setColor(Theme.BORDER);
                g2.drawRoundRect(0, 0, w, h, 10, 10);
                setForeground(isEnabled() ? Theme.TEXT : Theme.MUTED);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
