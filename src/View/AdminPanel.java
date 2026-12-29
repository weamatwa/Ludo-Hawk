package View;

import Model.Difficulty;
import Model.Question;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionListener;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.text.View;

/**
 * The question management screen, shown only to the logged-in admin (FR-43 to FR-47). On the left, every question in
 * the bank with its level and correct answer; on the right, a form with the question, its level, its four answers and
 * which one is correct. Selecting a question opens it in the form; New clears the form for a new question.
 * <p>
 * The screen only shows what the controller gives it and reports what was typed: whether a question may be saved,
 * and saving it, are decided by the controller and the model.
 */
public class AdminPanel extends JPanel implements AdminView {

    private static final String[] COLUMNS = {"#", "Level", "Question", "Correct answer"};
    private static final Color WARNING_BG = new Color(0xFFF4D6);
    private static final Color WARNING_TEXT = new Color(0x7A5A00);
    private static final Color OK = new Color(0x2E7D4F);

    private final JLabel account = new JLabel("Logged in as the administrator. Log out when you're done.");
    private final JLabel count = new JLabel(" ");
    private final RoundButton logOutButton = new RoundButton("Log Out", false);
    /** Reads the questions again; with the online database it is also how to try again after a failed connection. */
    private final RoundButton reloadButton = new RoundButton("Reload", false);
    private final JLabel notice = new WrapLabel("");

    private final Rows model = new Rows();
    private final JTable table = new JTable(model);

    private final JLabel formTitle = new JLabel("New question");
    private final JTextArea questionText = new JTextArea(3, 20);
    private final SegmentedControl<Difficulty> level = new SegmentedControl<>(List.of(Difficulty.values()));
    private final List<JTextField> answers = new ArrayList<>();
    private final List<JRadioButton> correct = new ArrayList<>();
    private final ButtonGroup correctGroup = new ButtonGroup();
    private final JLabel message = new WrapLabel(" ");
    private final RoundButton newButton = new RoundButton("New", false);
    private final RoundButton deleteButton = new RoundButton("Delete", false);
    private final RoundButton saveButton = new RoundButton("Add Question", true);
    private String messageText = "";
    /** Whether the form shows a question to edit, so Delete can come back after a busy spell. */
    private boolean formEditing;
    private boolean busy;

