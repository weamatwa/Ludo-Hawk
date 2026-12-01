package Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.AnswerResult;
import Model.Board;
import Model.BoostDice;
import Model.Die;
import Model.Difficulty;
import Model.Game;
import Model.HistoryFile;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionBankFile;
import Model.SquareType;
import Model.TurnOutcome;
import View.GamePanel;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.AbstractButton;
import javax.swing.JTextField;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T2.8 in the game screen's controller: a move onto a question square asks the question, the answer moves the piece,
 * and the turn carries on. The dialogs are replaced by a prompt that answers by itself and records what it was shown.
 */
class QuestionFlowTest {

    /** One question per level; answer index 2 is correct. */
    private static final List<Question> BANK = List.of(
            new Question(1, "Easy one", Difficulty.EASY, List.of("a", "b", "c", "d"), 2),
            new Question(2, "Medium one", Difficulty.MEDIUM, List.of("a", "b", "c", "d"), 2),
            new Question(3, "Hard one", Difficulty.HARD, List.of("a", "b", "c", "d"), 2));

    /** Answers with the given indexes in turn and keeps what the screen would have shown. */
    private static class ScriptedPrompt implements GameController.QuestionPrompt {
        final List<Integer> answers;
        final List<Question> asked = new ArrayList<>();
        final List<AnswerResult> results = new ArrayList<>();
        final List<Difficulty> missing = new ArrayList<>();

        ScriptedPrompt(Integer... answers) {
            this.answers = new ArrayList<>(List.of(answers));
        }

        @Override
        public int ask(Player player, Question question) {
            asked.add(question);
            return answers.remove(0);
        }

        @Override
        public void showResult(Player player, AnswerResult result) {
            results.add(result);
        }

        @Override
        public void showNoQuestion(Player player, Difficulty level) {
            missing.add(level);
        }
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

    private record Setup(Game game, GameController controller, GamePanel view, ScriptedPrompt prompt, Piece piece, int q) { }

    /**
     * A Medium game, green first. Green's piece 1 stands 2 squares before its first question square, and the dice
     * always roll 2 x (Boost 2 - 1) = 2 steps.
     */
    private static Setup medium(List<Question> bank, ScriptedPrompt prompt) {
        Game g = new Game(Difficulty.MEDIUM, List.of(new Player("Mor", PlayerColor.GREEN), new Player("Noy", PlayerColor.YELLOW)),
                Clock.systemUTC(), new Random(4));
        g.start();
        g.useQuestions(bank);
        g.setDice(new BoostDice(always(6, 2), always(3, 2)));
        Board b = g.getBoard();
        int q = -1;
        for (int step = 2; step < b.stepsToArrow(PlayerColor.GREEN); step++) {
            if (b.squareAt(PlayerColor.GREEN, step).getType() == SquareType.QUESTION) {
                q = step;
                break;
            }
        }
        Piece piece = g.getPlayers().get(0).getPiece(1);
        piece.enterBoard();
        piece.moveTo(q - 2);
        GamePanel view = new GamePanel();
        GameController gc = new GameController(view, () -> { }, r -> { });
        gc.setStepDelay(0);
        gc.setQuestionPrompt(prompt);
        gc.start(g);
        return new Setup(g, gc, view, prompt, piece, q);
    }

    @Test
    @DisplayName("roll, pick the piece, land on a question square: the question of the square's level is asked and a right answer moves it on")
    void rightAnswer() {
        Setup s = medium(BANK, new ScriptedPrompt(2, 2, 2, 2));
        Player mor = s.game().getPlayers().get(0);
        Difficulty level = s.game().getBoard().squareAt(PlayerColor.GREEN, s.q()).getQuestionLevel();
        s.controller().roll();
        s.controller().pieceChosen(s.piece());
        assertEquals(1, s.prompt().asked.size());
        assertEquals(level, s.prompt().asked.get(0).level());
        AnswerResult r = s.prompt().results.get(0);
        assertTrue(r.correct());
        int steps = Game.questionSteps(level);
        assertEquals(s.q() + steps, r.move().to());
        Model.Square landed = s.game().getBoard().squareAt(PlayerColor.GREEN, s.q() + steps);
        if (landed.getType() != SquareType.QUESTION) {
            assertEquals(s.q() + steps, s.piece().getSteps());
            assertEquals(TurnOutcome.MOVED, s.game().getOutcome());
            assertFalse(s.game().getCurrentPlayer() == mor, "a roll of 2 passes the turn after the answer");
            assertTrue(s.view().isRollEnabled());
            assertTrue(s.view().getTurnText().startsWith("Noy"));
        }
    }

