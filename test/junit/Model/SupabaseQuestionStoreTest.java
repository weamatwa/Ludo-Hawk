package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The online question bank and the admin login with Supabase (17.12.2026), against {@link FakeSupabase} on this
 * computer: these tests never reach the real project.
 */
class SupabaseQuestionStoreTest {

    private FakeSupabase server;
    private SupabaseClient client;
    private AdminSession session;
    private SupabaseQuestionStore store;
    private SupabaseAdminVerifier verifier;
    private MutableClock clock;

    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-17T10:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        server = new FakeSupabase().seeded();
        client = new SupabaseClient(server.config());
        clock = new MutableClock();
        session = new AdminSession(client, clock);
        store = new SupabaseQuestionStore(client, session);
        verifier = new SupabaseAdminVerifier(client, session);
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    private void logIn() {
        assertEquals(AdminVerifier.Kind.RIGHT, verifier.verify("test", FakeSupabase.ADMIN_PASSWORD.toCharArray()).kind());
    }

    private static Question newQuestion(Difficulty level) {
        return new Question(0, "Which test level checks the whole system?", level,
                List.of("Unit", "Integration", "System", "Acceptance"), 2);
    }

    // ---- reading

    @Test
    @DisplayName("SB-Q01: the 40 seeded questions load in id order, 13 easy, 14 medium, 13 hard, without a login")
    void loadsSeed() {
        CsvFileStore.Rows<Question> rows = store.load();
        assertNull(rows.error());
        assertEquals(BuiltInQuestions.all(), rows.records());
        assertEquals(13, rows.records().stream().filter(q -> q.level() == Difficulty.EASY).count());
        assertEquals(14, rows.records().stream().filter(q -> q.level() == Difficulty.MEDIUM).count());
        assertEquals(13, rows.records().stream().filter(q -> q.level() == Difficulty.HARD).count());
        assertFalse(server.requests.get(0).contains("[auth]"), "players read with the publishable key only");
    }

    @Test
    @DisplayName("SB-Q02: correct_answer 1 - 4 in the database is answer 0 - 3 in the game (ids 37 - 40: 2, 3, 4, 2)")
    void mapsAnswers() {
        List<Question> q = store.load().records();
        assertEquals(List.of(1, 2, 3, 1), q.subList(36, 40).stream().map(Question::correctAnswer).toList());
    }

    @Test
    @DisplayName("SB-Q03: a row with a level or correct answer the game can't use is left out and counted")
    void badRowsSkipped() {
        server.rows.get(5).put("level", "expert");
        server.rows.get(6).put("correct_answer", 7L);
        CsvFileStore.Rows<Question> rows = store.load();
        assertEquals(38, rows.records().size());
        assertEquals(List.of(5, 6), rows.skippedLines());
    }

    @Test
    @DisplayName("SB-Q04: no server: the load says the database can't be reached and gives no questions")
    void networkFailure() {
        server.close();
        CsvFileStore.Rows<Question> rows = store.load();
        assertTrue(rows.records().isEmpty());
        assertTrue(rows.error().contains("can't be reached"), rows.error());
    }

    @Test
    @DisplayName("SB-Q05: a server that doesn't answer times out instead of hanging")
    void timeout() {
        server.delayMillis = 3000;
        SupabaseQuestionStore slow = new SupabaseQuestionStore(new SupabaseClient(server.config(),
                Duration.ofMillis(300)), session);
        long start = System.nanoTime();
        CsvFileStore.Rows<Question> rows = slow.load();
        assertTrue(Duration.ofNanos(System.nanoTime() - start).toMillis() < 2500);
        assertTrue(rows.error().contains("didn't answer in time"), rows.error());
    }

    // ---- logging in

    @Test
    @DisplayName("SB-A01: the right username and password log in, and the session holds a token")
    void loginWorks() {
        logIn();
        assertTrue(session.isActive());
    }

    @Test
    @DisplayName("SB-A02: a wrong password is wrong; a wrong username is wrong without asking the server")
    void loginFails() {
        assertEquals(AdminVerifier.Kind.WRONG, verifier.verify("test", "nope".toCharArray()).kind());
        int asked = server.requests.size();
        assertEquals(AdminVerifier.Kind.WRONG, verifier.verify("Test", FakeSupabase.ADMIN_PASSWORD.toCharArray()).kind());
        assertEquals(asked, server.requests.size(), "an unknown username sends nothing");
        assertFalse(session.isActive());
    }

    @Test
    @DisplayName("SB-A03: the password is sent exactly as typed, spaces included, and the array is left as it was")
    void passwordNotTrimmed() {
        char[] typed = (" " + FakeSupabase.ADMIN_PASSWORD).toCharArray();
        assertEquals(AdminVerifier.Kind.WRONG, verifier.verify("test", typed).kind());
        assertEquals(" " + FakeSupabase.ADMIN_PASSWORD, new String(typed));
        assertTrue(server.bodies.get(0).contains("\"password\":\" " + FakeSupabase.ADMIN_PASSWORD + "\""));
    }

    // was one test, authRules (SB-A04); its two rules are separate tests now (T3.11, Samir)

