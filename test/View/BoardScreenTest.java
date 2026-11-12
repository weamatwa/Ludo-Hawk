package View;

import static Model.TestKit.check;
import static Model.TestKit.section;

import Model.Board;
import Model.BoardFactory;
import Model.Difficulty;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Square;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Board drawing and game screen layout at different window sizes. Nothing here needs a visible window. */
public final class BoardScreenTest {

    private static final double EPS = 0.01;

    private BoardScreenTest() {
    }

    public static void run() {
        section("board geometry at different sizes");
        int[][] sizes = {{420, 420}, {640, 640}, {800, 600}, {600, 900}, {1000, 1000}};
        for (int[] s : sizes) {
            boardFits(s[0], s[1]);
        }

        section("pieces on the board");
        piecesDontOverlap();
        finishedPiecesStayClear();
        clickPicksOnlySelectablePieces();

        section("game screen layout");
        int[][] windows = {{1000, 700}, {1366, 768}, {1920, 1080}, {1100, 950}, {1280, 1024}};
        for (int[] w : windows) {
            screenFits(w[0], w[1]);
        }
    }

    private static void boardFits(int w, int h) {
        BoardView v = view(w, h, players(4));
        Rectangle2D b = v.boardBounds();
        String size = " (" + w + "x" + h + ")";
        check(b.getWidth() == b.getHeight() && b.getWidth() <= Math.min(w, h), "board stays square and fits" + size);
        check(Math.abs(b.getCenterX() - w / 2.0) < 1 && Math.abs(b.getCenterY() - h / 2.0) < 1, "board is centred" + size);

        Board board = boardOf(v);
        List<Rectangle2D> cells = new ArrayList<>();
        for (Square sq : board.getTrack()) {
            cells.add(v.cellBounds(sq.getCell()));
        }
        for (PlayerColor c : PlayerColor.values()) {
            for (int i = 0; i < board.getLane(c).size() - 1; i++) {
                cells.add(v.cellBounds(board.getLane(c).get(i)));
            }
        }
        boolean inside = cells.stream().allMatch(r -> contains(b, r));
        check(inside, "every square is inside the board" + size);
        check(noOverlap(cells), "no two squares overlap" + size);

        boolean slotsOk = true;
        for (PlayerColor c : PlayerColor.values()) {
            for (int i = 0; i < 4; i++) {
                Point2D p = v.castleSlot(c, i);
                if (!b.contains(p)) {
                    slotsOk = false;
                }
                for (Rectangle2D r : cells) {
                    if (r.contains(p)) {
                        slotsOk = false;
                    }
                }
            }
        }
        check(slotsOk, "castle spots sit inside the castles, off the track" + size);
    }

    private static void piecesDontOverlap() {
        List<Player> ps = players(4);
        Player green = ps.get(0);
        green.getPiece(1).enterBoard();
        green.getPiece(1).moveTo(5);
        green.getPiece(2).enterBoard();
        green.getPiece(2).moveTo(5);
        green.getPiece(3).enterBoard();
        green.getPiece(3).moveTo(53);
        BoardView v = view(700, 700, ps);
        Map<Piece, Ellipse2D> shapes = v.pieceShapes();
        check(shapes.size() == 16, "all 16 pieces are drawn");
        Rectangle2D b = v.boardBounds();
        check(shapes.values().stream().allMatch(e -> contains(b, e.getBounds2D())), "every piece is inside the board");
        List<Ellipse2D> list = new ArrayList<>(shapes.values());
        check(noOverlapCircles(list), "pieces never cover each other, even two on one square");
        check(v.pieceAt(center(shapes.get(green.getPiece(3)))) == green.getPiece(3), "a piece can be found where it is drawn");
    }

    private static void finishedPiecesStayClear() {
        List<Player> ps = players(4);
        for (Player p : ps) {
            p.getPiece(1).enterBoard();
            p.getPiece(1).reachHome();
            p.getPiece(2).enterBoard();
            p.getPiece(2).reachHome();
            p.getPiece(3).enterBoard();
            p.getPiece(3).moveTo(56);
        }
        BoardView v = view(700, 700, ps);
        Map<Piece, Ellipse2D> shapes = v.pieceShapes();
        List<Ellipse2D> distinct = new ArrayList<>();
        for (Ellipse2D e : shapes.values()) {
            if (!distinct.contains(e)) {
                distinct.add(e);
            }
        }
        check(noOverlapCircles(distinct), "finished pieces don't cover pieces on the last lane square");
        boolean inOwn = ps.stream().allMatch(p -> v.finishTriangle(p.getColor()).contains(center(shapes.get(p.getPiece(1))))
                && v.finishTriangle(p.getColor()).contains(center(shapes.get(p.getPiece(2)))));
        check(inOwn, "finished pieces are drawn in their own color's triangle");
    }

