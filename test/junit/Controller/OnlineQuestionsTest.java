package Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AdminAuth;
import Model.AdminVerifier;
import Model.BuiltInQuestions;
import Model.CsvFileStore;
import Model.Difficulty;
import Model.GameQuestions;
import Model.HistoryFile;
import Model.Question;
import Model.QuestionBankException;
import Model.QuestionBankFile;
import Model.QuestionStore;
import View.AdminPanel;
import View.SegmentedControl;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import javax.swing.AbstractButton;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The screens with the online question database (17.12.2026): requests run away from the event thread, the screens
 * wait and say so, a failed connection offers a retry, and nothing is read from a file instead. The database is an
 * in-memory stand-in; the requests and their answers run when the test says, so "while it is loading" can be checked.
 */
@DisplayName("Online question database on the screens")
class OnlineQuestionsTest {

    /** An online store in memory that can be switched off. */
    static final class MemoryStore implements QuestionStore {
        final List<Question> questions = new ArrayList<>(BuiltInQuestions.all());
        boolean offline;
        int loads;
        int writes;

        @Override
        public CsvFileStore.Rows<Question> load() {
            loads++;
            if (offline) {
                return new CsvFileStore.Rows<>(List.of(), List.of(),
                        "The questions couldn't be loaded: the online question database can't be reached.");
            }
            return new CsvFileStore.Rows<>(List.copyOf(questions), List.of(), null);
        }

        @Override
        public boolean isMissing() {
            return false;
        }

        @Override
        public boolean createIfMissing(List<Question> q) {
            return false;
        }

        private void online(String what) throws QuestionBankException {
            if (offline) {
                throw new QuestionBankException(what + "the online question database can't be reached. Nothing was "
                        + "saved; try again.");
            }
            writes++;
        }

        @Override
        public Question add(Question q) throws QuestionBankException {
            online("The question wasn't added: ");
            Question saved = q.withId(questions.stream().mapToInt(Question::id).max().orElse(0) + 1);
            questions.add(saved);
            return saved;
        }

        @Override
        public Question update(Question shown, Question edited, boolean drop) throws QuestionBankException {
            online("The question wasn't changed: ");
            Question saved = edited.withId(shown.id());
            questions.replaceAll(q -> q.id() == shown.id() ? saved : q);
            return saved;
        }

