package Controller.skybound;

import Controller.AppController;
import Model.BoardFactory;
import Model.BuiltInQuestions;
import Model.CsvFileStore;
import Model.Difficulty;
import Model.Question;
import Model.QuestionBankException;
import Model.QuestionStore;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Gives games and practice the questions as they are now. The online database is read away from the screen's thread:
 * the player sees that it loads, and when it can't be reached chooses Retry or goes back to the menu. As in the classic
 * screens nothing older and no file is used instead, but a level without question squares (easy) starts at once.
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

        /** Shown until the player chooses, or until {@link #done}. */
        void failed(String problem, Runnable retry, Runnable stop);
    }

    private final QuestionStore store;
    private final Screen screen;
    private final Executor loader;
    private final Executor onScreen;
    /** What was read last in this run, or null; only for counts and titles, never for a new game that asks. */
    private List<Question> known;
    private boolean waiting;
    private boolean refreshing;
    /** Counts the requests and the times one was given up. */
    private int turn;

    /** @param loader where the database is read; {@code onScreen} brings the answer back to the screen's thread */
    QuestionDesk(QuestionStore store, Screen screen, Executor loader, Executor onScreen) {
        this.store = store;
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

    /** Whether a player waits for questions, or still has to choose after a failure. */
    boolean isWaiting() {
        return waiting;
    }

    /** The questions for a new game of this level; {@code start} doesn't run when they can't be had. */
    void forGame(Difficulty level, Consumer<Bank> start) {
        if (store.isOnline() && BoardFactory.create(level).getQuestionsPerLevel() == 0) {
            start.accept(new Bank(known == null ? List.of() : known, null));
            return;
        }
        ask(true, start);
    }

    /** The questions for practice. */
    void forPractice(Consumer<List<Question>> then) {
        ask(true, bank -> then.accept(bank.questions()));
    }

    /** For what works without them too: at once when they were read before, and empty when they can't be read. */
    void ifPossible(Consumer<List<Question>> then) {
        if (store.isOnline() && known != null) {
            then.accept(known);
            return;
        }
        ask(false, bank -> then.accept(bank.questions()));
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
        read(rows -> {
            refreshing = false;
            if (rows.error() == null) {
                then.accept(rows.records());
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

    private void ask(boolean needed, Consumer<Bank> then) {
        if (!store.isOnline()) {
            then.accept(readFile());
        } else if (!waiting) {
            load(needed, then);
        }
    }

    private void load(boolean needed, Consumer<Bank> then) {
        int mine = ++turn;
        waiting = true;
        screen.loading(() -> stop(mine));
        read(rows -> {
            if (mine != turn) {
                return; // given up meanwhile
            }
            screen.done();
            int choice = ++turn; // closing the first sheet stops nothing any more
            if (rows.error() != null && needed) {
                screen.failed(rows.error(), () -> {
                    if (choice == turn) {
                        load(true, then);
                    }
                }, () -> stop(choice));
                return;
            }
            waiting = false;
            then.accept(new Bank(rows.records(), rows.error() != null ? null
                    : AppController.questionDatabaseWarning(rows)));
        });
    }

    private void read(Consumer<CsvFileStore.Rows<Question>> then) {
        loader.execute(() -> {
            CsvFileStore.Rows<Question> rows;
            try {
                rows = store.load();
            } catch (RuntimeException e) {
                rows = new CsvFileStore.Rows<>(List.of(), List.of(), "The questions couldn't be loaded.");
            }
            CsvFileStore.Rows<Question> read = rows;
            onScreen.execute(() -> {
                if (read.error() == null) {
                    known = read.records();
                }
                then.accept(read);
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
