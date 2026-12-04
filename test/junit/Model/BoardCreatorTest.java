package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** T2.2: every level gets its own board creator (Factory Method), and the boards have the shape of FR-04 and FR-17. */
@DisplayName("Boards by level (FR-04, FR-17)")
class BoardCreatorTest {

    private static Board board(Difficulty level) {
        return BoardFactory.create(level, new Random(1));
    }

    private static boolean nextTo(Cell a, Cell b) {
        return Math.abs(a.row() - b.row()) + Math.abs(a.col() - b.col()) == 1;
    }

    /** One square on, straight or corner to corner. The cross turns corner to corner at its 4 inner corners. */
    private static boolean touches(Cell a, Cell b) {
        return Math.max(Math.abs(a.row() - b.row()), Math.abs(a.col() - b.col())) == 1;
    }

    /** A step along a ring: straight, except corner to corner at the inner corners of the cross (ring 0). */
    private static boolean stepAlong(int ring, Cell a, Cell b) {
        return ring == 0 ? touches(a, b) : nextTo(a, b);
    }

    // ---- Factory Method ----

    @Test
    @DisplayName("each level has its own creator")
    void eachLevelHasItsOwnCreator() {
        assertInstanceOf(EasyBoardCreator.class, BoardFactory.creatorFor(Difficulty.EASY));
        assertInstanceOf(MediumBoardCreator.class, BoardFactory.creatorFor(Difficulty.MEDIUM));
        assertInstanceOf(HardBoardCreator.class, BoardFactory.creatorFor(Difficulty.HARD));
    }

    @Test
    @DisplayName("each creator's factory method makes its own kind of board")
    void eachCreatorMakesItsOwnBoardClass() {
        assertInstanceOf(EasyBoard.class, new EasyBoardCreator().createBoard());
        assertInstanceOf(MediumBoard.class, new MediumBoardCreator().createBoard());
        assertInstanceOf(HardBoard.class, new HardBoardCreator().createBoard());
    }

    @ParameterizedTest(name = "{0} gives a {1}")
    @CsvSource({"EASY, EasyBoard", "MEDIUM, MediumBoard", "HARD, HardBoard"})
    @DisplayName("the game gets the level's board class through BoardFactory, seen only as a Board")
    void factoryGivesTheLevelsBoardClass(Difficulty level, String boardClass) {
        Board viaCreator = BoardFactory.creatorFor(level).newBoard(new Random(1));
        Board viaFactory = BoardFactory.create(level, new Random(1));
        assertEquals(boardClass, viaCreator.getClass().getSimpleName());
        assertEquals(boardClass, viaFactory.getClass().getSimpleName());
    }

    @ParameterizedTest(name = "{0} gives a {1}")
    @CsvSource({"EASY, EasyBoard", "MEDIUM, MediumBoard", "HARD, HardBoard"})
    @DisplayName("T2.2: Game.start() builds the board of the level's creator, a new one every game")
    void gameStartUsesTheLevelsCreator(Difficulty level, String boardClass) {
        List<Player> players = List.of(new Player("Mor", PlayerColor.GREEN), new Player("Noy", PlayerColor.YELLOW));
        Game g = new Game(level, players, java.time.Clock.systemUTC(), new Random(1));
        g.start();
        Board first = g.getBoard();
        assertEquals(BoardFactory.creatorFor(level).newBoard(new Random(1)).getClass(), first.getClass());
        assertEquals(boardClass, first.getClass().getSimpleName());
        assertEquals(level, first.getDifficulty());
        g.start();
        assertNotSame(first, g.getBoard(), "every start builds a new board");
        assertEquals(first.getClass(), g.getBoard().getClass());
    }

    @ParameterizedTest(name = "{0}: {1} protected, {2} questions of each level, {3} surprises")
    @CsvSource({"EASY, 4, 0, 0", "MEDIUM, 8, 2, 2", "HARD, 12, 3, 3"})
    @DisplayName("each board class gives its level's special-square quota from the SRS table")
    void boardsKnowTheirQuota(Difficulty level, int protectedCount, int perLevel, int surprises) {
        Board b = BoardFactory.creatorFor(level).createBoard();
        assertEquals(protectedCount, b.getProtectedCount());
        assertEquals(perLevel, b.getQuestionsPerLevel());
        assertEquals(surprises, b.getSurpriseCount());
    }

