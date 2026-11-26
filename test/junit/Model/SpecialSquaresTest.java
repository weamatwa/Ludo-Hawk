package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** T2.2: the special squares every level draws at random (FR-05, FR-06). */
@DisplayName("Special squares by level (FR-05, FR-06)")
class SpecialSquaresTest {

    private static final int SEEDS = 300;

    private static long count(Board b, SquareType type) {
        return b.getTrack().stream().filter(s -> s.getType() == type).count();
    }

    private static long questions(Board b, Difficulty level) {
        return b.getTrack().stream()
                .filter(s -> s.getType() == SquareType.QUESTION && s.getQuestionLevel() == level).count();
    }

    @ParameterizedTest(name = "{0}: {1} protected, {2} questions of each level, {3} surprises")
    @CsvSource({"EASY, 4, 0, 0", "MEDIUM, 8, 2, 2", "HARD, 12, 3, 3"})
    @DisplayName("every board gets the full number of each special square, whatever the draw (answer 92)")
    void fullCounts(Difficulty level, int protectedCount, int perLevel, int surprises) {
        for (int seed = 0; seed < SEEDS; seed++) {
            Board b = BoardFactory.create(level, new Random(seed));
            assertEquals(protectedCount, count(b, SquareType.PROTECTED), "seed " + seed);
            assertEquals(surprises, count(b, SquareType.SURPRISE), "seed " + seed);
            assertEquals(3L * perLevel, count(b, SquareType.QUESTION), "seed " + seed);
            for (Difficulty q : Difficulty.values()) {
                assertEquals(perLevel, questions(b, q), "seed " + seed + ", " + q + " questions");
            }
            assertEquals(4, count(b, SquareType.START), "seed " + seed);
            assertEquals(4L * b.getRingCount(), count(b, SquareType.ARROW), "seed " + seed + ": no arrow was covered");
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("specials never cover a start or arrow square, and only question squares have a question level")
    void specialsLeaveFixedSquaresAlone(Difficulty level) {
        for (int seed = 0; seed < SEEDS; seed++) {
            Board b = BoardFactory.create(level, new Random(seed));
            for (PlayerColor c : PlayerColor.values()) {
                assertEquals(SquareType.START, b.getStartSquare(c).getType());
                assertEquals(c, b.getStartSquare(c).getOwner());
                assertTrue(b.getArrowSquares(c).stream().allMatch(a -> a.getType() == SquareType.ARROW && a.getOwner() == c));
            }
            for (Square s : b.getTrack()) {
                assertEquals(s.getType() == SquareType.QUESTION, s.getQuestionLevel() != null, s.toString());
                if (s.getType() == SquareType.PROTECTED || s.getType() == SquareType.QUESTION
                        || s.getType() == SquareType.SURPRISE) {
                    assertNull(s.getOwner(), "random squares belong to nobody: " + s);
                }
            }
        }
    }

    @Test
    @DisplayName("the lanes hold no special squares: they aren't track squares at all")
    void lanesStayClear() {
        Board b = BoardFactory.create(Difficulty.HARD, new Random(4));
        Set<Cell> laneCells = new HashSet<>();
        for (PlayerColor c : PlayerColor.values()) {
            laneCells.addAll(b.getLane(c));
        }
        assertTrue(b.getTrack().stream().noneMatch(s -> laneCells.contains(s.getCell())));
    }

    @ParameterizedTest
    @EnumSource(value = Difficulty.class, names = {"MEDIUM", "HARD"})
    @DisplayName("specials can land on any ring, the old cross start squares included")
    void specialsReachEveryRing(Difficulty level) {
        Set<Integer> rings = new HashSet<>();
        Set<Integer> crossCorners = new HashSet<>();
        for (int seed = 0; seed < SEEDS; seed++) {
            Board b = BoardFactory.create(level, new Random(seed));
            for (Square s : b.getTrack()) {
                if (!s.isNormal() && s.getType() != SquareType.START && s.getType() != SquareType.ARROW) {
                    rings.add(s.getRing());
                    if (s.getRing() == 0 && s.getIndex() % 13 == 0) {
                        crossCorners.add(s.getIndex());
                    }
                }
            }
        }
        assertEquals(level == Difficulty.HARD ? Set.of(0, 1, 2) : Set.of(0, 1), rings);
        assertFalse(crossCorners.isEmpty(), "the cross squares that are start squares on Easy are normal squares here");
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("the same seed gives the same board, different seeds give different boards")
    void seededBoards(Difficulty level) {
        assertEquals(layout(BoardFactory.create(level, new Random(7))), layout(BoardFactory.create(level, new Random(7))));
        Set<List<String>> seen = new HashSet<>();
        for (int seed = 0; seed < 20; seed++) {
            seen.add(layout(BoardFactory.create(level, new Random(seed))));
        }
        assertTrue(seen.size() > 15, "only " + seen.size() + " different boards out of 20");
    }

    private static List<String> layout(Board b) {
        return b.getTrack().stream().map(Square::toString).toList();
    }

    @Test
    @DisplayName("start, protected and surprise squares are safe; question, arrow and normal squares are not (FR-19, answer 54)")
    void safeSquares() {
        assertTrue(SquareType.START.isSafe());
        assertTrue(SquareType.PROTECTED.isSafe());
        assertTrue(SquareType.SURPRISE.isSafe());
        assertFalse(SquareType.QUESTION.isSafe());
        assertFalse(SquareType.ARROW.isSafe());
        assertFalse(SquareType.NORMAL.isSafe());
    }

    @Test
    @DisplayName("a question square needs a level, and other squares have none")
    void questionLevel() {
        Square s = new Square(1, 0, new Cell(0, 0));
        assertNull(s.getQuestionLevel());
        assertThrows(IllegalArgumentException.class, () -> s.markQuestion(null));
        s.markQuestion(Difficulty.HARD);
        assertEquals(SquareType.QUESTION, s.getType());
        assertNotNull(s.getQuestionLevel());
        s.mark(SquareType.PROTECTED, null);
        assertNull(s.getQuestionLevel(), "re-marking a square clears its question level");
    }

    @Test
    @DisplayName("a board without room for all its specials is refused rather than built short")
    void tooFewSquaresIsRefused() {
        List<Square> ring = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            ring.add(new Square(i, new Cell(0, i)));
        }
        Board tiny = new Board(Difficulty.EASY, List.of(ring), new Cell(5, 5), 9) {
            @Override
            public int getProtectedCount() {
                return 9;
            }
        };
        assertThrows(IllegalStateException.class, () -> tiny.drawSpecialSquares(new Random(1)));
    }
}
