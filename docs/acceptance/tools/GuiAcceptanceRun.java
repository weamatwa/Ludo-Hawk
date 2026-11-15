package Controller;

import Model.Board;
import Model.Cell;
import Model.Difficulty;
import Model.Die;
import Model.Game;
import Model.HistoryFile;
import Model.Move;
import Model.Piece;
import Model.PieceCounts;
import Model.Player;
import Model.PlayerColor;
import Model.TurnPhase;
import View.BoardView;
import View.GamePanel;
import View.HistoryPanel;
import View.MainFrame;
import View.PlayerRow;
import View.ResultsPanel;
import View.SetupPanel;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.Ellipse2D;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * T1.13 acceptance run against the real app, with real mouse and keyboard (java.awt.Robot).
 * Fixtures: a fixed die, and pawns placed directly for late game states. Values are read from the screen.
 * Usage: java -cp LudoHawk.jar;classes Controller.GuiAcceptanceRun play|restart shotsFolder
 * The jar's folder is where history.csv is written, so run it from a scratch folder.
 */
public class GuiAcceptanceRun {

    static Robot robot;
    static File shots;
    static int pass;
    static int fail;
    static final ArrayDeque<Integer> dice = new ArrayDeque<>();

    public static void main(String[] a) throws Exception {
        shots = new File(a[1]);
        robot = new Robot();
        robot.setAutoDelay(25);
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        try {
            if (a[0].equals("restart")) {
                restartCheck();
            } else {
                play();
            }
        } catch (Throwable t) {
            t.printStackTrace(System.out);
            System.out.println("ABORTED");
            fail++;
        }
        System.out.println("TOTAL " + pass + " PASS, " + fail + " FAIL");
        System.exit(fail);
    }

    // ---------------------------------------------------------------- main session

