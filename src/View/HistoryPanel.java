package View;

import Model.HistoryRecord;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;
import java.awt.event.ActionListener;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableRowSorter;

/** Game history screen: one row per finished game, newest first (FR-41, SRS 3.1.1). */
public class HistoryPanel extends JPanel {

    static final String TABLE = "table";
    static final String MESSAGE = "message";

    private static final String[] COLUMNS = {"Game", "Level", "Finished", "1st", "2nd", "3rd", "4th", "Time"};
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy  HH:mm:ss");
    private static final Color GOLD = new Color(0xE0A800);
    private static final Color WARNING_BG = new Color(0xFFF4D6);
    private static final Color WARNING_TEXT = new Color(0x7A5A00);

    private final Rows model = new Rows();
    private final JTable table = new JTable(model);
    private final TableRowSorter<Rows> sorter = new TableRowSorter<>(model);
    private final CardLayout bodyCards = new CardLayout();
    private final JPanel body = new JPanel(bodyCards);
    private final JLabel location = new JLabel(" ");
    private final JLabel count = new JLabel(" ");
    private final Component countGap = Box.createHorizontalStrut(12);
    private final JLabel notice = new JLabel();
    private final JLabel messageTitle = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel messageText = new JLabel(" ", SwingConstants.CENTER);
    private final RoundButton backButton = new RoundButton("Back", false);
    private String shownBody = MESSAGE;

    public HistoryPanel() {
        super(new BorderLayout());
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(24, 32, 24, 32));

