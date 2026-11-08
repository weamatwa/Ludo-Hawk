package View;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** Opening screen: new game, game history and question management. */
public class MainMenuPanel extends JPanel {

    private final JButton newGameButton = new JButton("משחק חדש");
    private final JButton historyButton = new JButton("היסטוריית משחקים");
    private final JButton questionsButton = new JButton("ניהול שאלות");

    public MainMenuPanel() {
        super(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(60, 60, 60, 60));

        JLabel title = new JLabel("לודו לימודי", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 40f));
        JLabel subtitle = new JLabel("קבוצת HAWK", SwingConstants.CENTER);
        subtitle.setFont(subtitle.getFont().deriveFont(18f));

        JPanel header = new JPanel(new GridLayout(2, 1, 0, 8));
        header.add(title);
        header.add(subtitle);
        add(header, BorderLayout.NORTH);

        JPanel buttons = new JPanel(new GridLayout(3, 1, 0, 16));
        for (JButton b : new JButton[] {newGameButton, historyButton, questionsButton}) {
            b.setFont(b.getFont().deriveFont(20f));
            b.setPreferredSize(new Dimension(280, 56));
            buttons.add(b);
        }
        JPanel center = new JPanel();
        center.setBorder(BorderFactory.createEmptyBorder(50, 0, 0, 0));
        center.add(buttons);
        add(center, BorderLayout.CENTER);
    }

    public void onNewGame(ActionListener listener) {
        newGameButton.addActionListener(listener);
    }

    public void onHistory(ActionListener listener) {
        historyButton.addActionListener(listener);
    }

    public void onManageQuestions(ActionListener listener) {
        questionsButton.addActionListener(listener);
    }
}