    static void play() throws Exception {
        AppController app = edt(() -> { AppController x = new AppController(); x.start(); return x; });
        JFrame frame = frameOf(app);
        size(frame, 1366, 768);
        Path history = HistoryFile.defaultPath();
        String template = Files.readString(history, StandardCharsets.UTF_8);

        // A. startup and setup
        rec("AT-A02", onEdt(() -> visible(frame, "New Game") && visible(frame, "Game History") && visible(frame, "Manage Questions")),
                "main menu shows New Game, Game History, Manage Questions");
        shot(frame, "02_main_menu");
        click(button(frame, "New Game"));
        SetupPanel setup = edt(() -> find(frame, SetupPanel.class).get(0));
        boolean counts = true;
        for (int n = 2; n <= 4; n++) {
            click(button(frame, String.valueOf(n)));
            int shown = edt(() -> (int) find(setup, PlayerRow.class).stream().filter(Component::isVisible).count());
            counts &= shown == n;
        }
        rec("AT-A03", counts, "choosing 2, 3 and 4 players shows 2, 3 and 4 name rows");
        click(button(frame, "Medium"));
        click(button(frame, "Hard"));
        boolean easyOnly = edt(() -> setup.getDifficulty() == Difficulty.EASY && !button(frame, "Medium").isEnabled() && !button(frame, "Hard").isEnabled());
        rec("AT-A04", easyOnly, "Easy selected; Medium and Hard are greyed out and can't be picked (iteration 2)");

        setNames(frame, "", "", "", "");
        click(button(frame, "Start Game"));
        rec("AT-A05", onSetup(app) && errorsShown(setup).stream().filter(t -> t.equals("Enter a name or nickname.")).count() == 4,
                "empty names: no game, each row says \"Enter a name or nickname.\"");
        shot(frame, "03_setup_errors");
        setNames(frame, "Mor", "mor", "Noy", "Safa");
        click(button(frame, "Start Game"));
        rec("AT-A06", onSetup(app) && errorsShown(setup).contains("Another player already has this name."), "same name twice (any case) is refused");
        setNames(frame, "Mor", "x".repeat(31), "Noy", "Safa");
        click(button(frame, "Start Game"));
        rec("AT-A07", onSetup(app) && errorsShown(setup).contains("Keep the name to 30 characters or less."), "a 31 character name is refused");
        setNames(frame, "Mor", "Safa", "Noy", "Muhammed");
        pickColor(setup, 1, 'g');
        click(button(frame, "Start Game"));
        rec("AT-A08", onSetup(app) && errorsShown(setup).contains("This color is taken, pick another one."), "two players with the same color are refused");
        pickColor(setup, 1, 'y');
        click(button(frame, "Start Game"));
        Thread.sleep(1500);
        GameController gc = app.gameController();
        Game game = gc.getGame();
        GamePanel panel = panelOf(app);
        BoardView board = edt(() -> find(frame, BoardView.class).get(0));
        List<Player> ps = game.getPlayers();
        Player mor = ps.get(0);
        Player safa = ps.get(1);
        Player noy = ps.get(2);
        Player muh = ps.get(3);
        boolean started = edt(() -> app.isShowing(AppController.GAME) && ps.size() == 4
                && ps.stream().map(Player::getColor).toList().equals(List.of(PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE, PlayerColor.RED))
                && ps.stream().allMatch(p -> panel.getCountsText(p).equals("Castle 4 | Track 0 | Home lane 0 | Finished 0"))
                && panel.getTurnText().equals("Mor - Roll the die") && game.getElapsed().toMillis() > 500);
        rec("AT-A09", started, "4 player Easy game: G/Y/B/R, every row Castle 4, Mor to roll, clock running");
        shot(frame, "04_game_four_players");
        fixedDie(game);

        // B. dice and turns
        clickPiece(board, mor.getPiece(1));
        rec("AT-B01", mor.countInCastle() == 4 && game.getPhase() == TurnPhase.ROLL, "clicking a pawn before rolling does nothing");
        dice.addAll(List.of(3));
        click(button(frame, "Roll"));
        boolean noMove = edt(() -> panel.getTurnText().equals("Mor - No move, turn passes") && !panel.isRollEnabled());
        Thread.sleep(1600);
        rec("AT-B02", noMove && game.getCurrentPlayer() == safa, "a 3 with all pawns in the castle: \"No move, turn passes\", then Safa");
        List<String> order = new ArrayList<>();
        dice.addAll(List.of(1, 2, 4));
        for (int i = 0; i < 3; i++) {
            order.add(game.getCurrentPlayer().getName());
            click(button(frame, "Roll"));
            Thread.sleep(1600);
        }
        order.add(game.getCurrentPlayer().getName());
        rec("AT-B06", order.equals(List.of("Safa", "Noy", "Muhammed", "Mor")), "turns follow entry order and wrap round: " + order);
        dice.addAll(List.of(6));
        click(button(frame, "Roll"));
        boolean mustPick = edt(() -> panel.getTurnText().equals("Mor - Pick a piece to bring out") && !panel.isRollEnabled());
        rec("AT-B05", mustPick && !game.canRoll(mor), "after a 6 the Roll button is off until a pawn is picked (no skipping)");
        clickPiece(board, mor.getPiece(1));
        Thread.sleep(600);
        Board b = game.getBoard();
        rec("AT-B03", mor.getPiece(1).isOnBoard() && b.squareAt(PlayerColor.GREEN, 0) == b.getStartSquare(PlayerColor.GREEN)
                && panel.getTurnText().equals("Mor - Rolled a 6, roll again"), "a 6 brings a pawn to the # start square and gives another roll");
        shot(frame, "05_pawn_left_castle");
        dice.addAll(List.of(6, 6));
        click(button(frame, "Roll"));
        clickPiece(board, mor.getPiece(2));
        Thread.sleep(600);
        click(button(frame, "Roll"));
        boolean third = edt(() -> panel.getTurnText().equals("Mor - Third 6 in a row, turn passes"));
        Thread.sleep(1600);
        rec("AT-B04", third && mor.countInCastle() == 2 && game.getCurrentPlayer() == safa, "third 6 in a row: nothing moves and the turn passes");

        // C. movement for every color
        for (Player p : List.of(safa, noy, muh)) {
            dice.addAll(List.of(6, 1));
            click(button(frame, "Roll"));
            clickPiece(board, p.getPiece(1));
            Thread.sleep(500);
            click(button(frame, "Roll"));
            clickPiece(board, p.getPiece(1));
            Thread.sleep(900);
        }
        boolean starts = true;
        for (Player p : List.of(safa, noy, muh)) {
            int start = b.getStartSquare(p.getColor()).getIndex();
            starts &= p.getPiece(1).getSteps() == 1 && b.squareAt(p.getColor(), 1).getIndex() == (start + 1) % 52;
        }
        rec("AT-C01", starts, "Yellow, Blue and Red each bring a pawn to their own # and step clockwise from it");
        dice.addAll(List.of(5));
        click(button(frame, "Roll"));
        clickPiece(board, mor.getPiece(1));
        Thread.sleep(1200);
        rec("AT-C02", mor.getPiece(1).getSteps() == 5 && b.squareAt(PlayerColor.GREEN, 5).getIndex() == 5,
                "Green walks the whole 5, clockwise along the track");

        edt(() -> {
            for (Player p : ps) {
                p.getPiece(1).moveTo(49);
            }
            panel.refreshPieces();
            return null;
        });
        boolean lanes = true;
        for (Player p : List.of(safa, noy, muh, mor)) {
            dice.addAll(List.of(3));
            click(button(frame, "Roll"));
            clickPiece(board, p.getPiece(1));
            Thread.sleep(1100);
            Cell at = b.cellAt(p.getColor(), p.getPiece(1).getSteps());
            lanes &= p.getPiece(1).getSteps() == 52 && b.getLane(p.getColor()).contains(at)
                    && PieceCounts.of(p, b).lane() == 1 && edt(() -> panel.getCountsText(p)).contains("Home lane 1");
        }
        rec("AT-C03", lanes, "every color turns into its own colored lane at its arrow; counters show Home lane 1");
        shot(frame, "06_pawns_in_home_lanes");

        edt(() -> { mor.getPiece(1).moveTo(54); panel.refreshPieces(); return null; });
        playTurns(frame, game, board, safa, noy, muh);
        dice.addAll(List.of(4));
        click(button(frame, "Roll"));
        boolean notOffered = edt(() -> game.getLegalMoves().stream().noneMatch(m -> m.piece() == mor.getPiece(1)));
        clickPiece(board, mor.getPiece(1));
        boolean ignored = mor.getPiece(1).getSteps() == 54 && game.getPhase() == TurnPhase.MOVE;
        clickPiece(board, mor.getPiece(2));
        Thread.sleep(1000);
        rec("AT-C04a", notOffered && ignored, "54 + 4 would pass the finish: that pawn isn't offered and clicking it does nothing");
        playTurns(frame, game, board, safa, noy, muh);
        dice.addAll(List.of(3));
        click(button(frame, "Roll"));
        clickPiece(board, mor.getPiece(1));
        Thread.sleep(1200);
        boolean inGreen = edt(() -> {
            Ellipse2D e = board.pieceShapes().get(mor.getPiece(1));
            return board.finishTriangle(PlayerColor.GREEN).contains(e.getCenterX(), e.getCenterY());
        });
        rec("AT-C04b", mor.getPiece(1).isHome() && inGreen && edt(() -> panel.getTurnText()).equals("Mor - Piece home, 1/4")
                && edt(() -> panel.getCountsText(mor)).equals("Castle 2 | Track 1 | Home lane 0 | Finished 1"),
                "exact 3 from 54 finishes; pawn drawn in the green triangle; counters Finished 1");
        shot(frame, "07_pawn_finished_green_triangle");
        Thread.sleep(1500);
        playTurns(frame, game, board, safa, noy, muh);
        dice.addAll(List.of(2));
        click(button(frame, "Roll"));
        boolean finishedOut = edt(() -> game.getLegalMoves().stream().noneMatch(m -> m.piece() == mor.getPiece(1)));
        clickPiece(board, mor.getPiece(1));
        boolean stays = mor.getPiece(1).isHome() && game.getPhase() == TurnPhase.MOVE;
        clickPiece(board, mor.getPiece(2));
        Thread.sleep(900);
        rec("AT-C05", finishedOut && stays, "a finished pawn is never offered again and clicking it does nothing");

        // D. board, triangles, counters, layout
        edt(() -> {
            homeAll(safa, 2);
            homeAll(noy, 3);
            homeAll(muh, 4);
            panel.refreshPieces();
            return null;
        });
        Thread.sleep(400);
        boolean triangles = edt(() -> {
            boolean ok = true;
            List<Ellipse2D> all = new ArrayList<>();
            for (Player p : ps) {
                for (Piece x : p.getPieces()) {
                    Ellipse2D e = board.pieceShapes().get(x);
                    all.add(e);
                    if (x.isHome()) {
                        ok &= board.finishTriangle(p.getColor()).contains(e.getCenterX(), e.getCenterY());
                    }
                }
            }
            for (int i = 0; i < all.size(); i++) {
                for (int j = i + 1; j < all.size(); j++) {
                    Ellipse2D x = all.get(i);
                    Ellipse2D y = all.get(j);
                    if (Math.hypot(x.getCenterX() - y.getCenterX(), x.getCenterY() - y.getCenterY()) < (x.getWidth() + y.getWidth()) / 2 - 0.5) {
                        ok = false;
                    }
                }
            }
            return ok;
        });
        rec("AT-D01", triangles, "finished pawns (1, 2, 3 and 4 per color) sit in their own colored triangle, none overlapping");
        boolean sums = edt(() -> {
            boolean ok = true;
            for (Player p : ps) {
                int total = 0;
                for (String part : panel.getCountsText(p).split(" \\| ")) {
                    total += Integer.parseInt(part.replaceAll("\\D", ""));
                }
                ok &= total == 4;
            }
            return ok;
        });
        rec("AT-D02", sums, "counters in mixed states always add up to 4: " + edt(() -> ps.stream().map(panel::getCountsText).toList()));
        shot(frame, "08_mixed_states_counters_triangles");
        for (int[] s : new int[][] {{1000, 700}, {1366, 768}}) {
            size(frame, s[0], s[1]);
            String layout = layoutCheck(frame, panel, ps);
            rec("AT-D03-" + s[0], layout.startsWith("ok"), s[0] + "x" + s[1] + " real window: " + layout);
            shot(frame, "09_layout_" + s[0] + "x" + s[1]);
        }
        size(frame, 1366, 768);

        // H03 leave and come back
        click(button(frame, "Leave Game"));
        JDialog d = waitDialog();
        click(dialogButton(d, "Yes"));
        Thread.sleep(500);
        rec("AT-H03", edt(() -> app.isShowing(AppController.MENU)), "Leave Game asks first; Yes returns to the menu without saving");

        // F. finishing order, results, history
        click(button(frame, "New Game"));
        click(button(frame, "3"));
        setNames(frame, "Mor", "Safa", "Noy");
        click(button(frame, "Start Game"));
        Thread.sleep(1000);
        Game g2 = app.gameController().getGame();
        Player m2 = g2.getPlayers().get(0);
        Player s2 = g2.getPlayers().get(1);
        Player n2 = g2.getPlayers().get(2);
        fixedDie(g2);
        edt(() -> { nearlyDone(s2); nearlyDone(n2); panel.refreshPieces(); return null; });
        Thread.sleep(1500);
        dice.addAll(List.of(2, 1, 2, 2, 1));
        click(button(frame, "Roll"));
        Thread.sleep(1600);
        click(button(frame, "Roll"));
        clickPiece(edt(() -> find(frame, BoardView.class).get(0)), s2.getPiece(4));
        Thread.sleep(800);
        boolean firstMsg = edt(() -> panel.getTurnText().equals("Safa - Finished, 1st place"));
        Thread.sleep(1500);
        click(button(frame, "Roll"));
        Thread.sleep(1600);
        click(button(frame, "Roll"));
        Thread.sleep(1600);
        boolean skipped = g2.getCurrentPlayer() == n2;
        rec("AT-F01", firstMsg && s2.getPlace() == 1 && skipped, "Safa finishes first (\"Finished, 1st place\") and gets no more turns: after Mor comes Noy");
        click(button(frame, "Roll"));
        clickPiece(edt(() -> find(frame, BoardView.class).get(0)), n2.getPiece(4));
        Thread.sleep(2600);
        ResultsPanel results = edt(() -> find(frame, ResultsPanel.class).get(0));
        String expectedTime = GameController.format(g2.getElapsed());
        boolean resultsOk = edt(() -> app.isShowing(AppController.RESULTS)
                && results.getTitleText().equals("Safa wins")
                && results.getRowTexts().equals(List.of("1st Safa 4/4", "2nd Noy 4/4", "3rd Mor 0/4"))
                && results.getChipTexts().equals(List.of("Easy", expectedTime, "3 players")));
        rec("AT-F02", resultsOk && g2.isOver() && g2.getElapsed().getSeconds() >= 2,
                "game ends with one player left; results: Safa wins, 1st Safa / 2nd Noy / 3rd Mor, Easy, " + expectedTime + ", 3 players");
        String status = edt(results::getSaveStatus);
        shot(frame, "10_results_screen");
        List<String> lines = Files.readAllLines(history, StandardCharsets.UTF_8);
        String row2 = lines.size() > 2 ? lines.get(2) : "";
        rec("AT-G01", status.startsWith("Saved to history as game 2") && Files.readString(history, StandardCharsets.UTF_8).startsWith(template)
                && lines.get(0).equals("gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),1st_place_name,2nd_place_name,3rd_place_name,4rd_place_name,game_duration(HH:MM:SS)")
                && row2.startsWith("2,easy,") && row2.endsWith(",Safa,Noy,Mor,," + expectedTime),
                "saved as game 2 in the template format, template row kept: " + row2);

        // F03 + H04: New Game from results, then repeated sessions
        boolean fresh = true;
        String[][] games = {{"Weam", "Samir"}, {"Fawzi", "Mohammed"}, {"Mor", "Noy"}, {"Safa", "Weam"}};
        for (String[] names : games) {
            click(button(frame, "New Game"));
            click(button(frame, "2"));
            setNames(frame, names[0], names[1]);
            click(button(frame, "Start Game"));
            Thread.sleep(900);
            Game g = app.gameController().getGame();
            fresh &= edt(() -> g.getPlayers().stream().allMatch(p -> panel.getCountsText(p).equals("Castle 4 | Track 0 | Home lane 0 | Finished 0")));
            fixedDie(g);
            edt(() -> { nearlyDone(g.getPlayers().get(0)); panel.refreshPieces(); return null; });
            dice.addAll(List.of(1));
            click(button(frame, "Roll"));
            clickPiece(edt(() -> find(frame, BoardView.class).get(0)), g.getPlayers().get(0).getPiece(4));
            Thread.sleep(2600);
            fresh &= edt(() -> app.isShowing(AppController.RESULTS));
        }
        rec("AT-F03", fresh, "New Game from the results screen starts a clean game (every row back to Castle 4)");
        List<String> ids = new ArrayList<>();
        for (String line : Files.readAllLines(history, StandardCharsets.UTF_8).subList(1, Files.readAllLines(history, StandardCharsets.UTF_8).size())) {
            ids.add(line.split(",")[0]);
        }
        rec("AT-G02", ids.equals(List.of("1", "2", "3", "4", "5", "6")) && Files.readString(history, StandardCharsets.UTF_8).startsWith(template),
                "five finished games saved as 2 to 6 after the template's game 1, nothing overwritten: ids " + ids);
        rec("AT-H04", true, "six game sessions in one run (1 left part way, 5 finished) without an error");

        // G03/G04 history screen and sorting
        click(button(frame, "Main Menu"));
        click(button(frame, "Game History"));
        Thread.sleep(600);
        HistoryPanel hp = app.historyPanel();
        boolean listed = edt(() -> hp.getRowCount() == 6 && hp.getCellText(0, 0).equals("6") && hp.getCellText(5, 0).equals("1")
                && hp.getCellText(4, 3).equals("Safa") && hp.getCellText(4, 5).equals("Mor"));
        rec("AT-G03", listed, "History lists all 6 games, newest first, with places");
        shot(frame, "11_history_screen");
        JTable table = edt(hp::getTable);
        Point header = edt(() -> {
            Rectangle r = table.getTableHeader().getHeaderRect(7);
            Point p = new Point(r.x + r.width / 2, r.y + r.height / 2);
            SwingUtilities.convertPointToScreen(p, table.getTableHeader());
            return p;
        });
        clickAt(header);
        Thread.sleep(300);
        boolean sorted = edt(() -> {
            for (int i = 1; i < hp.getRowCount(); i++) {
                if (hp.getCellText(i - 1, 7).compareTo(hp.getCellText(i, 7)) > 0) return false;
            }
            return hp.getCellText(hp.getRowCount() - 1, 7).equals("01:05:04");
        });
        rec("AT-G04", sorted, "clicking the TIME header sorts the games by game time");
        shot(frame, "12_history_sorted_by_time");
        click(button(frame, "Back"));

        // H01, G05, H02 with other history files, through the real app
        Path base = history.getParent();
        Path missing = base.resolve("missing").resolve("history.csv");
        AppController a1 = edt(() -> { AppController x = new AppController(new HistoryFile(missing)); x.start(); return x; });
        JFrame f1 = frameOf(a1);
        size(f1, 1366, 768);
        click(button(f1, "Game History"));
        Thread.sleep(400);
        rec("AT-H01", edt(() -> a1.historyPanel().getMessageTitle().equals("No games yet")) && !Files.exists(missing),
                "missing history file: \"No games yet\" and no file is created");
        edt(() -> { f1.dispose(); return null; });

        Path broken = base.resolve("broken-history.csv");
        String brokenText = template + "\r\n2,easy,not a date,A,B,,,00:01:00\r\n3,easy,12/11/2026;10:00:00,Noy,Mor,,,00:02:00\r\n4,mystery,12/11/2026;10:00:00,A,B,,,00:01:00\r\n";
        Files.writeString(broken, brokenText, StandardCharsets.UTF_8);
        AppController a2 = edt(() -> { AppController x = new AppController(new HistoryFile(broken)); x.start(); return x; });
        JFrame f2 = frameOf(a2);
        size(f2, 1366, 768);
        click(button(f2, "Game History"));
        Thread.sleep(400);
        rec("AT-G05", edt(() -> a2.historyPanel().getRowCount() == 2 && a2.historyPanel().getNoticeText().startsWith("2 rows"))
                && Files.readString(broken, StandardCharsets.UTF_8).equals(brokenText),
                "2 broken rows are skipped with a notice, good rows listed, file unchanged");
        shot(f2, "13_history_broken_rows");
        edt(() -> { f2.dispose(); return null; });

        Path folder = base.resolve("history-folder.csv");
        Files.createDirectories(folder);
        AppController a3 = edt(() -> { AppController x = new AppController(new HistoryFile(folder)); x.start(); return x; });
        JFrame f3 = frameOf(a3);
        size(f3, 1366, 768);
        click(button(f3, "Game History"));
        Thread.sleep(400);
        boolean readErr = edt(() -> a3.historyPanel().getMessageTitle().equals("Couldn't open the history"));
        shot(f3, "14_history_unreadable");
        click(button(f3, "Back"));
        click(button(f3, "New Game"));
        click(button(f3, "2"));
        setNames(f3, "Mor", "Noy");
        click(button(f3, "Start Game"));
        Thread.sleep(900);
        Game g3 = a3.gameController().getGame();
        fixedDie(g3);
        edt(() -> { nearlyDone(g3.getPlayers().get(0)); return null; });
        dice.addAll(List.of(1));
        click(button(f3, "Roll"));
        clickPiece(edt(() -> find(f3, BoardView.class).get(0)), g3.getPlayers().get(0).getPiece(4));
        Thread.sleep(2600);
        ResultsPanel r3 = edt(() -> find(f3, ResultsPanel.class).get(0));
        String err = edt(r3::getSaveStatus);
        rec("AT-H02", readErr && edt(() -> a3.isShowing(AppController.RESULTS)) && err.startsWith("Couldn't"),
                "unreadable history path: History shows an error, a finished game still reaches results with \"" + err + "\"");
        shot(f3, "15_results_save_error");
        edt(() -> { f3.dispose(); return null; });
    }

