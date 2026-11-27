package Model;

/** The question file couldn't be changed. The message can be shown to the admin as is. */
public class QuestionBankException extends DataFileException {

    public QuestionBankException(String message) {
        super(message);
    }

    public QuestionBankException(String message, Throwable cause) {
        super(message, cause);
    }
}
