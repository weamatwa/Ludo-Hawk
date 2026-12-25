package Analysis.proof;

import Controller.record.Recording;
import Model.DiceStrategy;
import Model.StepDie;

import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * The proof, on background threads: one replays a finished game again and again and compares fingerprints, the other
 * rolls the dice of the game's level. The dice are seeded, so every run of the proof shows the same numbers.
 */
public final class ProofRun implements AutoCloseable {

    /** How far the replays are. {@code first} is the first replay that differs, or -1. */
    public record Replays(int done, int identical, int first, long nanos) { }

    private static final int BATCH = 10_000;

    private final Recording recording;
    private final int games;
    private final int rolls;
    private final ExecutorService threads;
    private volatile String fingerprint = "";
    private volatile int breaksAt = -1;
    private volatile Replays replays = new Replays(0, 0, -1, 0);
    private volatile DiceCount dice;
    private volatile RuntimeException problem;
    private volatile boolean closed;

    private ProofRun(Recording recording, int games, int rolls) {
        this.recording = new Recording(recording.table(), recording.decisions());
        this.games = games;
        this.rolls = rolls;
        this.dice = DiceCount.empty(strategy(new Random(0)).multiplierFaces());
        // normal priority: measured, with the lowest one other programs can hold the replays up for many seconds
        threads = Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "proof");
            t.setDaemon(true);
            return t;
        });
        threads.submit(() -> guarded(this::replay));
        threads.submit(() -> guarded(this::rollDice));
        threads.shutdown();
    }

    /** Starts {@code games} replays of {@code recording} and {@code rolls} rolls of its level's dice. */
    public static ProofRun start(Recording recording, int games, int rolls) {
        return new ProofRun(recording, games, rolls);
    }

    private DiceStrategy strategy(Random random) {
        return DiceStrategy.forDifficulty(recording.table().difficulty(), new StepDie(random), random);
    }

    private void guarded(Runnable work) {
        try {
            work.run();
        } catch (RuntimeException e) {
            problem = e;
            closed = true;
        }
    }

    private void replay() {
        String original = Fingerprint.of(recording);
        breaksAt = Fingerprint.breaksWithOtherDice(recording);
        fingerprint = original;
        long start = System.nanoTime();
        for (int i = 0; i < games && !closed; i++) {
            boolean same = Fingerprint.of(recording).equals(original);
            Replays r = replays;
            replays = new Replays(r.done() + 1, r.identical() + (same ? 1 : 0),
                    same || r.first() >= 0 ? r.first() : i, System.nanoTime() - start);
        }
    }

    private void rollDice() {
        DiceStrategy strategy = strategy(new Random(recording.table().seed()));
        while (dice.rolls() < rolls && !closed) {
            dice = dice.roll(strategy, (int) Math.min(BATCH, rolls - dice.rolls()));
        }
    }

    public int games() {
        return games;
    }

    public int rolls() {
        return rolls;
    }

    /** The code of the game itself; empty until it is known. */
    public String fingerprint() {
        return fingerprint;
    }

    /** The control: the decision at which the same decisions stop being possible with other dice, or -1 for not yet. */
    public int breaksAt() {
        return breaksAt;
    }

    public Replays replays() {
        return replays;
    }

    public DiceCount dice() {
        return dice;
    }

    public boolean isComplete() {
        return replays.done() == games && dice.rolls() == rolls;
    }

    /** What went wrong, or null. */
    public RuntimeException problem() {
        return problem;
    }

    /** Waits until the work is done; false if that takes longer than {@code millis}. */
    public boolean await(long millis) throws InterruptedException {
        return threads.awaitTermination(millis, TimeUnit.MILLISECONDS);
    }

    /** Stops the work; what is known stays. */
    @Override
    public void close() {
        closed = true;
    }
}