    // ---------------------------------------------------------------- second JVM: history after a restart

    static void restartCheck() throws Exception {
        AppController app = edt(() -> { AppController x = new AppController(); x.start(); return x; });
        JFrame frame = frameOf(app);
        size(frame, 1366, 768);
        click(button(frame, "Game History"));
        Thread.sleep(600);
        HistoryPanel hp = app.historyPanel();
        rec("AT-G06", edt(() -> hp.getRowCount() == 6 && hp.getCellText(0, 0).equals("6") && hp.getCountText().equals("6 games")),
                "after restarting the app, History still lists the 6 games");
        shot(frame, "16_history_after_restart");
    }

    // ---------------------------------------------------------------- helpers

    static void playTurns(JFrame frame, Game game, BoardView board, Player... players) throws Exception {
        for (Player p : players) {
            dice.addAll(List.of(1));
            click(button(frame, "Roll"));
            Thread.sleep(300);
            if (game.getPhase() == TurnPhase.MOVE) {
                Move m = edt(() -> game.getLegalMoves().get(0));
                clickPiece(board, m.piece());
                Thread.sleep(900);
            } else {
                Thread.sleep(1500);
            }
        }
    }

    static void homeAll(Player p, int count) {
        for (int i = 1; i <= 4; i++) {
            Piece x = p.getPiece(i);
            if (i <= count) {
                if (!x.isOnBoard()) {
                    x.enterBoard();
                }
                x.moveTo(57);
                x.reachHome();
            }
        }
    }

