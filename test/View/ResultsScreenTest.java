package View;

import static Model.TestKit.check;
import static Model.TestKit.section;

import Model.Difficulty;
import Model.GameResult;
import Model.Player;
import Model.PlayerColor;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;

/** The results screen: what it says and that it fits. */
public final class ResultsScreenTest {

    private ResultsScreenTest() {
    }

    public static void run() {
        section("results screen");
        showsPlacesInOrder();
        showsLevelTimeAndPlayers();
        twoPlayerResult();
        ordinals();
        buttonsAreWired();
        int[][] sizes = {{1000, 700}, {1366, 768}, {1920, 1080}, {900, 650}};
        for (int[] s : sizes) {
            fits(s[0], s[1]);
        }
    }

    private static void showsPlacesInOrder() {
        ResultsPanel p = new ResultsPanel();
        p.showResult(sample4(), "00:25:34");
        check(p.getTitleText().equals("Safa wins"), "the title names the winner");
        check(p.getRowTexts().equals(List.of("1st Safa 4/4", "2nd Muhammed 4/4", "3rd Mor 4/4", "4th Noy 2/4")),
                "one row per player, best first, with pieces home");
    }

    private static void showsLevelTimeAndPlayers() {
        ResultsPanel p = new ResultsPanel();
        p.showResult(sample4(), "00:25:34");
        check(p.getChipTexts().equals(List.of("Easy", "00:25:34", "4 players")), "level, game time and number of players");
    }

    private static void twoPlayerResult() {
        ResultsPanel p = new ResultsPanel();
        Player a = player("Noy", PlayerColor.RED, 4, 1);
        Player b = player("Mor", PlayerColor.BLUE, 1, 2);
        p.showResult(result(a, b), "00:04:10");
        check(p.getRowTexts().equals(List.of("1st Noy 4/4", "2nd Mor 1/4")), "a 2 player game shows two rows");
        p.showResult(sample4(), "00:25:34");
        check(p.getRowTexts().size() == 4 && p.getTitleText().equals("Safa wins"), "showing a new result replaces the old one");
    }

    private static void ordinals() {
        check(ResultsPanel.ordinal(1).equals("1st") && ResultsPanel.ordinal(2).equals("2nd")
                && ResultsPanel.ordinal(3).equals("3rd") && ResultsPanel.ordinal(4).equals("4th"), "places read 1st, 2nd, 3rd, 4th");
    }

    private static void buttonsAreWired() {
        ResultsPanel p = new ResultsPanel();
        List<String> clicked = new ArrayList<>();
        p.onMainMenu(e -> clicked.add("menu"));
        p.onNewGame(e -> clicked.add("new"));
        for (RoundButton b : find(p, RoundButton.class)) {
            b.doClick();
        }
        check(clicked.contains("menu") && clicked.contains("new"), "Main Menu and New Game both respond");
    }

    private static void fits(int w, int h) {
        ResultsPanel p = new ResultsPanel();
        p.showResult(sample4(), "00:25:34");
        p.setSize(w, h);
        layoutAll(p);
        Rectangle window = new Rectangle(0, 0, w, h);
        boolean inside = true;
        for (Component c : all(p)) {
            if (!c.isVisible() || c.getWidth() == 0) {
                continue;
            }
            Point at = SwingUtilities.convertPoint(c.getParent(), c.getLocation(), p);
            if (!window.contains(new Rectangle(at.x, at.y, c.getWidth(), c.getHeight()))) {
                inside = false;
            }
        }
        check(inside, "everything fits in the window (" + w + "x" + h + ")");
    }

    private static GameResult sample4() {
        Player safa = player("Safa", PlayerColor.YELLOW, 4, 1);
        Player mu = player("Muhammed", PlayerColor.RED, 4, 2);
        Player mor = player("Mor", PlayerColor.GREEN, 4, 3);
        Player noy = player("Noy", PlayerColor.BLUE, 2, 4);
        return result(safa, mu, mor, noy);
    }

    private static GameResult result(Player... standings) {
        return new GameResult(Difficulty.EASY, Instant.parse("2026-11-12T10:25:34Z"), Duration.ofSeconds(1534), List.of(standings));
    }

    private static Player player(String name, PlayerColor color, int home, int place) {
        Player p = new Player(name, color);
        for (int i = 1; i <= home; i++) {
            p.getPiece(i).enterBoard();
            p.getPiece(i).moveTo(56);
            p.getPiece(i).reachHome();
        }
        p.setPlace(place);
        return p;
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container k) {
                layoutAll(k);
            }
        }
    }

    private static List<Component> all(Container root) {
        List<Component> found = new ArrayList<>();
        for (Component c : root.getComponents()) {
            found.add(c);
            if (c instanceof Container k) {
                found.addAll(all(k));
            }
        }
        return found;
    }

    private static <T> List<T> find(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component c : all(root)) {
            if (type.isInstance(c)) {
                found.add(type.cast(c));
            }
        }
        return found;
    }
}
