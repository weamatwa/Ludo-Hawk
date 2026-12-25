package Controller.online;

import Analysis.store.Loadout;
import Controller.record.Decision;
import Controller.record.SaveFile;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executor;

/** A player in someone else's {@link RoomHost room}. All {@link Listener} calls run on {@code screen}. */
public final class RoomGuest {

    private static final int CONNECT_MILLIS = 6000;
    /** Room for a question of any sensible length. */
    private static final int LONGEST_FROM_HOST = 200_000;
    private static final int MOST_LINES = 20_000;

    /** What the room tells the game. */
    public interface Listener {
        void lobby(List<String> names);

        /** The rank numbers of those the next {@link #lobby} names, in the same order. */
        default void ranks(List<Integer> ranks) {
        }

        /** A game starts, or goes on after coming back. {@code seat} is this player's, or -1 to watch. */
        void game(SaveFile.Saved game, int seat);

        void decided(int index, Decision decision);

        /** Somebody in the room, maybe this player, wrote {@code text}. */
        default void said(String name, String text) {
        }

        /** Not only friends are here from now on. */
        default void strangers() {
        }

        /** The room looks for opponents, or has stopped looking. */
        default void looking(boolean on) {
        }

        /** Everyone goes on in the room {@code code} on the game server; this one is over. */
        default void move(String code) {
        }

        /** The room didn't let the player in; {@code why} is a short word. */
        void refused(String why);

        /** The room is gone: the host left or the network did. */
        void ended();
    }

    private final Executor screen;
    private final Listener listener;
    private final String token;
    private volatile Line line;
    private List<String> dealt;
    private int dealtSeat;
    private int dealtSize;
    private volatile boolean over;
    private volatile boolean closed;
    /** Shows a host that a returning player is the same computer, so nobody else can take the seat. */
    private static final String TOKEN = Long.toHexString(new java.security.SecureRandom().nextLong());

    public RoomGuest(Executor screen, Listener listener) {
        this(screen, listener, TOKEN);
    }

    RoomGuest(Executor screen, Listener listener, String token) {
        this.token = token;
        this.screen = screen;
        this.listener = listener;
    }

    /** Knocks on the room's door. Takes a moment, so not on the screen's thread. */
    public void join(RoomCode code, String name) throws IOException {
        join(code, name, 0);
    }

    /** The same with the player's rank number. */
    public void join(RoomCode code, String name, int rank) throws IOException {
        join(code, name, rank, Loadout.NONE);
    }

    /** The same with what the player wears. */
    public void join(RoomCode code, String name, int rank, Loadout look) throws IOException {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(code.host(), code.port()), CONNECT_MILLIS);
        enter(new SocketLine(socket, LONGEST_FROM_HOST), code.secret(), name, rank, look);
    }

    public void join(String webCode, String name, int rank, int patience) throws IOException {
        join(webCode, name, rank, Loadout.NONE, patience);
    }

    /**
     * Goes into a room on the game server.
     *
     * @param patience for so many milliseconds a room that isn't there yet is waited for
     */
    public void join(String webCode, String name, int rank, Loadout look, int patience) throws IOException {
        long start = System.nanoTime();
        while (true) {
            try {
                enter(new WebLine(webCode), 0, name, rank, look);
                return;
            } catch (Server.Refused e) {
                if (e.status != 404 || over || (System.nanoTime() - start) / 1_000_000 > patience) {
                    throw e;
                }
            }
            try {
                Thread.sleep(400);
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
        }
    }

    void enter(Line to, int secret, String name, int rank, Loadout look) throws IOException {
        to.open(this::received, () -> finish(listener::ended));
        line = to;
        if (closed) {
            to.close(); // the player left meanwhile, and nobody needs to hear of them
            return;
        }
        // the look comes last: an older host takes it for a part of the token, which does no harm
        line.send("HELLO " + RoomHost.VERSION + " " + secret + " " + RoomHost.enc(name) + " " + rank + " " + token
                + " " + look.toWord());
    }

    /** Everything the listener hears comes through here, so that after {@link #close} it hears nothing more. */
    private void tell(Runnable what) {
        screen.execute(() -> {
            if (!closed) {
                what.run();
            }
        });
    }

    private void finish(Runnable last) {
        if (!over) {
            over = true;
            tell(last);
        }
    }

    /** Runs on the reader's thread: reading a whole game there keeps the screen free. */
    private void received(String s) {
        if (over) {
            return;
        }
        if (dealt != null) {
            dealt.add(s);
            if (dealt.size() == dealtSize) {
                List<String> lines = dealt;
                dealt = null;
                int seat = dealtSeat;
                try {
                    SaveFile.Saved game = SaveFile.parse(lines);
                    tell(() -> listener.game(game, seat));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }
            return;
        }
        String[] f = s.split(" ");
        switch (f[0]) {
            case "LOBBY" -> {
                List<String> names = Arrays.stream(f).skip(1).map(RoomHost::dec).toList();
                tell(() -> listener.lobby(names));
            }
            case "RANKS" -> {
                List<Integer> ranks = Arrays.stream(f).skip(1).map(Integer::valueOf).toList();
                tell(() -> listener.ranks(ranks));
            }
            case "GAME" -> {
                dealtSeat = Integer.parseInt(f[1]);
                dealtSize = Integer.parseInt(f[2]);
                if (dealtSize < 1 || dealtSize > MOST_LINES) {
                    throw new IllegalStateException("not a game");
                }
                dealt = new ArrayList<>();
            }
            case "D" -> {
                int index = Integer.parseInt(f[1]);
                Decision d = SaveFile.decode(s.substring(s.indexOf(' ', 2) + 1));
                tell(() -> listener.decided(index, d));
            }
            case "SAY" -> {
                String name = ChatText.clean(RoomHost.dec(f[1]));
                String text = ChatText.clean(RoomHost.dec(f[2]));
                tell(() -> listener.said(name, text));
            }
            case "MEET" -> tell(listener::strangers);
            case "LOOK" -> tell(() -> listener.looking(f[1].equals("1")));
            case "MOVE" -> finish(() -> listener.move(f[1]));
            case "NO" -> finish(() -> listener.refused(f[1]));
            case "END" -> finish(listener::ended);
            default -> {
                // a word from a newer version: ignored
            }
        }
    }

    /** Tells the room a decision made on this computer. */
    public void send(int index, Decision d) {
        line.send("D " + index + " " + SaveFile.encode(d));
    }

    /** Tells the room the player's new rank number. */
    public void setRank(int rank) {
        line.send("RANK " + rank);
    }

    /** Writes to everyone. It is shown when the room sends it back, so all see the same order. */
    public void say(String text) {
        line.send("SAY " + RoomHost.enc(ChatText.clean(text)));
    }

    /** Leaves the room; the listener hears nothing more. */
    public void close() {
        closed = true;
        over = true;
        if (line != null) {
            line.finish();
        }
    }
}
