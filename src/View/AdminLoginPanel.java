package View;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.border.Border;

/**
 * Admin login for question management (FR-43). It only collects the username and password and shows the message it is
 * given; checking them is the controller's and model's job.
 */
public class AdminLoginPanel extends JPanel implements AdminLoginView {

    private static final int CARD_WIDTH = 420;
    private static final Border FIELD = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Theme.BORDER), BorderFactory.createEmptyBorder(6, 10, 6, 10));

    private final JTextField usernameField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private final JLabel message = new JLabel(" ");
    private final RoundButton logInButton = new RoundButton("Log In", true);
    private final RoundButton backButton = new RoundButton("Back", false);

    public AdminLoginPanel() {
        super(new GridBagLayout());
        setBackground(Theme.BACKGROUND);

        JPanel card = new JPanel() {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(CARD_WIDTH, super.getPreferredSize().height);
            }
        };
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(Theme.SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(32, 40, 28, 40)));

        JLabel title = new JLabel("Manage Questions");
        title.setFont(Theme.title(30));
        title.setForeground(Theme.TEXT);
        card.add(left(title));
        card.add(Box.createVerticalStrut(4));
        JLabel subtitle = new JLabel("Log in as the administrator to continue.");
        subtitle.setFont(Theme.body(13));
        subtitle.setForeground(Theme.MUTED);
        card.add(left(subtitle));
        card.add(Box.createVerticalStrut(22));

        card.add(left(field("Username", usernameField)));
        card.add(Box.createVerticalStrut(14));
        card.add(left(field("Password", passwordField)));
        card.add(Box.createVerticalStrut(10));

        message.setFont(Theme.body(13));
        message.setForeground(Theme.ERROR);
        card.add(left(message));
        card.add(Box.createVerticalStrut(14));

        JPanel actions = new JPanel(new BorderLayout());
        actions.setOpaque(false);
        actions.add(backButton, BorderLayout.WEST);
        actions.add(logInButton, BorderLayout.EAST);
        card.add(left(actions));

        add(card);

        usernameField.addActionListener(e -> passwordField.requestFocusInWindow());
        passwordField.addActionListener(e -> logInButton.doClick());
    }

    private static JComponent field(String label, JTextField input) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        JLabel l = new JLabel(label.toUpperCase());
        l.setFont(Theme.bold(12));
        l.setForeground(Theme.MUTED);
        l.setLabelFor(input);
        input.setFont(Theme.body(15));
        input.setBorder(FIELD);
        input.getAccessibleContext().setAccessibleName(label);
        p.add(l, BorderLayout.NORTH);
        p.add(input, BorderLayout.CENTER);
        return p;
    }

    @Override
    public void onLogIn(Runnable listener) {
        logInButton.addActionListener(e -> listener.run());
    }

    @Override
    public void onBack(Runnable listener) {
        backButton.addActionListener(e -> listener.run());
    }

    @Override
    public String getUsername() {
        return usernameField.getText();
    }

    /** The password typed, and the field is emptied. The caller clears the array when done with it. */
    @Override
    public char[] takePassword() {
        char[] password = passwordField.getPassword();
        passwordField.setText("");
        return password;
    }

    @Override
    public void showMessage(String text) {
        message.setText(text == null || text.isEmpty() ? " " : text);
    }

    /** Keeps the form from being used again until the credentials have been checked (FR-43). */
    @Override
    public void setBusy(boolean busy) {
        usernameField.setEnabled(!busy);
        passwordField.setEnabled(!busy);
        logInButton.setEnabled(!busy);
        backButton.setEnabled(!busy);
        message.setForeground(busy ? Theme.MUTED : Theme.ERROR);
        showMessage(busy ? "Signing in…" : null);
    }

    public String getMessage() {
        return message.getText().isBlank() ? "" : message.getText();
    }

    /** Empties both fields and the message, ready for the next login. */
    @Override
    public void clear() {
        usernameField.setText("");
        passwordField.setText("");
        showMessage(null);
    }

    /** Puts the cursor in the username field. */
    @Override
    public void focusUsername() {
        usernameField.requestFocusInWindow();
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }
}
