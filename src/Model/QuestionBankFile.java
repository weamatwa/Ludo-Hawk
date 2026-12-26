package Model;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * The question bank file, kept apart from the history (DATA-04): questions.csv next to the jar, UTF-8, one header line
 * and one question per row:
 * <pre>
 * id,level,question,answer_1,answer_2,answer_3,answer_4,correct_answer
 * 1,easy,What does MVC stand for?,Model View Controller,Many Visual Classes,Main View Code,Model Video Control,1
 * </pre>
 * {@code level} is easy, medium or hard, as in the history file, and {@code correct_answer} is the number (1 to 4)
 * of the correct answer. The header and every row have exactly these 8 fields: a row with more or fewer is reported,
 * never read with fields cut off, and a header with extra columns isn't this file's header. A field with a comma, a
 * quote or a line break is put in quotes, so question and answer texts may hold any of them. Rows may end with
 * "\r\n", "\n" or a lone "\r". The file is read by the strict CSV rules of
 * {@link Csv#rows(String, boolean, java.util.function.Predicate)}: a quote only starts a quoted field as the field's
 * first character, and a quote inside plain text is just a character. A row may run over several lines only if
 * every one of its fields is quoted; the game writes a question with a line break that way. A row written by hand
 * with only the multi-line field quoted (as Excel does) is reported instead of read, so a quote opened by mistake can't
 * make one row swallow the rows after it. The file must be UTF-8 (from Excel: "CSV UTF-8").
 * <p>
 * Rows that aren't a valid question, and a second row with an id already read, are skipped when reading and reported
 * with their line (FR-27, FR-45). If a fully quoted row's open quote would still close on a whole later question row,
 * the file isn't read at all and the error names the line, rather than guessing. Every question that is saved is read
 * back first and only written if it reads back exactly, so the game never writes a file it can't read. Rewriting the
 * file never drops a row silently: see {@link #saveAll(List)}.
 * <p>
 * The file is read and written by the shared steps of {@link CsvFileStore}; this class supplies the question format.
 */
public class QuestionBankFile extends CsvFileStore<Question, QuestionBankException> implements QuestionStore {

    public static final String FILE_NAME = "questions.csv";

    public static final List<String> HEADER = List.of("id", "level", "question",
            "answer_1", "answer_2", "answer_3", "answer_4", "correct_answer");

    /** The fewest questions the bank may have after a delete (FR-27, FR-47). */
    public static final int MINIMUM_QUESTIONS = 30;

    public QuestionBankFile(Path path) {
        super(path, "question file", "question");
    }

    /** The file's name, like questions.csv. */
    @Override
    public String name() {
        return getPath().getFileName().toString();
    }

    /** questions.csv next to the jar, or in the working folder when running from the classes (NFR-09). */
    public static Path defaultPath() {
        return besideTheJar(FILE_NAME);
    }

    /** Reads every valid question in the file, in file order. A missing or empty file means no questions yet. */
    @Override
    public Rows<Question> load() {
        return read();
    }

    /**
     * Creates questions.csv with these questions when there is no file at all (team decision: the bank starts from the
     * built-in questions). Anything already at the path, even an empty or damaged file, is left exactly as it is. The
     * file is written to a temporary file in the same folder, read back, and only then renamed into place with a
     * rename that never overwrites, so a half-written file is never left as questions.csv.
     *
     * @return true if the file was created, false if something was already there
     * @throws QuestionBankException if the file was missing and couldn't be created (for example, the folder can't be
     *     written to; the message then says so in plain words); nothing is left behind
     */
    @Override
    public boolean createIfMissing(List<Question> questions) throws QuestionBankException {
        if (!isMissing()) {
            return false;
        }
        return withWriteLock(() -> createLocked(questions), false);
    }

    private boolean createLocked(List<Question> questions) throws QuestionBankException {
        if (!isMissing()) {
            return false;
        }
        return write(questions, false);
    }

    /** Puts these questions in place of whatever is in the file, all at once: a crash leaves the old file or the new. */
    void overwrite(List<Question> questions) throws QuestionBankException {
        write(questions, true);
    }

    /** Writes a file beside this one, reads it back and only then gives it this one's name. */
    private boolean write(List<Question> questions, boolean replace) throws QuestionBankException {
        Path path = getPath();
        StringBuilder text = new StringBuilder(Csv.join(HEADER)).append(NEWLINE);
        for (Question q : questions) {
            String problem = q.problem();
            if (problem != null) {
                throw new IllegalArgumentException("question " + q.id() + ": " + problem);
            }
            text.append(row(q)).append(NEWLINE);
        }
        Path temp = null;
        Path folder = path.toAbsolutePath().getParent();
        try {
            temp = Files.createTempFile(folder, "questions", ".tmp");
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            Rows<Question> back = new QuestionBankFile(temp).load();
            if (back.error() != null || back.skippedRows() > 0 || !back.records().equals(questions)) {
                throw failure("The question file couldn't be created: it didn't read back the same.", null);
            }
            try {
                // a rename in the same folder; without REPLACE_EXISTING it never overwrites a file made meanwhile
                if (replace) {
                    Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    Files.move(temp, path);
                }
            } catch (FileAlreadyExistsException e) {
                return false;
            }
            temp = null;
            return true;
        } catch (IOException e) {
            throw failure("The question file " + path.getFileName() + " was missing and couldn't be created: "
                    + whyNotCreated(e, folder) + ".", e);
        } catch (SecurityException | UnsupportedOperationException e) {
            throw failure("The question file " + path.getFileName() + " was missing and couldn't be created ("
                    + e.getMessage() + ").", e);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException | SecurityException ignored) {
                    // nothing more to clean up
                }
            }
        }
    }

    /** Whether there is no question file yet (nothing at all at its path). */
    @Override
    public boolean isMissing() {
        return !Files.exists(getPath(), LinkOption.NOFOLLOW_LINKS);
    }

    /** Adds a question at the end of the file and returns it with its new id. An invalid question isn't saved (FR-45). */
    @Override
    public Question add(Question question) throws QuestionBankException {
        if (question == null) {
            throw new IllegalArgumentException("no question to add");
        }
        return append(question);
    }

    /**
     * Replaces one question of the file with its edited version, keeping its id and its place (FR-46). {@code shown} is
     * the question as the admin saw it: if the file now holds something else under that id, or no longer holds it,
     * nothing is saved, so a change made meanwhile is never overwritten. An invalid edit isn't saved and the file isn't
     * changed. Moving the last question of a level to another level is refused, as deleting it is (FR-47, answer 82).
     * Rows of the file that can't be read are dropped only if {@code dropUnreadableRows} says so (see
     * {@link #saveAllDroppingUnreadableRows(List)}).
     *
     * @return the question as saved
     */
    @Override
    public Question update(Question shown, Question edited, boolean dropUnreadableRows) throws QuestionBankException {
        if (shown == null || edited == null) {
            throw new IllegalArgumentException("no question to change");
        }
        Question saved = edited.withId(shown.id());
        String problem = saved.problem();
        if (problem != null) {
            throw failure("The question wasn't changed: " + problem + ".", null);
        }
        return withWriteLock(() -> {
            List<Question> questions = current();
            int index = indexOf(questions, shown);
            Difficulty level = questions.get(index).level();
            if (saved.level() != level && lastOfItsLevel(questions, index)) {
                throw failure("The question wasn't changed: it is the last " + level.getCsvName() + " question, so it can't "
                        + "move to " + saved.level().getCsvName() + ". Add another " + level.getCsvName()
                        + " question first.", null);
            }
            questions.set(index, saved);
            replaceLocked(questions, dropUnreadableRows);
            return saved;
        }, true);
    }

    /**
     * Deletes one question from the file (FR-47). {@code shown} is the question as the admin saw it, checked as in
     * {@link #update(Question, Question, boolean)}. The delete is refused, and the file isn't changed, if fewer than
     * {@link #MINIMUM_QUESTIONS} questions would be left, or none of the question's level (answer 82).
     */
    @Override
    public void delete(Question shown, boolean dropUnreadableRows) throws QuestionBankException {
        if (shown == null) {
            throw new IllegalArgumentException("no question to delete");
        }
        withWriteLock(() -> {
            List<Question> questions = current();
            int index = indexOf(questions, shown);
            String refused = deleteRefusalAt(questions, index);
            if (refused != null) {
                throw failure(refused, null);
            }
            questions.remove(index);
            replaceLocked(questions, dropUnreadableRows);
            return null;
        }, true);
    }

    /**
     * Why the question with this id can't be deleted from these questions, or null if it can (FR-47, answer 82): fewer
     * than {@link #MINIMUM_QUESTIONS} questions would be left, or none of its level. The management screen asks this
     * before it asks the admin to confirm a delete, so a delete that would be refused is never confirmed first;
     * {@link #delete(Question, boolean)} checks the same rules again against the file. Null also when the id isn't
     * among the questions: the delete itself then says so.
     */
    public static String deleteRefusal(List<Question> questions, int id) {
        for (int i = 0; i < questions.size(); i++) {
            if (questions.get(i).id() == id) {
                return deleteRefusalAt(questions, i);
            }
        }
        return null;
    }

    private static String deleteRefusalAt(List<Question> questions, int index) {
        if (questions.size() - 1 < MINIMUM_QUESTIONS) {
            return "The question wasn't deleted: the bank must keep at least " + MINIMUM_QUESTIONS
                    + " questions, and it has " + questions.size() + ". Add a question first, or edit this one instead.";
        }
        Difficulty level = questions.get(index).level();
        if (lastOfItsLevel(questions, index)) {
            return "The question wasn't deleted: it is the last " + level.getCsvName()
                    + " question, and question squares of that level need one. Add another "
                    + level.getCsvName() + " question first.";
        }
        return null;
    }

    /** The questions now in the file, to change and save again. Refused if the file can't be read at all. */
    private List<Question> current() throws QuestionBankException {
        Rows<Question> rows = load();
        if (rows.error() != null) {
            throw failure("The question file wasn't changed. " + rows.error(), null);
        }
        return new ArrayList<>(rows.records());
    }

    /** Whether no other question has the level of the one at this index; question squares of each level need one. */
    private static boolean lastOfItsLevel(List<Question> questions, int index) {
        Difficulty level = questions.get(index).level();
        return questions.stream().filter(q -> q.level() == level).count() == 1;
    }

    /** Where this question is in the file, as the admin saw it. */
    private int indexOf(List<Question> questions, Question shown) throws QuestionBankException {
        for (int i = 0; i < questions.size(); i++) {
            Question q = questions.get(i);
            if (q.id() == shown.id()) {
                if (!q.equals(shown)) {
                    throw failure("Question " + shown.id() + " was changed in the question file after it was shown, "
                            + "so nothing was saved. The list now shows the file's version; save again to replace it "
                            + "with yours.", null);
                }
                return i;
            }
        }
        throw failure("Question " + shown.id() + " is no longer in the question file, so nothing was saved. "
                + "Copy your text if you need it, then press New to add it as a new question.", null);
    }

    /**
     * Writes the file again with exactly these questions, for example after one was edited or deleted (FR-46 to FR-48).
     * Nothing is written, and the file stays exactly as it was, if any of the questions is invalid, if two have the
     * same id, or if the file now holds rows that can't be read: writing it again would lose those rows, so the
     * message names their lines and they must be fixed in the file, or dropped with
     * {@link #saveAllDroppingUnreadableRows(List)}. The minimum size and the one question of each level that
     * {@link #delete(Question, boolean)} keeps are kept here too (FR-47), so no caller can get round them by saving a
     * shorter list.
     */
    public void saveAll(List<Question> questions) throws QuestionBankException {
        replaceAll(questions);
    }

    /**
     * Same as {@link #saveAll(List)}, but rows of the file that can't be read are dropped on purpose. Only call this
     * after the admin chose to drop them. Their text is kept in questions.csv.dropped.txt, which is only added to.
     */
    public void saveAllDroppingUnreadableRows(List<Question> questions) throws QuestionBankException {
        replaceAllDroppingUnreadableRows(questions);
    }

    @Override
    protected List<String> header() {
        return HEADER;
    }

    /** Question and answer texts may hold line breaks, so the file is read by the strict rules and writes are read back. */
    @Override
    protected boolean fieldsMaySpanLines() {
        return true;
    }

    /** Exactly the 8 fields of {@link #HEADER}: nothing past them could be kept when the bank is saved again. */
    @Override
    protected boolean allowsExtraColumns() {
        return false;
    }

    /** The admin edits and deletes questions, so the bank is written again as a whole (FR-46 to FR-48). */
    @Override
    protected boolean allowsRewrite() {
        return true;
    }

    /**
     * The delete rules hold for every rewrite of a bank that meets them, not only for {@link #delete(Question, boolean)}
     * (FR-47, answer 82). When the file has at least {@link #MINIMUM_QUESTIONS} questions, a rewrite may not leave
     * fewer than that, and may not leave a level that has questions now with none. A file that is already below the
     * minimum (made by hand) can't be broken further by these rules, so it is rewritten as asked; deleting from it is
     * still refused by {@link #delete(Question, boolean)}.
     */
    @Override
    protected String replaceRefusal(List<Question> current, List<Question> questions) {
        if (current.size() < MINIMUM_QUESTIONS) {
            return null;
        }
        if (questions.size() < MINIMUM_QUESTIONS) {
            return "the bank must keep at least " + MINIMUM_QUESTIONS + " questions, and this would leave "
                    + questions.size();
        }
        for (Difficulty level : Difficulty.values()) {
            boolean hadSome = current.stream().anyMatch(q -> q.level() == level);
            if (hadSome && questions.stream().noneMatch(q -> q.level() == level)) {
                return "this would leave no " + level.getCsvName() + " question, and question squares of that level need one";
            }
        }
        return null;
    }

    @Override
    protected String encodingAdvice() {
        return "Save it as UTF-8: in Excel use Save As and choose \"CSV UTF-8 (Comma delimited)\".";
    }

    /** Ids must stay unique: a second question with an id already kept is skipped when reading and refused when saving. */
    @Override
    protected String conflict(Question question, List<Question> keptSoFar) {
        for (Question q : keptSoFar) {
            if (q.id() == question.id()) {
                return "two questions have the id " + question.id();
            }
        }
        return null;
    }

    @Override
    protected Question parse(List<String> fields) {
        if (fields.size() != HEADER.size()) {
            return null;
        }
        try {
            int id = Integer.parseInt(fields.get(0).trim());
            Difficulty level = Difficulty.fromCsv(fields.get(1));
            int correct = Integer.parseInt(fields.get(7).trim()) - 1;
            List<String> answers = fields.subList(3, 7).stream().map(CsvFileStore::unescapeSpreadsheetText).toList();
            Question q = new Question(id, unescapeSpreadsheetText(fields.get(2)), level, answers, correct);
            return q.isValid() ? q : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    protected List<String> toFields(Question question) {
        List<String> fields = new ArrayList<>();
        fields.add(String.valueOf(question.id()));
        fields.add(question.level().getCsvName());
        fields.add(escapeSpreadsheetText(question.text()));
        question.answers().stream().map(CsvFileStore::escapeSpreadsheetText).forEach(fields::add);
        fields.add(String.valueOf(question.correctAnswer() + 1));
        return fields;
    }

    @Override
    protected String problemWith(Question question) {
        String problem = question.problem();
        if (problem != null) {
            return problem;
        }
        List<String> texts = new ArrayList<>(question.answers());
        texts.add(0, question.text());
        for (String text : texts) {
            if (!keepsExactly(text)) {
                String sign = switch (text.charAt(0)) {
                    case '\t' -> "a tab";
                    case '\r' -> "a line break";
                    default -> String.valueOf(text.charAt(0));
                };
                return (question.id() > 0 ? "question " + question.id() + ": " : "") + "\"" + text.strip()
                        + "\" starts with " + sign + " and has an apostrophe right after it or at its end, which the "
                        + "file can't keep exactly. Change its first or last character";
            }
        }
        return null;
    }

    @Override
    protected Question withId(Question question, int id) {
        return question.withId(id);
    }

    @Override
    protected QuestionBankException failure(String message, Throwable cause) {
        return new QuestionBankException(message, cause);
    }
}
