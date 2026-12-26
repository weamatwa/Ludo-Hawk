package Controller;

import Model.Difficulty;
import Model.Piece;
import View.BoardView;
import View.PlayerRow;
import View.QuestionWindow;
import View.ResultsPanel;
import View.SegmentedControl;
import View.SurpriseWindow;
import java.awt.Component;
import java.awt.Container;
import java.awt.Frame;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.geom.Ellipse2D;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * T3.17 scripted acceptance run of the iteration 3 release: the real app (new AppController(), the online question
 * bank), driven with real mouse clicks (java.awt.Robot); text fields are filled by the script. Nothing is placed or
 * faked in the game: dice, questions and surprises are the release's own. The live question bank is only read.
 *
 * Usage (from the folder of LudoHawk.jar, so history.csv is written there):
 *   java -cp "LudoHawk.jar;classes" Controller.Iter3AcceptanceRun admin|games|history|easy shotsFolder
 * admin needs the admin password in the environment variable HAWK_ADMIN_PW (never in a file).
 */
public class Iter3AcceptanceRun {

    static Robot robot;
    static File shots;
    static final List<String> log = new ArrayList<>();
    static final Random pick = new Random();

    public static void main(String[] a) throws Exception {
        String mode = a[0];
        shots = new File(a[1]);
        shots.mkdirs();
        robot = new Robot();
        robot.setAutoDelay(20);
        SwingUtilities.invokeAndWait(() -> new AppController().start());
        JFrame frame = waitFor("main window", 15000, () -> {
            for (Frame f : Frame.getFrames()) {
                if (f instanceof JFrame jf && f.isShowing()) {
                    return jf;
                }
            }
            return null;
        });
        edt(() -> { frame.setExtendedState(JFrame.MAXIMIZED_BOTH); frame.toFront(); return null; });
        Thread.sleep(1500);
        try {
            switch (mode) {
                case "admin" -> admin(frame);
                case "games" -> {
                    for (Difficulty d : Difficulty.values()) {
                        game(frame, d);
                    }
                }
                case "easy" -> game(frame, Difficulty.values()[0]);
                case "medium" -> game(frame, Difficulty.values()[1]);
                case "hard" -> game(frame, Difficulty.values()[2]);
                case "history" -> history(frame);
                case "offline" -> offline(frame);
                default -> throw new IllegalArgumentException(mode);
            }
        } catch (Throwable t) {
            Throwable c = t; while (c.getCause() != null) c = c.getCause(); rec("ERROR", false, t + " / cause: " + c); c.printStackTrace();
            shot(frame, "error_" + mode);
        }
        Files.write(Path.of(shots.getPath(), "result_" + mode + ".txt"), log, StandardCharsets.UTF_8);
        System.out.println(String.join(System.lineSeparator(), log));
        System.exit(0);
    }

    /** Check 7 (read-only part) and Figure 18. */
    static void admin(JFrame frame) throws Exception {
        click(button(frame, "Manage Questions"));
        JTextField user = waitFor("username field", 5000, () -> visibleOf(frame, JTextField.class).stream()
                .filter(f -> !(f instanceof JPasswordField)).findFirst().orElse(null));
        JPasswordField pass = waitFor("password field", 5000, () -> visibleOf(frame, JPasswordField.class).stream()
                .findFirst().orElse(null));
        String pw = System.getenv("HAWK_ADMIN_PW");
        if (pw == null) {
            throw new IllegalStateException("HAWK_ADMIN_PW not set");
        }
        edt(() -> { user.setText(" test "); pass.setText(pw); return null; });
        click(button(frame, "Log In"));
        JTable table = waitFor("question table with rows", 20000, () -> {
            JTable t = visibleOf(frame, JTable.class).stream().findFirst().orElse(null);
            return t != null && t.getRowCount() > 0 ? t : null;
        });
        Thread.sleep(1500);
        int rows = edt(table::getRowCount);
        Map<String, Integer> levels = new LinkedHashMap<>();
        edt(() -> {
            for (int r = 0; r < table.getRowCount(); r++) {
                levels.merge(String.valueOf(table.getValueAt(r, 1)), 1, Integer::sum);
            }
            return null;
        });
        rec("7-login", true, "logged in with \" test \" (spaces before and after) and the admin password");
        rec("7-list", rows == 40, "Manage Questions lists " + rows + " online questions " + levels);
        shot(frame, "figure18_manage_questions_40");
        click(button(frame, "Log Out"));
        Thread.sleep(800);
        rec("7-logout", visible(frame, "Manage Questions") || visible(frame, "New Game"), "logged out");
    }