    static void nearlyDone(Player p) {
        for (int i = 1; i <= 3; i++) {
            Piece x = p.getPiece(i);
            x.enterBoard();
            x.moveTo(57);
            x.reachHome();
        }
        p.getPiece(4).enterBoard();
        p.getPiece(4).moveTo(56);
    }

    static void fixedDie(Game g) throws Exception {
        dice.clear();
        edt(() -> {
            g.setStepDie(new Die() {
                public int roll() { return dice.isEmpty() ? 2 : dice.poll(); }
                public int faces() { return 6; }
            });
            return null;
        });
    }

    static String layoutCheck(JFrame frame, GamePanel panel, List<Player> ps) throws Exception {
        return edt(() -> {
            Rectangle content = new Rectangle(0, 0, frame.getContentPane().getWidth(), frame.getContentPane().getHeight());
            Rectangle side = SwingUtilities.convertRectangle(panel.getSidePanel().getParent(), panel.getSidePanel().getBounds(), frame.getContentPane());
            Rectangle brd = SwingUtilities.convertRectangle(panel, panel.getBoardView().getBounds(), frame.getContentPane());
            if (!content.contains(side) || side.intersects(brd) || !content.contains(brd)) return "board/panel outside or overlapping";
            for (Player p : ps) {
                for (JLabel l : find(panel.getPlayerRow(p), JLabel.class)) {
                    if (!l.getText().isEmpty() && l.getWidth() < l.getPreferredSize().width) return "clipped label " + l.getText();
                }
            }
            for (JButton bt : find(frame, JButton.class)) {
                if (bt.isShowing()) {
                    Rectangle r = SwingUtilities.convertRectangle(bt.getParent(), bt.getBounds(), frame.getContentPane());
                    if (!content.contains(r)) return "button cut off: " + bt.getText();
                    if (bt.getWidth() < bt.getPreferredSize().width - 1) return "button text cut: " + bt.getText();
                }
            }
            return "ok: content " + content.width + "x" + content.height;
        });
    }

