package Model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The question bank in the team's Supabase database, table public.questions (17.12.2026). Everyone reads it with the
 * publishable key; adding, editing and deleting use the admin's access token from {@link AdminSession}, and the
 * database's row level security refuses any change by anyone else (see supabase/migrations).
 * <p>
 * Questions are online only: when the database can't be reached, {@link #load()} says so and nothing is read from a
 * file instead. The same rules as for questions.csv hold: an invalid question isn't saved (FR-45), a question changed
 * or deleted meanwhile isn't overwritten (FR-46), and at least 30 questions and one of each level stay (FR-47). The
 * database checks the last two again itself.
 * <p>
 * Every method waits for the network, so it must be called away from the Swing event thread.
 */
public class SupabaseQuestionStore implements QuestionStore {

    static final String TABLE = "questions";
    static final String COLUMNS = "id,level,question,answer_1,answer_2,answer_3,answer_4,correct_answer";

    private final SupabaseClient client;
    private final AdminSession session;

    public SupabaseQuestionStore(SupabaseClient client, AdminSession session) {
        this.client = client;
        this.session = session;
    }

    @Override
    public String name() {
        return "the online question database";
    }

    @Override
    public boolean isOnline() {
        return true;
    }

    /** The bank is created by the seed in supabase/seed, never by the game. */
    @Override
    public boolean isMissing() {
        return false;
    }

    @Override
    public boolean createIfMissing(List<Question> questions) {
        return false;
    }

    /**
     * Every question, by id. A row the game can't use is left out and its position given in
     * {@link CsvFileStore.Rows#skippedLines()}; when the database can't be reached, the error says so.
     */
    @Override
    public CsvFileStore.Rows<Question> load() {
        try {
            return toQuestions(client.select(TABLE, "select=" + COLUMNS + "&order=id.asc", null));
        } catch (SupabaseException e) {
            return new CsvFileStore.Rows<>(List.of(), List.of(), "The questions couldn't be loaded: " + e.getMessage()
                    + ".");
        }
    }

    @Override
    public Question add(Question question) throws QuestionBankException {
        if (question == null) {
            throw new IllegalArgumentException("no question to add");
        }
        String problem = question.withId(1).problem();
        if (problem != null) {
            throw new QuestionBankException("The question wasn't saved: " + problem + ".");
        }
        try {
            List<Map<String, Object>> saved = client.insert(TABLE, body(question), session.accessToken());
            Question back = saved.size() == 1 ? toQuestion(saved.get(0)) : null;
            if (back == null) {
                throw new QuestionBankException("The question wasn't added: the database didn't return it. Open Manage "
                        + "Questions again to check.");
            }
            return back;
        } catch (SupabaseException e) {
            throw refused("The question wasn't added: ", e);
        }
    }

    @Override
    public Question update(Question shown, Question edited, boolean dropUnreadableRows) throws QuestionBankException {
        if (shown == null || edited == null) {
            throw new IllegalArgumentException("no question to change");
        }
        Question saved = edited.withId(shown.id());
        String problem = saved.problem();
        if (problem != null) {
            throw new QuestionBankException("The question wasn't changed: " + problem + ".");
        }
        try {
            String token = session.accessToken();
            List<Question> now = current();
            Question stored = now.stream().filter(q -> q.id() == shown.id()).findFirst().orElse(null);
            unchanged("The question wasn't changed: ", shown, stored);
            if (saved.level() != stored.level() && now.stream().filter(q -> q.level() == stored.level()).count() == 1) {
                throw new QuestionBankException("The question wasn't changed: it is the last "
                        + stored.level().getCsvName() + " question, so it can't move to " + saved.level().getCsvName()
                        + ". Add another " + stored.level().getCsvName() + " question first.");
            }
            List<Map<String, Object>> changed = client.update(TABLE, "id=eq." + shown.id(), body(saved), token);
            if (changed.size() != 1) {
                throw new QuestionBankException("The question wasn't changed: the database didn't change it. It may "
                        + "have been deleted meanwhile, or this login may not change questions.");
            }
            return toQuestion(changed.get(0));
        } catch (SupabaseException e) {
            throw refused("The question wasn't changed: ", e);
        }
    }