        @Override
        public void delete(Question shown, boolean drop) throws QuestionBankException {
            online("The question wasn't deleted: ");
            questions.removeIf(q -> q.id() == shown.id());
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

    @TempDir
    Path dir;

    private MemoryStore store;
    private AppController app;
    private AdminPanel panel;
    /** Requests waiting to run, and answers waiting for the event thread. */
    private final Queue<Runnable> requests = new ArrayDeque<>();
    private final Queue<Runnable> answers = new ArrayDeque<>();
    private final List<String> warnings = new ArrayList<>();

    @BeforeEach
    void setUp() {
        store = new MemoryStore();
        AdminVerifier verifier = (u, p) -> "test".equals(u) && "pw".equals(new String(p))
                ? AdminVerifier.Verification.right(null) : AdminVerifier.Verification.wrong();
        app = new AppController(new HistoryFile(dir.resolve("history.csv")), new AdminAuth(verifier, Clock.systemUTC()),
                store);
        app.adminController().setLoginExecutor(Runnable::run);
        app.adminController().setStoreExecutors(requests::add, answers::add);
        app.adminController().setConfirm((t, x) -> true);
        app.loadQuestionsOn(requests::add, answers::add);
        app.onQuestionFileWarning(warnings::add);
        panel = app.adminPanel();
    }

    /** Runs every waiting request and then its answer, as the threads would. */
    private void finishRequests() {
        while (!requests.isEmpty() || !answers.isEmpty()) {
            while (!requests.isEmpty()) {
                requests.poll().run();
            }
            while (!answers.isEmpty()) {
                answers.poll().run();
            }
        }
    }

    private void startGame(Difficulty level) {
        click(app.menuPanel(), "New Game");
        List<JTextField> fields = of(app.setupPanel(), JTextField.class);
        fields.get(0).setText("Mor");
        fields.get(1).setText("Noy");
        for (SegmentedControl<?> s : of(app.setupPanel(), SegmentedControl.class)) {
            if (s.getSelected() instanceof Difficulty) {
                @SuppressWarnings("unchecked")
                SegmentedControl<Difficulty> d = (SegmentedControl<Difficulty>) s;
                d.setSelected(level);
            }
        }
        button(app.setupPanel(), "Start Game").doClick();
    }

    private void logIn() {
        click(app.menuPanel(), "Manage Questions");
        of(app.adminLoginPanel(), JPasswordField.class).get(0).setText("pw");
        for (JTextField t : of(app.adminLoginPanel(), JTextField.class)) {
            if (!(t instanceof JPasswordField)) {
                t.setText("test");
            }
        }
        try {
            // the login's answer is shown on the event thread, as in the app
            javax.swing.SwingUtilities.invokeAndWait(() -> click(app.adminLoginPanel(), "Log In"));
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        assertTrue(app.isShowing(AppController.ADMIN));
    }

    private void type(String text) {
        of(panel, JTextArea.class).get(0).setText(text);
        List<JTextField> fields = of(panel, JTextField.class);
        List<String> a = List.of("Unit", "Integration", "System", "Acceptance");
        for (int i = 0; i < 4; i++) {
            fields.get(i).setText(a.get(i));
        }
        of(panel, JRadioButton.class).get(2).doClick();
    }

    // ---- starting a game

    @Test
    @DisplayName("SB-G01: Start Game loads the questions off the event thread; the button says so until they arrive")
    void loadsBeforeStart() {
        startGame(Difficulty.MEDIUM);
        assertTrue(app.isLoadingQuestions());
        assertTrue(app.setupPanel().isLoading());
        assertTrue(app.isShowing(AppController.SETUP), "the game waits for the questions");
        finishRequests();
        assertTrue(app.isShowing(AppController.GAME));
        assertFalse(app.setupPanel().isLoading(), "the buttons are back for the next game");
        assertTrue(warnings.isEmpty());
        assertEquals(1, store.loads);
    }

    @ParameterizedTest
    @EnumSource(value = Difficulty.class, names = {"MEDIUM", "HARD"})
    @DisplayName("SB-G02: no connection: a medium or hard game starts with the built-in questions and says so")
    void offlineStartsWithBuiltIn(Difficulty level) {
        store.offline = true;
        startGame(level);
        finishRequests();
        assertTrue(app.isShowing(AppController.GAME));
        assertFalse(app.setupPanel().isLoading());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("can't be reached"));
        assertTrue(warnings.get(0).endsWith("The questions built into the game are used instead."));
    }

    @Test
    @DisplayName("SB-G03: after a game with the database, the next one without it has the questions saved then")
    void offlineStartsWithCopy() {
        store.questions.removeIf(q -> q.id() == 1);
        startGame(Difficulty.MEDIUM);
        finishRequests();
        assertEquals(List.of(), warnings);
        assertEquals(store.questions, new QuestionBankFile(dir.resolve(GameQuestions.COPY_NAME)).load().records());
        store.offline = true;
        app.gameController().stop();
        app.showMenu();
        startGame(Difficulty.MEDIUM);
        finishRequests();
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).endsWith("The questions last saved on this computer are used instead."));
    }

    @Test
    @DisplayName("SB-G04: an easy game has no question squares, so it starts even without a connection")
    void easyStartsOffline() {
        store.offline = true;
        startGame(Difficulty.EASY);
        finishRequests();
        assertTrue(warnings.isEmpty(), "it asks no questions, so there is nothing to say");
        assertTrue(app.isShowing(AppController.GAME));
    }

    @Test
    @DisplayName("SB-G05: a second press of Start Game while loading starts nothing more")
    void noDoubleStart() {
        startGame(Difficulty.MEDIUM);
        button(app.setupPanel(), "Loading questions...").doClick();
        assertEquals(1, requests.size());
        finishRequests();
        assertEquals(1, store.loads);
    }

    @Test
    @DisplayName("SB-G06: every new game reads the database again, so the admin's changes reach the next game")
    void nextGameUsesChanges() {
        startGame(Difficulty.MEDIUM);
        finishRequests();
        app.showMenu();
        store.questions.add(new Question(41, "Added online?", Difficulty.MEDIUM, List.of("a", "b", "c", "d"), 0));
        startGame(Difficulty.MEDIUM);
        assertEquals(1, requests.size(), "a new load, not the questions of the first game");
        finishRequests();
        assertEquals(2, store.loads);
        assertTrue(app.isShowing(AppController.GAME));
    }

