package Model;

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
 * of the correct answer. A field with a comma, a quote or a line break is put in quotes, so question and answer texts
 * may hold any of them. Rows that aren't a valid question, and a second row with an id already read, are skipped
 * when reading (FR-27, FR-45).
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

    /** Adds a question at the end of the file and returns it with its new id. An invalid question isn't saved (FR-45). */
    public Question add(Question question) throws QuestionBankException {
        if (question == null) {
            throw new IllegalArgumentException("no question to add");
        }
        return append(question);
    }

    /**
     * Writes the file again with exactly these questions, for example after one was edited or deleted (FR-46 to FR-48).
     * If any of them is invalid, or two have the same id, nothing is written and the file stays as it was.
     */
    public void saveAll(List<Question> questions) throws QuestionBankException {
        replaceAll(questions);
    }

    @Override
    protected List<String> header() {
        return HEADER;
    }

    /** Question and answer texts may hold line breaks. */
    @Override
    protected boolean fieldsMaySpanLines() {
        return true;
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
        if (fields.size() < HEADER.size()) {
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