    @Test
    @DisplayName("the factory method makes a board without special squares; newBoard draws them once")
    void specialsAreDrawnByNewBoardOnly() {
        Board fresh = new MediumBoardCreator().createBoard();
        assertTrue(fresh.getTrack().stream()
                .allMatch(s -> s.isNormal() || s.getType() == SquareType.START || s.getType() == SquareType.ARROW));
        fresh.drawSpecialSquares(new Random(1));
        assertThrows(IllegalStateException.class, () -> fresh.drawSpecialSquares(new Random(2)),
                "a board can't draw its special squares twice");
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("a creator builds boards of its own level, a new board every time")
    void creatorBuildsItsLevel(Difficulty level) {
        BoardCreator creator = BoardFactory.creatorFor(level);
        assertEquals(level, creator.getDifficulty());
        Board first = creator.newBoard(new Random(1));
        assertEquals(level, first.getDifficulty());
        assertEquals(level, board(level).getDifficulty(), "BoardFactory.create gives the same level");
        assertNotSame(first, creator.newBoard(new Random(1)));
    }

    @Test
    @DisplayName("a creator that builds the wrong level is caught, and a missing random source is refused")
    void wrongCreatorsAreCaught() {
        BoardCreator wrong = new BoardCreator() {
            @Override
            protected Board createBoard() {
                return new EasyBoard();
            }

            @Override
            public Difficulty getDifficulty() {
                return Difficulty.HARD;
            }
        };
        assertThrows(IllegalStateException.class, () -> wrong.newBoard(new Random(1)));
        assertThrows(NullPointerException.class, () -> new MediumBoardCreator().newBoard(null));
    }

    // ---- size and rings ----

    @ParameterizedTest(name = "{0}: {1} rings, {2} squares, {3} x {3} grid")
    @CsvSource({"EASY, 1, 52, 15", "MEDIUM, 2, 116, 17", "HARD, 3, 188, 19"})
    @DisplayName("rings, squares and grid size of each level")
    void sizes(Difficulty level, int rings, int squares, int grid) {
        Board b = board(level);
        assertEquals(rings, b.getRingCount());
        assertEquals(squares, b.getTrackLength());
        assertEquals(grid, b.getGridSize());
        assertEquals(new Cell(grid / 2, grid / 2), b.getFinish(), "the finish is in the middle");
    }

    @Test
    @DisplayName("ring 0 is the 52 square cross, ring 1 has 64 squares and ring 2 has 72 (FR-04)")
    void ringLengths() {
        Board hard = board(Difficulty.HARD);
        assertEquals(52, hard.getRing(0).size());
        assertEquals(64, hard.getRing(1).size());
        assertEquals(72, hard.getRing(2).size());
        assertEquals(64, board(Difficulty.MEDIUM).getRing(1).size());
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("every ring is a closed loop of neighbouring squares, numbered clockwise from 0")
    void ringsAreClosedLoops(Difficulty level) {
        Board b = board(level);
        for (int r = 0; r < b.getRingCount(); r++) {
            List<Square> ring = b.getRing(r);
            int diagonal = 0;
            for (int i = 0; i < ring.size(); i++) {
                Square s = ring.get(i);
                Cell next = ring.get((i + 1) % ring.size()).getCell();
                assertEquals(r, s.getRing());
                assertEquals(i, s.getIndex());
                assertTrue(stepAlong(r, s.getCell(), next), "ring " + r + " square " + i);
                if (!nextTo(s.getCell(), next)) {
                    diagonal++;
                }
            }
            assertEquals(r == 0 ? 4 : 0, diagonal, "corner to corner steps on ring " + r);
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("no two squares, lanes or the finish share a cell, and all are on the grid")
    void nothingOverlaps(Difficulty level) {
        Board b = board(level);
        Set<Cell> used = new HashSet<>();
        for (Square s : b.getTrack()) {
            assertTrue(used.add(s.getCell()), "two squares on " + s.getCell());
        }
        for (PlayerColor c : PlayerColor.values()) {
            assertEquals(Board.LANE_LENGTH, b.getLane(c).size());
            for (Cell cell : b.getLane(c)) {
                assertTrue(used.add(cell), "lane on " + cell);
            }
        }
        assertTrue(used.add(b.getFinish()));
        int n = b.getGridSize();
        assertTrue(used.stream().allMatch(c -> c.row() >= 0 && c.col() >= 0 && c.row() < n && c.col() < n));
    }

    @Test
    @DisplayName("the outer rings go round the cross, which is moved one cell in for every ring")
    void ringsSurroundTheCross() {
        Board hard = board(Difficulty.HARD);
        assertEquals(new Cell(0, 0), hard.getRing(2).get(0).getCell());
        assertEquals(new Cell(1, 1), hard.getRing(1).get(0).getCell());
        assertEquals(new Cell(8, 3), hard.getRing(0).get(0).getCell(), "Easy's (6, 1) moved two cells in");
        assertEquals(new Cell(7, 2), board(Difficulty.MEDIUM).getRing(0).get(0).getCell(), "Easy's (6, 1) moved one cell in");
    }

    // ---- start squares, arrows and routes ----

    @ParameterizedTest
    @CsvSource({"MEDIUM, 17", "HARD, 19"})
    @DisplayName("Medium and Hard: one start square per player, on the outer corner next to its castle")
    void startsOnTheOuterCorners(Difficulty level, int n) {
        Board b = board(level);
        int outer = b.getRingCount() - 1;
        assertEquals(new Cell(0, 0), b.getStartSquare(PlayerColor.GREEN).getCell());
        assertEquals(new Cell(0, n - 1), b.getStartSquare(PlayerColor.YELLOW).getCell());
        assertEquals(new Cell(n - 1, n - 1), b.getStartSquare(PlayerColor.BLUE).getCell());
        assertEquals(new Cell(n - 1, 0), b.getStartSquare(PlayerColor.RED).getCell());
        for (PlayerColor c : PlayerColor.values()) {
            Square start = b.getStartSquare(c);
            assertEquals(outer, start.getRing());
            assertEquals(SquareType.START, start.getType());
            assertEquals(c, start.getOwner());
        }
        assertEquals(4, b.getTrack().stream().filter(s -> s.getType() == SquareType.START).count(),
                "the cross has no start squares of its own on this level");
    }

    @ParameterizedTest(name = "{0}: {1} arrows")
    @CsvSource({"EASY, 4", "MEDIUM, 8", "HARD, 12"})
    @DisplayName("one arrow per color on every ring: 4, 8 and 12 arrows (FR-06)")
    void arrowCounts(Difficulty level, int arrows) {
        Board b = board(level);
        assertEquals(arrows, b.getTrack().stream().filter(s -> s.getType() == SquareType.ARROW).count());
        for (PlayerColor c : PlayerColor.values()) {
            List<Square> own = b.getArrowSquares(c);
            assertEquals(b.getRingCount(), own.size());
            for (int i = 0; i < own.size(); i++) {
                assertEquals(SquareType.ARROW, own.get(i).getType());
                assertEquals(c, own.get(i).getOwner());
                assertEquals(b.getRingCount() - 1 - i, own.get(i).getRing(), "outermost arrow first");
            }
        }
    }

    @Test
    @DisplayName("green's arrows step diagonally in towards its lane, as on the sample boards")
    void arrowStaircase() {
        assertEquals(List.of(new Cell(7, 0), new Cell(8, 1)), cells(board(Difficulty.MEDIUM).getArrowSquares(PlayerColor.GREEN)));
        assertEquals(List.of(new Cell(7, 0), new Cell(8, 1), new Cell(9, 2)),
                cells(board(Difficulty.HARD).getArrowSquares(PlayerColor.GREEN)));
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("a route moves one square at a time, steps one ring in at each arrow and ends next to the lane")
    void routesAreContinuous(Difficulty level) {
        Board b = board(level);
        for (PlayerColor c : PlayerColor.values()) {
            List<Square> route = b.getRoute(c);
            List<Square> arrows = b.getArrowSquares(c);
            for (int i = 0; i + 1 < route.size(); i++) {
                Square here = route.get(i);
                Square next = route.get(i + 1);
                if (here.getRing() == next.getRing()) {
                    assertTrue(stepAlong(here.getRing(), here.getCell(), next.getCell()), c + " step " + i);
                } else {
                    assertTrue(nextTo(here.getCell(), next.getCell()), c + " arrow " + i + " points at the next ring");
                }
                int ringChange = here.getRing() - next.getRing();
                if (arrows.contains(here)) {
                    assertEquals(1, ringChange, c + " moves one ring in at its arrow " + here);
                } else {
                    assertEquals(0, ringChange, c + " stays on its ring at " + here);
                }
            }
            assertEquals(0, b.getArrowSquare(c).getRing(), "the last arrow is on the cross");
            List<Cell> lane = b.getLane(c);
            assertTrue(nextTo(b.getArrowSquare(c).getCell(), lane.get(0)), c + " lane starts next to its arrow");
            for (int i = 0; i + 1 < lane.size(); i++) {
                assertTrue(nextTo(lane.get(i), lane.get(i + 1)));
            }
            Cell end = lane.get(lane.size() - 1);
            int dRow = end.row() - b.getFinish().row();
            int dCol = end.col() - b.getFinish().col();
            assertTrue((dRow == 0 || dCol == 0) && Math.abs(dRow) + Math.abs(dCol) == 2,
                    c + " lane ends right before its finish triangle, the middle 3 x 3");
            assertEquals(Board.LANE_LENGTH, lane.size(), c + " has 5 lane squares");
            for (Cell cell : lane) {
                assertFalse(Math.abs(cell.row() - b.getFinish().row()) <= 1 && Math.abs(cell.col() - b.getFinish().col()) <= 1,
                        c + " lane square " + cell + " is not inside the finish triangles (GUI-HOME-01)");
            }
            assertEquals(route.size(), new HashSet<>(route).size(), c + " never walks a square twice");
        }
    }

    @ParameterizedTest(name = "{0}: {1} steps to the last arrow, {2} to the finish")
    @CsvSource({"EASY, 50, 56", "MEDIUM, 109, 115", "HARD, 181, 187"})
    @DisplayName("route lengths of each level")
    void routeLengths(Difficulty level, int toArrow, int toFinish) {
        Board b = board(level);
        for (PlayerColor c : PlayerColor.values()) {
            assertEquals(toArrow, b.stepsToArrow(c));
            assertEquals(toFinish, b.stepsToFinish(c));
        }
    }

    @Test
    @DisplayName("Hard: 66 squares on the outer ring, all 64 of the middle ring, all 52 of the cross")
    void hardRouteRingByRing() {
        Board b = board(Difficulty.HARD);
        for (PlayerColor c : PlayerColor.values()) {
            List<Square> route = b.getRoute(c);
            assertEquals(66, route.stream().filter(s -> s.getRing() == 2).count());
            assertEquals(64, route.stream().filter(s -> s.getRing() == 1).count());
            assertEquals(52, route.stream().filter(s -> s.getRing() == 0).count());
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("each color's route is green's, turned a quarter of the board at a time")
    void routesAreTurnedCopies(Difficulty level) {
        Board b = board(level);
        int n = b.getGridSize();
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 1; i < colors.length; i++) {
            List<Cell> expected = cells(b.getRoute(colors[i - 1])).stream()
                    .map(c -> new Cell(c.col(), n - 1 - c.row())).collect(Collectors.toList());
            assertEquals(expected, cells(b.getRoute(colors[i])), colors[i] + " route");
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("every track square is on some player's route")
    void everySquareIsUsed(Difficulty level) {
        Board b = board(level);
        Set<Square> walked = new HashSet<>();
        for (PlayerColor c : PlayerColor.values()) {
            walked.addAll(b.getRoute(c));
        }
        assertEquals(b.getTrackLength(), walked.size());
    }

    @Test
    @DisplayName("a piece crossing the outer arrow goes on to the next ring in the same move (answer 39)")
    void pathCrossesTheArrow() {
        Board b = board(Difficulty.MEDIUM);
        List<Cell> path = b.path(PlayerColor.GREEN, 55, 59);
        assertEquals(List.of(new Cell(8, 0), new Cell(7, 0), new Cell(7, 1), new Cell(7, 2)), path);
        assertEquals(1, b.squareAt(PlayerColor.GREEN, 57).getRing());
        assertEquals(0, b.squareAt(PlayerColor.GREEN, 58).getRing());
        assertEquals(b.getLane(PlayerColor.GREEN).get(0), b.cellAt(PlayerColor.GREEN, 110));
        assertEquals(b.getFinish(), b.cellAt(PlayerColor.GREEN, 115));
    }

    private static List<Cell> cells(List<Square> squares) {
        return squares.stream().map(Square::getCell).collect(Collectors.toList());
    }

    @Test
    @DisplayName("Easy keeps its iteration 1 layout: starts 0/13/26/39 on the cross, one arrow two squares before")
    void easyIsUnchanged() {
        Board b = board(Difficulty.EASY);
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < colors.length; i++) {
            assertEquals(i * 13, b.getStartSquare(colors[i]).getIndex());
            assertEquals(Math.floorMod(i * 13 - 2, 52), b.getArrowSquare(colors[i]).getIndex());
        }
        assertEquals(new Cell(6, 1), b.getStartSquare(PlayerColor.GREEN).getCell());
        assertEquals(new Cell(7, 0), b.getArrowSquare(PlayerColor.GREEN).getCell());
        assertEquals(new Cell(7, 1), b.getLane(PlayerColor.GREEN).get(0));
        assertFalse(b.getTrack().stream().anyMatch(s -> s.getRing() != 0));
    }
}