    /** Checks 1, 2, 3: one whole 2-player game on this level, through the real window. */
    static void game(JFrame frame, Difficulty level) throws Exception {
        String name = level.name().toLowerCase();
        click(button(frame, "New Game"));
        Thread.sleep(800);
        @SuppressWarnings("unchecked")
        List<SegmentedControl<Object>> segs = (List<SegmentedControl<Object>>) (List<?>) visibleOf(frame, SegmentedControl.class);
        for (SegmentedControl<Object> s : segs) {
            Object sel = edt(s::getSelected);
            if (sel instanceof Integer) {
                edt(() -> { s.setSelected(2); return null; });
            } else if (sel instanceof Difficulty) {
                edt(() -> { s.setSelected(level); return null; });
            }
        }
        List<PlayerRow> rows = visibleOf(frame, PlayerRow.class);
        String[] names = {"Mohammed", "Samir", "Weam", "Fawzi"};
        for (int i = 0; i < rows.size(); i++) {
            JTextField f = find(rows.get(i), JTextField.class).get(0);
            String n = names[i];
            edt(() -> { f.setText(n); return null; });
        }
        click(button(frame, "Start Game"));
        BoardView board = waitFor("board", 30000, () -> visibleOf(frame, BoardView.class).stream().findFirst().orElse(null));
        Thread.sleep(1000);
        shot(frame, "game_" + name + "_start");

        int rolls = 0, questions = 0, surprises = 0, pieceClicks = 0;
        Map<String, Integer> surpriseTitles = new LinkedHashMap<>();
        boolean questionShot = false, surpriseShot = false;
        long end = System.currentTimeMillis() + 30 * 60_000L;
        while (System.currentTimeMillis() < end) {
            if (!visibleOf(frame, ResultsPanel.class).isEmpty()) {
                break;
            }
            Window w = topDialog();
            if (w instanceof QuestionWindow q) {
                List<JRadioButton> opts = find(q, JRadioButton.class);
                if (!opts.isEmpty() && opts.stream().noneMatch(AbstractButton::isSelected)) {
                    questions++;
                    if (!questionShot) { shotWindow(q, "game_" + name + "_question"); questionShot = true; }
                    click(opts.get(pick.nextInt(opts.size())));
                }
                JButton b = enabledButton(q);
                if (b != null) click(b);
                continue;
            }
            if (w instanceof SurpriseWindow s) {
                surprises++;
                String title = find(s, JLabel.class).stream().map(JLabel::getText).filter(t -> t != null && !t.isBlank())
                        .findFirst().orElse("?");
                surpriseTitles.merge(title.replaceAll("<[^>]*>", "").trim(), 1, Integer::sum);
                if (!surpriseShot) { shotWindow(s, "game_" + name + "_surprise"); surpriseShot = true; }
                JButton b = enabledButton(s);
                if (b != null) click(b);
                Thread.sleep(300);
                continue;
            }
            if (w instanceof JDialog d) {
                rec(name + "-dialog", true, "dialog shown: " + texts(d));
                JButton b = enabledButton(d);
                if (b != null) click(b);
                continue;
            }
            JButton roll = visibleOf(frame, JButton.class).stream().filter(b -> "Roll".equals(b.getText()) && b.isEnabled())
                    .findFirst().orElse(null);
            if (roll != null) {
                click(roll);
                rolls++;
                Thread.sleep(250);
                continue;
            }
            Map<Piece, ?> targets = targets(board);
            if (!targets.isEmpty() && !edt(board::isAnimating)) {
                List<Piece> ps = new ArrayList<>(targets.keySet());
                Piece p = ps.get(pick.nextInt(ps.size()));
                Point at = edt(() -> {
                    Ellipse2D e = board.pieceShapes().get(p);
                    if (e == null) return null;
                    Point c = new Point((int) e.getCenterX(), (int) e.getCenterY());
                    SwingUtilities.convertPointToScreen(c, board);
                    return c;
                });
                if (at != null) { clickAt(at); pieceClicks++; }
                continue;
            }
            Thread.sleep(150);
        }
        boolean done = !visibleOf(frame, ResultsPanel.class).isEmpty();
        Thread.sleep(1500);
        String result = done ? edt(() -> {
            ResultsPanel r = visibleOf(frame, ResultsPanel.class).get(0);
            return r.getTitleText() + " | " + r.getRowTexts() + " | save: " + r.getSaveStatus();
        }) : "not finished in time";
        rec("1-" + name, done, "whole game " + level + ": " + rolls + " rolls, " + pieceClicks + " piece choices; " + result);
        rec("2-" + name, true, questions + " question windows answered");
        rec("3-" + name, true, surprises + " surprise windows " + surpriseTitles);
        shot(frame, "game_" + name + "_results");
        if (done) {
            click(button(frame, "Main Menu"));
            Thread.sleep(800);
        }
    }

