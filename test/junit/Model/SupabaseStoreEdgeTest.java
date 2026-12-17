package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T3.11 (Samir): the cases of adding, editing and deleting an online question that coverage showed no test reached:
 * a question deleted or changed by someone else meanwhile, the last question of a level, a logged-in user who isn't
 * the admin, and the network failing during a save. Against {@link FakeSupabase}, never the real project.
 */
@DisplayName("Online question bank: edge cases of a change (SB-X)")
class SupabaseStoreEdgeTest {

    private FakeSupabase server;
    private SupabaseClient client;
    private AdminSession session;
    private SupabaseQuestionStore store;

    @BeforeEach
    void setUp() throws Exception {
        server = new FakeSupabase().seeded();
        client = new SupabaseClient(server.config());
        session = new AdminSession(client, new SupabaseQuestionStoreTest.MutableClock());
        store = new SupabaseQuestionStore(client, session);
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    private void logInAs(String email, String password) throws SupabaseException {
        session.start(client.signIn(email, password.toCharArray()));
    }

    private void logInAsAdmin() throws SupabaseException {
        logInAs(FakeSupabase.ADMIN_EMAIL, FakeSupabase.ADMIN_PASSWORD);
    }

    private Question shown(int id) {
        return store.load().records().stream().filter(q -> q.id() == id).findFirst().orElseThrow();
    }

    private static Question edit(Question q, String text) {
        return new Question(0, text, q.level(), q.answers(), q.correctAnswer());
    }

    // ---- arguments

    @Test
    @DisplayName("SB-X01: adding null is a programming error, refused before any request")
    void addNull() {
        assertThrows(IllegalArgumentException.class, () -> store.add(null));
        assertTrue(server.requests.isEmpty());
    }

    @Test
    @DisplayName("SB-X02: editing with a null question is a programming error")
    void updateNull() {
        Question q = shown(1);
        assertThrows(IllegalArgumentException.class, () -> store.update(q, null, false));
        assertThrows(IllegalArgumentException.class, () -> store.update(null, q, false));
    }

    @Test
    @DisplayName("SB-X03: deleting null is a programming error")
    void deleteNull() {
        assertThrows(IllegalArgumentException.class, () -> store.delete(null, false));
    }

    @Test
    @DisplayName("SB-X04: an edit that makes the question invalid isn't sent")
    void invalidEditNotSent() throws SupabaseException {
        logInAsAdmin();
        Question q = shown(1);
        int before = server.requests.size();
        QuestionBankException e = assertThrows(QuestionBankException.class,
                () -> store.update(q, edit(q, "  "), false));
        assertTrue(e.getMessage().startsWith("The question wasn't changed: the question has no text"), e.getMessage());
        assertEquals(before, server.requests.size());
    }

    // ---- someone else changed the bank meanwhile (FR-46)

    @Test
    @DisplayName("SB-X05: editing a question someone else deleted meanwhile says it is gone, and adds nothing")
    void editDeletedMeanwhile() throws SupabaseException {
        logInAsAdmin();
        Question q = shown(4);
        server.rows.remove(4);
        QuestionBankException e = assertThrows(QuestionBankException.class,
                () -> store.update(q, edit(q, "Mine"), false));
        assertTrue(e.getMessage().contains("no longer in the database"), e.getMessage());
        assertEquals(39, server.rows.size());
    }

    @Test
    @DisplayName("SB-X06: deleting a question someone else deleted meanwhile says it is gone")
    void deleteDeletedMeanwhile() throws SupabaseException {
        logInAsAdmin();
        Question q = shown(4);
        server.rows.remove(4);
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> store.delete(q, false));
        assertTrue(e.getMessage().contains("no longer in the database"), e.getMessage());
    }

