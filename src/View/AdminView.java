package View;

import Model.Difficulty;
import Model.Question;

import java.util.List;

/**
 * A screen for managing the questions: the list, the form, and what the controller has to say. It decides nothing
 * itself. {@link AdminPanel} is the one of the classic game; a front end can bring its own.
 */
public interface AdminView {

    /** Shows these questions in the list, in this order, with a summary line like "36 questions". */
    void showQuestions(List<Question> questions, String summary);

    /** A warning about the question bank, or null for none. */
    void showNotice(String text);

    /** Empties the list and the form, so nothing of the bank stays on screen after logging out (FR-43). */
    void clearQuestions();

    /** Fills the form with this question to edit it, or empties it for a new question when null. */
    void showForm(Question question);

    /** Selects a question by its place in the list (0 is the top), or clears the selection for -1. */
    void selectRow(int row);

    /** A message at the form: an error, or what was just done. Null clears it. */
    void showMessage(String text, boolean error);

    /** Asks the admin to confirm. True only for Yes. */
    boolean confirm(String title, String text);

    String getQuestionText();

    Difficulty getLevel();

    List<String> getAnswers();

    /** The answer marked correct, 0 to 3, or -1 when none is marked. */
    int getCorrectAnswer();

    /** The place of the selected question in the list (0 is the top), or -1. */
    int getSelectedRow();

    /** While the online database is asked, nothing can be changed; leaving still works. */
    void setBusy(boolean busy);

    void onReload(Runnable listener);

    void onLogOut(Runnable listener);

    void onNew(Runnable listener);

    void onSave(Runnable listener);

    void onDelete(Runnable listener);

    /** Called when the admin selects a question of the list. */
    void onSelect(Runnable listener);
}
