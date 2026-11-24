package Model;

import static Model.TestKit.check;
import static Model.TestKit.section;
import static Model.TestKit.throwsIllegalState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * T2.1: a color's route can run over several rings before its lane (FR-04, FR-17).
 * Uses a small two-ring board so every step can be checked by hand, plus the real Easy board.
 */
public final class BoardRouteTest {

    private BoardRouteTest() {
    }

    public static void run() {
        section("route over two rings (FR-04, FR-17)");
        routeStartsOnTheOuterRing();
        routeStepsInwardAtTheArrow();
        everyLegEndsOnAnArrow();
        laneAndFinishComeAfterTheLastArrow();
        pathCrossesFromRingToRing();
        colorsShareTheSameSquares();
        ringsAndSquareCounts();
        randomSquaresUseEveryRing();
        badBoardsAreRefused();

        section("Easy board keeps its iteration 1 layout");
        easyBoardHasOneRing();
        easyRoutesAreUnchanged();
    }

    /** Ring 0 has 8 squares, ring 1 has 12. Green walks ring 1 from 3 round to 1, then ring 0 from 5 round to 4. */
    static Board twoRings() {
        List<Square> inner = new ArrayList<>();
        List<Square> outer = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            inner.add(new Square(0, i, new Cell(0, i)));
        }
        for (int i = 0; i < 12; i++) {
            outer.add(new Square(1, i, new Cell(1, i)));
        }
        Board board = new Board(Difficulty.MEDIUM, List.of(inner, outer), new Cell(9, 9), 17);
        board.setRoute(PlayerColor.GREEN, new Board.Leg(1, 3, 1), new Board.Leg(0, 5, 4));
        board.setRoute(PlayerColor.YELLOW, new Board.Leg(1, 9, 7), new Board.Leg(0, 1, 0));
        for (PlayerColor c : List.of(PlayerColor.GREEN, PlayerColor.YELLOW)) {
            List<Cell> lane = new ArrayList<>();
            for (int i = 0; i < Board.LANE_LENGTH; i++) {
                lane.add(new Cell(5 + c.ordinal(), i));
            }
            board.setLane(c, lane);
        }
        return board;
    }

    private static void routeStartsOnTheOuterRing() {
        Board b = twoRings();
        Square start = b.squareAt(PlayerColor.GREEN, 0);
        check(start.getRing() == 1 && start.getIndex() == 3, "step 0 is the start square on the outer ring");
        check(start == b.getStartSquare(PlayerColor.GREEN), "that is the color's start square");
        check(start.getType() == SquareType.START && start.getOwner() == PlayerColor.GREEN, "marked as green's start");
        check(b.squareAt(PlayerColor.GREEN, 8).getIndex() == 11 && b.squareAt(PlayerColor.GREEN, 9).getIndex() == 0,
                "the outer leg wraps round its ring");
    }

    private static void routeStepsInwardAtTheArrow() {
        Board b = twoRings();
        Square lastOuter = b.squareAt(PlayerColor.GREEN, 10);
        Square firstInner = b.squareAt(PlayerColor.GREEN, 11);
        check(lastOuter.getRing() == 1 && lastOuter.getIndex() == 1, "step 10 is the end of the outer leg");
        check(firstInner.getRing() == 0 && firstInner.getIndex() == 5, "step 11 is already on the inner ring");
        check(b.squareAt(PlayerColor.GREEN, 18).getRing() == 0 && b.squareAt(PlayerColor.GREEN, 18).getIndex() == 4,
                "step 18 is the end of the inner leg");
        check(b.stepsToArrow(PlayerColor.GREEN) == 18, "11 outer squares + 8 inner squares: last arrow at step 18");
        check(b.getRoute(PlayerColor.GREEN).size() == 19, "the route lists all 19 track squares");
    }

    private static void everyLegEndsOnAnArrow() {
        Board b = twoRings();
        List<Square> arrows = b.getArrowSquares(PlayerColor.GREEN);
        check(arrows.size() == 2, "one arrow per ring");
        check(arrows.get(0) == b.squareAt(PlayerColor.GREEN, 10) && arrows.get(1) == b.squareAt(PlayerColor.GREEN, 18),
                "the arrows are the last squares of the two legs");
        check(arrows.stream().allMatch(a -> a.getType() == SquareType.ARROW && a.getOwner() == PlayerColor.GREEN),
                "both are green arrows");
        check(b.getArrowSquare(PlayerColor.GREEN) == arrows.get(1), "the lane arrow is the last one");
    }

    private static void laneAndFinishComeAfterTheLastArrow() {
        Board b = twoRings();
        check(b.squareAt(PlayerColor.GREEN, 19) == null, "step 19 is off the tracks");
        check(b.cellAt(PlayerColor.GREEN, 19).equals(b.getLane(PlayerColor.GREEN).get(0)), "step 19 is the first lane square");
        check(b.stepsToFinish(PlayerColor.GREEN) == 25 && b.lastLaneStep(PlayerColor.GREEN) == 24, "6 lane squares, then the finish");
        check(b.cellAt(PlayerColor.GREEN, 25).equals(b.getFinish()), "step 25 is the finish");
    }

    private static void pathCrossesFromRingToRing() {
        Board b = twoRings();
        List<Cell> path = b.path(PlayerColor.GREEN, 8, 13);
        check(path.size() == 5, "a move of 5 lists 5 squares");
        check(path.get(1).equals(new Cell(1, 1)) && path.get(2).equals(new Cell(0, 5)),
                "it goes over the arrow on the outer ring and on into the inner ring");
        check(path.get(4).equals(b.cellAt(PlayerColor.GREEN, 13)), "and ends on the target");
    }

    private static void colorsShareTheSameSquares() {
        Board b = twoRings();
        check(b.squareAt(PlayerColor.GREEN, 11) == b.squareAt(PlayerColor.YELLOW, 15),
                "green and yellow routes meet on the same inner square object");
        check(b.squareAt(PlayerColor.GREEN, 0) == b.squareAt(PlayerColor.YELLOW, 6),
                "and on the same outer square object");
        check(b.getArrowSquare(PlayerColor.YELLOW).getIndex() == 0 && b.getArrowSquare(PlayerColor.YELLOW).getRing() == 0,
                "yellow has its own lane arrow");
    }

    private static void ringsAndSquareCounts() {
        Board b = twoRings();
        check(b.getRingCount() == 2 && b.getRing(0).size() == 8 && b.getRing(1).size() == 12, "two rings of 8 and 12");
        check(b.getTrackLength() == 20 && b.getTrack().size() == 20, "20 track squares in all");
        check(b.getTrack().get(0) == b.getRing(0).get(0) && b.getTrack().get(8) == b.getRing(1).get(0), "ring 0 is listed first");
        check(b.getGridSize() == 17, "the board knows its grid size");
        check(b.getSquare(9) == b.getRing(0).get(1), "getSquare wraps round the shared ring");
    }

    private static void randomSquaresUseEveryRing() {
        Board b = twoRings();
        BoardFactory.placeAtRandom(b, SquareType.PROTECTED, 12, new Random(3));
        long outer = b.getRing(1).stream().filter(s -> s.getType() == SquareType.PROTECTED).count();
        long inner = b.getRing(0).stream().filter(s -> s.getType() == SquareType.PROTECTED).count();
        check(outer + inner == 12 && outer > 0 && inner > 0, "12 random squares, placed on both rings");
        check(b.getStartSquare(PlayerColor.GREEN).getType() == SquareType.START
                && b.getArrowSquares(PlayerColor.GREEN).stream().allMatch(a -> a.getType() == SquareType.ARROW),
                "start and arrow squares are never picked");
    }

    private static void badBoardsAreRefused() {
        List<Square> inner = List.of(new Square(0, 0, new Cell(0, 0)), new Square(1, 1, new Cell(0, 1)));
        throwsIllegalArgument(() -> new Board(Difficulty.EASY, List.of(inner), new Cell(5, 5), 15),
                "a square listed on the wrong ring is refused");
        throwsIllegalArgument(() -> new Board(Difficulty.EASY, List.<List<Square>>of(), new Cell(5, 5), 15),
                "a board without tracks is refused");
        Board b = twoRings();
        throwsIllegalArgument(() -> b.getRing(2), "asking for a ring the board doesn't have");
        throwsIllegalArgument(() -> b.setRoute(PlayerColor.RED), "a route without legs is refused");
        throwsIllegalState(() -> b.stepsToArrow(PlayerColor.BLUE), "a color without a route can't be asked for steps");
    }

    private static void easyBoardHasOneRing() {
        Board b = BoardFactory.create(Difficulty.EASY, new Random(1));
        check(b.getRingCount() == 1 && b.getTrackLength() == 52, "Easy has one ring of 52 squares");
        check(b.getGridSize() == 15, "drawn on a 15 x 15 grid");
        check(b.getTrack().stream().allMatch(s -> s.getRing() == 0), "every square is on ring 0");
    }

    private static void easyRoutesAreUnchanged() {
        Board b = BoardFactory.create(Difficulty.EASY, new Random(1));
        PlayerColor[] colors = PlayerColor.values();
        boolean same = true;
        for (int i = 0; i < colors.length; i++) {
            PlayerColor c = colors[i];
            same &= b.getStartSquare(c).getIndex() == i * 13;
            same &= b.getArrowSquare(c).getIndex() == Math.floorMod(i * 13 - 2, 52);
            same &= b.getArrowSquares(c).size() == 1 && b.stepsToArrow(c) == 50 && b.stepsToFinish(c) == 57;
        }
        check(same, "start squares 0/13/26/39, arrows two squares before, 50 steps to the arrow, 57 to the finish");
    }

    private static void throwsIllegalArgument(Runnable action, String what) {
        try {
            action.run();
            check(false, what);
        } catch (IllegalArgumentException e) {
            check(true, what);
        }
    }
}
