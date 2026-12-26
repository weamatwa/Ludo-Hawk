package Model;

import java.nio.file.Path;
import java.util.List;

/**
 * The questions a game or practice asks, which are there even without the internet. The team's online database always
 * comes first, and is tried again every time. When it can't be read, the questions saved on this computer the last time
 * it could be are used, and without those the {@link BuiltInQuestions}. The players are then told which ones they play
 * with (team decision of 26.12.2026; before that a medium or hard game didn't start without the database).
 * <p>
 * Only games and practice use this. The management screen works with the {@link QuestionStore} itself, so nothing is
 * ever changed offline, and the saved copy is never sent anywhere.
 */
public final class GameQuestions {

    /** Next to the jar, in the format of questions.csv. */
    public static final String COPY_NAME = "questions_offline.csv";

    static final String FROM_COPY = "The questions last saved on this computer are used instead.";
    static final String FROM_GAME = "The questions built into the game are used instead.";

    /**
     * @param rows the questions, as the store gives them
     * @param notice what the players should know when these aren't the questions of the online database, or null
     */
    public record Loaded(CsvFileStore.Rows<Question> rows, String notice) {
        public boolean isOffline() {
            return notice != null;
        }
    }

    private final QuestionStore store;
    private final QuestionBankFile copy;

    /** @param copy where the questions of an online store are saved; a store that is a file needs no copy */
    public GameQuestions(QuestionStore store, Path copy) {
        this.store = store;
        this.copy = new QuestionBankFile(copy);
    }

    public QuestionStore store() {
        return store;
    }

    /** Reads the online questions, or their replacement. It waits for the network, so never on a window's thread. */
    public Loaded load() {
        CsvFileStore.Rows<Question> online;
        try {
            online = store.load();
        } catch (RuntimeException e) {
            online = new CsvFileStore.Rows<>(List.of(), List.of(), "The questions couldn't be loaded.");
        }
        if (online.error() == null) {
            save(online.records());
            return new Loaded(online, null);
        }
        CsvFileStore.Rows<Question> saved = copy.load();
        if (isWhole(saved)) {
            return new Loaded(saved, online.error() + "\n" + FROM_COPY);
        }
        return new Loaded(new CsvFileStore.Rows<>(BuiltInQuestions.all(), List.of(), null),
                online.error() + "\n" + FROM_GAME);
    }

    /** Keeps the questions for a day without the internet. A game never fails because this did. */
    private void save(List<Question> questions) {
        if (!hasEveryLevel(questions)) {
            return; // an older copy that can ask on every square is worth more
        }
        CsvFileStore.Rows<Question> saved = copy.load();
        if (isWhole(saved) && saved.records().equals(questions)) {
            return;
        }
        try {
            copy.overwrite(questions);
        } catch (QuestionBankException | RuntimeException e) {
            // the folder can't be written to: the next game without the internet has the built-in questions
        }
    }

    /** A copy with a row that can't be read was damaged, so none of it is trusted. */
    private static boolean isWhole(CsvFileStore.Rows<Question> rows) {
        return rows.error() == null && rows.skippedRows() == 0 && hasEveryLevel(rows.records());
    }

    /** Boards with question squares have squares of every level. */
    private static boolean hasEveryLevel(List<Question> questions) {
        for (Difficulty level : Difficulty.values()) {
            if (questions.stream().noneMatch(q -> q.level() == level)) {
                return false;
            }
        }
        return true;
    }
}
