package Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AnswerResult;
import Model.Board;
import Model.BoostDice;
import Model.D5Readings;
import Model.Die;
import Model.Difficulty;
import Model.Game;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.SquareType;
import Model.Surprise;
import View.GamePanel;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * D1 and D5 on the game screen (17.12.2026). D1: when Mor's "move an opponent back" pushes Noy's piece onto a question
 * square, the question window is Noy's and Noy answers; then Mor's turn ends as it would have. D5: "lose a turn"
 * after a 6 says that the extra roll is lost and the turn passes (the game's rule, staff answers 57 and 95); with the
 * team's earlier reading it says that the roll again stays and the next turn is lost, and Roll stays on.
 * <p>
 * A Medium game of Mor (green) and Noy (yellow) on the board of {@code new Random(4)}, the same as in
 * {@link GameControllerSurpriseTest}. The prompts record what they would show; walks jump straight to their square.
 */
class ForcedSquareScreenTest {

    /** Records who was asked and what the turn card said at that moment, and always answers 0. */
    private class RecordingQuestions implements GameController.QuestionPrompt {
        final List<Player> asked = new ArrayList<>();
        final List<String> turnTexts = new ArrayList<>();

        @Override
        public int ask(Player player, Question question) {
            asked.add(player);
            turnTexts.add(view.getTurnText());
            return 0;
        }

        @Override
        public void showResult(Player player, AnswerResult result) {
        }

        @Override
        public void showNoQuestion(Player player, Difficulty level) {
        }
    }

    private static class RecordingSurprises implements GameController.SurprisePrompt {
        final List<Player> players = new ArrayList<>();
        final List<String> messages = new ArrayList<>();

        @Override
        public void show(Player player, Surprise surprise, String message) {
            players.add(player);
            messages.add(message);
        }
    }

    private Game game;
    private GamePanel view;
    private GameController controller;
    private final RecordingQuestions questions = new RecordingQuestions();
    private final RecordingSurprises surprises = new RecordingSurprises();
    private Player mor;
    private Player noy;
    private Surprise next;

    /** Starts the game with a step die that always shows {@code step} and a Boost die that always shows 2 (times 1). */
    private void start(int step) {
        mor = new Player("Mor", PlayerColor.GREEN);
        noy = new Player("Noy", PlayerColor.YELLOW);
        game = new Game(Difficulty.MEDIUM, List.of(mor, noy), Clock.systemUTC(), new Random(4));
        game.start();
        game.setDice(new BoostDice(always(6, step), always(3, 2)));
        game.useSurprises(() -> next);
        game.useQuestions(List.of(
                new Question(1, "Easy?", Difficulty.EASY, List.of("a", "b", "c", "d"), 1),
                new Question(2, "Medium?", Difficulty.MEDIUM, List.of("a", "b", "c", "d"), 1),
                new Question(3, "Hard?", Difficulty.HARD, List.of("a", "b", "c", "d"), 1)));
        view = new GamePanel();
        controller = new GameController(view, () -> { }, r -> { });
        controller.setStepDelay(0);
        controller.setQuestionPrompt(questions);
        controller.setSurprisePrompt(surprises);
    }

    @AfterEach
    void tearDown() throws Exception {
        SwingUtilities.invokeAndWait(controller::stop);
    }

    /** A step of Mor's on a surprise square whose square {@code before} steps back is normal: the piece starts there. */
    private int morSurprise(int before) {
        Board b = game.getBoard();
        for (int step = before + 1; step < b.stepsToArrow(PlayerColor.GREEN); step++) {
            if (b.squareAt(PlayerColor.GREEN, step).getType() != SquareType.SURPRISE) {
                continue;
            }
            if (b.squareAt(PlayerColor.GREEN, step - before).getType() == SquareType.NORMAL) {
                return step;
            }
        }
        throw new IllegalStateException("test setup: no surprise square for Mor");
    }

    /** A step of Noy's on a question square whose next square is normal, so a push of 1 lands on the question. */
    private int noyQuestion() {
        Board b = game.getBoard();
        for (int step = 2; step < b.stepsToArrow(PlayerColor.YELLOW) - 1; step++) {
            if (b.squareAt(PlayerColor.YELLOW, step).getType() == SquareType.QUESTION
                    && b.squareAt(PlayerColor.YELLOW, step + 1).getType() == SquareType.NORMAL) {
                return step;
            }
        }
        throw new IllegalStateException("test setup: no question square for Noy");
    }

    private static Piece put(Player player, int number, int steps) {
        Piece p = player.getPiece(number);
        p.enterBoard();
        p.moveTo(steps);
        return p;
    }

    @Test
    @DisplayName("D1-S1: Noy's piece pushed onto a question square: Noy is asked, then the turn passes on from Mor")
    void pushedPieceOwnerAnswers() {
        start(2);
        next = Surprise.MOVE_OPPONENT_BACK;
        Piece morPiece = put(mor, 1, morSurprise(2) - 2);
        int question = noyQuestion();
        Piece noyPiece = put(noy, 1, question + 1);
        controller.start(game);
        controller.roll();
        controller.pieceChosen(morPiece);
        assertTrue(view.getBoardView().getSelectable().contains(noyPiece), "test setup: Noy's piece can be picked");
        controller.pieceChosen(noyPiece); // the step die shows 2: back 1, onto the question square
        assertEquals(List.of(noy), questions.asked, "Noy answers for Noy's piece");
        assertTrue(questions.turnTexts.get(0).startsWith("Noy - Answer the "), questions.turnTexts.get(0));
        assertTrue(questions.turnTexts.get(0).endsWith("(piece pushed in Mor's turn)"), questions.turnTexts.get(0));
        // Mor rolled a 2, so Mor's turn is over: Noy plays next
        assertSame(noy, game.getCurrentPlayer());
        assertSame(noy, game.getActingPlayer());
        assertEquals("Noy - Roll the die", view.getTurnText());
        assertTrue(view.isRollEnabled());
        assertFalse(questions.asked.size() > 1, "the question was asked once");
    }

    @Test
    @DisplayName("D5-S1 (team reading): lose a turn after a 6 says the roll again stays, and Roll stays on for Mor")
    void loseTurnAfterSixMessage() {
        start(6);
        D5Readings.useTeamReading(game);
        next = Surprise.LOSE_TURN;
        Piece morPiece = put(mor, 1, morSurprise(6) - 6);
        controller.start(game);
        controller.roll();
        controller.pieceChosen(morPiece);
        assertEquals(List.of("Mor still rolls again for the 6, then misses their next turn."), surprises.messages);
        assertSame(mor, game.getCurrentPlayer());
        assertTrue(view.isRollEnabled());
        assertEquals("Mor - Rolled a 6, roll again", view.getTurnText());
        assertTrue(game.losesNextTurn(mor));
    }

    @Test
    @DisplayName("D5-S2: with the game's rule, lose a turn after a 6 says the extra roll is lost, and Noy plays next")
    void loseTurnAfterSixCancelsMessage() {
        start(6);
        next = Surprise.LOSE_TURN;
        Piece morPiece = put(mor, 1, morSurprise(6) - 6);
        controller.start(game);
        controller.roll();
        controller.pieceChosen(morPiece);
        assertEquals(List.of("The extra roll for the 6 is lost, so the turn passes."), surprises.messages);
        assertSame(noy, game.getCurrentPlayer());
        assertEquals("Noy - Roll the die", view.getTurnText());
        assertFalse(game.losesNextTurn(mor));
    }

    private static Die always(int faces, int value) {
        return new Die() {
            @Override
            public int roll() {
                return value;
            }

            @Override
            public int faces() {
                return faces;
            }
        };
    }
}
