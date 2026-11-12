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

        section("finish area: each color in its own triangle");
        for (PlayerColor c : PlayerColor.values()) {
            for (int home = 1; home <= 4; home++) {
                finishedPiecesInOwnTriangle(c, home);
            }
        }
        allColorsFinishedAtOnce();
        int[][] boards = {{668, 668}, {736, 736}, {1048, 1048}};
        for (int[] b : boards) {
            finishAreaAtSize(b[0], b[1]);
        }
        landingHintPointsAtTheTriangle();
        walkEndsInTheTriangle();
        centerCircleIsGone();

        section("game screen layout");
        int[][] windows = {{984, 661}, {1000, 700}, {1366, 768}, {1920, 1080}, {1100, 950}, {1280, 1024}};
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
        boolean inOwn = ps.stream().allMatch(p -> insideTriangle(v, p.getColor(), shapes.get(p.getPiece(1)))
                && insideTriangle(v, p.getColor(), shapes.get(p.getPiece(2))));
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

    private static void finishedPiecesInOwnTriangle(PlayerColor color, int home) {
        List<Player> ps = players(4);
        Player p = ps.stream().filter(x -> x.getColor() == color).findFirst().orElseThrow();
        for (int i = 1; i <= home; i++) {
            p.getPiece(i).enterBoard();
            p.getPiece(i).moveTo(57);
            p.getPiece(i).reachHome();
        }
        if (home < 4) {
            p.getPiece(4).enterBoard();
            p.getPiece(4).moveTo(56);
        }
        BoardView v = view(700, 700, ps);
        Map<Piece, Ellipse2D> shapes = v.pieceShapes();
        List<Ellipse2D> finished = new ArrayList<>();
        boolean inside = true;
        for (Piece x : p.getPieces()) {
            if (x.isHome()) {
                finished.add(shapes.get(x));
                if (!insideTriangle(v, color, shapes.get(x))) {
                    inside = false;
                }
            }
        }
        List<Ellipse2D> withLane = new ArrayList<>(finished);
        if (home < 4) {
            withLane.add(shapes.get(p.getPiece(4)));
        }
        String what = color + " with " + home + " home";
        check(finished.size() == home && inside, what + ": every finished piece sits fully inside its own triangle");
        check(noOverlapCircles(withLane), what + ": no overlap with each other or the piece on the last lane square");
        boolean clearOfOthers = true;
        for (PlayerColor other : PlayerColor.values()) {
            if (other != color) {
                for (Ellipse2D e : finished) {
                    if (v.finishTriangle(other).contains(e.getCenterX(), e.getCenterY())) {
                        clearOfOthers = false;
                    }
                }
            }
        }
        check(clearOfOthers, what + ": nothing lands in another color's triangle");
    }

    private static void allColorsFinishedAtOnce() {
        List<Player> ps = players(4);
        for (Player p : ps) {
            for (int i = 1; i <= 3; i++) {
                p.getPiece(i).enterBoard();
                p.getPiece(i).moveTo(57);
                p.getPiece(i).reachHome();
            }
            p.getPiece(4).enterBoard();
            p.getPiece(4).moveTo(56);
        }
        BoardView v = view(700, 700, ps);
        List<Ellipse2D> all = new ArrayList<>(v.pieceShapes().values());
        check(all.size() == 16 && noOverlapCircles(all), "3 finished + 1 on the last lane square for all 4 colors: nothing overlaps");
        List<Player> full = players(4);
        for (Player p : full) {
            for (Piece x : p.getPieces()) {
                x.enterBoard();
                x.moveTo(57);
                x.reachHome();
            }
        }
        BoardView w = view(700, 700, full);
        boolean ok = noOverlapCircles(new ArrayList<>(w.pieceShapes().values()));
        for (Player p : full) {
            for (Piece x : p.getPieces()) {
                ok &= insideTriangle(w, p.getColor(), w.pieceShapes().get(x));
            }
        }
        check(ok, "all 16 pieces finished: four per triangle, each in its own, none overlapping");
    }

    private static void finishAreaAtSize(int w, int h) {
        List<Player> ps = players(4);
        for (Player p : ps) {
            for (Piece x : p.getPieces()) {
                x.enterBoard();
                x.moveTo(57);
                x.reachHome();
            }
        }
        BoardView v = view(w, h, ps);
        boolean ok = noOverlapCircles(new ArrayList<>(v.pieceShapes().values()));
        for (Player p : ps) {
            for (Piece x : p.getPieces()) {
                ok &= insideTriangle(v, p.getColor(), v.pieceShapes().get(x));
            }
        }
        check(ok, "board " + w + "x" + h + ": finished pieces stay inside their triangles");
    }

    private static void landingHintPointsAtTheTriangle() {
        List<Player> ps = players(2);
        Player green = ps.get(0);
        green.getPiece(1).enterBoard();
        green.getPiece(1).moveTo(57);
        green.getPiece(1).reachHome();
        Piece next = green.getPiece(2);
        next.enterBoard();
        next.moveTo(54);
        BoardView v = view(700, 700, ps);
        v.setSelectable(java.util.Set.of(next));
        v.setTargets(Map.of(next, v.getBoard().getFinish()));
        v.setHovered(next);
        Point2D ring = v.getShownTargetCenter();
        check(ring != null && ring.distance(v.finishSlot(PlayerColor.GREEN, 1)) < 0.01,
                "the landing hint for the finish points at the next free spot in the green triangle");
        check(ring != null && v.finishTriangle(PlayerColor.GREEN).contains(ring), "inside the green triangle");
    }

    private static void walkEndsInTheTriangle() {
        List<Player> ps = players(2);
        Player yellow = ps.get(1);
        Piece piece = yellow.getPiece(3);
        piece.enterBoard();
        piece.moveTo(57);
        piece.reachHome();
        BoardView v = view(700, 700, ps);
        Board b = v.getBoard();
        v.animateMove(piece, List.of(b.cellAt(PlayerColor.YELLOW, 56), b.getFinish()), 60_000, () -> { });
        Ellipse2D first = v.pieceShapes().get(piece);
        Rectangle2D laneEnd = v.cellBounds(b.cellAt(PlayerColor.YELLOW, 56));
        check(laneEnd.contains(first.getCenterX(), first.getCenterY()), "the walk starts on the last lane square");
        v.animateMove(piece, List.of(b.getFinish(), b.getFinish()), 60_000, () -> { });
        Ellipse2D last = v.pieceShapes().get(piece);
        check(insideTriangle(v, PlayerColor.YELLOW, last), "and its last step lands in the yellow triangle, not the middle");
        v.animateMove(piece, List.of(), 0, () -> { });
    }

    private static void centerCircleIsGone() {
        BoardView v = view(700, 700, players(4));
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(700, 700, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = img.createGraphics();
        v.paint(g);
        g.dispose();
        Rectangle2D finish = v.cellBounds(v.getBoard().getFinish());
        int x = (int) (finish.getCenterX() + finish.getWidth() * 0.3);
        int y = (int) finish.getCenterY();
        java.awt.Color seen = new java.awt.Color(img.getRGB(x, y));
        check(!seen.equals(java.awt.Color.WHITE), "the big white circle is gone, the triangles show right up to the middle");
    }

    /** Fully inside: the centre is in the triangle and the circle doesn't cross any of its sides. */
    private static boolean insideTriangle(BoardView v, PlayerColor color, Ellipse2D e) {
        if (e == null) {
            return false;
        }
        java.awt.geom.Path2D t = v.finishTriangle(color);
        if (!t.contains(e.getCenterX(), e.getCenterY())) {
            return false;
        }
        double r = e.getWidth() / 2;
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            if (!t.contains(e.getCenterX() + Math.cos(a) * r * 0.999, e.getCenterY() + Math.sin(a) * r * 0.999)) {
                return false;
            }
        }
        return true;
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
