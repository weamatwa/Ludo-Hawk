package Model;

import static Model.QuestionTest.ANSWERS;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T2.15 fixes to the data files: the 30-question floor holds for every rewrite (CR-5), and a folder that can't be
 * written to, or a jar folder that can't be found, is reported in plain words instead of silently (PK-5). Every file
 * is in a temp folder.
 */
@DisplayName("Data file fixes (T2.15: CR-5, PK-5)")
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

    @Nested
    @DisplayName("PK-5: a folder that can't be written to is reported in plain words")
    class ReadOnlyFolder {

        @Test
        @DisplayName("the reason names the folder, not the temporary file the system was making")
        void reasonInPlainWords() {
            Path folder = dir.resolve("game");
            String denied = CsvFileStore.whyNotCreated(new AccessDeniedException(folder.resolve("questions123.tmp").toString()), folder);
            assertTrue(denied.contains("can't be written to") && denied.contains(folder.toString()), denied);
            assertFalse(denied.contains(".tmp"), denied);
            String missing = CsvFileStore.whyNotCreated(new NoSuchFileException(folder.resolve("questions123.tmp").toString()), folder);
            assertTrue(missing.contains("doesn't exist") && !missing.contains(".tmp"), missing);
        }

        @Test
        @DisplayName("questions.csv that can't be created says why, without a temporary file's name")
        void questionsMessage() {
            Path folder = dir.resolve("no such folder");
            QuestionBankFile f = new QuestionBankFile(folder.resolve(QuestionBankFile.FILE_NAME));
            QuestionBankException e = assertThrows(QuestionBankException.class, () -> f.createIfMissing(BuiltInQuestions.all()));
            assertTrue(e.getMessage().startsWith("The question file questions.csv was missing and couldn't be created: its "
                    + "folder, " + folder.toAbsolutePath() + ", doesn't exist"), e.getMessage());
            assertFalse(e.getMessage().contains(".tmp"), e.getMessage());
        }

        @Test
        @DisplayName("admin.txt that can't be written: the predefined admin works for this run, with a warning saying so")
        void adminWarning() {
            Path file = dir.resolve("no such folder").resolve(AdminAccountFile.FILE_NAME);
            AdminAccountFile.Loaded loaded = new AdminAccountFile(file).load();
            assertSame(AdminCredential.PREDEFINED, loaded.credential());
            assertFalse(loaded.created());
            assertNotNull(loaded.warning(), "no longer silent");
            assertTrue(loaded.warning().startsWith("admin.txt couldn't be created: its folder"), loaded.warning());
            assertTrue(loaded.warning().contains("isn't saved"), loaded.warning());
            assertFalse(loaded.warning().contains(".tmp"), loaded.warning());
        }

        @Test
        @DisplayName("an admin.txt that was written has no warning")
        void noWarningWhenWritten() {
            AdminAccountFile.Loaded loaded = new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME)).load();
            assertTrue(loaded.created());
            assertEquals(null, loaded.warning());
        }

        @Test
        @DisplayName("the login passes the warning on, and the login still works")
        void loginPassesTheWarningOn() {
            AdminAuth auth = new AdminAuth(new AdminAccountFile(dir.resolve("missing").resolve(AdminAccountFile.FILE_NAME)));
            AdminAuth.Attempt attempt = auth.logIn("test", "test123".toCharArray());
            assertEquals(AdminAuth.Result.LOGGED_IN, attempt.result());
            assertNotNull(attempt.warning(), "a warning is given");
            assertTrue(attempt.warning().startsWith("admin.txt couldn't be created"), attempt.warning());
        }
    }

    @Nested
    @DisplayName("PK-5: the jar's folder that can't be found is reported, not silent")
    class JarFolder {

        @Test
        @DisplayName("a location that isn't a valid URI falls back to the working folder, and the reason is kept and reported")
        @SuppressWarnings("deprecation")
        void badLocation() throws Exception {
            URL bad = new URL("file:/C:/a folder with spaces/LudoHawk.jar");
            Path p = CsvFileStore.besideTheJar("history.csv", () -> bad);
            assertEquals(Path.of("history.csv").toAbsolutePath(), p);
            String warning = CsvFileStore.locationWarning();
            assertNotNull(warning);
            assertTrue(warning.contains("history.csv is kept in the working folder"), warning);
        }

        @Test
        @DisplayName("no location at all falls back the same way, with a warning")
        void noLocation() {
            Path p = CsvFileStore.besideTheJar("questions.csv", () -> null);
            assertEquals(Path.of("questions.csv").toAbsolutePath(), p);
            assertTrue(CsvFileStore.locationWarning().contains("questions.csv is kept in the working folder"),
                    CsvFileStore.locationWarning());
        }
    }
}