    @Test
    @DisplayName("SB-X07: deleting a question someone else changed meanwhile is refused, so the change isn't lost")
    void deleteChangedMeanwhile() throws SupabaseException {
        logInAsAdmin();
        Question q = shown(4);
        server.rows.get(4).put("question", "Changed by someone else");
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> store.delete(q, false));
        assertTrue(e.getMessage().contains("changed meanwhile"), e.getMessage());
        assertEquals(40, server.rows.size());
    }

    // ---- every level keeps a question (FR-47, answer 82)

    /** Leaves one easy question, id 1, and the medium and hard ones: 28 questions. */
    private void onlyOneEasyLeft() {
        for (Question q : BuiltInQuestions.all()) {
            if (q.level() == Difficulty.EASY && q.id() != 1) {
                server.rows.remove(q.id());
            }
        }
    }

    @Test
    @DisplayName("SB-X08: the last easy question can't be moved to another level")
    void lastOfLevelCantMove() throws SupabaseException {
        logInAsAdmin();
        onlyOneEasyLeft();
        Question q = shown(1);
        Question toHard = new Question(0, q.text(), Difficulty.HARD, q.answers(), q.correctAnswer());
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> store.update(q, toHard, false));
        assertTrue(e.getMessage().contains("it is the last easy question"), e.getMessage());
        assertEquals("easy", server.rows.get(1).get("level"));
    }

    @Test
    @DisplayName("SB-X09: the last easy question can still be edited if it stays easy")
    void lastOfLevelCanBeEdited() throws Exception {
        logInAsAdmin();
        onlyOneEasyLeft();
        Question q = shown(1);
        assertEquals("Still easy?", store.update(q, edit(q, "Still easy?"), false).text());
    }

    @Test
    @DisplayName("SB-X10: a question of a level with more than one can move to another level")
    void otherLevelsCanMove() throws Exception {
        logInAsAdmin();
        Question q = shown(1);
        Question toHard = new Question(0, q.text(), Difficulty.HARD, q.answers(), q.correctAnswer());
        assertEquals(Difficulty.HARD, store.update(q, toHard, false).level());
    }

    @Test
    @DisplayName("SB-X11: deleting the last easy question is refused before anything is sent to delete")
    void lastOfLevelCantBeDeleted() throws SupabaseException {
        logInAsAdmin();
        // 31 questions, one of them easy: the 30-question rule allows a delete, the level rule doesn't
        onlyOneEasyLeft();
        for (int id = 41; server.rows.size() < 31; id++) {
            server.rows.put(id, FakeSupabase.row(id, "medium", "Extra " + id, List.of("a", "b", "c", "d"), 1));
        }
        Question q = shown(1);
        assertThrows(QuestionBankException.class, () -> store.delete(q, false));
        assertTrue(server.requests.stream().noneMatch(r -> r.startsWith("DELETE")), "no delete was sent");
        assertEquals(31, server.rows.size());
    }

    // ---- a login that isn't the admin's, and the network

    @Test
    @DisplayName("SB-X12: a logged-in user who isn't the admin edits: no row changes, and the game says so")
    void nonAdminEdit() throws SupabaseException {
        logInAs(FakeSupabase.OTHER_EMAIL, FakeSupabase.OTHER_PASSWORD);
        Question q = shown(4);
        QuestionBankException e = assertThrows(QuestionBankException.class,
                () -> store.update(q, edit(q, "Mine"), false));
        assertTrue(e.getMessage().contains("the database didn't change it"), e.getMessage());
        assertEquals(BuiltInQuestions.all(), store.load().records());
    }

    @Test
    @DisplayName("SB-X13: a logged-in user who isn't the admin deletes: no row is deleted, and the game says so")
    void nonAdminDelete() throws SupabaseException {
        logInAs(FakeSupabase.OTHER_EMAIL, FakeSupabase.OTHER_PASSWORD);
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> store.delete(shown(4), false));
        assertTrue(e.getMessage().contains("the database didn't delete it"), e.getMessage());
        assertEquals(40, server.rows.size());
    }

    @Test
    @DisplayName("SB-X14: a logged-in user who isn't the admin adds: refused by row level security")
    void nonAdminAdd() throws SupabaseException {
        logInAs(FakeSupabase.OTHER_EMAIL, FakeSupabase.OTHER_PASSWORD);
        Question q = new Question(0, "Which test level checks the whole system?", Difficulty.EASY,
                List.of("Unit", "Integration", "System", "Acceptance"), 2);
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> store.add(q));
        assertTrue(e.getMessage().contains("only the question admin may change questions"), e.getMessage());
        assertEquals(40, server.rows.size());
    }

    @Test
    @DisplayName("SB-X15: the network failing during an add says nothing was saved and to try again")
    void networkFailureOnAdd() throws SupabaseException {
        logInAsAdmin();
        server.close();
        Question q = new Question(0, "Which test level checks the whole system?", Difficulty.EASY,
                List.of("Unit", "Integration", "System", "Acceptance"), 2);
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> store.add(q));
        assertTrue(e.getMessage().endsWith("Nothing was saved; try again."), e.getMessage());
    }

    @Test
    @DisplayName("SB-X16: an expired login during an edit asks the admin to log out and log in again")
    void expiredLoginOnEdit() throws SupabaseException {
        logInAsAdmin();
        server.expireAccessTokens();
        Question q = shown(4);
        QuestionBankException e = assertThrows(QuestionBankException.class,
                () -> store.update(q, edit(q, "Mine"), false));
        assertTrue(e.getMessage().endsWith("Log out and log in again."), e.getMessage());
        assertEquals(BuiltInQuestions.all(), store.load().records());
    }

    @Test
    @DisplayName("SB-X17: the online store never creates a bank of its own: that is the seed's job")
    void neverCreatesTheBank() {
        assertFalse(store.isMissing());
        assertFalse(store.createIfMissing(BuiltInQuestions.all()));
        assertTrue(server.requests.isEmpty(), "and it asks the server nothing");
        assertTrue(store.isOnline());
    }
}