    // ---- the management screen

    @Test
    @DisplayName("SB-M01: after the login the list loads in the background, with the buttons waiting meanwhile")
    void listLoads() {
        logIn();
        assertTrue(panel.isBusy());
        assertFalse(panel.isSaveEnabled());
        assertTrue(panel.getNotice().contains("Loading"));
        finishRequests();
        assertFalse(panel.isBusy());
        assertEquals(40, panel.getRowCount());
        assertTrue(panel.getSummary().startsWith("40 questions: 13 easy, 14 medium, 13 hard"), panel.getSummary());
    }

    @Test
    @DisplayName("SB-M02: Add Question saves to the database and the list shows it")
    void addOnline() {
        logIn();
        finishRequests();
        type("Which test level checks the whole system?");
        click(panel, "Add Question");
        assertTrue(panel.isBusy());
        finishRequests();
        assertEquals(1, store.writes);
        assertEquals(41, panel.getRowCount());
        assertTrue(panel.getMessage().startsWith("Question 41 was added."), panel.getMessage());
    }

    @Test
    @DisplayName("SB-M03: no connection: the change isn't claimed as saved, the typed text stays, buttons come back")
    void saveOffline() {
        logIn();
        finishRequests();
        type("Which test level checks the whole system?");
        store.offline = true;
        click(panel, "Add Question");
        finishRequests();
        assertTrue(panel.getMessage().contains("can't be reached"), panel.getMessage());
        assertFalse(panel.getMessage().contains("was added"));
        assertFalse(panel.isBusy());
        assertTrue(panel.isSaveEnabled());
        assertEquals("Which test level checks the whole system?", of(panel, JTextArea.class).get(0).getText());
        assertEquals(40, store.questions.size());
    }

    @Test
    @DisplayName("SB-M04: the list couldn't load: nothing can be changed, and Reload tries again")
    void reloadRetries() {
        store.offline = true;
        logIn();
        finishRequests();
        assertTrue(panel.getNotice().contains("Press Reload"), panel.getNotice());
        type("Anything?");
        click(panel, "Add Question");
        assertTrue(requests.isEmpty(), "no change is sent while the list isn't loaded");
        assertTrue(panel.getMessage().contains("Press Reload"));
        store.offline = false;
        click(panel, "Reload");
        finishRequests();
        assertEquals(40, panel.getRowCount());
        assertFalse(panel.getNotice().contains("Press Reload"), "the error is gone");
    }

    @Test
    @DisplayName("SB-M05: edit and delete go to the database; delete asks first")
    void editAndDelete() {
        logIn();
        finishRequests();
        panel.selectRow(4);
        of(panel, JTextArea.class).get(0).setText("Edited online");
        click(panel, "Save Changes");
        finishRequests();
        assertEquals("Edited online", store.questions.get(4).text());
        panel.selectRow(0);
        click(panel, "Delete");
        finishRequests();
        assertEquals(39, store.questions.size());
        assertTrue(panel.getMessage().contains("was deleted"), panel.getMessage());
    }

    @Test
    @DisplayName("SB-M06: logging out while a request runs: its answer is never shown, and no admin is logged in")
    void logoutWhileBusy() {
        logIn();
        finishRequests();
        type("Late question");
        click(panel, "Add Question");
        click(panel, "Log Out");
        assertFalse(app.adminController().isLoggedIn());
        assertFalse(panel.isBusy());
        finishRequests();
        assertEquals(0, panel.getRowCount(), "the list stays empty after logging out");
        assertTrue(app.isShowing(AppController.MENU));
    }

    // ---- helpers

    private static AbstractButton button(Container root, String text) {
        return of(root, AbstractButton.class).stream().filter(b -> text.equals(b.getText())).findFirst()
                .orElseThrow(() -> new AssertionError("no button " + text));
    }

    private static void click(Container root, String text) {
        button(root, text).doClick();
    }

    private static <T> List<T> of(Container root, Class<T> type) {
        List<T> out = new ArrayList<>();
        collect(root, type, out);
        return out;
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