    @Test
    @DisplayName("SB-A04a: with Supabase, spaces around the username are still ignored at login")
    void authTrimsTheUsername() {
        AdminAuth auth = new AdminAuth(verifier, clock);
        assertEquals(AdminAuth.Result.LOGGED_IN, auth.logIn(" test ", FakeSupabase.ADMIN_PASSWORD.toCharArray()).result());
        assertTrue(auth.isLoggedIn());
    }

    @Test
    @DisplayName("SB-A04b: with Supabase, 4 wrong passwords are WRONG and the 5th locks (NFR-06)")
    void authLocksAfterFiveWrongTries() {
        AdminAuth auth = new AdminAuth(verifier, clock);
        for (int i = 0; i < AdminAuth.MAX_FAILURES - 1; i++) {
            assertEquals(AdminAuth.Result.WRONG, auth.logIn("test", "bad".toCharArray()).result(), "try " + (i + 1));
        }
        assertEquals(AdminAuth.Result.LOCKED, auth.logIn("test", "bad".toCharArray()).result());
    }

    @Test
    @DisplayName("SB-A05: no network at login: the login can't be checked, and that isn't counted as a wrong try")
    void loginOffline() {
        server.close();
        AdminVerifier.Verification v = verifier.verify("test", FakeSupabase.ADMIN_PASSWORD.toCharArray());
        assertEquals(AdminVerifier.Kind.UNAVAILABLE, v.kind());
        assertTrue(v.problem().contains("can't be reached"));
    }

    @Test
    @DisplayName("SB-A06: an account that isn't the listed admin can't log in to Manage Questions")
    void otherAccountNotAdmin() throws Exception {
        SupabaseConfig other = new SupabaseConfig(server.config().url(), FakeSupabase.KEY, "test",
                FakeSupabase.OTHER_EMAIL);
        SupabaseAdminVerifier otherVerifier = new SupabaseAdminVerifier(new SupabaseClient(other), session);
        AdminVerifier.Verification v = otherVerifier.verify("test", FakeSupabase.OTHER_PASSWORD.toCharArray());
        assertEquals(AdminVerifier.Kind.UNAVAILABLE, v.kind());
        assertTrue(v.problem().contains("isn't the question admin"));
        assertFalse(session.isActive());
    }

    @Test
    @DisplayName("SB-A07: an access token about to end is renewed before a change")
    void tokenRenewed() throws Exception {
        server.expiresIn = 120;
        logIn();
        String first = session.accessToken();
        clock.now = clock.now.plusSeconds(90); // 30 s left: inside the 60 s margin
        String second = session.accessToken();
        assertFalse(first.equals(second));
        assertNotNull(store.add(newQuestion(Difficulty.EASY)));
    }

