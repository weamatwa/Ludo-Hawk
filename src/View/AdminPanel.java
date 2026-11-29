package View;

import java.awt.BorderLayout;
import java.awt.GridBagLayout;
import java.awt.event.ActionListener;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/**
 * The question management screen, shown only to the logged-in admin (FR-43). For now it holds the header and the
 * Log Out button; the question list and its actions are added here later (FR-44 to FR-47).
 */
public class AdminPanel extends JPanel {

    private final JLabel account = new JLabel("Logged in as the administrator. Log out when you're done.");
    private final RoundButton logOutButton = new RoundButton("Log Out", false);

    public AdminPanel() {
        super(new BorderLayout());
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(24, 32, 24, 32));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 16, 0));
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Manage Questions");
        title.setFont(Theme.title(30));
        title.setForeground(Theme.TEXT);
        account.setFont(Theme.body(12));
        account.setForeground(Theme.MUTED);
        left.add(title);
        left.add(Box.createVerticalStrut(4));
        left.add(account);
        JPanel right = new JPanel(new GridBagLayout());
        right.setOpaque(false);
        right.add(logOutButton);
        header.add(left, BorderLayout.CENTER);
        header.add(right, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel body = new JPanel(new GridBagLayout());
        body.setBackground(Theme.SURFACE);
        body.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        JLabel empty = new JLabel("The question list isn't available yet.", SwingConstants.CENTER);
        empty.setFont(Theme.body(15));
        empty.setForeground(Theme.MUTED);
        body.add(empty);
        add(body, BorderLayout.CENTER);
    }

    public void onLogOut(ActionListener listener) {
        logOutButton.addActionListener(listener);
    }
}
