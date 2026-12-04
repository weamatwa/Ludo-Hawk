package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.Board;
import Model.BoardFactory;
import Model.Cell;
import Model.Difficulty;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Square;
import Model.SquareType;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import javax.swing.AbstractButton;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * T2.9: the board screen draws the Medium (17x17) and Hard (19x19) boards as well as Easy (FR-01, FR-05, NFR-07,
 * NFR-08). Everything is checked on the component's geometry or an off-screen image, so no window is needed.
 */
class BigBoardViewTest {

    private static final double EPS = 0.01;
    private static final int[][] SIZES = {{420, 420}, {700, 700}, {1000, 640}, {600, 900}, {1200, 1200}};

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("the grid comes from the board: 15, 17 or 19 cells, and the outer ring touches the board's edges")
    void gridFollowsTheBoard(Difficulty level) {
        BoardView v = view(level, 700, 700, players(4));
        int grid = v.getBoard().getGridSize();
        assertEquals(switch (level) { case EASY -> 15; case MEDIUM -> 17; case HARD -> 19; }, grid);
        assertEquals(grid, v.gridSize());
        Rectangle2D b = v.boardBounds();
        assertEquals(b.getWidth(), v.cellSize() * grid, EPS);
        Rectangle2D first = v.cellBounds(new Cell(0, 0));
        Rectangle2D last = v.cellBounds(new Cell(grid - 1, grid - 1));
        assertEquals(b.getMinX(), first.getMinX(), EPS);
        assertEquals(b.getMinY(), first.getMinY(), EPS);
        assertEquals(b.getMaxX(), last.getMaxX(), EPS);
        assertEquals(b.getMaxY(), last.getMaxY(), EPS);
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("at every size, every track and lane square is inside the board and no two overlap")
    void squaresFitAndDontOverlap(Difficulty level) {
        for (int[] s : SIZES) {
            BoardView v = view(level, s[0], s[1], players(4));
            String size = level + " " + s[0] + "x" + s[1];
            Rectangle2D b = v.boardBounds();
            assertEquals(b.getWidth(), b.getHeight(), EPS, size + ": board stays square");
            assertTrue(b.getWidth() <= Math.min(s[0], s[1]), size + ": board fits");
            assertEquals(s[0] / 2.0, b.getCenterX(), 1, size + ": centred");
            assertEquals(s[1] / 2.0, b.getCenterY(), 1, size + ": centred");
            List<Rectangle2D> cells = trackAndLaneCells(v);
            assertEquals(v.getBoard().getTrackLength() + 4 * Board.LANE_LENGTH, cells.size());
            assertTrue(cells.stream().allMatch(r -> contains(b, r)), size + ": every square inside the board");
            assertTrue(noOverlap(cells), size + ": no two squares overlap");
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("castles and the finish area sit inside the rings and never cover a track or lane square")
    void castlesAndCenterAreClearOfTheTrack(Difficulty level) {
        BoardView v = view(level, 760, 760, players(4));
        Board board = v.getBoard();
        int grid = board.getGridSize();
        List<Rectangle2D> cells = trackAndLaneCells(v);
        Rectangle2D center = v.centerBounds();
        Cell finish = board.getFinish();
        assertEquals(new Cell(grid / 2, grid / 2), finish, "the finish is the middle cell");
        Rectangle2D fin = v.cellBounds(finish);
        assertEquals(v.boardBounds().getCenterX(), fin.getCenterX(), EPS);
        assertEquals(v.boardBounds().getCenterY(), fin.getCenterY(), EPS);
        assertEquals(v.boardBounds().getCenterX(), center.getCenterX(), EPS, "finish area is in the middle");
        for (Rectangle2D r : cells) {
            assertFalse(overlaps(center, r), level + ": a square is drawn inside the finish area");
        }
        for (PlayerColor c : PlayerColor.values()) {
            Cell corner = v.castleCorner(c);
            assertTrue(corner.row() >= 0 && corner.col() >= 0 && corner.row() + 6 <= grid && corner.col() + 6 <= grid,
                    level + " " + c + ": castle on the board");
            Rectangle2D castle = new Rectangle2D.Double(v.cellBounds(corner).getX(), v.cellBounds(corner).getY(),
                    6 * v.cellSize(), 6 * v.cellSize());
            for (Rectangle2D r : cells) {
                assertFalse(overlaps(castle, r), level + " " + c + ": the castle covers a square");
            }
            assertTrue(castle.contains(v.castleSlot(c, 0)) && castle.contains(v.castleSlot(c, 3)),
                    level + " " + c + ": parking spots in the castle");
            Cell start = board.getStartSquare(c).getCell();
            double dist = Math.max(Math.abs(start.row() - (corner.row() + 2.5)), Math.abs(start.col() - (corner.col() + 2.5)));
            assertTrue(dist <= 3.5 + board.getRingCount() - 1, level + " " + c + ": the start square is next to its castle");
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("a piece on any step of its route is drawn on that step's square, and the mouse finds it there")
    void everyStepIsDrawnWhereTheModelSays(Difficulty level) {
        for (PlayerColor c : PlayerColor.values()) {
            List<Player> ps = players(4);
            Player p = ps.get(c.ordinal());
            Piece piece = p.getPiece(1);
            piece.enterBoard();
            BoardView v = view(level, 760, 760, ps);
            Board board = v.getBoard();
            for (int step = 0; step <= board.lastLaneStep(c); step++) {
                piece.moveTo(step);
                Ellipse2D shape = v.pieceShapes().get(piece);
                Rectangle2D cell = v.cellBounds(board.cellAt(c, step));
                assertTrue(cell.contains(shape.getCenterX(), shape.getCenterY()), level + " " + c + " step " + step);
                assertSame(piece, v.pieceAt(center(shape)), level + " " + c + " step " + step + ": found by the mouse");
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("the finish is 56 / 115 / 187: the step before is drawn on the last lane square, a finished piece in its own triangle")
    void finishPositions(Difficulty level) {
        int expected = switch (level) { case EASY -> 56; case MEDIUM -> 115; case HARD -> 187; };
        for (PlayerColor c : PlayerColor.values()) {
            List<Player> ps = players(4);
            Player p = ps.get(c.ordinal());
            BoardView v = view(level, 760, 760, ps);
            Board board = v.getBoard();
            assertEquals(expected, board.stepsToFinish(c), level + " " + c);
            Piece lane = p.getPiece(1);
            lane.enterBoard();
            lane.moveTo(expected - 1);
            Piece home = p.getPiece(2);
            home.enterBoard();
            home.moveTo(expected);
            home.reachHome();
            Ellipse2D laneShape = v.pieceShapes().get(lane);
            assertTrue(v.cellBounds(board.getLane(c).get(Board.LANE_LENGTH - 1))
                    .contains(laneShape.getCenterX(), laneShape.getCenterY()), level + " " + c + ": on the last lane square");
            assertFalse(overlaps(v.centerBounds(), laneShape.getBounds2D()),
                    level + " " + c + ": a piece one step short isn't drawn in the finish area");
            Ellipse2D homeShape = v.pieceShapes().get(home);
            assertTrue(insideTriangle(v, c, homeShape), level + " " + c + ": finished piece fully inside its own triangle");
            for (PlayerColor other : PlayerColor.values()) {
                if (other != c) {
                    assertFalse(v.finishTriangle(other).contains(homeShape.getCenterX(), homeShape.getCenterY()));
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(value = Difficulty.class, names = {"MEDIUM", "HARD"})
    @DisplayName("all 16 pieces finished on a big board: four per triangle, none overlapping")
    void allFinished(Difficulty level) {
        List<Player> ps = players(4);
        BoardView v = view(level, 700, 700, ps);
        for (Player p : ps) {
            for (Piece x : p.getPieces()) {
                x.enterBoard();
                x.moveTo(v.getBoard().stepsToFinish(p.getColor()));
                x.reachHome();
            }
        }
        List<Ellipse2D> all = new ArrayList<>(v.pieceShapes().values());
        assertEquals(16, all.size());
        assertTrue(noOverlapCircles(all));
        for (Player p : ps) {
            for (Piece x : p.getPieces()) {
                assertTrue(insideTriangle(v, p.getColor(), v.pieceShapes().get(x)), level + " " + x);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(value = Difficulty.class, names = {"MEDIUM", "HARD"})
    @DisplayName("clicking works on a big board: only a selectable piece is reported, on the outer ring too")
    void clicksOnBigBoards(Difficulty level) {
        List<Player> ps = players(4);
        Piece mine = ps.get(0).getPiece(1);
        mine.enterBoard();
        Piece other = ps.get(1).getPiece(1);
        other.enterBoard();
        BoardView v = view(level, 760, 760, ps);
        assertEquals(level.ordinal(), v.getBoard().squareAt(PlayerColor.GREEN, 0).getRing(), "start is on the outer ring");
        List<Piece> clicked = new ArrayList<>();
        v.onPieceClicked(clicked::add);
        v.setSelectable(Set.of(mine));
        click(v, center(v.pieceShapes().get(other)));
        assertTrue(clicked.isEmpty(), "a piece that can't move does nothing");
        click(v, center(v.pieceShapes().get(mine)));
        assertEquals(List.of(mine), clicked);
        Piece inCastle = ps.get(0).getPiece(2);
        v.setSelectable(Set.of(inCastle));
        click(v, center(v.pieceShapes().get(inCastle)));
        assertEquals(List.of(mine, inCastle), clicked, "a piece in a castle can be clicked");
    }

    @ParameterizedTest
    @EnumSource(value = Difficulty.class, names = {"MEDIUM", "HARD"})
    @DisplayName("the landing hint and the walk use the big board's squares")
    void hintAndWalk(Difficulty level) {
        List<Player> ps = players(2);
        Piece piece = ps.get(0).getPiece(1);
        piece.enterBoard();
        piece.moveTo(30);
        BoardView v = view(level, 760, 760, ps);
        Board b = v.getBoard();
        Cell target = b.cellAt(PlayerColor.GREEN, 36);
        v.setSelectable(Set.of(piece));
        v.setTargets(Map.of(piece, target));
        v.setHovered(piece);
        Point2D ring = v.getShownTargetCenter();
        Rectangle2D r = v.cellBounds(target);
        assertEquals(r.getCenterX(), ring.getX(), EPS);
        assertEquals(r.getCenterY(), ring.getY(), EPS);

        List<Cell> path = b.path(PlayerColor.GREEN, 30, 36);
        v.animateMove(piece, path, 60_000, () -> { });
        Ellipse2D first = v.pieceShapes().get(piece);
        assertTrue(v.cellBounds(path.get(0)).contains(first.getCenterX(), first.getCenterY()));
        v.animateMove(piece, List.of(), 0, () -> { });
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("every arrow points at an adjacent square: the next ring in, or the first lane square for the last arrow")
    void arrowsPointInward(Difficulty level) {
        BoardView v = view(level, 700, 700, players(4));
        Board b = v.getBoard();
        for (PlayerColor c : PlayerColor.values()) {
            List<Square> arrows = b.getArrowSquares(c);
            assertEquals(b.getRingCount(), arrows.size());
            for (int i = 0; i < arrows.size(); i++) {
                Square a = arrows.get(i);
                Cell to = v.arrowTarget(a);
                int dr = Math.abs(to.row() - a.getCell().row());
                int dc = Math.abs(to.col() - a.getCell().col());
                assertEquals(1, dr + dc, level + " " + c + " arrow " + i + " points at a neighbour");
                if (i == arrows.size() - 1) {
                    assertEquals(b.getLane(c).get(0), to, level + " " + c + ": last arrow into the lane");
                } else {
                    Square next = squareOn(b, to);
                    assertNotNull(next, level + " " + c + " arrow " + i + " points at a track square");
                    assertEquals(a.getRing() - 1, next.getRing(), level + " " + c + " arrow " + i + " points one ring in");
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(value = Difficulty.class, names = {"MEDIUM", "HARD"})
    @DisplayName("question and surprise squares get a symbol, not only a color (FR-05, NFR-08)")
    void specialSquaresAreMarked(Difficulty level) {
        BoardView v = view(level, 760, 760, players(4));
        BufferedImage img = paint(v, 760, 760);
        int questions = 0;
        int surprises = 0;
        for (Square sq : v.getBoard().getTrack()) {
            Rectangle2D r = v.cellBounds(sq.getCell());
            int ink = darkPixels(img, r);
            if (sq.getType() == SquareType.QUESTION) {
                questions++;
                assertTrue(ink > 20, level + " " + sq + ": question square has its ? drawn (" + ink + ")");
            } else if (sq.getType() == SquareType.SURPRISE) {
                surprises++;
                assertTrue(ink > 20, level + " " + sq + ": surprise square has its gift drawn (" + ink + ")");
            } else if (sq.getType() == SquareType.NORMAL) {
                assertEquals(0, ink, level + " " + sq + ": a plain square stays empty");
            }
        }
        Board b = v.getBoard();
        assertEquals(3 * b.getQuestionsPerLevel(), questions);
        assertEquals(b.getSurpriseCount(), surprises);
    }

    @Test
    @DisplayName("the three question levels look different: 1, 2 or 3 dots under the ?, on the level's color")
    void questionLevelsDiffer() {
        Board b = BoardFactory.create(Difficulty.HARD, new Random(11));
        BoardView v = new BoardView();
        v.setSize(760, 760);
        v.setBoard(b, players(4));
        BufferedImage img = paint(v, 760, 760);
        int[] dotsInk = new int[3];
        for (Square sq : b.getTrack()) {
            if (sq.getType() == SquareType.QUESTION) {
                Rectangle2D r = v.cellBounds(sq.getCell());
                Rectangle2D bottom = new Rectangle2D.Double(r.getX() + 2, r.getY() + r.getHeight() * 0.74,
                        r.getWidth() - 4, r.getHeight() * 0.18);
                int ink = inkPixels(img, bottom, BoardView.questionInk(sq.getQuestionLevel()));
                int lvl = sq.getQuestionLevel().ordinal();
                if (dotsInk[lvl] == 0) {
                    dotsInk[lvl] = ink;
                } else {
                    assertEquals(dotsInk[lvl], ink, 6, "same level, same mark");
                }
            }
        }
        assertTrue(dotsInk[0] > 0 && dotsInk[0] < dotsInk[1] && dotsInk[1] < dotsInk[2],
                "easy < medium < hard dots: " + java.util.Arrays.toString(dotsInk));
    }

    @ParameterizedTest
    @EnumSource(value = Difficulty.class, names = {"MEDIUM", "HARD"})
    @DisplayName("the tooltip names the square under the mouse")
    void tooltips(Difficulty level) {
        BoardView v = view(level, 760, 760, players(4));
        for (Square sq : v.getBoard().getTrack()) {
            Rectangle2D r = v.cellBounds(sq.getCell());
            Point p = new Point((int) r.getCenterX(), (int) r.getCenterY());
            assertSame(sq, v.squareAt(p));
            String tip = v.getToolTipText(new MouseEvent(v, MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false));
            switch (sq.getType()) {
                case QUESTION -> assertEquals("Question square, " + sq.getQuestionLevel().getCsvName() + " question", tip);
                case SURPRISE -> assertEquals("Surprise square", tip);
                case PROTECTED -> assertEquals("Protected square", tip);
                case START -> assertTrue(tip.startsWith("Start square, "));
                case ARROW -> assertTrue(tip.startsWith("Arrow, "));
                default -> assertNull(tip);
            }
        }
        Rectangle2D castle = v.cellBounds(v.castleCorner(PlayerColor.GREEN));
        assertNull(v.squareAt(new Point((int) castle.getCenterX() + 30, (int) castle.getCenterY() + 30)));
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("resizing the same view redraws the board to the new size (NFR-07)")
    void resizing(Difficulty level) {
        List<Player> ps = players(4);
        Piece p = ps.get(2).getPiece(1);
        p.enterBoard();
        p.moveTo(17);
        BoardView v = view(level, 420, 420, ps);
        for (int[] s : SIZES) {
            v.setSize(s[0], s[1]);
            double expectedCell = (Math.min(s[0], s[1]) - 24) / (double) v.gridSize();
            assertEquals(expectedCell, v.cellSize(), EPS, level + " " + s[0] + "x" + s[1]);
            Ellipse2D shape = v.pieceShapes().get(p);
            assertTrue(v.cellBounds(v.getBoard().cellAt(PlayerColor.BLUE, 17)).contains(shape.getCenterX(), shape.getCenterY()));
            assertTrue(contains(v.boardBounds(), shape.getBounds2D()));
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("game screen at 1366x768 and larger: the whole board shows, nothing overlaps, squares stay readable (NFR-07)")
    void gameScreenAt1366x768(Difficulty level) {
        // 1366x768 screen; a maximised window on Windows leaves about 1366x705 for the content
        int[][] windows = {{1366, 705}, {1366, 768}, {1000, 700}, {1920, 1080}};
        for (int[] w : windows) {
            GamePanel panel = new GamePanel();
            Board board = BoardFactory.create(level, new Random(3));
            panel.showGame(board, players(4), level);
            panel.setSize(w[0], w[1]);
            layoutAll(panel);
            String size = level + " " + w[0] + "x" + w[1];
            Rectangle boardRect = panel.getBoardView().getBounds();
            Rectangle sideRect = panel.getSidePanel().getBounds();
            Rectangle window = new Rectangle(0, 0, w[0], w[1]);
            assertTrue(window.contains(boardRect) && window.contains(sideRect), size + ": fits in the window");
            assertFalse(boardRect.intersects(sideRect), size + ": board and panel don't overlap");
            BoardView v = panel.getBoardView();
            assertTrue(contains(new Rectangle2D.Double(0, 0, boardRect.width, boardRect.height), v.boardBounds()), size);
            assertTrue(v.cellSize() >= 20, size + ": squares at least 20 px (" + v.cellSize() + ")");
        }
    }

    @Test
    @DisplayName("setup offers all three levels (FR-01) and the chosen one reaches the game")
    void setupOffersAllLevels() {
        SetupPanel setup = new SetupPanel();
        for (Difficulty level : Difficulty.values()) {
            AbstractButton button = findButton(setup, level.toString());
            assertNotNull(button, level + " button");
            assertTrue(button.isEnabled(), level + " can be picked");
            button.doClick();
            assertEquals(level, setup.getDifficulty());
        }
    }

    // ---- helpers

    private static BoardView view(Difficulty level, int w, int h, List<Player> players) {
        BoardView v = new BoardView();
        v.setSize(w, h);
        v.setBoard(BoardFactory.create(level, new Random(11)), players);
        return v;
    }

    private static List<Player> players(int n) {
        String[] names = {"Mor", "Noy", "Safa", "Muhammed"};
        List<Player> ps = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ps.add(new Player(names[i], PlayerColor.values()[i]));
        }
        return ps;
    }

    private static List<Rectangle2D> trackAndLaneCells(BoardView v) {
        List<Rectangle2D> cells = new ArrayList<>();
        for (Square sq : v.getBoard().getTrack()) {
            cells.add(v.cellBounds(sq.getCell()));
        }
        for (PlayerColor c : PlayerColor.values()) {
            for (Cell cell : v.getBoard().getLane(c)) {
                cells.add(v.cellBounds(cell));
            }
        }
        return cells;
    }

    private static Square squareOn(Board b, Cell cell) {
        for (Square sq : b.getTrack()) {
            if (sq.getCell().equals(cell)) {
                return sq;
            }
        }
        return null;
    }

    private static BufferedImage paint(BoardView v, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = img.createGraphics();
        v.paint(g);
        g.dispose();
        return img;
    }

    /** Pixels clearly darker than a square's light fill, inside a rectangle kept clear of its outline. */
    private static int darkPixels(BufferedImage img, Rectangle2D r) {
        return darkPixels(img, r, 3);
    }

    /** Pixels drawn in the mark's own ink: question squares now have a colored fill, so "dark" no longer means ink. */
    private static int inkPixels(BufferedImage img, Rectangle2D r, Color ink) {
        int count = 0;
        for (int y = (int) Math.ceil(r.getMinY()); y < (int) r.getMaxY(); y++) {
            for (int x = (int) Math.ceil(r.getMinX()); x < (int) r.getMaxX(); x++) {
                Color c = new Color(img.getRGB(x, y));
                int d = Math.abs(c.getRed() - ink.getRed()) + Math.abs(c.getGreen() - ink.getGreen())
                        + Math.abs(c.getBlue() - ink.getBlue());
                if (d < 90) {
                    count++;
                }
            }
        }
        return count;
    }

    private static int darkPixels(BufferedImage img, Rectangle2D r, int inset) {
        int count = 0;
        for (int y = (int) Math.ceil(r.getMinY() + inset); y < (int) r.getMaxY() - inset; y++) {
            for (int x = (int) Math.ceil(r.getMinX() + inset); x < (int) r.getMaxX() - inset; x++) {
                Color c = new Color(img.getRGB(x, y));
                if (c.getRed() + c.getGreen() + c.getBlue() < 450) {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean insideTriangle(BoardView v, PlayerColor color, Ellipse2D e) {
        java.awt.geom.Path2D t = v.finishTriangle(color);
        double r = e.getWidth() / 2;
        if (!t.contains(e.getCenterX(), e.getCenterY())) {
            return false;
        }
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            if (!t.contains(e.getCenterX() + Math.cos(a) * r * 0.999, e.getCenterY() + Math.sin(a) * r * 0.999)) {
                return false;
            }
        }
        return true;
    }

    private static boolean contains(Rectangle2D outer, Rectangle2D inner) {
        return inner.getMinX() >= outer.getMinX() - EPS && inner.getMinY() >= outer.getMinY() - EPS
                && inner.getMaxX() <= outer.getMaxX() + EPS && inner.getMaxY() <= outer.getMaxY() + EPS;
    }

    private static boolean overlaps(Rectangle2D a, Rectangle2D b) {
        Rectangle2D x = a.createIntersection(b);
        return x.getWidth() > EPS && x.getHeight() > EPS;
    }

    private static boolean noOverlap(List<Rectangle2D> rects) {
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                if (overlaps(rects.get(i), rects.get(j))) {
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

    private static AbstractButton findButton(Container c, String text) {
        for (Component child : c.getComponents()) {
            if (child instanceof AbstractButton b && text.equals(b.getText())) {
                return b;
            }
            if (child instanceof Container k) {
                AbstractButton found = findButton(k, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