    @Test
    @DisplayName("SB-A08: logging out forgets the token at once; a change afterwards is refused")
    void logoutClears() throws Exception {
        logIn();
        verifier.endSession();
        assertFalse(session.isActive());
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> store.add(newQuestion(Difficulty.EASY)));
        assertTrue(e.getMessage().contains("isn't logged in"));
        assertEquals(40, server.rows.size());
    }

    @Test
    @DisplayName("SB-A09: a token the server no longer accepts asks the admin to log in again; nothing is saved")
    void expiredOnServer() {
        logIn();
        server.expireAccessTokens();
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> store.add(newQuestion(Difficulty.EASY)));
        assertTrue(e.getMessage().contains("log in again"), e.getMessage());
        assertEquals(40, server.rows.size());
    }

    // ---- changing

    @Test
    @DisplayName("SB-W01: the admin adds a question; it gets id 41 and is in the next load")
    void add() throws Exception {
        logIn();
        Question added = store.add(newQuestion(Difficulty.MEDIUM));
        assertEquals(41, added.id());
        assertEquals(added, store.load().records().get(40));
        assertFalse(server.bodies.get(server.bodies.size() - 1).contains("\"id\""), "the id is the database's");
    }

    @Test
    @DisplayName("SB-W02: the admin edits a question; only that row changes")
    void edit() throws Exception {
        logIn();
        Question shown = store.load().records().get(9);
        Question edited = new Question(0, shown.text() + " (edited)", shown.level(), shown.answers(), shown.correctAnswer());
        Question back = store.update(shown, edited, false);
        assertEquals(shown.id(), back.id());
        List<Question> now = store.load().records();
        assertEquals(back, now.get(9));
        assertEquals(BuiltInQuestions.all().get(10), now.get(10));
    }

    @Test
    @DisplayName("SB-W03: the admin deletes a question; it is gone from the next load")
    void delete() throws Exception {
        logIn();
        Question shown = store.load().records().get(0);
        store.delete(shown, false);
        assertEquals(39, store.load().records().size());
        assertFalse(store.load().records().contains(shown));
    }

    // SB-W04 and SB-W07 each checked several cases in one test; each case is its own test now (T3.11, Samir)

    @Test
    @DisplayName("SB-W04a: a question with a blank answer isn't sent at all")
    void blankAnswerNotSent() {
        logIn();
        int before = server.requests.size();
        Question blank = new Question(0, "Q?", Difficulty.EASY, List.of("a", "", "c", "d"), 0);
        assertThrows(QuestionBankException.class, () -> store.add(blank));
        assertEquals(before, server.requests.size());
    }

    @Test
    @DisplayName("SB-W04b: a question with two answers that are the same isn't sent at all")
    void sameAnswersNotSent() {
        logIn();
        int before = server.requests.size();
        Question same = new Question(0, "Q?", Difficulty.EASY, List.of("a", "A", "c", "d"), 0);
        assertThrows(QuestionBankException.class, () -> store.add(same));
        assertEquals(before, server.requests.size());
    }

    @Test
    @DisplayName("SB-W05: a question changed meanwhile isn't overwritten (FR-46)")
    void changedMeanwhile() {
        logIn();
        Question shown = store.load().records().get(3);
        server.rows.get(4).put("question", "Changed by someone else");
        Question edited = new Question(0, "Mine", shown.level(), shown.answers(), shown.correctAnswer());
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> store.update(shown, edited, false));
        assertTrue(e.getMessage().contains("changed meanwhile"));
        assertEquals("Changed by someone else", server.rows.get(4).get("question"));
    }

    @Test
    @DisplayName("SB-W06: deleting below 30 questions is refused (FR-47), also by the database itself")
    void minimumKept() throws Exception {
        logIn();
        for (int id = 1; id <= 10; id++) {
            Question q = store.load().records().get(0);
            store.delete(q, false);
        }
        assertEquals(30, server.rows.size());
        Question q = store.load().records().get(0);
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> store.delete(q, false));
        assertTrue(e.getMessage().contains("30"), e.getMessage());
        assertEquals(30, server.rows.size());
    }

    @Test
    @DisplayName("SB-W07a: without a login, adding is refused and nothing changes")
    void anonymousAddRefused() {
        assertThrows(QuestionBankException.class, () -> store.add(newQuestion(Difficulty.EASY)));
        assertEquals(BuiltInQuestions.all(), store.load().records());
    }

    @Test
    @DisplayName("SB-W07b: without a login, editing is refused and nothing changes")
    void anonymousEditRefused() {
        Question shown = store.load().records().get(0);
        assertThrows(QuestionBankException.class, () -> store.update(shown, newQuestion(Difficulty.EASY), false));
        assertEquals(BuiltInQuestions.all(), store.load().records());
    }

    @Test
    @DisplayName("SB-W07c: without a login, deleting is refused and nothing changes")
    void anonymousDeleteRefused() {
        Question shown = store.load().records().get(0);
        assertThrows(QuestionBankException.class, () -> store.delete(shown, false));
        assertEquals(40, server.rows.size());
        assertEquals(BuiltInQuestions.all(), store.load().records());
    }

    @Test
    @DisplayName("SB-W08: the database refuses writes from anyone but the admin, even when the game is bypassed")
    void databaseRefusesDirectWrites() throws Exception {
        String body = SupabaseQuestionStore.body(newQuestion(Difficulty.EASY));
        SupabaseException anon = assertThrows(SupabaseException.class,
                () -> client.insert("questions", body, null));
        assertEquals(SupabaseException.Kind.FORBIDDEN, anon.kind());
        SupabaseClient.Tokens other = client.signIn(FakeSupabase.OTHER_EMAIL, FakeSupabase.OTHER_PASSWORD.toCharArray());
        SupabaseException user = assertThrows(SupabaseException.class,
                () -> client.insert("questions", body, other.accessToken()));
        assertEquals(SupabaseException.Kind.FORBIDDEN, user.kind());
        assertTrue(client.delete("questions", "id=eq.1", other.accessToken()).isEmpty(), "RLS hides the row");
        assertEquals(40, server.rows.size());
    }

    @Test
    @DisplayName("SB-W09: an id set by a client is refused, so no duplicate id can be made")
    void noClientIds() throws Exception {
        logIn();
        String withId = "{\"id\":1," + SupabaseQuestionStore.body(newQuestion(Difficulty.EASY)).substring(1);
        assertThrows(SupabaseException.class, () -> client.insert("questions", withId, session.accessToken()));
        Question a = store.add(newQuestion(Difficulty.EASY));
        Question b = store.add(newQuestion(Difficulty.HARD));
        assertEquals(List.of(41, 42), List.of(a.id(), b.id()));
    }

    @Test
    @DisplayName("SB-W10: no message shown to the user holds the key or a token")
    void noSecretsInMessages() {
        logIn();
        server.expireAccessTokens();
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> store.add(newQuestion(Difficulty.EASY)));
        assertFalse(e.getMessage().contains(FakeSupabase.KEY));
        assertFalse(e.getMessage().contains("access-"));
        assertFalse(session.toString().contains("access-"));
    }

    @Test
    @DisplayName("SB-W11: loading again and again adds nothing: the bank stays 40")
    void repeatedLoads() {
        for (int i = 0; i < 3; i++) {
            assertEquals(40, store.load().records().size());
        }
        assertFalse(store.isMissing());
        assertFalse(store.createIfMissing(BuiltInQuestions.all()));
        assertEquals(40, server.rows.size());
    }
}
