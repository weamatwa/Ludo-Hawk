package View;

import static Model.TestKit.check;
import static Model.TestKit.section;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

/** The four counters next to each player: what they say and that they fit. */
public final class PlayerCountersTest {

    private PlayerCountersTest() {
    }

    public static void run() {
        section("player counters on the game screen");
        showsTheCounts();
        updatesOnRefresh();
        int[][] windows = {{984, 661}, {1000, 700}, {1366, 768}, {1920, 1080}};
        for (int[] w : windows) {
            fitsWithoutClipping(w[0], w[1]);
        }
        longNameDoesNotCoverCounters();
    }

    private static void showsTheCounts() {
        List<Player> ps = players();
        Player mor = ps.get(0);
        place(mor, 1, 12);
        place(mor, 2, 53);
        place(mor, 3, 57).reachHome();
        GamePanel p = panel(ps, 1366, 768);
        check(p.getCountsText(mor).equals("Castle 1 | Track 1 | Home lane 1 | Finished 1"), "a mix of states is shown per place");
        check(p.getCountsText(ps.get(1)).equals("Castle 4 | Track 0 | Home lane 0 | Finished 0"), "a player who hasn't moved: castle 4");
        boolean labels = texts(p.getPlayerRow(mor)).containsAll(List.of("Castle", "Track", "Home lane", "Finished"));
        check(labels, "each number has its label");
    }

    private static void updatesOnRefresh() {
        List<Player> ps = players();
        Player safa = ps.get(1);
        GamePanel p = panel(ps, 1366, 768);
        place(safa, 1, 0);
        p.refreshPieces();
        check(p.getCountsText(safa).equals("Castle 3 | Track 1 | Home lane 0 | Finished 0"), "the row reads the pieces again on refresh");
        place(safa, 1, 55);
        p.refreshPieces();
        check(p.getCountsText(safa).equals("Castle 3 | Track 0 | Home lane 1 | Finished 0"), "and follows a piece into its lane");
    }

    /** 984x661 is what a 1000x700 window leaves inside its title bar and borders on Windows. */
    private static void fitsWithoutClipping(int w, int h) {
        List<Player> ps = players();
        place(ps.get(3), 1, 20);
        GamePanel p = panel(ps, w, h);
        String size = " (" + w + "x" + h + ")";
        boolean labelsWhole = true;
        boolean inside = true;
        Rectangle sideArea = new Rectangle(0, 0, p.getSidePanel().getWidth(), p.getSidePanel().getHeight());
        for (Player pl : ps) {
            JComponent row = p.getPlayerRow(pl);
            Rectangle inSide = SwingUtilities.convertRectangle(row.getParent(), row.getBounds(), p.getSidePanel());
            if (!sideArea.contains(inSide)) {
                inside = false;
            }
            for (JLabel l : labels(row)) {
                if (!l.getText().isEmpty() && l.getWidth() < l.getPreferredSize().width) {
                    labelsWhole = false;
                }
                if (l.getHeight() < l.getPreferredSize().height - 1) {
                    labelsWhole = false;
                }
            }
        }
        check(inside, "every player row fits in the panel with 4 players" + size);
        check(labelsWhole, "every number and label is shown whole, nothing cut" + size);
    }

    private static void longNameDoesNotCoverCounters() {
        List<Player> ps = new ArrayList<>(players());
        ps.set(0, new Player("A really long player nickname", PlayerColor.GREEN));
        GamePanel p = panel(ps, 1000, 700);
        JComponent row = p.getPlayerRow(ps.get(0));
        JLabel name = null;
        List<JLabel> numbers = new ArrayList<>();
        for (JLabel l : labels(row)) {
            if (l.getText().startsWith("A really")) {
                name = l;
            } else {
                numbers.add(l);
            }
        }
        boolean clear = name != null;
        if (name != null) {
            Rectangle n = SwingUtilities.convertRectangle(name.getParent(), name.getBounds(), row);
            for (JLabel l : numbers) {
                Rectangle r = SwingUtilities.convertRectangle(l.getParent(), l.getBounds(), row);
                if (n.intersects(r)) {
                    clear = false;
                }
            }
        }
        check(clear, "a long name never overlaps the counters");
    }

    private static GamePanel panel(List<Player> ps, int w, int h) {
        GamePanel p = new GamePanel();
        p.showGame(BoardFactory.create(Difficulty.EASY, new Random(4)), ps, Difficulty.EASY);
        p.setSize(w, h);
        layoutAll(p);
        return p;
    }

    private static List<Player> players() {
        return new ArrayList<>(List.of(new Player("Mor", PlayerColor.GREEN), new Player("Safa", PlayerColor.YELLOW),
                new Player("Noy", PlayerColor.BLUE), new Player("Muhammed", PlayerColor.RED)));
    }

    private static Piece place(Player p, int number, int steps) {
        Piece piece = p.getPiece(number);
        piece.enterBoard();
        piece.moveTo(steps);
        return piece;
    }

    private static List<String> texts(Container root) {
        List<String> out = new ArrayList<>();
        for (JLabel l : labels(root)) {
            out.add(l.getText());
        }
        return out;
    }

    private static List<JLabel> labels(Container root) {
        List<JLabel> out = new ArrayList<>();
        for (Component c : root.getComponents()) {
            if (c instanceof JLabel l) {
                out.add(l);
            }
            if (c instanceof Container k) {
                out.addAll(labels(k));
            }
        }
        return out;
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container k) {
                layoutAll(k);
            }
        }
    }
}
