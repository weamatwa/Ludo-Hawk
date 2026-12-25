package Controller.online;

import Controller.record.Mode;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/** Waits on the {@link Server} for opponents near one's rank. All {@link Listener} calls run on {@code screen}. */
public final class MatchSearch {

    /** What the search tells the game; {@link #host}, {@link #join} or {@link #failed} is the last call. */
    public interface Listener {
        /** So many players look for the same thing now, this one too. */
        void waiting(int people);

        /** This computer opens the room {@code code}. Four seats; null is a computer player's. */
        void host(String code, List<String> seats);

        /** The room is {@code code}, on another computer. */
        void join(String code);

        void failed();
    }

    /** Older games look here too. */
    public static final String RANKED = RoomHost.VERSION;

    /**
     * Where players of an unranked mode wait. The server only brings together who sends the same version, so a letter
     * after it makes a queue of its own, without any change there.
     */
    public static String queue(Mode mode) {
        return RoomHost.VERSION + switch (mode) {
            case CLASSIC -> "C";
            case TEAMS -> "T";
            case KNOCKOUT -> "K";
            case QUICK -> "Q";
        };
    }

    private final Executor screen;
    private final Listener listener;
    private volatile Wire wire;
    private volatile boolean over;

    public MatchSearch(Executor screen, Listener listener) {
        this.screen = screen;
        this.listener = listener;
    }

    /**
     * Starts to look; takes a moment, so not on the screen's thread.
     *
     * @param queue {@link #RANKED}, or the {@link #queue} of a mode
     * @param names this player, or in a duo also the friend who is in the room already
     * @param rank the rank number; of two friends the higher one
     * @param code the room this computer opens, or has open, if it becomes the host
     */
    public void start(String queue, boolean duo, List<String> names, int rank, String code) throws IOException {
        StringBuilder path = new StringBuilder("/match?v=" + queue + "&kind=" + (duo ? "duo" : "solo")
                + "&rank=" + rank + "&code=" + code);
        names.forEach(n -> path.append("&name=").append(RoomHost.enc(n)));
        wire = new Wire(path.toString(), this::received, () -> finish(listener::failed));
        wire.begin();
        if (over) {
            wire.close(); // cancelled meanwhile
        }
    }

    private void received(String text) {
        String[] f = text.split(" ");
        switch (f[0]) {
            case "WAITING" -> {
                int people = Integer.parseInt(f[1]);
                screen.execute(() -> {
                    if (!over) {
                        listener.waiting(people);
                    }
                });
            }
            case "HOST" -> {
                List<String> seats = new ArrayList<>();
                for (int i = 2; i < 6; i++) {
                    seats.add(f[i].equals("-") ? null : RoomHost.dec(f[i]));
                }
                finish(() -> listener.host(f[1], seats));
            }
            case "JOIN" -> finish(() -> listener.join(f[1]));
            default -> {
                // a word from a newer server: ignored
            }
        }
    }

    private void finish(Runnable tell) {
        screen.execute(() -> {
            if (!over) {
                over = true;
                tell.run();
            }
        });
    }

    /** Stops looking; the listener hears nothing more. */
    public void cancel() {
        over = true;
        if (wire != null) {
            wire.finish();
        }
    }
}
