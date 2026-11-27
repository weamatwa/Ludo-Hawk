package Model;

/** A data file of the game couldn't be read or changed. The message can be shown to the user as is. */
public class DataFileException extends Exception {

    public DataFileException(String message) {
        super(message);
    }

    public DataFileException(String message, Throwable cause) {
        super(message, cause);
    }
}
