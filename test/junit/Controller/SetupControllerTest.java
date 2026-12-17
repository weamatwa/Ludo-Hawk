package Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.Game;
import Model.Player;
import Model.PlayerColor;
import View.PlayerRow;
import View.SetupPanel;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T3.11 (Samir): the setup screen's controller (FR-01, FR-02). It reads the form, shows each problem next to its
 * field and starts no game until the form is valid. The real {@link SetupPanel} is driven on the event thread, the
 * way a user fills it in; no window is opened. GameSetupTest checks the rules themselves; this checks that the
 * controller shows them where FR-02 says, and starts the game once when they pass.
 */
@DisplayName("Setup screen controller (FR-01, FR-02)")
class SetupControllerTest {

    private SetupPanel panel;
    private final List<Game> started = new ArrayList<>();
    private int backs;

    @BeforeEach
    void setUp() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            panel = new SetupPanel();
            new SetupController(panel, started::add, () -> backs++);
        });
    }

    private static <T extends Component> List<T> all(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component c : root.getComponents()) {
            if (type.isInstance(c)) {
                found.add(type.cast(c));
            }
            if (c instanceof Container inner) {
                found.addAll(all(inner, type));
            }
        }
        return found;
    }

    private PlayerRow row(int index) {
        return all(panel, PlayerRow.class).get(index);
    }

    private void type(int index, String name) throws Exception {
        SwingUtilities.invokeAndWait(() -> all(row(index), JTextField.class).get(0).setText(name));
    }

    @SuppressWarnings("unchecked")
    private void color(int index, PlayerColor color) throws Exception {
        SwingUtilities.invokeAndWait(() -> all(row(index), JComboBox.class).get(0).setSelectedItem(color));
    }

    /** The message under a player's row: the row's last label, added under its name line. */
    private String errorOf(int index) {
        List<JLabel> labels = all(row(index), JLabel.class);
        return labels.get(labels.size() - 1).getText();
    }

    private void click(String text) throws Exception {
        SwingUtilities.invokeAndWait(() -> all(panel, AbstractButton.class).stream()
                .filter(b -> text.equals(b.getText())).findFirst().orElseThrow().doClick());
    }

    @Test
    @DisplayName("JU-S34: two valid players start one game, in the order they were entered")
    void validFormStartsOneGame() throws Exception {
        type(0, "Mor");
        type(1, "Noy");
        click("Start Game");
        assertEquals(1, started.size());
        assertEquals(List.of("Mor", "Noy"), started.get(0).getPlayers().stream().map(Player::getName).toList());
        assertNotNull(started.get(0).getCurrentPlayer(), "the game was started, so a player is on turn");
    }

    @Test
    @DisplayName("JU-S35: an empty name is shown under that player's row, and no game starts")
    void emptyNameShownAtTheRow() throws Exception {
        type(0, "Mor");
        click("Start Game");
        assertEquals("Enter a name or nickname.", errorOf(1));
        assertEquals(" ", errorOf(0), "the valid row shows nothing");
        assertTrue(started.isEmpty());
    }

    @Test
    @DisplayName("JU-S36: a color two players chose is shown at the second of them, and no game starts")
    void repeatedColorShownAtTheSecondRow() throws Exception {
        type(0, "Mor");
        type(1, "Noy");
        color(1, PlayerColor.GREEN);
        color(0, PlayerColor.GREEN);
        click("Start Game");
        assertEquals("This color is taken, pick another one.", errorOf(1));
        assertTrue(started.isEmpty());
    }

    @Test
    @DisplayName("JU-S37: after fixing the problem, Start clears the old message and starts the game")
    void fixingClearsTheMessage() throws Exception {
        type(0, "Mor");
        click("Start Game");
        type(1, "Noy");
        click("Start Game");
        assertEquals(" ", errorOf(1));
        assertEquals(1, started.size());
    }

    @Test
    @DisplayName("JU-S38: Back clears the messages and goes back, without starting a game")
    void backClearsAndLeaves() throws Exception {
        click("Start Game");
        click("Back");
        assertEquals(" ", errorOf(0));
        assertEquals(" ", errorOf(1));
        assertEquals(1, backs);
        assertTrue(started.isEmpty());
    }
}
