package Controller;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.HistoryFile;
import Model.Question;
import Model.QuestionBankFile;
import View.AdminPanel;
import View.SegmentedControl;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T2.12 in the real app: the logged-in admin sees, adds, edits and deletes questions on the management screen
 * (FR-44 to FR-48), every action is checked in the controller (NFR-05), and file problems give a message instead of a
 * crash or a lost question (NFR-04). Every file is in a temp folder.
 */
@DisplayName("Question management (FR-44 - FR-48, NFR-04, NFR-05)")
class QuestionManagementTest {

    @TempDir
    Path dir;

    private Path bankFile;
    private AppController app;
    private AdminPanel panel;
    private final List<String> confirmations = new ArrayList<>();
    private boolean answerYes = true;

    @BeforeEach
    void app() {
        bankFile = dir.resolve(QuestionBankFile.FILE_NAME);
        app = newApp();
    }

    private AppController newApp() {
        AppController a = new AppController(new HistoryFile(dir.resolve("history.csv")),
                new AdminAuth(new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME))), new QuestionBankFile(bankFile));
        a.adminController().setLoginExecutor(Runnable::run);
        a.onQuestionFileWarning(w -> { });
        a.adminController().setConfirm((title, text) -> {
            confirmations.add(title);
            return answerYes;
        });
        panel = a.adminPanel();
        return a;
    }

    private void logIn() {
        click(app.menuPanel(), "Manage Questions");
        for (Component c : all(app.adminLoginPanel())) {
            if (c instanceof JPasswordField p) {
                p.setText("test123");
            } else if (c instanceof JTextField t) {
                t.setText("test");
            }
        }
        try {
            SwingUtilities.invokeAndWait(() -> click(app.adminLoginPanel(), "Log In"));
        } catch (InterruptedException | InvocationTargetException e) {
            throw new AssertionError(e);
        }
        assertTrue(app.isShowing(AppController.ADMIN));
    }

    /** Types a question into the form, as the admin would. {@code correct} is 0 to 3, or -1 to mark none. */
    @SuppressWarnings("unchecked")
    private void type(String text, Difficulty level, List<String> answers, int correct) {
        for (Component c : all(panel)) {
            if (c instanceof JTextArea a) {
                a.setText(text);
            } else if (c instanceof SegmentedControl<?> s) {
                ((SegmentedControl<Difficulty>) s).setSelected(level);
            }
        }
        List<JTextField> fields = of(JTextField.class);
        List<JRadioButton> radios = of(JRadioButton.class);
        for (int i = 0; i < 4; i++) {
            fields.get(i).setText(answers.get(i));
        }
        if (correct >= 0) {
            radios.get(correct).doClick();
        }
    }

    private <T> List<T> of(Class<T> type) {
        return all(panel).stream().filter(type::isInstance).map(type::cast).toList();
    }

    private static final List<String> ANSWERS = List.of("Model", "View", "Controller", "Database");

    private byte[] bytes() throws Exception {
        return Files.readAllBytes(bankFile);
    }

    private List<Question> fileQuestions() {
        return new QuestionBankFile(bankFile).load().records();
    }

    // ---- who may do it (FR-43, NFR-05) ----

    @Test
    @DisplayName("without a login every question action is refused in the controller, and nothing is read or written")
    void everyActionNeedsTheLogin() {
        AdminController admin = app.adminController();
        assertThrows(SecurityException.class, admin::reload);
        assertThrows(SecurityException.class, admin::save);
        assertThrows(SecurityException.class, admin::delete);
        assertThrows(SecurityException.class, admin::newQuestion);
        assertThrows(SecurityException.class, admin::selectRow);
        assertThrows(SecurityException.class, admin::showManagement);
        assertEquals(0, panel.getRowCount());
        assertFalse(Files.exists(bankFile));
    }

    @Test
    @DisplayName("after Log Out, or going back to the menu, the actions are refused again and the list is empty")
    void refusedAfterLeaving() {
        logIn();
        click(panel, "Log Out");
        assertThrows(SecurityException.class, app.adminController()::save);
        assertThrows(SecurityException.class, app.adminController()::delete);
        assertEquals(0, panel.getRowCount());

        logIn();
        app.showMenu();
        assertThrows(SecurityException.class, app.adminController()::reload);
        assertEquals(0, panel.getRowCount());
    }

    // ---- viewing (FR-44) ----

    @Test
    @DisplayName("with no questions.csv yet the built-in questions are listed, and just looking writes nothing")
    void viewingWithoutAFile() {
        logIn();
        assertEquals(40, panel.getRowCount());
        assertEquals("40 questions: 13 easy, 14 medium, 13 hard", panel.getSummary());
        assertTrue(panel.getNotice().contains("doesn't exist yet"), panel.getNotice());
        assertFalse(Files.exists(bankFile), "viewing never creates the file");
    }

    // was one test, listAndForm; the list, a selected question and the New button are separate tests now (T3.11, Samir)

    @Test
    @DisplayName("every question is listed with its id, level, text and correct answer")
    void listShowsEachQuestion() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        logIn();
        assertEquals("", panel.getNotice());
        Question q29 = BuiltInQuestions.all().get(28);
        assertEquals("29", panel.getCellText(28, 0));
        assertEquals("Hard", panel.getCellText(28, 1));
        assertEquals(q29.text(), panel.getCellText(28, 2));
        assertEquals("4. 4", panel.getCellText(28, 3));
    }

    @Test
    @DisplayName("selecting a question shows all 4 answers with the correct one marked, ready to save or delete")
    void selectingFillsTheForm() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        logIn();
        Question q29 = BuiltInQuestions.all().get(28);
        panel.selectRow(28);
        assertEquals("Question 29", panel.getFormTitle());
        assertEquals(q29.answers(), of(JTextField.class).stream().map(JTextField::getText).toList());
        assertTrue(of(JRadioButton.class).get(3).isSelected(), "answer 4 is the correct one");
        assertEquals("Save Changes", panel.getSaveLabel());
        assertTrue(panel.isDeleteEnabled());
    }

    @Test
    @DisplayName("New after a selection clears the form for a new question, and Delete is off")
    void newClearsTheForm() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        logIn();
        panel.selectRow(28);
        click(panel, "New");
        assertEquals("New question", panel.getFormTitle());
        assertFalse(panel.isDeleteEnabled());
    }

    // ---- adding (FR-45) ----

    @Test
    @DisplayName("adding a valid question: the file is created from the built-in bank plus it, id 41, and the next game uses it")
    void addQuestion() throws Exception {
        logIn();
        type("Which MVC part handles user input?", Difficulty.HARD, ANSWERS, 2);
        click(panel, "Add Question");
        assertEquals("Question 41 was added. It is used from the next game.", panel.getMessage());
        List<Question> saved = fileQuestions();
        assertEquals(41, saved.size());
        assertEquals(BuiltInQuestions.all(), saved.subList(0, 40), "the built-in questions are kept");
        assertEquals(new Question(41, "Which MVC part handles user input?", Difficulty.HARD, ANSWERS, 2), saved.get(40));
        assertEquals(41, panel.getRowCount());
        assertEquals("Question 41", panel.getFormTitle());

        click(panel, "Log Out");
        Game game = start(app);
        assertEquals(saved, game.getQuestions(), "the next game reads the changed file (FR-48, answer 53)");
        app.gameController().stop();
    }

    @Test
    @DisplayName("an invalid question isn't added, the reason is shown, and the form keeps what was typed (FR-45)")
    void invalidNotAdded() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        logIn();
        byte[] before = bytes();
        record Case(String text, List<String> answers, int correct, String reason) { }
        List<Case> cases = List.of(
                new Case("  ", ANSWERS, 0, "the question has no text"),
                new Case("Q?", List.of("a", "b", "", "d"), 0, "answer 3 is empty"),
                new Case("Q?", List.of("a", "b", "A", "d"), 0, "two answers are the same"),
                new Case("Q?", ANSWERS, -1, "choose which of the 4 answers is correct"));
        for (Case c : cases) {
            click(panel, "New");
            type(c.text(), Difficulty.EASY, c.answers(), c.correct());
            click(panel, "Add Question");
            assertTrue(panel.getMessage().startsWith("The question wasn't added: " + c.reason()), panel.getMessage());
            assertArrayEquals(before, bytes(), "the file isn't changed");
            assertEquals(c.answers(), of(JTextField.class).stream().map(JTextField::getText).toList());
        }
    }

    @Test
    @DisplayName("line breaks typed into the question become spaces, so every question stays one line in the file")
    void oneLine() throws Exception {
        logIn();
        type("First line\nsecond line", Difficulty.MEDIUM, ANSWERS, 0);
        click(panel, "Add Question");
        assertEquals("First line second line", fileQuestions().get(40).text());
    }

    // ---- editing (FR-46) ----

    @Test
    @DisplayName("editing keeps the id and place; the change is saved and the other questions are untouched")
    void editQuestion() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        logIn();
        panel.selectRow(4);
        type("A requirement about response time is what kind of requirement?", Difficulty.MEDIUM,
                List.of("Functional", "Domain", "Non-functional", "User story"), 2);
        click(panel, "Save Changes");
        assertEquals("Question 5 was saved. It is used from the next game.", panel.getMessage());
        List<Question> after = fileQuestions();
        assertEquals(40, after.size());
        assertEquals(new Question(5, "A requirement about response time is what kind of requirement?", Difficulty.MEDIUM,
                List.of("Functional", "Domain", "Non-functional", "User story"), 2), after.get(4));
        List<Question> others = new ArrayList<>(after);
        others.remove(4);
        List<Question> builtOthers = new ArrayList<>(BuiltInQuestions.all());
        builtOthers.remove(4);
        assertEquals(builtOthers, others);
        assertEquals("Question 5", panel.getFormTitle(), "the edited question stays open");
    }

    @Test
    @DisplayName("an invalid edit doesn't change the original question (FR-46)")
    void invalidEdit() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        logIn();
        byte[] before = bytes();
        panel.selectRow(0);
        of(JTextField.class).get(1).setText("");
        click(panel, "Save Changes");
        assertEquals("The question wasn't changed: answer 2 is empty.", panel.getMessage());
        assertArrayEquals(before, bytes());
    }

    @Test
    @DisplayName("editing a built-in question before the file exists creates the file first, so nothing else is lost")
    void editWithoutAFile() {
        logIn();
        panel.selectRow(0);
        of(JTextArea.class).get(0).setText("What are the four basic activities of the software process?");
        click(panel, "Save Changes");
        List<Question> after = fileQuestions();
        assertEquals(40, after.size());
        assertEquals("What are the four basic activities of the software process?", after.get(0).text());
    }

    @Test
    @DisplayName("a question changed in the file after the list was shown isn't overwritten; the message says to reload")
    void changedMeanwhile() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        logIn();
        panel.selectRow(2);
        List<Question> meanwhile = new ArrayList<>(BuiltInQuestions.all());
        Question q3 = meanwhile.get(2);
        meanwhile.set(2, new Question(3, "Changed in the file", q3.level(), q3.answers(), q3.correctAnswer()));
        new QuestionBankFile(bankFile).saveAll(meanwhile);
        byte[] before = bytes();

        of(JTextArea.class).get(0).setText("My edit");
        click(panel, "Save Changes");
        assertTrue(panel.getMessage().contains("was changed in the question file"), panel.getMessage());
        assertArrayEquals(before, bytes());
        assertEquals("Changed in the file", panel.getCellText(2, 2), "the list now shows the file as it is");
    }

    /** CR-10: after a failed save the form shows the text the way a save would keep it, as everywhere else. */
    @Test
    @DisplayName("after a failed save the form keeps what was typed with line breaks made spaces, as saving does")
    void failedSaveKeepsTheTextOnOneLine() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        logIn();
        panel.selectRow(2);
        List<Question> meanwhile = new ArrayList<>(BuiltInQuestions.all());
        Question q3 = meanwhile.get(2);
        meanwhile.set(2, new Question(3, "Changed in the file", q3.level(), q3.answers(), q3.correctAnswer()));
        new QuestionBankFile(bankFile).saveAll(meanwhile);

        of(JTextArea.class).get(0).setText("My edit\nover two lines");
        click(panel, "Save Changes");
        assertTrue(panel.getMessage().contains("was changed in the question file"), panel.getMessage());
        assertEquals("My edit over two lines", of(JTextArea.class).get(0).getText());
    }

    // ---- deleting (FR-47) ----

    @Test
    @DisplayName("Delete asks first: No keeps the question, Yes deletes it from the file")
    void deleteAfterConfirmation() throws Exception {
        List<Question> bank = new ArrayList<>(BuiltInQuestions.all());
        new QuestionBankFile(bankFile).createIfMissing(bank);
        logIn();
        byte[] before = bytes();
        panel.selectRow(10);
        answerYes = false;
        click(panel, "Delete");
        assertEquals(List.of("Delete question 11"), confirmations);
        assertEquals("Question 11 wasn't deleted.", panel.getMessage());
        assertArrayEquals(before, bytes());

        answerYes = true;
        click(panel, "Delete");
        bank.remove(10);
        assertEquals(bank, fileQuestions());
        assertEquals(39, panel.getRowCount());
        assertEquals("Question 11 was deleted. The next game won't ask it.", panel.getMessage());
        assertEquals("New question", panel.getFormTitle());
    }

    @Test
    @DisplayName("Delete with nothing chosen says to choose a question; nothing is asked or changed")
    void deleteNothing() throws Exception {
        logIn();
        app.adminController().delete();
        assertEquals("Choose a question in the list first.", panel.getMessage());
        assertTrue(confirmations.isEmpty());
        assertFalse(Files.exists(bankFile));
    }

    @Test
    @DisplayName("deleting below 30 questions is refused with the reason, and the file isn't changed (FR-47)")
    void deleteRefusedAtThirty() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all().subList(0, 30));
        logIn();
        byte[] before = bytes();
        panel.selectRow(0);
        click(panel, "Delete");
        assertTrue(panel.getMessage().contains("at least 30 questions"), panel.getMessage());
        assertArrayEquals(before, bytes());
        assertEquals(30, panel.getRowCount());
    }

    /** CR-4 (audit F2): the refusal used to come only after "This can't be undone" was answered Yes. */
    @Test
    @DisplayName("at 30 questions Delete is refused at once with the reason, without asking to confirm first (FR-47)")
    void deleteAtThirtyRefusedBeforeAsking() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all().subList(0, 30));
        logIn();
        byte[] before = bytes();
        panel.selectRow(0);
        click(panel, "Delete");
        assertEquals(List.of(), confirmations, "no confirmation for a delete that would be refused");
        assertTrue(panel.getMessage().contains("at least 30 questions"), panel.getMessage());
        assertArrayEquals(before, bytes());
        assertEquals(30, panel.getRowCount());
    }

    @Test
    @DisplayName("the last question of a level is refused at once with the reason, without asking to confirm first (FR-47)")
    void deleteLastOfLevelRefusedBeforeAsking() throws Exception {
        List<Question> bank = new ArrayList<>();
        for (int id = 1; id <= 35; id++) {
            bank.add(new Question(id, "Question " + id + "?", id % 2 == 0 ? Difficulty.EASY : Difficulty.MEDIUM, ANSWERS, 0));
        }
        bank.add(new Question(36, "The only hard one?", Difficulty.HARD, ANSWERS, 0));
        new QuestionBankFile(bankFile).createIfMissing(bank);
        logIn();
        byte[] before = bytes();
        panel.selectRow(35);
        click(panel, "Delete");
        assertEquals(List.of(), confirmations);
        assertTrue(panel.getMessage().contains("it is the last hard question"), panel.getMessage());
        assertArrayEquals(before, bytes());

        panel.selectRow(0);
        click(panel, "Delete");
        assertEquals(List.of("Delete question 1"), confirmations, "a delete the rules allow still asks first");
        assertEquals(35, fileQuestions().size());
    }

    // ---- file problems (NFR-04) ----

    @Test
    @DisplayName("rows that can't be read: editing asks first; No saves nothing, Yes saves and keeps their text aside")
    void unreadableRows() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        Files.writeString(bankFile, Files.readString(bankFile) + "99,easy,Broken row\r\n", StandardCharsets.UTF_8);
        logIn();
        assertTrue(panel.getNotice().contains("Line 42"), panel.getNotice());
        byte[] before = bytes();
        panel.selectRow(0);
        of(JTextArea.class).get(0).setText("Edited question?");
        answerYes = false;
        click(panel, "Save Changes");
        assertEquals(List.of("Rows that can't be read"), confirmations);
        assertTrue(panel.getMessage().startsWith("Nothing was saved. Fix line 42"), panel.getMessage());
        assertArrayEquals(before, bytes());

        answerYes = true;
        click(panel, "Save Changes");
        assertEquals("Edited question?", fileQuestions().get(0).text());
        assertTrue(Files.readString(dir.resolve(QuestionBankFile.FILE_NAME + ".dropped.txt")).contains("Broken row"));
        assertEquals("", panel.getNotice());
    }

    @Test
    @DisplayName("adding to a file with unreadable rows keeps them, without asking")
    void addKeepsUnreadableRows() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        Files.writeString(bankFile, Files.readString(bankFile) + "99,easy,Broken row\r\n", StandardCharsets.UTF_8);
        logIn();
        type("New question?", Difficulty.EASY, ANSWERS, 1);
        click(panel, "Add Question");
        assertTrue(confirmations.isEmpty());
        assertTrue(Files.readString(bankFile).contains("99,easy,Broken row"));
        assertEquals(new Question(100, "New question?", Difficulty.EASY, ANSWERS, 1), fileQuestions().get(40),
                "the new id is above the broken row's, so they never clash");
    }

    @Test
    @DisplayName("a file that can't be read is shown as an error; nothing can be saved and the file isn't touched")
    void damagedFile() throws Exception {
        byte[] damaged = "something,else\r\n1,easy,Q,a,b,c,d,1\r\n".getBytes(StandardCharsets.UTF_8);
        Files.write(bankFile, damaged);
        logIn();
        assertEquals(0, panel.getRowCount());
        assertTrue(panel.getNotice().contains("Nothing can be changed here until the file is fixed"), panel.getNotice());
        type("Q?", Difficulty.EASY, ANSWERS, 0);
        click(panel, "Add Question");
        assertTrue(panel.getMessage().startsWith("Nothing was saved, because the question file can't be read"),
                panel.getMessage());
        assertArrayEquals(damaged, bytes());
    }

    @Test
    @DisplayName("when the folder can't be written to, adding shows the error and the app keeps working")
    void cannotWrite() {
        bankFile = dir.resolve("no-such-folder").resolve(QuestionBankFile.FILE_NAME);
        app = newApp();
        logIn();
        type("Q?", Difficulty.EASY, ANSWERS, 0);
        click(panel, "Add Question");
        assertTrue(panel.getMessage().contains("couldn't be created"), panel.getMessage());
        assertFalse(Files.exists(bankFile.getParent()));
        assertTrue(app.isShowing(AppController.ADMIN));
    }

    @Test
    @DisplayName("the last question of a level can't be moved to another level, as it can't be deleted (FR-47, answer 82)")
    void editCannotEmptyALevel() throws Exception {
        List<Question> bank = new ArrayList<>(BuiltInQuestions.all().subList(0, 36));
        bank.removeIf(q -> q.level() == Difficulty.HARD);
        int id = 100;
        while (bank.size() < 35) {
            Question e = BuiltInQuestions.all().get(0);
            bank.add(new Question(id++, "Copy " + id + " " + e.text(), e.level(), e.answers(), e.correctAnswer()));
        }
        Question onlyHard = new Question(id, "The only hard question", Difficulty.HARD, ANSWERS, 0);
        bank.add(onlyHard);
        new QuestionBankFile(bankFile).createIfMissing(bank);
        logIn();
        byte[] before = bytes();
        panel.selectRow(bank.size() - 1);
        type("The only hard question", Difficulty.EASY, ANSWERS, 0);
        click(panel, "Save Changes");
        assertTrue(panel.getMessage().startsWith("The question wasn't changed: it is the last hard question"),
                panel.getMessage());
        assertArrayEquals(before, bytes());

        type("The only hard question, reworded", Difficulty.HARD, ANSWERS, 0);
        click(panel, "Save Changes");
        assertEquals("The only hard question, reworded", fileQuestions().get(bank.size() - 1).text(),
                "its text can still be edited");
    }

    @Test
    @DisplayName("a question deleted from the file while it was open: nothing is saved, and the message says what to do")
    void deletedMeanwhile() throws Exception {
        List<Question> bank = new ArrayList<>(BuiltInQuestions.all());
        new QuestionBankFile(bankFile).createIfMissing(bank);
        logIn();
        panel.selectRow(7);
        bank.remove(7);
        new QuestionBankFile(bankFile).saveAll(bank);
        byte[] before = bytes();
        of(JTextArea.class).get(0).setText("My edit");
        click(panel, "Save Changes");
        assertTrue(panel.getMessage().contains("is no longer in the question file")
                && panel.getMessage().contains("press New"), panel.getMessage());
        assertArrayEquals(before, bytes());
        assertEquals(39, panel.getRowCount());
    }

    @Test
    @DisplayName("a read-only questions.csv: the change isn't saved, the message says how to fix it, and once fixed saving works (NFR-08)")
    void readOnlyFile() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        logIn();
        Assumptions.assumeTrue(bankFile.toFile().setReadOnly() && !Files.isWritable(bankFile), "read-only not supported here");
        try {
            byte[] before = bytes();
            panel.selectRow(0);
            of(JTextArea.class).get(0).setText("Edited while read-only");
            click(panel, "Save Changes");
            assertTrue(panel.getMessage().contains("Close questions.csv if it is open in another program such as Excel, "
                    + "check that questions.csv, questions.csv.bak and their folder aren't read-only, then try again."),
                    panel.getMessage());
            assertArrayEquals(before, bytes());
            assertTrue(app.isShowing(AppController.ADMIN), "the app keeps working");
            assertEquals("Edited while read-only", of(JTextArea.class).get(0).getText(), "what was typed is kept");

            // the admin follows the advice, and the same Save Changes now works (Stage B: the backup used to stay read-only)
            assertTrue(bankFile.toFile().setWritable(true));
            click(panel, "Save Changes");
            assertEquals("Question 1 was saved. It is used from the next game.", panel.getMessage());
            assertEquals("Edited while read-only", fileQuestions().get(0).text());
            assertArrayEquals(before, Files.readAllBytes(dir.resolve(QuestionBankFile.FILE_NAME + ".bak")),
                    "the backup is the file before this save");
        } finally {
            bankFile.toFile().setWritable(true);
        }
    }

    @Test
    @DisplayName("a message that needs no fix keeps its own text, without the file advice")
    void noAdviceForRules() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all().subList(0, 30));
        logIn();
        panel.selectRow(0);
        click(panel, "Delete");
        assertFalse(panel.getMessage().contains("read-only"), panel.getMessage());
    }

    // ---- layout at the smallest window ----

    @Test
    @DisplayName("at the smallest window size the buttons and a long message are fully in view, and ids up to 300 fit")
    void smallestWindow() {
        logIn();
        panel.selectRow(3);
        panel.showMessage("Question 3 was changed in the question file after it was shown, so nothing was saved. "
                + "The list now shows the file's version; save again to replace it with yours.", true);
        panel.setSize(984, 661);
        layout(panel);
        layout(panel);
        for (String b : List.of("Log Out", "New", "Delete", "Save Changes")) {
            Component button = all(panel).stream().filter(c -> c instanceof AbstractButton a && b.equals(a.getText()))
                    .findFirst().orElseThrow();
            Rectangle r = SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), panel);
            assertTrue(r.y >= 0 && r.y + r.height <= panel.getHeight(), b + " is cut off at " + r);
        }
        JLabel message = all(panel).stream().filter(c -> c instanceof JLabel l && l.getText().contains("save again"))
                .map(c -> (JLabel) c).findFirst().orElseThrow();
        assertTrue(message.getHeight() >= message.getPreferredSize().height && message.getHeight() > 30,
                "the message wraps onto more lines instead of being cut off");
        assertTrue(message.getPreferredSize().width <= message.getParent().getWidth());
        JTable table = all(panel).stream().filter(c -> c instanceof JTable).map(c -> (JTable) c).findFirst().orElseThrow();
        int idWidth = table.getFontMetrics(table.getFont()).stringWidth("300") + 20;
        assertTrue(table.getColumnModel().getColumn(0).getWidth() >= idWidth, "the id column fits 300");
    }

    private static void layout(Container c) {
        c.doLayout();
        for (Component k : c.getComponents()) {
            if (k instanceof Container cc) {
                layout(cc);
            }
        }
    }

    // ---- persistence and games (FR-48, answer 53, T2.8) ----

    @Test
    @DisplayName("changes are still there after the app is started again")
    void keptAfterRestart() throws Exception {
        logIn();
        type("Survives a restart?", Difficulty.EASY, ANSWERS, 3);
        click(panel, "Add Question");
        panel.selectRow(0);
        click(panel, "Delete");
        List<Question> saved = fileQuestions();

        app = newApp();
        logIn();
        assertEquals(40, panel.getRowCount());
        assertEquals(saved, app.adminController().shownQuestions());
        assertEquals("Survives a restart?", panel.getCellText(39, 2));
    }

    @Test
    @DisplayName("a game already started keeps its questions; the next game gets the changed bank")
    void runningGameUnaffected() throws Exception {
        new QuestionBankFile(bankFile).createIfMissing(BuiltInQuestions.all());
        Game running = start(app);
        List<Question> before = List.copyOf(running.getQuestions());
        app.gameController().stop();

        logIn();
        panel.selectRow(0);
        click(panel, "Delete");
        type("Only in the next game?", Difficulty.HARD, ANSWERS, 0);
        click(panel, "Add Question");
        assertEquals(before, running.getQuestions());

        click(panel, "Log Out");
        Game next = start(app);
        assertEquals(fileQuestions(), next.getQuestions());
        assertTrue(next.getQuestions().stream().anyMatch(q -> q.text().equals("Only in the next game?")
                && q.level() == Difficulty.HARD), "a hard question square can ask the new question (T2.8)");
        app.gameController().stop();
    }

    // ---- helpers ----

    private static Game start(AppController app) {
        List<JTextField> fields = new ArrayList<>();
        for (Component c : all(app.setupPanel())) {
            if (c instanceof JTextField t) {
                fields.add(t);
            }
        }
        fields.get(0).setText("Mor");
        fields.get(1).setText("Noy");
        for (Component c : all(app.setupPanel())) {
            if (c instanceof AbstractButton b && "Hard".equals(b.getText())) {
                b.doClick();
            }
        }
        click(app.setupPanel(), "Start Game");
        return app.gameController().getGame();
    }

    private static void click(Container root, String text) {
        for (Component c : all(root)) {
            if (c instanceof AbstractButton b && text.equals(b.getText())) {
                b.doClick();
                return;
            }
        }
        throw new IllegalStateException("no button " + text);
    }

    private static List<Component> all(Container root) {
        List<Component> found = new ArrayList<>();
        for (Component c : root.getComponents()) {
            found.add(c);
            if (c instanceof Container k) {
                found.addAll(all(k));
            }
        }
        return found;
    }
}