    private static void clickPicksOnlySelectablePieces() {
        List<Player> ps = players(2);
        BoardView v = view(700, 700, ps);
        List<Piece> clicked = new ArrayList<>();
        v.onPieceClicked(clicked::add);
        Piece mine = ps.get(0).getPiece(2);
        Piece other = ps.get(1).getPiece(1);
        v.setSelectable(Set.of(mine));
        click(v, center(v.pieceShapes().get(other)));
        check(clicked.isEmpty(), "clicking a piece that can't move does nothing");
        click(v, center(v.pieceShapes().get(mine)));
        check(clicked.equals(List.of(mine)), "clicking a piece that can move reports it");
        click(v, new Point(2, 2));
        check(clicked.size() == 1, "clicking empty space does nothing");
    }

    private static void screenFits(int w, int h) {
        GamePanel panel = new GamePanel();
        Board board = BoardFactory.create(Difficulty.EASY, new Random(3));
        panel.showGame(board, players(4), Difficulty.EASY);
        panel.setSize(w, h);
        layoutAll(panel);
        String size = " (" + w + "x" + h + ")";
        Rectangle boardRect = panel.getBoardView().getBounds();
        Rectangle sideRect = panel.getSidePanel().getBounds();
        Rectangle window = new Rectangle(0, 0, w, h);
        check(window.contains(boardRect) && window.contains(sideRect), "board and panel fit in the window" + size);
        check(!boardRect.intersects(sideRect), "board and panel don't overlap" + size);
        check(boardRect.width == boardRect.height && boardRect.width >= 400, "board is square and big enough" + size);
        boolean childrenInside = true;
        for (Component c : panel.getSidePanel().getComponents()) {
            Rectangle r = c.getBounds();
            if (r.y < 0 || r.y + r.height > sideRect.height || r.x + r.width > sideRect.width) {
                childrenInside = false;
            }
        }
        check(childrenInside, "nothing in the panel is cut off" + size);
    }

    private static BoardView view(int w, int h, List<Player> players) {
        BoardView v = new BoardView();
        v.setSize(w, h);
        v.setBoard(BoardFactory.create(Difficulty.EASY, new Random(11)), players);
        return v;
    }

    private static Board boardOf(BoardView v) {
        return v.getBoard();
    }

    private static List<Player> players(int n) {
        String[] names = {"Mor", "Noy", "Safa", "Muhammed"};
        PlayerColor[] colors = PlayerColor.values();
        List<Player> ps = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ps.add(new Player(names[i], colors[i]));
        }
        return ps;
    }

    private static boolean contains(Rectangle2D outer, Rectangle2D inner) {
        return inner.getMinX() >= outer.getMinX() - EPS && inner.getMinY() >= outer.getMinY() - EPS
                && inner.getMaxX() <= outer.getMaxX() + EPS && inner.getMaxY() <= outer.getMaxY() + EPS;
    }

    private static boolean noOverlap(List<Rectangle2D> rects) {
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                Rectangle2D x = rects.get(i).createIntersection(rects.get(j));
                if (x.getWidth() > EPS && x.getHeight() > EPS) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean noOverlapCircles(List<Ellipse2D> circles) {
        for (int i = 0; i < circles.size(); i++) {
            for (int j = i + 1; j < circles.size(); j++) {
                Ellipse2D a = circles.get(i);
                Ellipse2D b = circles.get(j);
                double dist = Point2D.distance(a.getCenterX(), a.getCenterY(), b.getCenterX(), b.getCenterY());
                if (dist < (a.getWidth() + b.getWidth()) / 2 - EPS) {
                    return false;
                }
            }
        }
        return true;
    }

    private static Point center(Ellipse2D e) {
        return new Point((int) Math.round(e.getCenterX()), (int) Math.round(e.getCenterY()));
    }

    private static void click(Component c, Point p) {
        MouseEvent e = new MouseEvent(c, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0,
                p.x, p.y, 1, false, MouseEvent.BUTTON1);
        for (var l : c.getMouseListeners()) {
            l.mouseClicked(e);
        }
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