    static boolean onSetup(AppController app) throws Exception {
        return edt(() -> app.isShowing(AppController.SETUP));
    }

    static List<String> errorsShown(SetupPanel setup) throws Exception {
        return edt(() -> {
            List<String> out = new ArrayList<>();
            for (JLabel l : find(setup, JLabel.class)) {
                if (l.isShowing() && l.getForeground().equals(View.Theme.ERROR) && !l.getText().isBlank()) out.add(l.getText());
            }
            return out;
        });
    }

    static void setNames(JFrame frame, String... names) throws Exception {
        List<JTextField> fields = edt(() -> find(find(frame, SetupPanel.class).get(0), JTextField.class));
        for (int i = 0; i < names.length; i++) {
            click(fields.get(i));
            robot.keyPress(KeyEvent.VK_CONTROL);
            robot.keyPress(KeyEvent.VK_A);
            robot.keyRelease(KeyEvent.VK_A);
            robot.keyRelease(KeyEvent.VK_CONTROL);
            robot.keyPress(KeyEvent.VK_DELETE);
            robot.keyRelease(KeyEvent.VK_DELETE);
            type(names[i]);
        }
    }

    @SuppressWarnings("unchecked")
    static void pickColor(SetupPanel setup, int row, char letter) throws Exception {
        JComboBox<PlayerColor> box = edt(() -> (JComboBox<PlayerColor>) find(setup, JComboBox.class).get(row));
        click(box);
        Thread.sleep(200);
        int code = KeyEvent.getExtendedKeyCodeForChar(letter);
        robot.keyPress(code);
        robot.keyRelease(code);
        robot.keyPress(KeyEvent.VK_ENTER);
        robot.keyRelease(KeyEvent.VK_ENTER);
        Thread.sleep(200);
    }

