package Model;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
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
public class QuestionBankFile extends CsvFileStore<Question, QuestionBankException> {

    public static final String FILE_NAME = "questions.csv";

    public static final List<String> HEADER = List.of("id", "level", "question",
            "answer_1", "answer_2", "answer_3", "answer_4", "correct_answer");

    public QuestionBankFile(Path path) {
        super(path, "question file", "question");
    }

    /** questions.csv next to the jar, or in the working folder when running from the classes (NFR-09). */
    public static Path defaultPath() {
        return besideTheJar(FILE_NAME);
    }

    /** Reads every valid question in the file, in file order. A missing or empty file means no questions yet. */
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
     *     written to); nothing is left behind
     */
    public boolean createIfMissing(List<Question> questions) throws QuestionBankException {
        Path path = getPath();
        if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
            return false;
        }
        StringBuilder text = new StringBuilder(Csv.join(HEADER)).append(NEWLINE);
        for (Question q : questions) {
            String problem = q.problem();
            if (problem != null) {
                throw new IllegalArgumentException("built-in question " + q.id() + ": " + problem);
            }
            text.append(Csv.join(toFields(q))).append(NEWLINE);
        }
        Path temp = null;
        try {
            Path folder = path.toAbsolutePath().getParent();
            temp = Files.createTempFile(folder, "questions", ".tmp");
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            Rows<Question> back = new QuestionBankFile(temp).load();
            if (back.error() != null || back.skippedRows() > 0 || !back.records().equals(questions)) {
                throw failure("The question file couldn't be created: it didn't read back the same.", null);
            }
            try {
                // a rename in the same folder; without REPLACE_EXISTING it never overwrites a file made meanwhile
                Files.move(temp, path);
            } catch (FileAlreadyExistsException e) {
                return false;
            }
            temp = null;
            return true;
        } catch (IOException | SecurityException | UnsupportedOperationException e) {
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

    /** Adds a question at the end of the file and returns it with its new id. An invalid question isn't saved (FR-45). */
    public Question add(Question question) throws QuestionBankException {
        if (question == null) {
            throw new IllegalArgumentException("no question to add");
        }
        return append(question);
    }

    /**
     * Writes the file again with exactly these questions, for example after one was edited or deleted (FR-46 to FR-48).
     * Nothing is written, and the file stays exactly as it was, if any of the questions is invalid, if two have the
     * same id, or if the file now holds rows that can't be read: writing it again would lose those rows, so the
     * message names their lines and they must be fixed in the file, or dropped with
     * {@link #saveAllDroppingUnreadableRows(List)}.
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
            Question q = new Question(id, fields.get(2), level, fields.subList(3, 7), correct);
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
        fields.add(question.text());
        fields.addAll(question.answers());
        fields.add(String.valueOf(question.correctAnswer() + 1));
        return fields;
    }

    @Override
    protected String problemWith(Question question) {
        return question.problem();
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
