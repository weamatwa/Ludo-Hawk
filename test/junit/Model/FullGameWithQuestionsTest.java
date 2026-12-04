package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.Clock;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * T2.8 / T2.13: whole games with the real question bank (BuiltInQuestions), played to the end by the model alone.
 * Every choice (which legal move, which answer) comes from a seeded Random, and the game's own dice come from a
 * seeded Random too, so every run plays exactly the same games. After every action the rules that must always hold
 * are checked: no two colors share a square that isn't protected, and every answer moves the piece the right way and
 * no more than the question is worth. Every game must end in GAME_OVER with every player placed.
 */
@DisplayName("Whole games with the real question bank (FR-25, FR-28 to FR-31, FR-38, FR-39)")
class FullGameWithQuestionsTest {

    /** Games per level and number of players: 10 for each of 2, 3 and 4 players, so 30 per level. */
    private static final int GAMES = 10;

    /** A real game takes a few thousand actions at most; far more than that means the game can't end. */
    private static final int MAX_ACTIONS = 100_000;

    @ParameterizedTest(name = "{0}, {1} players")
    @CsvSource({
        "EASY, 2", "EASY, 3", "EASY, 4",
        "MEDIUM, 2", "MEDIUM, 3", "MEDIUM, 4",
        "HARD, 2", "HARD, 3", "HARD, 4"})
    @DisplayName("FR-25, FR-28-31, FR-38, FR-39: seeded games with random moves and answers all end with every player placed")
    void seededGamesEndWithStandings(Difficulty level, int n) {
        int questionsAsked = 0;
        for (int seed = 1; seed <= GAMES; seed++) {
            questionsAsked += play(level, n, seed * 1000 + n);
        }
        if (level != Difficulty.EASY) {
            assertTrue(questionsAsked > 0, "the Medium and Hard boards have question squares, so some must be asked");
        }
    }

    /** Plays one game to the end and returns how many questions it asked. */
    private static int play(Difficulty level, int n, long seed) {
        List<Player> players = Arrays.stream(PlayerColor.values()).limit(n)
                .map(c -> new Player(c.toString(), c)).toList();
        Game g = new Game(level, players, Clock.systemUTC(), new Random(seed));
        g.useQuestions(BuiltInQuestions.all());
        g.start();
        Random choices = new Random(seed ^ 0x5DEECE66DL);
        String game = level + ", " + n + " players, seed " + seed;
        int actions = 0;
        int asked = 0;
        while (!g.isOver()) {
            if (++actions > MAX_ACTIONS) {
                fail(game + ": not over after " + MAX_ACTIONS + " actions, the game can't end");
            }
            Player p = g.getCurrentPlayer();
            switch (g.getPhase()) {
                case ROLL -> g.roll(p);
                case MOVE -> {
                    List<Move> moves = g.getLegalMoves();
                    g.move(p, moves.get(choices.nextInt(moves.size())));
                }
                case ANSWER -> {
                    asked++;
                    checkAnswer(g, p, choices.nextInt(Question.ANSWERS), game);
                }
            }
            checkNoSharedPlainSquare(g, game + ", action " + actions);
        }
        assertEquals(TurnOutcome.GAME_OVER, g.getOutcome(), game);
        assertEquals(n, g.getStandings().size(), game + ": every player has a place");
        assertEquals(new HashSet<>(players), new HashSet<>(g.getStandings()), game + ": each player placed once");
        for (int place = 1; place <= n; place++) {
            assertEquals(place, g.getStandings().get(place - 1).getPlace(), game);
        }
        assertNotNull(g.getResult(), game);
        assertEquals(level, g.getResult().difficulty(), game);
        return asked;
    }

    /** Answers the waiting question and checks the move it made (FR-30, FR-31). */
    private static void checkAnswer(Game g, Player p, int chosen, String game) {
        Question q = g.getPendingQuestion();
        Piece piece = g.getQuestionPiece();
        assertNotNull(q, game);
        Square square = g.getBoard().squareAt(piece.getColor(), piece.getSteps());
        assertEquals(SquareType.QUESTION, square.getType(), game + ": the question comes from the square the piece is on");
        assertEquals(square.getQuestionLevel(), q.level(), game + ": a question of the square's level");
        int from = piece.getSteps();
        AnswerResult r = g.answer(p, chosen);
        assertEquals(Game.questionSteps(q.level()), r.steps(), game);
        assertEquals(q.isCorrect(chosen), r.correct(), game);
        assertTrue(r.moved() <= r.steps(), game + ": moved " + r.moved() + " for a " + q.level() + " question");
        if (r.move() == null) {
            assertEquals(from, piece.getSteps(), game + ": no move, the piece stays");
        } else {
            assertEquals(from, r.move().from(), game);
            assertEquals(r.move().to(), piece.getSteps(), game);
            if (r.correct()) {
                assertTrue(r.move().to() > from, game + ": a correct answer moves forward");
            } else {
                assertTrue(r.move().to() < from, game + ": a wrong answer moves back");
                assertTrue(piece.getSteps() >= 0, game + ": never back past the start square");
            }
        }
    }

    /** No square that isn't protected holds pieces of two colors: one would have eaten the other (FR-18, FR-19). */
    private static void checkNoSharedPlainSquare(Game g, String where) {
        Map<Square, Set<PlayerColor>> colors = new HashMap<>();
        for (Player player : g.getPlayers()) {
            for (Piece piece : player.getPieces()) {
                if (!piece.isOnBoard()) {
                    continue;
                }
                Square s = g.getBoard().squareAt(piece.getColor(), piece.getSteps());
                if (s != null && !s.getType().isSafe()) {
                    colors.computeIfAbsent(s, k -> EnumSet.noneOf(PlayerColor.class)).add(piece.getColor());
                }
            }
        }
        colors.forEach((s, c) -> assertFalse(c.size() > 1, where + ": " + s + " holds " + c));
    }
}