    @Test
    @DisplayName("a wrong answer moves the piece back and the next player rolls")
    void wrongAnswer() {
        Setup s = medium(BANK, new ScriptedPrompt(0, 0, 0, 0));
        Difficulty level = s.game().getBoard().squareAt(PlayerColor.GREEN, s.q()).getQuestionLevel();
        s.controller().roll();
        s.controller().pieceChosen(s.piece());
        AnswerResult r = s.prompt().results.get(0);
        assertFalse(r.correct());
        assertEquals(Math.max(0, s.q() - Game.questionSteps(level)), r.move().to());
        assertFalse(s.game().canAnswer(s.game().getPlayers().get(0)));
        assertTrue(s.view().isRollEnabled() || s.game().getOutcome() == TurnOutcome.QUESTION);
    }

    @Test
    @DisplayName("no question of the level in the bank: the screen shows the error, the piece stays, and the game goes on (FR-32)")
    void noQuestion() {
        Setup s = medium(List.of(), new ScriptedPrompt());
        Difficulty level = s.game().getBoard().squareAt(PlayerColor.GREEN, s.q()).getQuestionLevel();
        s.controller().roll();
        s.controller().pieceChosen(s.piece());
        assertEquals(List.of(level), s.prompt().missing);
        assertTrue(s.prompt().asked.isEmpty());
        assertEquals(s.q(), s.piece().getSteps());
        assertTrue(s.view().isRollEnabled());
        assertTrue(s.view().getTurnText().startsWith("Noy"));
    }

    @Test
    @DisplayName("while the question is open the Roll button is off")
    void rollOffWhileAsking() {
        Setup[] holder = new Setup[1];
        boolean[] rollWasOn = {true};
        ScriptedPrompt prompt = new ScriptedPrompt(2, 2, 2, 2) {
            @Override
            public int ask(Player player, Question question) {
                rollWasOn[0] = holder[0].view().isRollEnabled();
                return super.ask(player, question);
            }
        };
        holder[0] = medium(BANK, prompt);
        holder[0].controller().roll();
        holder[0].controller().pieceChosen(holder[0].piece());
        assertFalse(rollWasOn[0]);
        assertFalse(prompt.asked.isEmpty());
    }

    @Test
    @DisplayName("each new game reads questions.csv again, so a change reaches the next game (answer 53)")
    void appLoadsTheBankForEveryGame(@TempDir Path dir) throws Exception {
        QuestionBankFile file = new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME));
        file.add(Question.draft("First", Difficulty.EASY, List.of("a", "b", "c", "d"), 0));
        AppController app = new AppController(new HistoryFile(dir.resolve("history.csv")),
                new AdminAuth(new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME))), file);
        Game first = start(app);
        assertEquals(List.of("First"), first.getQuestions().stream().map(Question::text).toList());
        file.add(Question.draft("Second", Difficulty.HARD, List.of("a", "b", "c", "d"), 3));
        assertEquals(1, first.getQuestions().size(), "the running game keeps its questions");
        app.gameController().stop();
        Game second = start(app);
        assertEquals(List.of("First", "Second"), second.getQuestions().stream().map(Question::text).toList());
        app.gameController().stop();
    }

    @Test
    @DisplayName("no questions.csv: the game starts with no questions instead of failing")
    void appWithoutBankFile(@TempDir Path dir) {
        AppController app = new AppController(new HistoryFile(dir.resolve("history.csv")),
                new AdminAuth(new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME))),
                new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME)));
        Game g = start(app);
        assertTrue(g.getQuestions().isEmpty());
        assertSame(g, app.gameController().getGame());
        app.gameController().stop();
    }

    /** Fills in two players on the real setup screen and presses Start Game. */
    private static Game start(AppController app) {
        List<JTextField> fields = new ArrayList<>();
        collect(app.setupPanel(), JTextField.class, fields);
        fields.get(0).setText("Mor");
        fields.get(1).setText("Noy");
        List<AbstractButton> buttons = new ArrayList<>();
        collect(app.setupPanel(), AbstractButton.class, buttons);
        buttons.stream().filter(b -> "Start Game".equals(b.getText())).findFirst().orElseThrow().doClick();
        return app.gameController().getGame();
    }

    private static <T> void collect(Container c, Class<T> type, List<T> out) {
        for (Component k : c.getComponents()) {
            if (type.isInstance(k)) {
                out.add(type.cast(k));
            }
            if (k instanceof Container cc) {
                collect(cc, type, out);
            }
        }
    }
}