    @Override
    public void delete(Question shown, boolean dropUnreadableRows) throws QuestionBankException {
        if (shown == null) {
            throw new IllegalArgumentException("no question to delete");
        }
        try {
            String token = session.accessToken();
            List<Question> now = current();
            Question stored = now.stream().filter(q -> q.id() == shown.id()).findFirst().orElse(null);
            unchanged("The question wasn't deleted: ", shown, stored);
            String refused = QuestionBankFile.deleteRefusal(now, shown.id());
            if (refused != null) {
                throw new QuestionBankException(refused);
            }
            List<Map<String, Object>> deleted = client.delete(TABLE, "id=eq." + shown.id(), token);
            if (deleted.size() != 1) {
                throw new QuestionBankException("The question wasn't deleted: the database didn't delete it. It may "
                        + "have been deleted meanwhile, or this login may not change questions.");
            }
        } catch (SupabaseException e) {
            throw refused("The question wasn't deleted: ", e);
        }
    }

    /** The questions now in the database, to check a change against. */
    private List<Question> current() throws SupabaseException {
        return toQuestions(client.select(TABLE, "select=" + COLUMNS + "&order=id.asc", null)).records();
    }

    /** A change is made only to the question as the admin saw it (FR-46). */
    private static void unchanged(String what, Question shown, Question stored) throws QuestionBankException {
        if (stored == null) {
            throw new QuestionBankException(what + "question " + shown.id() + " is no longer in the database. Open "
                    + "Manage Questions again to see the questions as they are now.");
        }
        if (!stored.equals(shown)) {
            throw new QuestionBankException(what + "question " + shown.id() + " was changed meanwhile. Open Manage "
                    + "Questions again to see it as it is now.");
        }
    }

    private static QuestionBankException refused(String what, SupabaseException e) {
        if (e.kind() == SupabaseException.Kind.REFUSED && e.getMessage().startsWith("The question wasn't")) {
            return new QuestionBankException(e.getMessage()); // the database's own rule, already a full sentence
        }
        String advice = switch (e.kind()) {
            case UNAUTHORIZED -> " Log out and log in again.";
            case NETWORK, RATE_LIMITED -> " Nothing was saved; try again.";
            default -> "";
        };
        return new QuestionBankException(what + e.getMessage() + "." + advice);
    }

    private static CsvFileStore.Rows<Question> toQuestions(List<Map<String, Object>> rows) {
        List<Question> questions = new ArrayList<>();
        List<Integer> skipped = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Question q = toQuestion(rows.get(i));
            if (q == null) {
                skipped.add(i + 1);
            } else {
                questions.add(q);
            }
        }
        return new CsvFileStore.Rows<>(questions, skipped, null);
    }

    /** One row as a question, or null if it isn't a valid one. correct_answer is 1 to 4 in the database. */
    static Question toQuestion(Map<String, Object> row) {
        try {
            if (!(row.get("id") instanceof Number id) || !(row.get("correct_answer") instanceof Number correct)
                    || !(row.get("level") instanceof String level) || !(row.get("question") instanceof String text)) {
                return null;
            }
            List<String> answers = new ArrayList<>();
            for (int i = 1; i <= Question.ANSWERS; i++) {
                if (!(row.get("answer_" + i) instanceof String a)) {
                    return null;
                }
                answers.add(a);
            }
            Difficulty d = Difficulty.fromCsv(level);
            if (d == null || id.doubleValue() != id.longValue() || correct.doubleValue() != correct.longValue()) {
                return null;
            }
            Question q = new Question(id.intValue(), text, d, answers, correct.intValue() - 1);
            return q.problem() == null ? q : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The fields an admin may set; never the id (the database grants don't allow it either). */
    static String body(Question q) {
        StringBuilder b = new StringBuilder("{\"level\":").append(Json.quote(q.level().getCsvName()))
                .append(",\"question\":").append(Json.quote(q.text()));
        for (int i = 0; i < Question.ANSWERS; i++) {
            b.append(",\"answer_").append(i + 1).append("\":").append(Json.quote(q.answers().get(i)));
        }
        return b.append(",\"correct_answer\":").append(q.correctAnswer() + 1).append('}').toString();
    }
}
