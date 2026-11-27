package Model;

/** A game couldn't be written to the history file. The message can be shown to the players as is. */
public class HistoryException extends DataFileException {

    public HistoryException(String message) {
        super(message);
    }

    public HistoryException(String message, Throwable cause) {
        super(message, cause);
    }
}
