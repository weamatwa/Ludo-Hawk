package Analysis.fork;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Flies the futures of a fork on background threads. The number of futures is fixed and each one depends only on its
 * own number, so the finished odds are the same however many threads there are and however fast they run.
 */
public final class ForkRun implements AutoCloseable {

    private final Fork fork;
    private final int futures;
    private final ExecutorService threads;
    private final AtomicInteger next = new AtomicInteger();
    private volatile boolean closed;
    private volatile Odds odds;
    private volatile RuntimeException problem;

    private ForkRun(Fork fork, int futures) {
        this.fork = fork;
        this.futures = futures;
        this.odds = Odds.empty(fork.options().size());
        // measured: four threads are hardly faster than two on a laptop, and take more from the drawing
        int count = Runtime.getRuntime().availableProcessors() > 2 ? 2 : 1;
        threads = Executors.newFixedThreadPool(count, r -> {
            Thread t = new Thread(r, "fork futures");
            t.setDaemon(true);
            // not the lowest: Windows then leaves these threads waiting, and the verdict took up to a minute
            t.setPriority(Thread.NORM_PRIORITY);
            return t;
        });
        for (int i = 0; i < count; i++) {
            threads.submit(this::fly);
        }
        threads.shutdown();
    }

    /** Starts {@code futures} futures for every option of {@code fork}. */
    public static ForkRun start(Fork fork, int futures) {
        return new ForkRun(fork, futures);
    }

    private void fly() {
        try {
            for (int i = next.getAndIncrement(); i < futures && !closed; i = next.getAndIncrement()) {
                add(fork.won(i));
            }
        } catch (RuntimeException e) {
            problem = e;
            closed = true;
        }
    }

    private synchronized void add(boolean[] won) {
        if (!closed) {
            odds = odds.plus(won);
        }
    }

    /** The odds so far. */
    public Odds odds() {
        return odds;
    }

    /** How many futures each option gets. */
    public int futures() {
        return futures;
    }

    public boolean isComplete() {
        return odds.games() == futures;
    }

    /** What went wrong, or null. */
    public RuntimeException problem() {
        return problem;
    }

    /** Waits until every thread is done; false if that takes longer than {@code millis}. */
    public boolean await(long millis) throws InterruptedException {
        return threads.awaitTermination(millis, TimeUnit.MILLISECONDS);
    }

    /** Stops the work; the odds stay as they are. */
    @Override
    public synchronized void close() {
        closed = true;
    }
}