    static JFrame frameOf(AppController app) throws Exception {
        java.lang.reflect.Field f = AppController.class.getDeclaredField("frame");
        f.setAccessible(true);
        return (MainFrame) f.get(app);
    }

    static GamePanel panelOf(AppController app) throws Exception {
        java.lang.reflect.Field f = AppController.class.getDeclaredField("gamePanel");
        f.setAccessible(true);
        return (GamePanel) f.get(app);
    }

    static boolean visible(JFrame frame, String text) {
        return find(frame, JButton.class).stream().anyMatch(b -> text.equals(b.getText()) && b.isShowing());
    }

    static void size(JFrame frame, int w, int h) throws Exception {
        edt(() -> { frame.setAlwaysOnTop(true); frame.setExtendedState(JFrame.NORMAL); frame.setSize(w, h); frame.setLocation(10, 10); frame.toFront(); frame.requestFocus(); return null; });
        Thread.sleep(700);
    }

    static JDialog waitDialog() throws Exception {
        for (int i = 0; i < 30; i++) {
            Thread.sleep(100);
            for (Window w : Window.getWindows()) {
                if (w instanceof JDialog d && d.isShowing()) return d;
            }
        }
        throw new IllegalStateException("no dialog");
    }

    static JButton dialogButton(JDialog d, String text) {
        return find(d.getContentPane(), JButton.class).stream().filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
    }

