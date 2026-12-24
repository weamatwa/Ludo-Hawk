package Controller.online;

import Analysis.store.Loadout;
import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.SaveFile;
import Model.PlayerColor;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * The room on the computer of the player who opened it. Up to three others join. Every computer plays the same game
 * from the same table; only the players' {@link Decision}s travel. The host's game is the one that counts: a guest's
 * decision reaches the others only after it was checked and played there, so all games stay the same one.
 * <p>
 * A guest decides only for their own seat. Chat goes through the host too, who puts the name to it, so nobody can write
 * under another name. All methods and all {@link Listener} calls belong to the thread of {@code screen}.
 */
public final class RoomHost {

    static final int GUESTS = 3;
    static final String VERSION = "4";
    /** Longer than any decision, name or message a guest sends: a letter can take nine bytes on the way. */
    private static final int LONGEST_FROM_GUEST = 1600;
    /** More messages than this in five seconds are dropped: nobody writes so fast. */
    private static final int MOST_AT_ONCE = 8;
    private static final int LONGEST_NAME = 20;

    /** What the room tells the game. Seats count from 0; the one who opened the room is guest -1. */
    public interface Listener {
        /** Who is in the room now, the host first. */
        void lobby(List<String> names);

        void decided(int seat, int index, Decision decision);

        void left(int seat, String name);

        /** The player of {@code seat} is back and waits for {@link #welcomeBack}. */
        void back(int seat, String name);

        /** Somebody in the room, maybe the host, wrote {@code text}. */
        default void said(String name, String text) {
        }

        /** The way to the game server is lost, and with it the room. Everyone who played has {@link #left} already. */
        default void closed() {
        }
    }

    private final class Guest {
        final Line line;
        String name;
        int rank;
        String token = "";
        Loadout look = Loadout.NONE;
        /** -1 until the game starts, and for one who only watches. */
        int seat = -1;
        boolean here;
        private final java.util.ArrayDeque<Long> wrote = new java.util.ArrayDeque<>();
        private final java.util.ArrayDeque<Long> ranked = new java.util.ArrayDeque<>();

        boolean mayRank() {
            long now = System.nanoTime();
            ranked.removeIf(t -> now - t > 10_000_000_000L);
            return ranked.size() < 3 && ranked.add(now);
        }

        Guest(Line line) {
            this.line = line;
        }

        boolean mayWrite() {
            long now = System.nanoTime();
            wrote.removeIf(t -> now - t > 5_000_000_000L);
            return wrote.size() < MOST_AT_ONCE && wrote.add(now);
        }
    }

    /** The door of a room on this network, or the one of a room on the game server; the other is null. */
    private final ServerSocket server;
    private final WebDoor web;
    private final RoomCode code;
    private boolean strangers;
    private final String hostName;
    private final Executor screen;
    private final Listener listener;
    private final List<Guest> guests = new ArrayList<>();
    private int hostRank;
    private Loadout hostLook = Loadout.NONE;
    /** What the running game was dealt with: a player who comes back gets the same. */
    private SaveFile.Extras extras;
    private boolean started;
    private boolean closed;

    public RoomHost(String hostName, Executor screen, Listener listener) throws IOException {
        this(hostName, screen, listener, RoomCode.ownAddress());
    }

