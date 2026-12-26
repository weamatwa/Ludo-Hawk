package Model;

import java.time.Clock;
import java.util.List;

/**
 * The game's question bank and admin login as one pair, both through the team's Supabase project (17.12.2026), so they
 * share one admin session. When supabase.properties is missing or wrong, both still work, saying why on every try:
 * there is then no admin login and nothing can be changed, and games have the questions of {@link GameQuestions}.
 *
 * @param auth the admin login, with the lockout and username rules of {@link AdminAuth}
 * @param store the questions
 */
public record OnlineQuestionBank(AdminAuth auth, QuestionStore store) {

    /** From {@link SupabaseConfig#load()}. */
    public static OnlineQuestionBank open() {
        return open(SupabaseConfig.load());
    }

    static OnlineQuestionBank open(SupabaseConfig.Loaded loaded) {
        if (!loaded.ok()) {
            String problem = "The online question database isn't available: " + loaded.problem() + ".";
            AdminVerifier none = (username, password) -> AdminVerifier.Verification.unavailable(problem);
            return new OnlineQuestionBank(new AdminAuth(none, Clock.systemUTC()), new Unavailable(problem));
        }
        SupabaseClient client = new SupabaseClient(loaded.config());
        AdminSession session = new AdminSession(client);
        return new OnlineQuestionBank(new AdminAuth(new SupabaseAdminVerifier(client, session), Clock.systemUTC()),
                new SupabaseQuestionStore(client, session));
    }

    /** No database is set up: nothing can be read or changed, and every try says why. */
    private record Unavailable(String problem) implements QuestionStore {

        @Override
        public CsvFileStore.Rows<Question> load() {
            return new CsvFileStore.Rows<>(List.of(), List.of(), problem);
        }

        @Override
        public boolean isMissing() {
            return false;
        }

        @Override
        public boolean createIfMissing(List<Question> questions) {
            return false;
        }

        @Override
        public Question add(Question question) throws QuestionBankException {
            throw new QuestionBankException(problem);
        }

        @Override
        public Question update(Question shown, Question edited, boolean drop) throws QuestionBankException {
            throw new QuestionBankException(problem);
        }

        @Override
        public void delete(Question shown, boolean drop) throws QuestionBankException {
            throw new QuestionBankException(problem);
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
}
