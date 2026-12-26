package Controller.skybound;

import Controller.AppController;
import Model.BoardFactory;
import Model.BuiltInQuestions;
import Model.CsvFileStore;
import Model.Difficulty;
import Model.GameQuestions;
import Model.Question;
import Model.QuestionBankException;
import Model.QuestionStore;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Gives games and practice the questions as they are now. The online database is read away from the screen's thread:
 * the player sees that it loads. When it can't be reached, the game has the questions of {@link GameQuestions} instead and
 * says so, as in the classic screens. A level without question squares (easy) starts at once.
 * <p>
 * Everything here is called on the screen's thread. Only one request that a player waits for runs at a time, and one
 * that was given up changes nothing when its answer comes.
 */
final class QuestionDesk {

    /** The questions, and what the players should know about them, or null. */
    record Bank(List<Question> questions, String warning) { }

    /** What the player sees meanwhile. {@code stop} is for every way of closing it. */
    interface Screen {
        void loading(Runnable stop);

        /** The answer is here, or nobody waits for it any more. */
        void done();
    }

    private final QuestionStore store;
    private final GameQuestions source;
    private final Screen screen;
    private final Executor loader;
    private final Executor onScreen;
    /** What was read last from the online database in this run, or null; only for counts and titles, never for a new game that asks. */
    private List<Question> known;
    private boolean waiting;
    private boolean refreshing;
    /** Counts the requests and the times one was given up. */
    private int turn;

    /** @param loader where the database is read; {@code onScreen} brings the answer back to the screen's thread */
    QuestionDesk(GameQuestions source, Screen screen, Executor loader, Executor onScreen) {
        this.source = source;
        this.store = source.store();
        this.screen = screen;
        this.loader = loader;
        this.onScreen = onScreen;
    }

    /** A thread of its own for each request, which doesn't keep the program open. */
    static void inBackground(Runnable load) {
        Thread t = new Thread(load, "load questions");
        t.setDaemon(true);
        t.start();
    }

    boolean isOnline() {
        return store.isOnline();
    }

    /** Whether a player waits for questions. */
    boolean isWaiting() {
        return waiting;
    }

    /** The questions for a new game of this level; {@code start} doesn't run when the player stops waiting. */
    void forGame(Difficulty level, Consumer<Bank> start) {
        if (store.isOnline() && BoardFactory.create(level).getQuestionsPerLevel() == 0) {
            start.accept(new Bank(known == null ? List.of() : known, null));
            return;
        }
        ask(start);
    }

    /** The questions for practice. */
    void forPractice(Consumer<List<Question>> then) {
        ask(bank -> then.accept(bank.questions()));
    }

    /** For what doesn't need them as they are now: at once when they were read before. */
    void ifPossible(Consumer<List<Question>> then) {
        if (store.isOnline() && known != null) {
            then.accept(known);
            return;
        }
        ask(bank -> then.accept(bank.questions()));
    }

    /**
     * Never lets anybody wait: {@code then} gets what is known now, and again what is there now once it has been read.
     * Without a connection the second time doesn't come.
     */
    void refresh(Consumer<List<Question>> then) {
        if (!store.isOnline()) {
            then.accept(readFile().questions());
            return;
        }
        if (known != null) {
            then.accept(known);
        }
        if (refreshing) {
            return;
        }
        refreshing = true;
        read(loaded -> {
            refreshing = false;
            if (!loaded.isOffline()) {
                then.accept(loaded.rows().records());
            }
        });
    }

    /** Nobody waits any more: the player went elsewhere. */
    void stop() {
        stop(turn);
    }

    private void stop(int which) {
        if (which != turn || !waiting) {
            return;
        }
        turn++;
        waiting = false;
        screen.done();
    }

    private void ask(Consumer<Bank> then) {
        if (!store.isOnline()) {
            then.accept(readFile());
        } else if (!waiting) {
            load(then);
        }
    }

    private void load(Consumer<Bank> then) {
        int mine = ++turn;
        waiting = true;
        screen.loading(() -> stop(mine));
        read(loaded -> {
            if (mine != turn) {
                return; // given up meanwhile
            }
            turn++; // closing the sheet stops nothing any more
            waiting = false;
            screen.done();
            then.accept(new Bank(loaded.rows().records(), AppController.questionWarning(loaded)));
        });
    }

    private void read(Consumer<GameQuestions.Loaded> then) {
        loader.execute(() -> {
            GameQuestions.Loaded loaded = source.load();
            onScreen.execute(() -> {
                if (!loaded.isOffline()) {
                    known = loaded.rows().records();
                }
                then.accept(loaded);
            });
        });
    }

    /** The question file of a run without the network, made with the built-in questions when it isn't there. */
    private Bank readFile() {
        String problem = null;
        try {
            store.createIfMissing(BuiltInQuestions.all());
        } catch (QuestionBankException e) {
            problem = e.getMessage();
        }
        CsvFileStore.Rows<Question> rows = store.load();
        problem = rows.error() != null ? rows.error() : problem;
        return new Bank(rows.records(), problem == null ? null
                : problem + "\nQuestion squares may ask nothing in this game.");
    }
}
