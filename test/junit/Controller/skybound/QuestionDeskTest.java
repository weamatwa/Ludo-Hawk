package Controller.skybound;

import Model.BuiltInQuestions;
import Model.CsvFileStore;
import Model.Difficulty;
import Model.GameQuestions;
import Model.Question;
import Model.QuestionStore;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The questions of the Skybound screens with a stand-in for the online database. The requests and their answers run
 * when the test says so, and nothing goes over the network.
 */
class QuestionDeskTest {

    /** An online store in memory that can be switched off. It is never changed here. */
    private static final class Online implements QuestionStore {
        private List<Question> questions = BuiltInQuestions.all();
        private List<Integer> skipped = List.of();
        private boolean offline;
        private int loads;

        @Override
        public CsvFileStore.Rows<Question> load() {
            loads++;
            return offline ? new CsvFileStore.Rows<>(List.of(), List.of(), "No connection.")
                    : new CsvFileStore.Rows<>(questions, skipped, null);
        }

        @Override
        public boolean isMissing() {
            return false;
        }

        @Override
        public boolean createIfMissing(List<Question> all) {
            throw new AssertionError("nothing may be written online");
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

        @Override
        public boolean isOnline() {
            return true;
        }
    }

    private static final class Sheets implements QuestionDesk.Screen {
        private final List<String> shown = new ArrayList<>();
        private Runnable stop;

        @Override
        public void loading(Runnable stop) {
            shown.add("loading");
            this.stop = stop;
        }

        @Override
        public void done() {
            shown.add("done");
        }
    }

    private final Online store = new Online();
    private final Sheets sheets = new Sheets();
    private final Queue<Runnable> background = new ArrayDeque<>();
    private final Queue<Runnable> screen = new ArrayDeque<>();
    private final List<QuestionDesk.Bank> started = new ArrayList<>();
    @TempDir
    Path folder;
    private QuestionDesk desk;

    @BeforeEach
    void setUp() {
        desk = new QuestionDesk(new GameQuestions(store, folder.resolve(GameQuestions.COPY_NAME)), sheets,
                background::add, screen::add);
    }

    /** The database answers the oldest request, and the answer reaches the screen. */
    private void answer() {
        background.remove().run();
        screen.remove().run();
    }

    @ParameterizedTest
    @ValueSource(strings = {"MEDIUM", "HARD"})
    @DisplayName("a game with question squares starts once, with the questions of the database, after they are here")
    void loaded(Difficulty level) {
        desk.forGame(level, started::add);
        desk.forGame(level, started::add); // a second click
        assertEquals(0, store.loads, "not on the screen's thread");
        assertTrue(desk.isWaiting());
        assertEquals(1, background.size());
        background.remove().run();
        assertTrue(started.isEmpty(), "the answer isn't used beside the screen's thread");
        screen.remove().run();
        assertEquals(List.of(new QuestionDesk.Bank(BuiltInQuestions.all(), null)), started);
        assertEquals(List.of("loading", "done"), sheets.shown);
        assertFalse(desk.isWaiting());
    }

    @Test
    @DisplayName("every new game reads the questions again")
    void current() {
        desk.forGame(Difficulty.HARD, started::add);
        answer();
        store.questions = BuiltInQuestions.all().subList(0, 31);
        desk.forGame(Difficulty.HARD, started::add);
        answer();
        assertEquals(31, started.get(1).questions().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"MEDIUM", "HARD"})
    @DisplayName("without a connection the game starts with the built-in questions and says so once")
    void offline(Difficulty level) {
        store.offline = true;
        desk.forGame(level, started::add);
        answer();
        assertEquals(1, started.size());
        assertEquals(BuiltInQuestions.all(), started.get(0).questions());
        assertEquals("No connection.\nThe questions built into the game are used instead.", started.get(0).warning());
        assertEquals(List.of("loading", "done"), sheets.shown);
        assertFalse(desk.isWaiting());
    }

    @Test
    @DisplayName("questions read before are used without a connection, and the next game with one is online again")
    void offlineAfterOnline() {
        store.questions = BuiltInQuestions.all().subList(0, 35);
        desk.refresh(q -> { }); // the menu's number is enough to have them
        answer();
        store.offline = true;
        desk.forGame(Difficulty.HARD, started::add);
        answer();
        assertEquals(store.questions, started.get(0).questions());
        assertTrue(started.get(0).warning().endsWith("The questions last saved on this computer are used instead."));
        store.offline = false;
        desk.forGame(Difficulty.HARD, started::add);
        answer();
        assertEquals(new QuestionDesk.Bank(store.questions, null), started.get(1));
    }