    public AdminPanel() {
        super(new BorderLayout());
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(24, 32, 24, 32));
        add(header(), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(16, 12));
        center.setOpaque(false);
        notice.setOpaque(true);
        notice.setBackground(WARNING_BG);
        notice.setForeground(WARNING_TEXT);
        notice.setFont(Theme.body(13));
        notice.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        notice.setVisible(false);
        center.add(notice, BorderLayout.NORTH);
        center.add(tableCard(), BorderLayout.CENTER);
        center.add(formCard(), BorderLayout.EAST);
        add(center, BorderLayout.CENTER);
        showForm(null);
    }

    private JComponent header() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 16, 0));
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Manage Questions");
        title.setFont(Theme.title(30));
        title.setForeground(Theme.TEXT);
        JPanel info = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        info.setOpaque(false);
        info.setAlignmentX(LEFT_ALIGNMENT);
        count.setFont(Theme.bold(13));
        count.setForeground(Theme.TEXT);
        account.setFont(Theme.body(12));
        account.setForeground(Theme.MUTED);
        info.add(count);
        info.add(Box.createHorizontalStrut(12));
        info.add(account);
        title.setAlignmentX(LEFT_ALIGNMENT);
        left.add(title);
        left.add(Box.createVerticalStrut(4));
        left.add(info);
        JPanel right = new JPanel(new GridBagLayout());
        right.setOpaque(false);
        right.add(reloadButton);
        right.add(Box.createHorizontalStrut(8));
        right.add(logOutButton);
        header.add(left, BorderLayout.CENTER);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JComponent tableCard() {
        table.setRowHeight(36);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(Theme.lighter(Theme.ACCENT, 0.85));
        table.setSelectionForeground(Theme.TEXT);
        table.setFont(Theme.body(14));
        table.setBackground(Theme.SURFACE);
        table.getAccessibleContext().setAccessibleName("Questions");
        JTableHeader head = table.getTableHeader();
        head.setReorderingAllowed(false);
        head.setPreferredSize(new Dimension(10, 36));
        head.setDefaultRenderer(new HeaderCell());
        Cell cell = new Cell();
        int[] widths = {44, 74, 330, 200};
        // ids up to 300 (NFR-03) and "Medium" stay readable at the smallest window size
        int[] minWidths = {48, 86, 80, 80};
        for (int i = 0; i < COLUMNS.length; i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(cell);
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            table.getColumnModel().getColumn(i).setMinWidth(minWidths[i]);
        }
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.SURFACE);
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        JPanel card = roundCard(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JComponent formCard() {
        FormPanel form = new FormPanel();
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.anchor = GridBagConstraints.WEST;

        formTitle.setFont(Theme.title(18));
        formTitle.setForeground(Theme.TEXT);
        c.gridy = 0;
        c.insets = new Insets(0, 0, 12, 0);
        form.add(formTitle, c);

        c.gridy++;
        c.insets = new Insets(0, 0, 4, 0);
        form.add(fieldLabel("Question"), c);
        questionText.setLineWrap(true);
        questionText.setWrapStyleWord(true);
        questionText.setFont(Theme.body(14));
        questionText.setForeground(Theme.TEXT);
        questionText.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        questionText.getAccessibleContext().setAccessibleName("Question text");
        JScrollPane textScroll = new JScrollPane(questionText);
        textScroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        textScroll.setPreferredSize(new Dimension(340, 78));
        // GridBagLayout falls back to minimum sizes when space is short; keep three lines of text visible
        textScroll.setMinimumSize(new Dimension(120, 78));
        c.gridy++;
        c.insets = new Insets(0, 0, 12, 0);
        form.add(textScroll, c);

        c.gridy++;
        c.insets = new Insets(0, 0, 4, 0);
        form.add(fieldLabel("Level"), c);
        c.gridy++;
        c.insets = new Insets(0, 0, 12, 0);
        form.add(level, c);

        c.gridy++;
        c.insets = new Insets(0, 0, 4, 0);
        form.add(fieldLabel("Answers (choose the correct one)"), c);
        for (int i = 0; i < Question.ANSWERS; i++) {
            JRadioButton r = new JRadioButton();
            r.setOpaque(false);
            r.setToolTipText("Answer " + (i + 1) + " is the correct one");
            r.getAccessibleContext().setAccessibleName("Answer " + (i + 1) + " is correct");
            correctGroup.add(r);
            correct.add(r);
            JTextField f = new JTextField();
            f.setFont(Theme.body(14));
            f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BORDER),
                    BorderFactory.createEmptyBorder(6, 8, 6, 8)));
            f.getAccessibleContext().setAccessibleName("Answer " + (i + 1));
            answers.add(f);
            c.gridy++;
            c.gridwidth = 1;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            c.insets = new Insets(0, 0, 6, 6);
            form.add(r, c);
            c.gridx = 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.insets = new Insets(0, 0, 6, 0);
            form.add(f, c);
            c.gridx = 0;
            c.gridwidth = 2;
        }

        c.gridy++;
        c.weighty = 1;
        form.add(Box.createVerticalGlue(), c);

        // the message and the buttons stay under the fields, always in view; only the fields scroll
        message.setFont(Theme.body(13));
        message.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        for (RoundButton b : List.of(newButton, deleteButton, saveButton)) {
            b.setFont(Theme.bold(14));
            b.setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
            buttons.add(b);
        }
        JPanel actions = new JPanel(new BorderLayout());
        actions.setOpaque(false);
        actions.add(message, BorderLayout.CENTER);
        actions.add(buttons, BorderLayout.SOUTH);

        JPanel card = roundCard(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        card.setPreferredSize(new Dimension(400, 10));
        card.add(actions, BorderLayout.SOUTH);
        // on a short window the fields scroll instead of being cut off
        JScrollPane scroll = new JScrollPane(form, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private static JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.bold(12));
        l.setForeground(Theme.MUTED);
        return l;
    }

    // ---- what the controller shows ----

    /** Shows these questions in the list, in this order, with a summary line like "36 questions". */
    @Override
    public void showQuestions(List<Question> questions, String summary) {
        model.setQuestions(questions);
        count.setText(summary == null || summary.isEmpty() ? " " : summary);
    }

    /** A warning above the list about the question file, or null for none. */
    @Override
    public void showNotice(String text) {
        notice.setText(text == null ? "" : "<html>" + escape(text).replace("\n", "<br>") + "</html>");
        notice.setVisible(text != null);
    }

    /** Empties the list and the form, so nothing of the bank stays on screen after logging out (FR-43). */
    @Override
    public void clearQuestions() {
        model.setQuestions(List.of());
        count.setText(" ");
        showNotice(null);
        showForm(null);
        showMessage(null, false);
    }

    /** Fills the form with this question to edit it, or empties it for a new question when null. */
    @Override
    public void showForm(Question question) {
        boolean editing = question != null;
        formTitle.setText(editing ? "Question " + question.id() : "New question");
        questionText.setText(editing ? question.text() : "");
        level.setSelected(editing && question.level() != null ? question.level() : Difficulty.EASY);
        correctGroup.clearSelection();
        for (int i = 0; i < Question.ANSWERS; i++) {
            answers.get(i).setText(editing && i < question.answers().size() ? question.answers().get(i) : "");
            if (editing && i == question.correctAnswer()) {
                correct.get(i).setSelected(true);
            }
        }
        saveButton.setText(editing ? "Save Changes" : "Add Question");
        formEditing = editing;
        deleteButton.setEnabled(editing && !busy);
        if (!editing) {
            table.clearSelection();
        }
        questionText.setCaretPosition(0);
    }

    /** Selects a row of the list (0 is the top), or clears the selection for -1. */
    @Override
    public void selectRow(int row) {
        if (row < 0 || row >= table.getRowCount()) {
            table.clearSelection();
            return;
        }
        table.setRowSelectionInterval(row, row);
        table.scrollRectToVisible(table.getCellRect(row, 0, true));
    }

    /** A message under the form: an error in red, or what was just done in green. Null clears it. */
    @Override
    public void showMessage(String text, boolean error) {
        message.setForeground(error ? Theme.ERROR : OK);
        message.setText(text == null ? " " : "<html>" + escape(text).replace("\n", "<br>") + "</html>");
        messageText = text == null ? "" : text;
    }

    /** Asks the admin to confirm, with Yes and No. True only for Yes. */
    @Override
    public boolean confirm(String title, String text) {
        return JOptionPane.showConfirmDialog(SwingUtilities.getWindowAncestor(this), text, title,
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    // ---- what the admin typed ----

    @Override
    public String getQuestionText() {
        return questionText.getText();
    }

    @Override
    public Difficulty getLevel() {
        return level.getSelected();
    }

    @Override
    public List<String> getAnswers() {
        return answers.stream().map(JTextField::getText).toList();
    }

    /** The answer marked correct, 0 to 3, or -1 when none is marked. */
    @Override
    public int getCorrectAnswer() {
        for (int i = 0; i < correct.size(); i++) {
            if (correct.get(i).isSelected()) {
                return i;
            }
        }
        return -1;
    }

    /** The selected row of the list (0 is the top), or -1. */
    @Override
    public int getSelectedRow() {
        return table.getSelectedRow();
    }

    // ---- for the controller and the tests ----

    /**
     * While the online database is asked, the list and the buttons that change it wait; Log Out still works. False
     * puts them back as they were.
     */
    @Override
    public void setBusy(boolean busy) {
        this.busy = busy;
        newButton.setEnabled(!busy);
        saveButton.setEnabled(!busy);
        reloadButton.setEnabled(!busy);
        deleteButton.setEnabled(!busy && formEditing);
        table.setEnabled(!busy);
        if (busy) {
            showMessage("Working with the online question database...", false);
        }
    }

    public boolean isBusy() {
        return busy;
    }

    public boolean isSaveEnabled() {
        return saveButton.isEnabled();
    }

    @Override
    public void onReload(Runnable listener) {
        reloadButton.addActionListener(e -> listener.run());
    }

    @Override
    public void onLogOut(Runnable listener) {
        logOutButton.addActionListener(e -> listener.run());
    }

    @Override
    public void onNew(Runnable listener) {
        newButton.addActionListener(e -> listener.run());
    }

    @Override
    public void onSave(Runnable listener) {
        saveButton.addActionListener(e -> listener.run());
    }

    @Override
    public void onDelete(Runnable listener) {
        deleteButton.addActionListener(e -> listener.run());
    }

    /** Called when the admin selects another row of the list. */
    @Override
    public void onSelect(Runnable listener) {
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0) {
                listener.run();
            }
        });
    }

    public int getRowCount() {
        return table.getRowCount();
    }

    public String getCellText(int row, int column) {
        Object v = table.getValueAt(row, column);
        return v == null ? "" : v.toString();
    }

    public String getMessage() {
        return messageText;
    }

    public String getNotice() {
        return notice.isVisible() ? notice.getText() : "";
    }

    public String getSummary() {
        return count.getText();
    }

    public String getFormTitle() {
        return formTitle.getText();
    }

    public String getSaveLabel() {
        return saveButton.getText();
    }

    public boolean isDeleteEnabled() {
        return deleteButton.isEnabled();
    }

    // ---- painting ----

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

    /** The form; it is as wide as the card, and scrolls when the window is too short for it. */
    private static final class FormPanel extends JPanel implements Scrollable {
        FormPanel() {
            super(new GridBagLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 20;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return Math.max(20, visible.height - 20);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getParent().getHeight() > getPreferredSize().height;
        }
    }

    /**
     * A label whose text wraps at the width its container gives it, and that asks for the height the wrapped text needs,
     * so a long message or warning is never cut off.
     */
    private static final class WrapLabel extends JLabel {
        WrapLabel(String text) {
            super(text);
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension size = super.getPreferredSize();
            View html = (View) getClientProperty(BasicHTML.propertyKey);
            if (html == null || getParent() == null) {
                return size;
            }
            Insets parent = getParent().getInsets();
            int width = getParent().getWidth() - parent.left - parent.right;
            if (width <= 0) {
                return size;
            }
            Insets own = getInsets();
            html.setSize(Math.max(1, width - own.left - own.right), 0);
            int height = (int) Math.ceil(html.getPreferredSpan(View.Y_AXIS)) + own.top + own.bottom;
            return new Dimension(Math.min(size.width, width), height);
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(0, getPreferredSize().height);
        }
    }

    /** The questions behind the list. */
    private static class Rows extends AbstractTableModel {
        private List<Question> questions = new ArrayList<>();

        void setQuestions(List<Question> questions) {
            this.questions = new ArrayList<>(questions);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return questions.size();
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
        public Object getValueAt(int row, int column) {
            Question q = questions.get(row);
            return switch (column) {
                case 0 -> q.id();
                case 1 -> q.level() == null ? "" : q.level().toString();
                case 2 -> q.text().replaceAll("\\s+", " ");
                default -> q.correctAnswer() >= 0 && q.correctAnswer() < q.answers().size()
                        ? (q.correctAnswer() + 1) + ". " + q.correctAnswerText() : "";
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
                    BorderFactory.createEmptyBorder(0, 12, 0, 8)));
            return l;
        }
    }

    /** Padding and soft stripes; question texts are shown as plain text, never as HTML; the full text in a tooltip. */
    private static class Cell extends DefaultTableCellRenderer {
        Cell() {
            putClientProperty("html.disable", Boolean.TRUE);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focused,
                                                       int row, int column) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, selected, false, row, column);
            l.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 8));
            l.setFont(Theme.body(14));
            l.setForeground(column == 0 ? Theme.MUTED : Theme.TEXT);
            String text = value == null ? "" : value.toString();
            // a tooltip starting with <html> would be shown as HTML, so such a text gets no tooltip
            l.setToolTipText(column >= 2 && !text.isEmpty() && !text.regionMatches(true, 0, "<html", 0, 5) ? text : null);
            if (!selected) {
                l.setBackground(row % 2 == 0 ? Theme.SURFACE : Theme.BACKGROUND);
            }
            return l;
        }
    }
}