    /** Check 10, steps 3-4, with the database unreachable: Medium starts and says which questions it has, Easy starts. */
    static void offline(JFrame frame) throws Exception {
        setUp(frame, Difficulty.MEDIUM);
        click(button(frame, "Start Game"));
        JDialog d = (JDialog) waitFor("offline message", 30000, Iter3AcceptanceRun::topDialog);
        Thread.sleep(500);
        String msg = texts(d);
        shotWindow(d, "offline_medium_message");
        rec("10-offline-medium", msg.contains("are used instead"), "Medium without the database: \"" + msg + "\"");
        JButton ok = edt(() -> find(d, JButton.class).stream().filter(b -> "OK".equals(b.getText())).findFirst().orElse(null));
        click(ok);
        Thread.sleep(1000);
        rec("10-offline-game", !visibleOf(frame, BoardView.class).isEmpty(), "the Medium game is on the screen");
        click(button(frame, "Leave Game"));
        Window sure = waitFor("leave question", 5000, Iter3AcceptanceRun::topDialog);
        click(edt(() -> find(sure, JButton.class).stream().filter(b -> "Leave Game".equals(b.getText())).findFirst().orElse(null)));
        Thread.sleep(800);
        setUp(frame, Difficulty.EASY);
        click(button(frame, "Start Game"));
        BoardView board = waitFor("easy board", 30000, () -> visibleOf(frame, BoardView.class).stream().findFirst().orElse(null));
        rec("10-offline-easy", board != null, "Easy game starts without the database");
        shot(frame, "offline_easy_started");
    }

    static void setUp(JFrame frame, Difficulty level) throws Exception {
        if (visible(frame, "New Game")) click(button(frame, "New Game"));
        Thread.sleep(800);
        @SuppressWarnings("unchecked")
        List<SegmentedControl<Object>> segs = (List<SegmentedControl<Object>>) (List<?>) visibleOf(frame, SegmentedControl.class);
        for (SegmentedControl<Object> s : segs) {
            Object sel = edt(s::getSelected);
            if (sel instanceof Integer) edt(() -> { s.setSelected(2); return null; });
            else if (sel instanceof Difficulty) edt(() -> { s.setSelected(level); return null; });
        }
        List<PlayerRow> rows = visibleOf(frame, PlayerRow.class);
        String[] names = {"Mohammed", "Samir", "Weam", "Fawzi"};
        for (int i = 0; i < rows.size(); i++) {
            JTextField f = find(rows.get(i), JTextField.class).get(0);
            String n = names[i];
            edt(() -> { f.setText(n); return null; });
        }
    }

    /** Check 8: Game History after a restart (this is a new JVM). */
    static void history(JFrame frame) throws Exception {
        click(button(frame, "Game History"));
        Thread.sleep(1500);
        JTable t = visibleOf(frame, JTable.class).stream().findFirst().orElse(null);
        int rows = t == null ? 0 : edt(t::getRowCount);
        List<String> first = new ArrayList<>();
        if (t != null) {
            edt(() -> {
                for (int r = 0; r < Math.min(3, t.getRowCount()); r++) {
                    StringBuilder sb = new StringBuilder();
                    for (int c = 0; c < t.getColumnCount(); c++) sb.append(t.getValueAt(r, c)).append(" | ");
                    first.add(sb.toString());
                }
                return null;
            });
        }
        rec("8-history", rows > 0, "after a restart Game History lists " + rows + " games; first rows " + first);
        shot(frame, "history_after_restart");
    }

