package View;

import Model.PlayerColor;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.Border;

/** One player's inputs on the setup screen: name, color and the error line under them. */
public class PlayerRow extends JPanel {

    private static final Border FIELD_OK = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Theme.BORDER), BorderFactory.createEmptyBorder(6, 10, 6, 10));
    private static final Border FIELD_BAD = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Theme.ERROR, 2), BorderFactory.createEmptyBorder(5, 9, 5, 9));

    private final Badge badge;
    private final JTextField nameField = new JTextField();
    private final JComboBox<PlayerColor> colorBox = new JComboBox<>(PlayerColor.values());
    private final JLabel error = new JLabel(" ");

    public PlayerRow(int number, PlayerColor startColor) {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        badge = new Badge(number);
        nameField.setFont(Theme.body(15));
        nameField.setBorder(FIELD_OK);
        nameField.setToolTipText("1 to 30 characters");
        nameField.getAccessibleContext().setAccessibleName("Player " + number + " name");

        colorBox.setFont(Theme.body(14));
        colorBox.setRenderer(new SwatchRenderer());
        colorBox.setPreferredSize(new Dimension(130, 36));
        colorBox.setSelectedItem(startColor);
        colorBox.addActionListener(e -> badge.repaint());
        colorBox.getAccessibleContext().setAccessibleName("Player " + number + " color");

        JPanel line = new JPanel(new BorderLayout(10, 0));
        line.setOpaque(false);
        line.add(badge, BorderLayout.WEST);
        line.add(nameField, BorderLayout.CENTER);
        line.add(colorBox, BorderLayout.EAST);
        line.setAlignmentX(LEFT_ALIGNMENT);

        error.setFont(Theme.body(12));
        error.setForeground(Theme.ERROR);
        error.setBorder(BorderFactory.createEmptyBorder(3, 46, 0, 0));
        error.setAlignmentX(LEFT_ALIGNMENT);

        add(line);
        add(error);
        add(Box.createVerticalStrut(6));
    }

    public String getPlayerName() {
        return nameField.getText();
    }

    public PlayerColor getPlayerColor() {
        return (PlayerColor) colorBox.getSelectedItem();
    }

    public void setPlayerColor(PlayerColor color) {
        colorBox.setSelectedItem(color);
    }

    /** Shows the message under the row and marks the field it belongs to. */
    public void showError(String message, boolean onName) {
        error.setText(message);
        nameField.setBorder(onName ? FIELD_BAD : FIELD_OK);
        colorBox.setBorder(onName ? null : BorderFactory.createLineBorder(Theme.ERROR, 2));
    }

    public void clearError() {
        error.setText(" ");
        nameField.setBorder(FIELD_OK);
        colorBox.setBorder(null);
    }

    public void focusName() {
        nameField.requestFocusInWindow();
    }

    /** Round number badge filled with the player's current color. */
    private class Badge extends JComponent {
        private final int number;

        Badge(int number) {
            this.number = number;
            setPreferredSize(new Dimension(36, 36));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int y = (getHeight() - 32) / 2;
            g2.setColor(Theme.of(getPlayerColor()));
            g2.fillOval(2, y, 32, 32);
            g2.setColor(java.awt.Color.WHITE);
            g2.setFont(Theme.bold(15));
            String s = String.valueOf(number);
            int sw = g2.getFontMetrics().stringWidth(s);
            g2.drawString(s, 18 - sw / 2, y + 21);
            g2.dispose();
        }
    }

    private static class SwatchRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean selected, boolean focused) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value instanceof PlayerColor c) {
                label.setIcon(new Swatch(c));
                label.setIconTextGap(8);
            }
            label.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
            return label;
        }
    }

    private record Swatch(PlayerColor color) implements Icon {
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Theme.of(color));
            g2.fillRoundRect(x, y, 14, 14, 4, 4);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return 14;
        }

        @Override
        public int getIconHeight() {
            return 14;
        }
    }
}
