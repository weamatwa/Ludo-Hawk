package Model;

import static Model.QuestionTest.ANSWERS;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T2.15 fixes to the data files: the 30-question floor holds for every rewrite (CR-5). Every file is in a temp folder.
 */
@DisplayName("Data file fixes (T2.15: CR-5)")
class FileHardeningTest {

    @TempDir
    Path dir;

    private static Question q(int id, Difficulty level) {
        return new Question(id, "Question " + id + "?", level, ANSWERS, id % 4);
    }

    /** 36 questions: 18 easy, 17 medium and 1 hard (the last). */
    private static List<Question> bankWithOneHard() {
        List<Question> bank = new ArrayList<>();
        for (int id = 1; id <= 35; id++) {
            bank.add(q(id, id % 2 == 0 ? Difficulty.EASY : Difficulty.MEDIUM));
        }
        bank.add(q(36, Difficulty.HARD));
        return bank;
    }

    @Nested
    @DisplayName("CR-5: saveAll keeps the delete rules (FR-47)")
    class Floor {

        private QuestionBankFile bank(List<Question> questions) throws Exception {
            QuestionBankFile f = new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME));
            assertTrue(f.createIfMissing(questions));
            return f;
        }

        @Test
        @DisplayName("from a full bank, saving 1 question, or none, is refused and the file isn't changed (audit D-1)")
        void belowThirtyRefused() throws Exception {
            QuestionBankFile f = bank(BuiltInQuestions.all());
            byte[] before = Files.readAllBytes(f.getPath());
            QuestionBankException one = assertThrows(QuestionBankException.class,
                    () -> f.saveAll(BuiltInQuestions.all().subList(0, 1)));
            assertEquals("The question file wasn't changed: the bank must keep at least 30 questions, and this would "
                    + "leave 1.", one.getMessage());
            assertThrows(QuestionBankException.class, () -> f.saveAll(List.of()));
            assertThrows(QuestionBankException.class, () -> f.saveAll(BuiltInQuestions.all().subList(0, 29)));
            assertThrows(QuestionBankException.class,
                    () -> f.saveAllDroppingUnreadableRows(BuiltInQuestions.all().subList(0, 29)));
            assertArrayEquals(before, Files.readAllBytes(f.getPath()));
        }

        @Test
        @DisplayName("removing the last question of a level is refused, even with 30 or more left")
        void lastOfLevelRefused() throws Exception {
            QuestionBankFile f = bank(bankWithOneHard());
            byte[] before = Files.readAllBytes(f.getPath());
            QuestionBankException e = assertThrows(QuestionBankException.class,
                    () -> f.saveAll(bankWithOneHard().subList(0, 35)));
            assertTrue(e.getMessage().contains("no hard question"), e.getMessage());
            assertArrayEquals(before, Files.readAllBytes(f.getPath()));
        }

        @Test
        @DisplayName("what delete allows is still saved: down to exactly 30, with every level kept")
        void downToThirtyAllowed() throws Exception {
            QuestionBankFile f = bank(BuiltInQuestions.all());
            List<Question> thirty = new ArrayList<>(BuiltInQuestions.all().subList(6, 36));
            f.saveAll(thirty);
            assertEquals(thirty, f.load().records());
        }
    }
}
