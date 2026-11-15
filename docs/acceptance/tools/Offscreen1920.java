import Model.*;
import View.GamePanel;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.swing.*;

/** 1920x1080 doesn't fit this screen: render the game screen offscreen and check its geometry. */
public class Offscreen1920 {
    public static void main(String[] a) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                for (int[] s : new int[][] {{1920, 1080}, {1904, 1041}}) {
                    List<Player> ps = List.of(new Player("Mor", PlayerColor.GREEN), new Player("Safa", PlayerColor.YELLOW),
                            new Player("Noy", PlayerColor.BLUE), new Player("Muhammed the Great", PlayerColor.RED));
                    put(ps.get(0), 1, 12); put(ps.get(0), 2, 53); put(ps.get(0), 3, 57).reachHome();
                    put(ps.get(1), 1, 54); put(ps.get(1), 2, 55);
                    for (int i = 1; i <= 3; i++) put(ps.get(2), i, 57).reachHome();
                    put(ps.get(2), 4, 56);
                    GamePanel p = new GamePanel();
                    p.showGame(BoardFactory.create(Difficulty.EASY, new Random(2)), ps, Difficulty.EASY);
                    p.setSize(s[0], s[1]);
                    layout(p);
                    Rectangle area = new Rectangle(0, 0, s[0], s[1]);
                    Rectangle side = p.getSidePanel().getBounds();
                    Rectangle board = p.getBoardView().getBounds();
                    String verdict = area.contains(side) && !side.intersects(board) ? "ok" : "FAIL";
                    for (Player pl : ps) {
                        JComponent row = p.getPlayerRow(pl);
                        Rectangle rr = SwingUtilities.convertRectangle(row.getParent(), row.getBounds(), p);
                        if (!area.contains(rr)) verdict = "FAIL row " + pl.getName();
                        for (JLabel l : labels(row)) if (!l.getText().isEmpty() && l.getWidth() < l.getPreferredSize().width) verdict = "FAIL clipped " + l.getText();
                        System.out.println("  " + pl.getName() + ": " + p.getCountsText(pl));
                    }
                    JButton leave = buttons(p).stream().filter(b -> "Leave Game".equals(b.getText())).findFirst().orElseThrow();
                    Rectangle lb = SwingUtilities.convertRectangle(leave.getParent(), leave.getBounds(), p);
                    if (!area.contains(lb)) verdict = "FAIL Leave Game " + lb;
                    System.out.println(s[0] + "x" + s[1] + " offscreen: " + verdict + " side=" + side + " board=" + board + " leave=" + lb);
                    BufferedImage img = new BufferedImage(s[0], s[1], BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = img.createGraphics();
                    p.printAll(g);
                    g.dispose();
                    ImageIO.write(img, "png", new File(a[0], "17_offscreen_" + s[0] + "x" + s[1] + ".png"));
                }
            } catch (Exception e) { throw new RuntimeException(e); }
        });
        System.exit(0);
    }
    static Piece put(Player p, int n, int st) { Piece x = p.getPiece(n); x.enterBoard(); x.moveTo(st); return x; }
    static void layout(Container c) { c.doLayout(); for (Component k : c.getComponents()) if (k instanceof Container q) layout(q); }
    static java.util.List<JLabel> labels(Container c) { java.util.List<JLabel> o = new java.util.ArrayList<>(); for (Component k : c.getComponents()) { if (k instanceof JLabel l) o.add(l); if (k instanceof Container q) o.addAll(labels(q)); } return o; }
    static java.util.List<JButton> buttons(Container c) { java.util.List<JButton> o = new java.util.ArrayList<>(); for (Component k : c.getComponents()) { if (k instanceof JButton b) o.add(b); if (k instanceof Container q) o.addAll(buttons(q)); } return o; }
}
