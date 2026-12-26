package Model;

import java.util.List;

/**
 * Where the question bank is kept (FR-27, FR-44 to FR-48). From 17.12.2026 the game keeps it online, in the team's
 * Supabase PostgreSQL database ({@link SupabaseQuestionStore}); {@link QuestionBankFile}, the questions.csv of
 * iterations 2 and 3, still implements it, for the tests and to hold the 40-question seed. What a game asks when the
 * online store can't be read is decided in {@link GameQuestions}; a store itself never answers with other questions.
 * <p>
 * The management screen and the game only use these methods, so they work the same with either store. The rules for
 * a question ({@link Question#problem()}, {@link QuestionBankFile#deleteRefusal}) are the same for both.
 */
public interface QuestionStore {

    /** Every valid question, in id order. A store that can't be read says why in {@link CsvFileStore.Rows#error()}. */
    CsvFileStore.Rows<Question> load();

    /** Whether there is no bank yet, so the built-in questions are shown until the first change creates it. */
    boolean isMissing();

    /** Creates the bank with these questions if there is none yet. */
    boolean createIfMissing(List<Question> questions) throws QuestionBankException;

    /** Adds a question and returns it with its new id (FR-45). */
    Question add(Question question) throws QuestionBankException;

    /** Replaces {@code shown}, as the admin saw it, with {@code edited}, keeping its id (FR-46). */
    Question update(Question shown, Question edited, boolean dropUnreadableRows) throws QuestionBankException;

    /** Deletes {@code shown}, as the admin saw it (FR-47). */
    void delete(Question shown, boolean dropUnreadableRows) throws QuestionBankException;

    /** How the screens name the bank, like "questions.csv" or "the online question database". */
    String name();

    /**
     * Whether reading or changing the bank goes over the network. The screens then do it away from the event thread
     * and keep the window responsive; a file is read and written at once, as before.
     */
    default boolean isOnline() {
        return false;
    }
}