    @Test
    @DisplayName("an answer that comes after the player left starts nothing, and doesn't disturb the next request")
    void late() {
        desk.forGame(Difficulty.HARD, started::add);
        desk.stop();
        assertFalse(desk.isWaiting());
        List<QuestionDesk.Bank> next = new ArrayList<>();
        desk.forGame(Difficulty.MEDIUM, next::add);
        answer();
        assertTrue(started.isEmpty());
        assertTrue(next.isEmpty());
        answer();
        assertTrue(started.isEmpty());
        assertEquals(1, next.size());
        assertEquals(List.of("loading", "done", "loading", "done"), sheets.shown);
    }

    @Test
    @DisplayName("a player who cancels while it loads starts nothing, also when there is no connection")
    void cancelled() {
        store.offline = true;
        desk.forGame(Difficulty.HARD, started::add);
        sheets.stop.run();
        assertFalse(desk.isWaiting());
        answer();
        assertTrue(started.isEmpty());
    }

    @Test
    @DisplayName("an easy game starts at once and asks for nothing")
    void easy() {
        store.offline = true;
        desk.forGame(Difficulty.EASY, started::add);
        assertEquals(List.of(new QuestionDesk.Bank(List.of(), null)), started);
        assertTrue(sheets.shown.isEmpty());
        assertTrue(background.isEmpty());
    }

    @Test
    @DisplayName("questions the game can't use, and an empty database, are said")
    void warnings() {
        store.skipped = List.of(4);
        desk.forGame(Difficulty.HARD, started::add);
        answer();
        assertTrue(started.get(0).warning().startsWith("1 question in the online database"));
        store.skipped = List.of();
        store.questions = List.of();
        desk.forGame(Difficulty.HARD, started::add);
        answer();
        assertTrue(started.get(1).warning().contains("has no questions"));
    }

    @Test
    @DisplayName("the menu's number never waits: what is known, then what is there now, and nothing without a connection")
    void refresh() {
        List<Integer> counts = new ArrayList<>();
        store.offline = true;
        desk.refresh(bank -> counts.add(bank.size()));
        assertTrue(counts.isEmpty());
        answer();
        assertTrue(counts.isEmpty());
        store.offline = false;
        desk.refresh(bank -> counts.add(bank.size()));
        desk.refresh(bank -> counts.add(bank.size()));
        assertEquals(1, background.size(), "one request at a time");
        answer();
        desk.refresh(bank -> counts.add(bank.size()));
        assertEquals(List.of(BuiltInQuestions.all().size(), BuiltInQuestions.all().size()), counts);
        assertTrue(sheets.shown.isEmpty());
        assertFalse(desk.isWaiting());
    }

    @Test
    @DisplayName("practice and the progress work without a connection too, and take the online questions once it is back")
    void practice() {
        store.offline = true;
        store.questions = BuiltInQuestions.all().subList(0, 35);
        List<List<Question>> got = new ArrayList<>();
        desk.ifPossible(got::add);
        answer();
        desk.forPractice(got::add);
        answer();
        assertEquals(List.of(BuiltInQuestions.all(), BuiltInQuestions.all()), got);
        store.offline = false;
        desk.ifPossible(got::add);
        answer();
        assertEquals(store.questions, got.get(2), "replacements aren't kept as the known questions");
        desk.ifPossible(got::add);
        assertEquals(store.questions, got.get(3), "the topics are known by now");
    }

    @ParameterizedTest
    @ValueSource(strings = {"--shots", "--clips", "--perf", "--opening-shots", "--dice-shots", "--academy-shots",
            "--fork-shots", "--chronicle-shots", "--proof-shots", "--feature-shots", "--online-shots", "--demo"})
    @DisplayName("a run for measurements or the demo has the built-in questions in its own folder, never the network")
    void measuring(String flag, @TempDir Path dir) {
        SessionBank bank = SessionBank.of(List.of(flag, "x"), () -> dir, () -> {
            throw new AssertionError("the online database was opened");
        });
        assertFalse(bank.store().isOnline());
        QuestionDesk own = new QuestionDesk(new GameQuestions(bank.store(), dir.resolve("copy.csv")), sheets, r -> {
            throw new AssertionError("no thread is needed");
        }, Runnable::run);
        own.forGame(Difficulty.HARD, started::add);
        own.refresh(q -> assertEquals(BuiltInQuestions.all(), q));
        assertEquals(List.of(new QuestionDesk.Bank(BuiltInQuestions.all(), null)), started);
        assertTrue(sheets.shown.isEmpty());
        assertTrue(Files.exists(dir.resolve("questions.csv")));
        assertNotNull(bank.admin().get().name());
        assertNull(bank.admin().get().problem());
    }

    @Test
    @DisplayName("a player's game has the online database")
    void player() {
        IllegalStateException opened = new IllegalStateException();
        assertEquals(opened, assertThrows(IllegalStateException.class, () -> SessionBank.of(List.of("--skybound"),
                () -> {
                    throw new AssertionError("no folder of its own");
                }, () -> {
                    throw opened;
                })));
    }
}