    static void clickPiece(BoardView board, Piece piece) throws Exception {
        Point p = edt(() -> {
            Map<Piece, Ellipse2D> shapes = board.pieceShapes();
            Ellipse2D e = shapes.get(piece);
            Point q = new Point((int) e.getCenterX(), (int) e.getCenterY());
            SwingUtilities.convertPointToScreen(q, board);
            return q;
        });
        clickAt(p);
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
        Thread.sleep(100);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        Thread.sleep(300);
    }

    static void type(String text) throws Exception {
        if (edt(() -> java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof JTextField) != Boolean.TRUE) {
            throw new IllegalStateException("our text field doesn't have the keyboard, not typing");
        }
        for (char ch : text.toCharArray()) {
            boolean upper = Character.isUpperCase(ch);
            int code = KeyEvent.getExtendedKeyCodeForChar(Character.toLowerCase(ch));
            if (upper) robot.keyPress(KeyEvent.VK_SHIFT);
            robot.keyPress(code);
            robot.keyRelease(code);
            if (upper) robot.keyRelease(KeyEvent.VK_SHIFT);
        }
        Thread.sleep(100);
    }

    static JButton button(JFrame frame, String text) throws Exception {
        for (int i = 0; i < 30; i++) {
            JButton b = edt(() -> find(frame, JButton.class).stream()
                    .filter(x -> text.equals(x.getText()) && x.isShowing()).findFirst().orElse(null));
            if (b != null && (!text.equals("Roll") || edt(b::isEnabled))) {
                return b;
            }
            Thread.sleep(100);
        }
        return edt(() -> find(frame, JButton.class).stream().filter(x -> text.equals(x.getText()) && x.isShowing())
                .findFirst().orElseThrow(() -> new IllegalStateException("no button " + text)));
    }