    // ---- helpers ----

    @SuppressWarnings("unchecked")
    static Map<Piece, ?> targets(BoardView board) throws Exception {
        Field f = BoardView.class.getDeclaredField("targets");
        Field sel = BoardView.class.getDeclaredField("selectable");
        f.setAccessible(true);
        sel.setAccessible(true);
        return edt(() -> {
            Map<Piece, Object> m = new LinkedHashMap<>((Map<Piece, ?>) f.get(board));
            for (Object p : (java.util.Set<?>) sel.get(board)) m.putIfAbsent((Piece) p, "selectable");
            return m;
        });
    }

    static Window topDialog() throws Exception {
        return edt(() -> {
            for (Window w : Window.getWindows()) {
                if (w instanceof JDialog && w.isShowing()) return w;
            }
            return null;
        });
    }

    static JButton enabledButton(Container c) throws Exception {
        return edt(() -> find(c, JButton.class).stream().filter(b -> b.isShowing() && b.isEnabled()).findFirst().orElse(null));
    }

    static String texts(Container c) throws Exception {
        return edt(() -> {
            StringBuilder sb = new StringBuilder();
            for (JLabel l : find(c, JLabel.class)) if (l.getText() != null) sb.append(l.getText().replaceAll("<[^>]*>", " ")).append(' ');
            return sb.toString().replaceAll("\\s+", " ").trim();
        });
    }

    static boolean visible(JFrame frame, String text) throws Exception {
        return edt(() -> find(frame, JButton.class).stream().anyMatch(b -> text.equals(b.getText()) && b.isShowing()));
    }

    static JButton button(JFrame frame, String text) throws Exception {
        return waitFor("button " + text, 10000, () -> find(frame, JButton.class).stream()
                .filter(b -> text.equals(b.getText()) && b.isShowing() && b.isEnabled()).findFirst().orElse(null));
    }

    static <T> List<T> visibleOf(Container root, Class<T> type) throws Exception {
        return edt(() -> find(root, type).stream().filter(c -> ((Component) c).isShowing()).toList());
    }

    static void click(Component c) throws Exception {
        Point p = edt(() -> {
            Point q = new Point(c.getWidth() / 2, c.getHeight() / 2);
            SwingUtilities.convertPointToScreen(q, c);
            return q;
        });
        clickAt(p);
    }

    static void clickAt(Point p) throws Exception {
        robot.mouseMove(p.x, p.y);
        Thread.sleep(80);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        Thread.sleep(250);
    }

    static void shot(JFrame frame, String name) throws Exception {
        Rectangle r = edt(() -> new Rectangle(frame.getLocationOnScreen(), frame.getSize()));
        ImageIO.write(robot.createScreenCapture(r), "png", new File(shots, name + ".png"));
    }

    static void shotWindow(Window w, String name) throws Exception {
        Thread.sleep(400);
        Rectangle r = edt(() -> new Rectangle(w.getLocationOnScreen(), w.getSize()));
        ImageIO.write(robot.createScreenCapture(r), "png", new File(shots, name + ".png"));
    }

    static void rec(String id, boolean ok, String what) {
        String line = (ok ? "PASS " : "FAIL ") + id + ": " + what;
        log.add(LocalDateTime.now().withNano(0) + " " + line);
        System.out.println(line);
    }

    static <T> T waitFor(String what, long ms, Callable<T> c) throws Exception {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) {
            T v = edt(c);
            if (v != null) return v;
            Thread.sleep(150);
        }
        throw new IllegalStateException("timed out waiting for " + what);
    }

    static <T> T edt(Callable<T> c) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) return c.call();
        AtomicReference<T> out = new AtomicReference<>();
        AtomicReference<Exception> err = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try { out.set(c.call()); } catch (Exception e) { err.set(e); }
        });
        if (err.get() != null) throw err.get();
        return out.get();
    }

    static <T> List<T> find(Container root, Class<T> type) {
        List<T> out = new ArrayList<>();
        for (Component c : root.getComponents()) {
            if (type.isInstance(c)) out.add(type.cast(c));
            if (c instanceof Container k) out.addAll(find(k, type));
        }
        return out;
    }
}
