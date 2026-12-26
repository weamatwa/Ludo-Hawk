package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which questions a game has with and without the online database. Nothing goes over the network. */
@DisplayName("Questions without the internet")
class GameQuestionsTest {

    /** An online store that only reads: whatever would change it fails the test. */
    private static final class Online implements QuestionStore {
        private List<Question> questions = BuiltInQuestions.all().subList(0, 35);
        private List<Integer> skipped = List.of();
        private String error;
        private boolean broken;

        @Override
        public CsvFileStore.Rows<Question> load() {
            if (broken) {
                throw new IllegalStateException("not JSON");
            }
            return error != null ? new CsvFileStore.Rows<>(List.of(), List.of(), error)
                    : new CsvFileStore.Rows<>(questions, skipped, null);
        }

        @Override
        public boolean isMissing() {
            throw new AssertionError();
        }

        @Override
        public boolean createIfMissing(List<Question> all) {
            throw new AssertionError();
        }

        @Override
        public Question add(Question question) {
            throw new AssertionError();
        }

        @Override
        public Question update(Question shown, Question edited, boolean drop) {
            throw new AssertionError();
        }

        @Override
        public void delete(Question shown, boolean drop) {
            throw new AssertionError();
        }

        @Override
        public String name() {
            return "the online question database";
        }
    }

    private static final String NO_NET = "The questions couldn't be loaded: no connection.";

    @TempDir
    Path dir;
    private Path copy;
    private final Online store = new Online();
    private GameQuestions questions;

    @BeforeEach
    void setUp() {
        copy = dir.resolve(GameQuestions.COPY_NAME);
        questions = new GameQuestions(store, copy);
    }

    private void assertBuiltIn(GameQuestions.Loaded loaded) {
        assertEquals(BuiltInQuestions.all(), loaded.rows().records());
        assertNull(loaded.rows().error());
        assertTrue(loaded.isOffline());
        assertTrue(loaded.notice().endsWith("\n" + GameQuestions.FROM_GAME), loaded.notice());
    }

    @Test
    @DisplayName("with the database its questions are used and saved, and no temporary file stays")
    void online() throws IOException {
        GameQuestions.Loaded loaded = questions.load();
        assertEquals(store.questions, loaded.rows().records());
        assertFalse(loaded.isOffline());
        assertEquals(store.questions, new QuestionBankFile(copy).load().records());
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of(copy), files.toList());
        }
    }

    @Test
    @DisplayName("without it the saved copy is used, and the notice says why and which questions these are")
    void saved() {
        questions.load();
        store.error = NO_NET;
        GameQuestions.Loaded loaded = questions.load();
        assertEquals(store.questions, loaded.rows().records());
        assertEquals(NO_NET + "\n" + GameQuestions.FROM_COPY, loaded.notice());
    }

    @Test
    @DisplayName("without a copy the built-in questions are used, and they aren't saved as if they came from the database")
    void builtIn() {
        store.error = NO_NET;
        assertBuiltIn(questions.load());
        assertFalse(Files.exists(copy));
    }

    @Test
    @DisplayName("an answer that can't be understood counts as no database")
    void broken() {
        store.broken = true;
        assertBuiltIn(questions.load());
    }

    @Test
    @DisplayName("the next game tries the database again")
    void backOnline() {
        store.error = NO_NET;
        questions.load();
        store.error = null;
        assertFalse(questions.load().isOffline());
    }

    @Test
    @DisplayName("what the admin changed is in the copy after the next game")
    void changed() {
        questions.load();
        store.questions = BuiltInQuestions.all().subList(1, 40);
        questions.load();
        store.error = NO_NET;
        assertEquals(store.questions, questions.load().rows().records());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "half", "row", "header", "easy only", "folder"})
    @DisplayName("a copy that is empty, cut off, damaged or without a level isn't used, and the next one online repairs it")
    void damaged(String how) throws IOException {
        questions.load();
        String text = Files.readString(copy);
        List<String> lines = text.lines().toList();
        switch (how) {
            case "" -> Files.writeString(copy, "");
            case "half" -> Files.writeString(copy, text.substring(0, text.length() / 2 + 7));
            case "row" -> Files.writeString(copy, text + "41,easy,only a question\r\n");
            case "header" -> Files.writeString(copy, "something else\r\n" + text);
            case "easy only" -> Files.writeString(copy, String.join("\r\n", lines.stream()
                    .filter(l -> l.startsWith("id,") || l.contains(",easy,")).toList()) + "\r\n");
            default -> {
                Files.delete(copy);
                Files.createDirectory(copy);
            }
        }
        store.error = NO_NET;
        assertBuiltIn(questions.load());
        store.error = null;
        assertFalse(questions.load().isOffline());
        store.error = NO_NET;
        assertEquals(store.questions, questions.load().rows().records());
    }

    @Test
    @DisplayName("where nothing can be written the game still has its questions")
    void readOnly() {
        GameQuestions nowhere = new GameQuestions(store, dir.resolve("missing").resolve("copy.csv"));
        assertEquals(store.questions, nowhere.load().rows().records());
        store.error = NO_NET;
        assertBuiltIn(nowhere.load());
    }

    @Test
    @DisplayName("a database without questions of one level doesn't replace a copy that has them all")
    void poorer() {
        questions.load();
        List<Question> before = store.questions;
        store.questions = before.stream().filter(q -> q.level() != Difficulty.HARD).toList();
        assertEquals(store.questions, questions.load().rows().records(), "the game still has what is in the database");
        store.error = NO_NET;
        assertEquals(before, questions.load().rows().records());
    }

    @Test
    @DisplayName("missing or wrong settings: games have questions, but nothing can be changed")
    void noSettings() {
        QuestionStore unset = OnlineQuestionBank.open(new SupabaseConfig.Loaded(null, "it isn't set up")).store();
        GameQuestions.Loaded loaded = new GameQuestions(unset, copy).load();
        assertBuiltIn(loaded);
        assertTrue(loaded.notice().contains("it isn't set up"));
        assertThrows(QuestionBankException.class, () -> unset.add(BuiltInQuestions.all().get(0)));
        assertThrows(QuestionBankException.class, () -> unset.delete(BuiltInQuestions.all().get(0), false));
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("the built-in questions have enough of every level for a game")
    void enough(Difficulty level) {
        assertTrue(BuiltInQuestions.all().stream().filter(q -> q.level() == level).count() >= 10);
    }
}