        add(header(), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        notice.setOpaque(true);
        notice.setBackground(WARNING_BG);
        notice.setForeground(WARNING_TEXT);
        notice.setFont(Theme.body(13));
        notice.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        notice.setVisible(false);
        center.add(notice, BorderLayout.NORTH);

        body.setOpaque(false);
        body.add(tableCard(), TABLE);
        body.add(messageCard(), MESSAGE);
        center.add(body, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    private JComponent header() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 16, 0));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Game History");
        title.setFont(Theme.title(30));
        title.setForeground(Theme.TEXT);
        title.setAlignmentX(LEFT_ALIGNMENT);
        JPanel info = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        info.setOpaque(false);
        info.setAlignmentX(LEFT_ALIGNMENT);
        count.setFont(Theme.bold(13));
        count.setForeground(Theme.TEXT);
        count.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 2));
        location.setFont(Theme.body(12));
        location.setForeground(Theme.MUTED);
        location.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
        info.add(count);
        info.add(countGap);
        info.add(location);
        left.add(title);
        left.add(Box.createVerticalStrut(4));
        left.add(info);

        JPanel right = new JPanel(new GridBagLayout());
        right.setOpaque(false);
        right.add(backButton);

        header.add(left, BorderLayout.CENTER);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JComponent tableCard() {
        table.setRowSorter(sorter);
        table.setRowHeight(40);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(Theme.lighter(Theme.ACCENT, 0.85));
        table.setSelectionForeground(Theme.TEXT);
        table.setFont(Theme.body(14));
        table.setForeground(Theme.TEXT);
        table.setBackground(Theme.SURFACE);
        table.getAccessibleContext().setAccessibleName("Finished games");

        JTableHeader head = table.getTableHeader();
        head.setReorderingAllowed(false);
        head.setPreferredSize(new Dimension(10, 38));
        head.setDefaultRenderer(new HeaderCell());
        head.setToolTipText("Click a column to sort");

        Cell cell = new Cell();
        for (int i = 0; i < COLUMNS.length; i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(cell);
        }
        int[] widths = {70, 80, 170, 130, 130, 130, 130, 90};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        sorter.setComparator(0, Comparator.comparingInt((Integer v) -> v));
        sorter.setComparator(2, Comparator.naturalOrder());
        sorter.setComparator(7, Comparator.naturalOrder());
        sorter.setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.DESCENDING)));

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.SURFACE);
        scroll.getVerticalScrollBar().setUnitIncrement(20);

        JPanel card = roundCard(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JComponent messageCard() {
        JPanel card = roundCard(new GridBagLayout());
        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        messageTitle.setFont(Theme.title(20));
        messageTitle.setForeground(Theme.TEXT);
        messageTitle.setAlignmentX(CENTER_ALIGNMENT);
        messageText.setFont(Theme.body(14));
        messageText.setForeground(Theme.MUTED);
        messageText.setAlignmentX(CENTER_ALIGNMENT);
        stack.add(messageTitle);
        stack.add(Box.createVerticalStrut(8));
        stack.add(messageText);
        card.add(stack);
        return card;
    }

    /**
     * Fills the screen from what the history file gave. {@code fileName} is the short name shown under the
     * title, {@code filePath} the full path in its tooltip.
     */
    public void showHistory(List<HistoryRecord> records, int skippedRows, String error, String fileName, String filePath) {
        location.setText(fileName == null ? " " : fileName);
        location.setToolTipText(filePath);
        model.setRecords(error == null ? records : List.of());
        sorter.setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.DESCENDING)));

        if (error == null && skippedRows > 0) {
            notice.setText(skippedRows == 1
                    ? "1 row in the file couldn't be read and isn't shown."
                    : skippedRows + " rows in the file couldn't be read and aren't shown.");
            notice.setVisible(true);
        } else {
            notice.setVisible(false);
        }

        count.setVisible(error == null);
        countGap.setVisible(error == null);
        if (error != null) {
            count.setText(" ");
            showMessage("Couldn't open the history", error, true);
        } else if (records.isEmpty()) {
            count.setText("0 games");
            showMessage("No games yet", "Finished games show up here.", false);
        } else {
            count.setText(records.size() == 1 ? "1 game" : records.size() + " games");
            shownBody = TABLE;
            bodyCards.show(body, TABLE);
            table.scrollRectToVisible(table.getCellRect(0, 0, true));
        }
        revalidate();
        repaint();
    }

    private void showMessage(String title, String text, boolean error) {
        messageTitle.setText(title);
        messageTitle.setForeground(error ? Theme.ERROR : Theme.TEXT);
        messageText.setText("<html><div style='text-align:center;width:420px'>" + escape(text) + "</div></html>");
        shownBody = MESSAGE;
        bodyCards.show(body, MESSAGE);
    }

    public void onBack(ActionListener listener) {
        backButton.addActionListener(listener);
    }

    /** Rows as shown, top to bottom, after sorting. */
    public int getRowCount() {
        return table.getRowCount();
    }

    public String getCellText(int row, int column) {
        return text(table.getValueAt(row, column));
    }

    public String getCountText() {
        return count.getText();
    }

    public String getLocationText() {
        return location.getText();
    }

    public String getLocationTooltip() {
        return location.getToolTipText();
    }

    public String getNoticeText() {
        return notice.isVisible() ? notice.getText() : "";
    }

    public String getMessageTitle() {
        return MESSAGE.equals(shownBody) ? messageTitle.getText() : "";
    }

    public boolean isTableShown() {
        return TABLE.equals(shownBody);
    }

    /** Sorts by a column, as clicking its header would. */
    public void sortBy(int column, boolean ascending) {
        sorter.setSortKeys(List.of(new RowSorter.SortKey(column, ascending ? SortOrder.ASCENDING : SortOrder.DESCENDING)));
    }

    public JTable getTable() {
        return table;
    }

    private static String text(Object value) {
        if (value instanceof java.time.LocalDateTime t) {
            return t.format(WHEN);
        }
        if (value instanceof java.time.Duration d) {
            return HistoryRecord.formatDuration(d);
        }
        return value == null ? "" : value.toString();
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static JPanel roundCard(java.awt.LayoutManager layout) {
        JPanel card = new JPanel(layout) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.SURFACE);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                g2.setColor(Theme.BORDER);
                g2.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                g2.dispose();
            }
        };
        card.setOpaque(false);
        return card;
    }

    /** The records behind the table. Values keep their type so sorting by date and time works. */
    private static class Rows extends AbstractTableModel {
        private List<HistoryRecord> records = new ArrayList<>();

        void setRecords(List<HistoryRecord> records) {
            this.records = new ArrayList<>(records);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return records.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return switch (column) {
                case 0 -> Integer.class;
                case 2 -> java.time.LocalDateTime.class;
                case 7 -> java.time.Duration.class;
                default -> String.class;
            };
        }

        @Override
        public Object getValueAt(int row, int column) {
            HistoryRecord r = records.get(row);
            return switch (column) {
                case 0 -> r.gameId();
                case 1 -> r.difficulty().toString();
                case 2 -> r.timestamp();
                case 7 -> r.duration();
                default -> r.names().get(column - 3);
            };
        }
    }

    private static class HeaderCell extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focused,
                                                       int row, int column) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, false, false, row, column);
            l.setText(String.valueOf(value).toUpperCase());
            l.setFont(Theme.bold(11));
            l.setForeground(Theme.MUTED);
            l.setBackground(Theme.SURFACE);
            l.setOpaque(true);
            l.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                    BorderFactory.createEmptyBorder(0, 14, 0, 8)));
            return l;
        }
    }

    /** Padding, soft stripes, the winner in bold with a small gold dot. Names are shown as typed, never as HTML. */
    private static class Cell extends DefaultTableCellRenderer {
        Cell() {
            Theme.plainText(this);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focused,
                                                       int row, int column) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(table, text(value), selected, false, row, column);
            l.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 8));
            l.setFont(column == 3 ? Theme.bold(14) : Theme.body(14));
            l.setForeground(column == 0 || column == 7 ? Theme.MUTED : Theme.TEXT);
            l.setIcon(column == 3 && value != null && !value.toString().isEmpty() ? new Dot() : null);
            l.setIconTextGap(8);
            if (!selected) {
                l.setBackground(row % 2 == 0 ? Theme.SURFACE : Theme.BACKGROUND);
            }
            return l;
        }
    }

    private static class Dot implements Icon {
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(GOLD);
            g2.fill(new Ellipse2D.Double(x, y + 1, 8, 8));
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return 8;
        }

        @Override
        public int getIconHeight() {
            return 10;
        }
    }
}