    RoomHost(String hostName, Executor screen, Listener listener, InetAddress shown) throws IOException {
        this.hostName = hostName;
        this.screen = screen;
        this.listener = listener;
        ServerSocket s = null;
        for (int door = 0; door < RoomCode.DOORS && s == null; door++) {
            try {
                s = new ServerSocket(RoomCode.FIRST_PORT + door, 8);
            } catch (IOException taken) {
                if (door == RoomCode.DOORS - 1) {
                    throw taken;
                }
            }
        }
        server = s;
        web = null;
        code = RoomCode.of(shown, server.getLocalPort(), new SecureRandom().nextInt(RoomCode.SECRETS));
        Thread t = new Thread(this::welcome, "room door");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Opens a room on the game server, where players from everywhere can come in with {@code webCode}. Takes a moment,
     * so not on the screen's thread.
     */
    public RoomHost(String hostName, Executor screen, Listener listener, String webCode) throws IOException {
        this.hostName = hostName;
        this.screen = screen;
        this.listener = listener;
        server = null;
        code = null;
        web = new WebDoor(webCode, LONGEST_FROM_GUEST, this::letIn, () -> screen.execute(() -> {
            if (!closed) {
                listener.closed();
            }
        }));
    }

    /** The code of a room on this network; null when the room is on the game server. */
    public RoomCode code() {
        return code;
    }

    private void welcome() {
        while (!server.isClosed()) {
            try {
                letIn(new SocketLine(server.accept(), LONGEST_FROM_GUEST));
            } catch (IOException e) {
                // the room was closed, or this one caller hung up at once
            }
        }
    }

    private void letIn(Line line) {
        Guest g = new Guest(line);
        try {
            line.open(s -> screen.execute(() -> received(g, s)), () -> screen.execute(() -> lost(g)));
        } catch (IOException e) {
            line.close();
        }
    }

    private void received(Guest g, String line) {
        if (closed) {
            return;
        }
        String[] f = line.split(" ", 8); // HELLO may get more fields in newer versions
        try {
            if (g.here && f[0].equals("D") && g.seat >= 0) {
                int index = Integer.parseInt(f[1]);
                listener.decided(g.seat, index, SaveFile.decode(line.substring(line.indexOf(' ', 2) + 1)));
            } else if (g.here && f[0].equals("SAY") && f.length == 2) {
                if (g.mayWrite()) {
                    said(g.name, dec(f[1]));
                }
            } else if (!g.here && f[0].equals("HELLO") && f.length >= 4) {
                g.rank = f.length > 4 ? rank(f[4]) : 0;
                g.token = f.length > 5 ? f[5] : "";
                g.look = f.length > 6 ? Loadout.parse(f[6]) : Loadout.NONE; // older versions don't say
                hello(g, f[1], Integer.parseInt(f[2]), dec(f[3]));
            } else if (g.here && f[0].equals("RANK") && f.length == 2) {
                int now = rank(f[1]);
                if (now != g.rank && g.mayRank()) { // every change is told to everyone
                    g.rank = now;
                    showLobby();
                }
            } else {
                g.line.close();
            }
        } catch (RuntimeException nonsense) {
            g.line.close();
        }
    }

    private void hello(Guest g, String version, int secret, String name) {
        String n = name.strip().replaceAll("\\s+", " ");
        // the same computer again: its old connection broke, and only we haven't noticed yet
        guests.stream().filter(o -> o.here && !g.token.isEmpty() && o.token.equals(g.token)
                && o.name.equalsIgnoreCase(n)).findFirst().ifPresent(o -> {
                    lost(o);
                    o.line.close();
                });
        if (code != null && secret != code.secret()) { // on the server the code itself is the secret
            refuse(g, "CODE");
        } else if (!version.equals(VERSION)) {
            refuse(g, "VERSION");
        } else if (n.isEmpty() || n.length() > LONGEST_NAME) {
            refuse(g, "NAME");
        } else if (started) {
            Guest was = guests.stream().filter(o -> !o.here && o.name.equalsIgnoreCase(n)).findFirst().orElse(null);
            if (was == null) {
                refuse(g, "STARTED");
                return;
            }
            guests.remove(was);
            g.name = was.name;
            g.seat = was.seat;
            g.here = true;
            guests.add(g);
            meet(g);
            listener.back(g.seat, g.name);
        } else if (guests.size() >= GUESTS) {
            refuse(g, "FULL");
        } else if (names().stream().anyMatch(n::equalsIgnoreCase)) {
            refuse(g, "TAKEN");
        } else {
            g.name = n;
            g.here = true;
            guests.add(g);
            meet(g);
            showLobby();
        }
    }

    /** People who don't know each other play here from now on: every computer shows only the ready-made phrases. */
    public void setStrangers() {
        strangers = true;
        guests.forEach(this::meet);
    }

    private void meet(Guest g) {
        if (strangers) {
            g.line.send("MEET");
        }
    }

    /** Tells the friends that this room looks for opponents, or has stopped looking. */
    public void setLooking(boolean on) {
        guests.forEach(g -> g.line.send("LOOK " + (on ? 1 : 0)));
    }

    /** Sends everyone to another room, and closes this one. */
    public void move(String webCode) {
        guests.forEach(g -> g.line.send("MOVE " + webCode));
        shut("");
    }

    private static void refuse(Guest g, String why) {
        g.line.send("NO " + why);
        g.line.finish();
    }

    private void lost(Guest g) {
        if (closed || !g.here) {
            return;
        }
        g.here = false;
        if (started) {
            listener.left(g.seat, g.name); // the seat is kept for them
        } else {
            guests.remove(g);
            showLobby();
        }
    }

    /** Everyone in the room, the host first. */
    public List<String> names() {
        List<String> out = new ArrayList<>(List.of(hostName));
        guests.stream().filter(g -> g.here || started).forEach(g -> out.add(g.name));
        return out;
    }

    /** The rank number of everyone in {@link #names()}, in the same order: what each computer says about its player. */
    public List<Integer> ranks() {
        List<Integer> out = new ArrayList<>(List.of(hostRank));
        guests.stream().filter(g -> g.here || started).forEach(g -> out.add(g.rank));
        return out;
    }

    /** The host's own rank, now and after every ranked game. */
    public void setRank(int rank) {
        hostRank = rank;
        showLobby();
    }

    /** What the host wears from the next game on. */
    public void setLook(Loadout look) {
        hostLook = look;
    }

    private static int rank(String s) {
        return Math.max(0, Math.min(99, Integer.parseInt(s)));
    }

    private void showLobby() {
        StringBuilder r = new StringBuilder("RANKS");
        ranks().forEach(i -> r.append(' ').append(i));
        guests.forEach(g -> g.line.send(r.toString()));
        StringBuilder s = new StringBuilder("LOBBY");
        names().forEach(n -> s.append(' ').append(enc(n)));
        guests.forEach(g -> g.line.send(s.toString()));
        listener.lobby(names());
    }

    /** Starts a game, or the next round, on every computer. A guest sits where their name does, or watches. */
    public void start(Recording game, List<String> playedBy) {
        start(game, playedBy, SaveFile.Extras.of(game.table()));
    }

    /**
     * The same for a later round of a match.
     *
     * @param more the match and the tallies so far; the looks in it are replaced by what the people here wear
     */
    public void start(Recording game, List<String> playedBy, SaveFile.Extras more) {
        started = true;
        Map<PlayerColor, Loadout> looks = new EnumMap<>(PlayerColor.class);
        for (int i = 0; i < game.table().seats().size(); i++) {
            if (playedBy.get(i).equals(Seats.PERSON) && game.table().seats().get(i).name().equals(hostName)) {
                looks.put(game.table().seats().get(i).color(), hostLook);
            }
        }
        for (Guest g : guests) {
            g.seat = -1;
            for (int i = 0; i < game.table().seats().size(); i++) {
                if (playedBy.get(i).equals(Seats.PERSON) && game.table().seats().get(i).name().equals(g.name)) {
                    g.seat = i;
                    looks.put(game.table().seats().get(i).color(), g.look);
                }
            }
        }
        looks.values().removeIf(Loadout::isNone);
        extras = new SaveFile.Extras(more.match(), looks, more.tallies(), more.fallen());
        guests.stream().filter(g -> g.here).forEach(g -> deal(g, game, playedBy));
    }

    /** What the last game was started with, and what everyone in it wears. Null before the first. */
    public SaveFile.Extras extras() {
        return extras;
    }

    /** Gives a returning player the game as it is now. */
    public void welcomeBack(int seat, Recording game, List<String> playedBy) {
        guests.stream().filter(g -> g.here && g.seat == seat).forEach(g -> deal(g, game, playedBy));
    }

    /** The same for somebody without a seat, who watches. */
    public void welcomeBack(String name, Recording game, List<String> playedBy) {
        guests.stream().filter(g -> g.here && g.name.equals(name)).forEach(g -> deal(g, game, playedBy));
    }

    private void deal(Guest g, Recording game, List<String> playedBy) {
        List<String> lines = SaveFile.lines(game, playedBy, 0, Map.of(), Set.of(), extras);
        g.line.send("GAME " + g.seat + " " + lines.size());
        lines.forEach(g.line::send);
    }

    /** Whether {@code seat} belongs to a guest who is here. */
    public boolean isGuest(int seat) {
        return guests.stream().anyMatch(g -> g.here && g.seat == seat);
    }

    /** Tells everyone a decision this computer's game has just played, whoever made it. */
    public void send(int index, Decision d) {
        guests.stream().filter(g -> g.here).forEach(g -> g.line.send("D " + index + " " + SaveFile.encode(d)));
    }

    /** The host writes to everyone. */
    public void say(String text) {
        said(hostName, text);
    }

    private void said(String name, String text) {
        String clean = ChatText.clean(text);
        if (!clean.isEmpty()) {
            guests.stream().filter(g -> g.here).forEach(g -> g.line.send("SAY " + enc(name) + " " + enc(clean)));
            listener.said(name, clean);
        }
    }

    public void close() {
        shut("END");
    }

    private void shut(String lastWord) {
        closed = true;
        guests.forEach(g -> {
            if (!lastWord.isEmpty()) {
                g.line.send(lastWord);
            }
            g.line.finish();
        });
        if (web != null) {
            web.finish();
            return;
        }
        try {
            server.close();
        } catch (IOException ignored) {
            // it is closed either way
        }
    }

    static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    static String dec(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }
}