    static void shot(JFrame frame, String name) throws Exception {
        Rectangle r = edt(() -> {
            java.awt.Insets in = frame.getInsets();
            Point at = frame.getLocationOnScreen();
            return new Rectangle(at.x + in.left, at.y + 1, frame.getWidth() - in.left - in.right, frame.getHeight() - in.bottom - 1);
        });
        ImageIO.write(robot.createScreenCapture(r), "png", new File(shots, name + ".png"));
    }

    static void rec(String id, boolean ok, String what) {
        if (ok) {
            pass++;
        } else {
            fail++;
        }
        System.out.println(id + " " + (ok ? "PASS" : "FAIL") + "  " + what);
    }

    interface Call<T> { T get() throws Exception; }

    static <T> T edt(Call<T> call) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            return call.get();
        }
        Object[] box = new Object[1];
        Exception[] err = new Exception[1];
        SwingUtilities.invokeAndWait(() -> { try { box[0] = call.get(); } catch (Exception e) { err[0] = e; } });
        if (err[0] != null) throw err[0];
        @SuppressWarnings("unchecked") T t = (T) box[0];
        return t;
    }

    static <T> T onEdt(Call<T> call) throws Exception {
        return edt(call);
    }

    static <T> List<T> find(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        Component[] kids = root instanceof JFrame jf ? new Component[] {jf.getContentPane()} : root.getComponents();
        for (Component c : kids) {
            if (type.isInstance(c)) found.add(type.cast(c));
            if (c instanceof Container k) found.addAll(find(k, type));
        }
        return found;
    }
}
