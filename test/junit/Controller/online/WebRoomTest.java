package Controller.online;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import Analysis.store.Loadout;
import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.SaveFile;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.PlayerColor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Rooms on the game server and finding opponents. The codes are always checked; the rest needs a server and is left out
 * without one: start it with "npx wrangler dev" in the folder "server" and give the tests
 * {@code -Dskybound.server=ws://127.0.0.1:8787}.
 */
class WebRoomTest {

    private final ExecutorService screen = Executors.newSingleThreadExecutor();
    private final List<Runnable> closing = new ArrayList<>();
    private final List<String> heard = Collections.synchronizedList(new ArrayList<>());

    @AfterEach
    void close() throws Exception {
        for (Runnable r : closing) {
            screen.submit(r).get();
        }
        Thread.sleep(200);
        screen.shutdown();
    }

    private static void until(String what, int seconds, BooleanSupplier done) throws InterruptedException {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        while (!done.getAsBoolean()) {
            assertTrue(System.nanoTime() < end, "never happened: " + what);
            Thread.sleep(20);
        }
    }

    private static void needsServer() {
        assumeTrue(System.getProperty("skybound.server") != null, "no game server given"); // never the real one by itself
    }

    @Test
    @DisplayName("a server room's code is read however it is typed, and never taken for a Wi-Fi room's code")
    void codes() {
        for (int i = 0; i < 500; i++) {
            String c = WebCode.random();
            assertEquals(c, WebCode.parse(WebCode.show(c)));
            assertEquals(c, WebCode.parse(" " + c.toLowerCase().replace('0', 'o').replace('1', 'l') + " "));
            assertNull(RoomCode.parse(WebCode.show(c)));
        }
        for (String bad : new String[]{null, "", "K7M-3Q", "K7M-3QXX", "K7M-3QU", "R1M-04R-3KD", "../../a"}) {
            assertNull(WebCode.parse(bad));
        }
    }

    private final class Guest implements RoomGuest.Listener {
        final RoomGuest room = new RoomGuest(screen, this);
        volatile List<String> lobby = List.of();
        volatile SaveFile.Saved game;
        volatile int seat = -2;
        volatile String moved;
        volatile String refused;
        volatile boolean ended;
        volatile boolean met;
        final List<String> chat = Collections.synchronizedList(new ArrayList<>());
        final List<Integer> decided = Collections.synchronizedList(new ArrayList<>());

        Guest join(String code, String name) throws Exception {
            return join(code, name, Loadout.NONE);
        }

        Guest join(String code, String name, Loadout look) throws Exception {
            room.join(code, name, 3, look, 3000);
            closing.add(room::close);
            return this;
        }

        @Override
        public void lobby(List<String> names) {
            lobby = names;
        }

        @Override
        public void game(SaveFile.Saved g, int s) {
            seat = s;
            game = g;
        }

        @Override
        public void decided(int index, Decision decision) {
            decided.add(index);
        }

        @Override
        public void said(String name, String text) {
            chat.add(name + ": " + text);
        }

        @Override
        public void strangers() {
            met = true;
        }

        @Override
        public void move(String code) {
            moved = code;
        }

        @Override
        public void refused(String why) {
            refused = why;
        }

        @Override
        public void ended() {
            ended = true;
        }
    }

    private RoomHost open(String code) throws Exception {
        RoomHost h = new RoomHost("Noa", screen, new RoomHost.Listener() {
            @Override
            public void lobby(List<String> names) {
                heard.add("lobby " + names);
            }

            @Override
            public void decided(int seat, int index, Decision decision) {
                heard.add("decided " + seat + " " + index + " " + decision);
            }

            @Override
            public void left(int seat, String name) {
                heard.add("left " + seat + " " + name);
            }

            @Override
            public void back(int seat, String name) {
                heard.add("back " + seat + " " + name);
            }

            @Override
            public void closed() {
                heard.add("closed");
            }
        }, code);
        closing.add(h::close);
        return h;
    }

    @Test
    @DisplayName("friends meet in a room on the server: lobby, a whole game with its questions, moves, chat, coming back")
    void room() throws Exception {
        needsServer();
        String code = WebCode.random();
        RoomHost host = open(code);
        Loadout dice = Loadout.parse("royal-dice");
        Guest a = new Guest().join(code, "עומר", dice);
        Guest b = new Guest().join(code, "Lior");
        until("both see three", 5, () -> a.lobby.size() == 3 && b.lobby.size() == 3);
        TableSetup t = new TableSetup(5, Difficulty.MEDIUM, List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
                new TableSetup.Seat("עומר", PlayerColor.YELLOW), new TableSetup.Seat("Lior", PlayerColor.BLUE)),
                BuiltInQuestions.all());
        screen.submit(() -> host.start(new Recording(t), List.of("PERSON", "PERSON", "PERSON"))).get();
        until("the game is dealt", 5, () -> a.game != null && b.game != null);
        assertEquals(t, a.game.recording().table());
        assertEquals(new SaveFile.Extras(5, Map.of(PlayerColor.YELLOW, dice), Map.of()), b.game.extras());
        assertEquals(1, a.seat);
        assertEquals(2, b.seat);
        screen.submit(() -> {
            for (int i = 0; i < 60; i++) {
                host.send(i, new Decision.Roll());
            }
        }).get();
        until("all decisions, in order", 5, () -> b.decided.size() == 60 && a.decided.size() == 60);
        for (int i = 0; i < 60; i++) {
            assertEquals(i, b.decided.get(i));
        }
        a.room.send(60, new Decision.Roll());
        until("the host hears a guest", 5, () -> heard.stream().anyMatch(s -> s.startsWith("decided 1 60")));
        a.room.say("שלום!");
        until("everyone reads it", 5, () -> b.chat.equals(List.of("עומר: שלום!")) && a.chat.equals(b.chat));
        a.room.close();
        until("the host hears that one left", 5, () -> heard.contains("left 1 עומר"));
        Guest again = new Guest().join(code, "עומר");
        until("and that they are back", 5, () -> heard.contains("back 1 עומר"));
        screen.submit(() -> host.welcomeBack(1, new Recording(t), List.of("PERSON", "PERSON", "PERSON"))).get();
        until("with their seat", 5, () -> again.seat == 1);
        assertEquals(b.game.extras(), again.game.extras(), "everyone keeps the running game's looks");
        screen.submit(host::close).get();
        until("the room ends for all", 5, () -> again.ended && b.ended);
    }

    @Test
    @DisplayName("no room, a taken code, a taken name, a full room, and nonsense")
    void refusals() throws Exception {
        needsServer();
        String code = WebCode.random();
        Server.Refused none = assertThrows(Server.Refused.class, () -> new RoomGuest(screen, new Guest()).join(code, "A",
                0, 0));
        assertEquals(404, none.status);
        open(code);
        assertThrows(Server.Refused.class, () -> open(code));
        Guest taken = new Guest().join(code, "noa");
        until("the name is taken", 5, () -> "TAKEN".equals(taken.refused));
        for (String n : new String[]{"A", "B", "C"}) {
            new Guest().join(code, n);
        }
        until("four are in", 5, () -> heard.contains("lobby [Noa, A, B, C]"));
        Guest full = new Guest().join(code, "D");
        until("full", 5, () -> "FULL".equals(full.refused));
        Wire[] w = new Wire[1];
        boolean[] lost = new boolean[1];
        w[0] = new Wire("/join/" + code, s -> { }, () -> lost[0] = true);
        w[0].begin();
        w[0].send("", "GET / nonsense");
        until("nonsense is shown out", 5, () -> lost[0]);
        assertEquals("lobby [Noa, A, B, C]", heard.get(heard.size() - 1));
    }

    @Test
    @DisplayName("who leaves while the door opens hears nothing more, and the room never sees them")
    void leftAtTheDoor() throws Exception {
        needsServer();
        String code = WebCode.random();
        Guest a = new Guest();
        Thread t = new Thread(() -> {
            try {
                a.room.join(code, "A", 0, 4000);
            } catch (java.io.IOException expected) {
                // left before the room was there
            }
        });
        t.start();
        Thread.sleep(300);
        a.room.close();
        open(code);
        t.join(6000);
        Thread.sleep(500);
        assertTrue(heard.isEmpty(), heard.toString());
        assertTrue(a.lobby.isEmpty() && !a.ended);
    }

    private final class Seeker implements MatchSearch.Listener {
        final MatchSearch search = new MatchSearch(screen, this);
        volatile String host;
        volatile List<String> seats;
        volatile String join;
        volatile int waiting;
        volatile boolean failed;

        Seeker look(boolean duo, int rank, String code, String... names) throws Exception {
            search.start(MatchSearch.RANKED, duo, List.of(names), rank, code);
            closing.add(search::cancel);
            return this;
        }

        @Override
        public void waiting(int people) {
            waiting = people;
        }

        @Override
        public void host(String code, List<String> s) {
            seats = s;
            host = code;
        }

        @Override
        public void join(String code) {
            join = code;
        }

        @Override
        public void failed() {
            failed = true;
        }
    }

    @Test
    @DisplayName("four who look for the same find each other at once; who cancelled is not among them")
    void fourMeet() throws Exception {
        needsServer();
        String code = WebCode.random();
        Seeker gone = new Seeker().look(false, 5, WebCode.random(), "Gone");
        until("waiting", 5, () -> gone.waiting == 1);
        gone.search.cancel();
        Thread.sleep(500);
        Seeker a = new Seeker().look(false, 5, code, "דנה");
        until("alone again", 5, () -> a.waiting == 1);
        Seeker b = new Seeker().look(false, 6, WebCode.random(), "B & b");
        Seeker c = new Seeker().look(false, 7, WebCode.random(), "C+c");
        Seeker d = new Seeker().look(false, 5, WebCode.random(), "D%");
        until("all four", 5, () -> a.host != null && b.join != null && c.join != null && d.join != null);
        assertEquals(code, a.host);
        assertEquals(List.of(code, code, code), List.of(b.join, c.join, d.join));
        assertEquals(java.util.Set.of("דנה", "B & b", "C+c", "D%"), java.util.Set.copyOf(a.seats));
        assertNull(gone.join);
    }

    @Test
    @DisplayName("two friends and two others: the friends stay partners in their own room")
    void friendsMeetOthers() throws Exception {
        needsServer();
        String ours = WebCode.random();
        Seeker a = new Seeker().look(true, 4, WebCode.random(), "A");
        Seeker b = new Seeker().look(true, 5, WebCode.random(), "B");
        Seeker friends = new Seeker().look(true, 5, ours, "X", "Y");
        until("they meet", 5, () -> friends.host != null && a.join != null && b.join != null);
        assertEquals(ours, friends.host);
        assertEquals(Arrays.asList("X", "Y"), Arrays.asList(friends.seats.get(0), friends.seats.get(2)));
        assertEquals(ours, a.join);
    }

    @Test
    @DisplayName("friends whose opponents are the host move into that room together")
    void moving() throws Exception {
        needsServer();
        String code = WebCode.random();
        RoomHost host = open(code);
        Guest a = new Guest().join(code, "A");
        until("in", 5, () -> a.lobby.size() == 2);
        screen.submit(host::setStrangers).get();
        until("told", 5, () -> a.met);
        screen.submit(() -> host.move("K7M3QX")).get();
        until("moved", 5, () -> "K7M3QX".equals(a.moved));
        assertTrue(!a.ended);
    }

    @Test
    @DisplayName("nobody else comes: after 30 seconds the seats are for computer players")
    void alone() throws Exception {
        needsServer();
        Seeker a = new Seeker().look(false, 18, WebCode.random(), "Solo");
        until("alone", 40, () -> a.host != null);
        assertNotNull(a.seats);
        assertEquals(Arrays.asList("Solo", null, null, null), a.seats);
    }
}
