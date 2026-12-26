package Controller.online;

import Analysis.store.Item;
import Analysis.store.Loadout;
import Analysis.store.Tally;
import Controller.flow.Beat;
import Controller.flow.Prompt;
import Controller.flow.Stage;
import Controller.flow.TurnFlow;
import Controller.record.Decision;
import Controller.record.Mode;
import Controller.record.Recording;
import Controller.record.SaveFile;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.PlayerColor;
import Model.Question;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rooms over real connections on this computer. */
@Timeout(30)
class RoomTest {

    /** One screen thread for all, as if every computer were this one. */
    private final ExecutorService screen = Executors.newSingleThreadExecutor();
    private final List<Runnable> closing = new ArrayList<>();
    private final List<String> heard = java.util.Collections.synchronizedList(new ArrayList<>());

    @AfterEach
    void close() {
        closing.forEach(Runnable::run);
        screen.shutdownNow();
    }

    private static void until(BooleanSupplier done) throws InterruptedException {
        for (int i = 0; i < 1500 && !done.getAsBoolean(); i++) {
            Thread.sleep(10);
        }
        assertTrue(done.getAsBoolean(), "waited too long");
    }

    /** A computer at the table: plays its own seats with a seeded player and the others as they come in. */
    private static final class Table implements Stage {
        final TurnFlow flow;
        final java.util.function.IntPredicate mine;
        final java.util.Map<Integer, Decision> waiting = new java.util.HashMap<>();
        final Random policy = new Random(4);
        volatile boolean over;
        /** The host tells every decision its game plays, not only its own. */
        final boolean everything;

        Table(Recording start, java.util.function.IntPredicate mine, java.util.function.BiConsumer<Integer, Decision> tell,
              boolean everything) {
            this.everything = everything;
            this.mine = mine;
            flow = new TurnFlow(start.replay(), new Recording(start.table(), start.decisions()), this);
            flow.watchDecisions(d -> {
                if ((everything || mine.test(seat())) && !(d instanceof Decision.TakeSurprise)) {
                    tell.accept(flow.recording().size(), d);
                }
            });
            flow.watchPrompts(p -> go());
        }

        int seat() {
            return flow.game().getPlayers().indexOf(flow.game().getActingPlayer());
        }

        void hear(int index, Decision d) {
            waiting.put(index, d);
            go();
        }

        void go() {
            Prompt p = flow.prompt();
            if (p instanceof Prompt.Over) {
                over = true;
            } else if (p != null && mine.test(seat())) {
                if (p instanceof Prompt.Roll) {
                    flow.roll();
                } else if (p instanceof Prompt.PickMove m) {
                    flow.move(m.moves().get(policy.nextInt(m.moves().size())));
                } else if (p instanceof Prompt.Answer) {
                    flow.answer(policy.nextInt(4));
                } else if (p instanceof Prompt.PickOpponent o) {
                    flow.pickOpponent(o.pieces().get(0));
                }
            } else if (p != null) {
                Decision d = waiting.remove(flow.recording().size());
                if (d != null) {
                    assertTrue(flow.play(d), "a decision that doesn't fit: " + d);
                }
            }
        }

        @Override
        public void play(Beat beat, Runnable done) {
            done.run();
        }

        @Override
        public void await(Prompt prompt) {
        }
    }

    private class Guest implements RoomGuest.Listener {
        final RoomGuest room = new RoomGuest(screen, this);
        volatile Table table;
        volatile int seat = -2;
        volatile List<String> lobby = List.of();
        volatile String refused;
        volatile boolean ended;

        Guest join(RoomCode code, String name) throws Exception {
            return join(code, name, 0);
        }

        Guest join(RoomCode code, String name, int rank) throws Exception {
            return join(code, name, rank, Loadout.NONE);
        }

        Guest join(RoomCode code, String name, int rank, Loadout look) throws Exception {
            room.join(code, name, rank, look);
            closing.add(room::close);
            return this;
        }

        volatile SaveFile.Extras extras;

        volatile List<Integer> ranks = List.of();

        @Override
        public void ranks(List<Integer> now) {
            ranks = now;
        }

        @Override
        public void lobby(List<String> names) {
            lobby = names;
        }

        @Override
        public void game(SaveFile.Saved game, int seat) {
            this.seat = seat;
            extras = game.extras();
            table = new Table(game.recording(), s -> s == seat, room::send, false);
            table.flow.begin();
        }

        @Override
        public void decided(int index, Decision decision) {
            table.hear(index, decision);
        }

        final List<String> chat = java.util.Collections.synchronizedList(new ArrayList<>());

        @Override
        public void said(String name, String text) {
            chat.add(name + ": " + text);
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

    private volatile Table hostTable;
    private volatile RoomHost host;
    private static final List<String> WHO = List.of("PERSON", "PERSON", "PERSON", "OWL");

    private RoomHost open() throws Exception {
        host = new RoomHost("Noa", screen, new RoomHost.Listener() {
            @Override
            public void lobby(List<String> names) {
                heard.add("lobby " + names);
            }

            @Override
            public void decided(int seat, int index, Decision decision) {
                hostTable.hear(index, decision);
            }

            @Override
            public void said(String name, String text) {
                heard.add("chat " + name + ": " + text);
            }

            @Override
            public void left(int seat, String name) {
                heard.add("left " + seat + " " + name);
                hostTable.go(); // the host plays the seat from now on
            }

            @Override
            public void back(int seat, String name) {
                heard.add("back " + seat + " " + name);
                host.welcomeBack(seat, hostTable.flow.recording(), WHO);
            }
        }, InetAddress.getLoopbackAddress());
        closing.add(host::close);
        return host;
    }

    @Test
    @DisplayName("the same computer may come back before its old connection is given up; another one may not take the seat")
    void sameComputer() throws Exception {
        RoomHost room = open();
        Guest a = new Guest().join(room.code(), "עומר");
        until(() -> a.lobby.size() == 2);
        startGame(Difficulty.EASY, Mode.CLASSIC);
        until(() -> a.table != null);
        List<String> answers = java.util.Collections.synchronizedList(new ArrayList<>());
        RoomGuest thief = new RoomGuest(screen, new Guest() {
            @Override
            public void refused(String why) {
                answers.add(why);
            }
        }, "another");
        closing.add(thief::close);
        thief.join(room.code(), "עומר");
        until(() -> answers.equals(List.of("STARTED")));
        Guest again = new Guest().join(room.code(), "עומר");
        until(() -> again.table != null && again.seat == a.seat);
        until(() -> a.ended);
    }

    @Test
    @DisplayName("everybody sees everybody's rank, also after it changes and after someone goes")
    void ranks() throws Exception {
        RoomHost room = open();
        room.setRank(4);
        Guest a = new Guest().join(room.code(), "עומר", 7);
        until(() -> a.ranks.equals(List.of(4, 7)));
        Guest b = new Guest().join(room.code(), "Lior", 2);
        until(() -> a.ranks.equals(List.of(4, 7, 2)) && b.ranks.equals(a.ranks));
        assertEquals(List.of(4, 7, 2), room.ranks());
        a.room.setRank(8);
        screen.execute(() -> room.setRank(3)); // where the game calls it: a room belongs to its screen's thread
        until(() -> b.ranks.equals(List.of(3, 8, 2)));
        a.room.close();
        until(() -> b.ranks.equals(List.of(3, 2)));
    }

    @Test
    @DisplayName("a guest who changes the rank all the time doesn't make the room write to everyone all the time")
    void rankFlood() throws Exception {
        RoomHost room = open();
        Guest a = new Guest().join(room.code(), "עומר", 7);
        Guest b = new Guest().join(room.code(), "Lior", 2);
        until(() -> b.ranks.size() == 3);
        for (int i = 0; i < 500; i++) {
            a.room.setRank(10 + i % 20);
        }
        until(() -> b.ranks.equals(List.of(0, 12, 2)));
        a.room.say("done");
        until(() -> heard.stream().anyMatch(h -> h.contains("done")));
        assertEquals(List.of(0, 12, 2), room.ranks(), "only the first three changes count");
    }

    private static TableSetup table(Difficulty level, Mode mode) {
        return new TableSetup(11, level, List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
                new TableSetup.Seat("עומר", PlayerColor.YELLOW), new TableSetup.Seat("Lior", PlayerColor.BLUE),
                new TableSetup.Seat("Owl", PlayerColor.RED)), BuiltInQuestions.all(), mode);
    }

    private void startGame(Difficulty level, Mode mode) {
        startGame(table(level, mode));
    }

    private void startGame(TableSetup table) {
        screen.execute(() -> {
            Recording r = new Recording(table);
            host.start(r, WHO);
            hostTable = new Table(r, s -> !host.isGuest(s), host::send, true);
            hostTable.flow.begin();
        });
    }

    @Test
    @DisplayName("a code survives being typed carelessly, and anything else is no code")
    void codes() throws Exception {
        RoomCode c = RoomCode.of(InetAddress.getByAddress(new byte[]{(byte) 192, (byte) 168, 1, 77}), 47_813, 700);
        assertEquals(c, RoomCode.parse(c.toString()));
        assertEquals(c, RoomCode.parse(" " + c.toString().toLowerCase().replace("-", " ").replace('0', 'o')));
        assertEquals("192.168.1.77", c.host());
        assertEquals(47_813, c.port());
        for (String no : new String[]{null, "", "ABC", "UUU-UUU-UUU", "ABCDEFGHJK"}) {
            assertNull(RoomCode.parse(no));
        }
    }

    @Test
    @DisplayName("three computers play whole games together and end with the same game, on every level and mode")
    void sameGame() throws Exception {
        for (Mode mode : Mode.values()) {
            heard.clear();
            RoomHost room = open();
            Guest a = new Guest().join(room.code(), "עומר");
            until(() -> a.lobby.size() == 2);
            Guest b = new Guest().join(room.code(), "Lior");
            until(() -> b.lobby.size() == 3 && a.lobby.equals(b.lobby));
            assertEquals(List.of("Noa", "עומר", "Lior"), b.lobby);
            startGame(mode == Mode.CLASSIC ? Difficulty.HARD : Difficulty.MEDIUM, mode);
            until(() -> hostTable != null && hostTable.over && a.table.over && b.table.over);
            assertEquals(hostTable.flow.recording().decisions(), a.table.flow.recording().decisions());
            assertEquals(hostTable.flow.recording().decisions(), b.table.flow.recording().decisions());
            assertEquals(1, a.seat);
            assertEquals(2, b.seat);
            room.close();
            until(() -> a.ended && b.ended);
            hostTable = null;
        }
    }

    @Test
    @DisplayName("questions the admin wrote reach the guests as they are, and everybody plays with the host's bank")
    void adminsQuestions() throws Exception {
        List<Question> bank = new ArrayList<>();
        int id = 501; // ids the built-in questions don't have
        for (Difficulty level : Difficulty.values()) {
            for (int i = 0; i < 4; i++) {
                bank.add(new Question(id++, "מהי בדיקה? \"" + level + "\", 100% | a=b; \\ line one\nline two " + i, level,
                        List.of("כן, תמיד", "ما الاختبار؟", "<b>no</b>", "a\tb"), i));
            }
        }
        RoomHost room = open();
        Guest a = new Guest().join(room.code(), "עומר");
        until(() -> a.lobby.size() == 2);
        Guest b = new Guest().join(room.code(), "Lior");
        until(() -> b.lobby.size() == 3);
        TableSetup usual = table(Difficulty.HARD, Mode.CLASSIC);
        startGame(new TableSetup(usual.seed(), usual.difficulty(), usual.seats(), bank, usual.mode()));
        until(() -> hostTable != null && hostTable.over && a.table != null && a.table.over
                && b.table != null && b.table.over);
        assertEquals(bank, a.table.flow.recording().table().questions());
        assertEquals(bank, b.table.flow.recording().table().questions());
        assertTrue(hostTable.flow.recording().decisions().stream().anyMatch(d -> d instanceof Decision.Answer),
                "a hard game asks questions");
        assertEquals(hostTable.flow.recording().decisions(), a.table.flow.recording().decisions());
        assertEquals(hostTable.flow.recording().decisions(), b.table.flow.recording().decisions());
    }

    @Test
    @DisplayName("a guest who drops out is replaced, comes back by name and gets the game as it is")
    void comesBack() throws Exception {
        RoomHost room = open();
        Guest a = new Guest().join(room.code(), "עומר");
        Guest b = new Guest().join(room.code(), "Lior");
        until(() -> heard.contains("lobby [Noa, עומר, Lior]") || heard.contains("lobby [Noa, Lior, עומר]"));
        a.room.close();
        until(() -> heard.contains("lobby [Noa, Lior]"));
        Guest a2 = new Guest().join(room.code(), "עומר");
        until(() -> a2.lobby.size() == 3);
        CountDownLatch gone = new CountDownLatch(1);
        screen.execute(() -> {
            Recording r = new Recording(table(Difficulty.MEDIUM, Mode.CLASSIC));
            host.start(r, WHO);
            hostTable = new Table(r, s -> !host.isGuest(s), host::send, true);
            hostTable.flow.watchPrompts(p -> {
                if (hostTable.flow.recording().size() > 60 && gone.getCount() > 0) {
                    a2.room.close();
                    gone.countDown();
                }
            });
            hostTable.flow.begin();
        });
        assertTrue(gone.await(15, TimeUnit.SECONDS));
        until(() -> heard.contains("left 1 עומר"));
        Guest a3 = new Guest().join(room.code(), "עומר");
        until(() -> hostTable.over && b.table.over && (a3.table != null && a3.table.over));
        assertTrue(heard.contains("back 1 עומר"));
        assertEquals(hostTable.flow.recording().decisions(), b.table.flow.recording().decisions());
        assertEquals(hostTable.flow.recording().decisions(), a3.table.flow.recording().decisions());
    }

    @Test
    @DisplayName("the wrong secret, a taken name, a full or started room are refused, with the reason")
    void refusals() throws Exception {
        RoomHost room = open();
        RoomCode c = room.code();
        Guest wrong = new Guest().join(new RoomCode(c.address(), c.door(), (c.secret() + 1) % 1024), "Dan");
        until(() -> "CODE".equals(wrong.refused));
        Guest taken = new Guest().join(c, "noa");
        until(() -> "TAKEN".equals(taken.refused));
        Guest empty = new Guest().join(c, "  ");
        until(() -> "NAME".equals(empty.refused));
        new Guest().join(c, "עומר");
        new Guest().join(c, "Lior");
        Guest third = new Guest().join(c, "Gal");
        until(() -> third.lobby.size() == 4);
        Guest full = new Guest().join(c, "Dan");
        until(() -> "FULL".equals(full.refused));
        startGame(Difficulty.EASY, Mode.QUICK);
        until(() -> third.seat == -1); // not at this table: Gal watches
        Guest late = new Guest().join(c, "Dan");
        until(() -> "STARTED".equals(late.refused));
        assertFalse(late.ended, "refused is told once, not as a lost room too");
        until(() -> third.table.over);
    }

    @Test
    @DisplayName("everyone sees every message in the same order, before and during the game, under the writer's name")
    void chat() throws Exception {
        RoomHost room = open();
        Guest omer = new Guest().join(room.code(), "עומר");
        until(() -> omer.lobby.size() == 2);
        Guest lior = new Guest().join(room.code(), "Lior");
        until(() -> lior.lobby.size() == 3);
        omer.room.say("שלום לכולם");
        until(() -> lior.chat.size() == 1);
        screen.execute(() -> room.say("  hi\nD 0 R   there "));
        until(() -> omer.chat.size() == 2 && lior.chat.size() == 2);
        startGame(Difficulty.EASY, Mode.QUICK);
        until(() -> lior.table != null && omer.table != null);
        lior.room.say("مرحبا 100% + 1 & 😀");
        until(() -> omer.chat.size() == 3 && lior.chat.size() == 3);
        List<String> all = List.of("עומר: שלום לכולם", "Noa: hi D 0 R there", "Lior: مرحبا 100% + 1 & 😀");
        assertEquals(all, omer.chat);
        assertEquals(all, lior.chat);
        assertEquals(all, heard.stream().filter(s -> s.startsWith("chat ")).map(s -> s.substring(5)).toList());
        until(() -> omer.table.over && lior.table.over);
        assertEquals(hostTable.flow.recording().decisions(), lior.table.flow.recording().decisions());
    }

    @Test
    @DisplayName("the longest message in any script gets through, an empty one doesn't, and a flood is thinned out")
    void chatLimits() throws Exception {
        RoomHost room = open();
        Guest a = new Guest().join(room.code(), "Lior");
        until(() -> a.lobby.size() == 2);
        a.room.say(" \u202e\t ");
        a.room.say("漢".repeat(500));
        until(() -> a.chat.size() == 1);
        assertEquals("Lior: " + "漢".repeat(ChatText.LONGEST), a.chat.get(0));
        for (int i = 0; i < 40; i++) {
            a.room.say("m" + i);
        }
        screen.execute(() -> room.say("last"));
        until(() -> a.chat.contains("Noa: last"));
        Thread.sleep(200);
        assertTrue(a.chat.size() <= 9, "messages " + a.chat.size());
        assertFalse(a.ended);
        String emoji = ChatText.clean("x" + "😀".repeat(200));
        assertEquals(ChatText.LONGEST - 1, emoji.length(), "no half of an emoji");
    }

    private static final Loadout ALL = Loadout.parse("royal-dice,royal-trail,royal-pawns");
    private static final Loadout DICE = Loadout.parse("skyborn-dice");

    /** A program that only speaks lines, to play an older or a dishonest one. */
    private final class Raw {
        final Socket socket;
        final List<String> got = java.util.Collections.synchronizedList(new ArrayList<>());
        volatile boolean ended;

        Raw(Socket socket) {
            this.socket = socket;
            closing.add(() -> {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // over either way
                }
            });
            Thread t = new Thread(() -> {
                try {
                    var in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                    for (String s = in.readLine(); s != null; s = in.readLine()) {
                        got.add(s);
                    }
                } catch (IOException e) {
                    // the end
                }
                ended = true;
            });
            t.setDaemon(true);
            t.start();
        }

        Raw(RoomCode c, String rest) throws IOException {
            this(new Socket(c.host(), c.port()));
            say("HELLO 4 " + c.secret() + " " + rest);
        }

        void say(String line) throws IOException {
            socket.getOutputStream().write((line + "\n").getBytes(StandardCharsets.UTF_8));
        }

        boolean has(String start) {
            synchronized (got) {
                return got.stream().anyMatch(s -> s.startsWith(start));
            }
        }
    }

    /** Deals without playing; {@code who} in the order of {@link #table}. */
    private void dealOnly(List<String> who, SaveFile.Extras more) throws Exception {
        Recording r = new Recording(table(Difficulty.EASY, Mode.CLASSIC));
        screen.submit(() -> {
            hostTable = new Table(r, s -> false, (i, d) -> { }, true);
            if (more == null) {
                host.start(r, who);
            } else {
                host.start(r, who, more);
            }
        }).get();
    }

    @Test
    @DisplayName("everybody sees what everybody wears, also two with the same; a computer player wears nothing")
    void looks() throws Exception {
        RoomHost room = open();
        screen.submit(() -> room.setLook(ALL)).get();
        Guest a = new Guest().join(room.code(), "עומר", 1, ALL);
        until(() -> a.lobby.size() == 2);
        Guest b = new Guest().join(room.code(), "Lior", 2, DICE);
        until(() -> b.lobby.size() == 3);
        dealOnly(WHO, null);
        until(() -> a.extras != null && b.extras != null);
        SaveFile.Extras all = new SaveFile.Extras(11, Map.of(PlayerColor.GREEN, ALL, PlayerColor.YELLOW, ALL,
                PlayerColor.BLUE, DICE), Map.of());
        assertEquals(all, room.extras());
        assertEquals(all, a.extras);
        assertEquals(all, b.extras);
        assertEquals(1, a.seat);
        // the next game: the host has changed, and a bird has taken Lior's chair, name and all
        screen.submit(() -> room.setLook(Loadout.NONE)).get();
        dealOnly(List.of("PERSON", "PERSON", "OWL", "OWL"), null);
        until(() -> a.extras.looks().equals(Map.of(PlayerColor.YELLOW, ALL)) && b.seat == -1);
        assertEquals(a.extras, b.extras);
    }

    @Test
    @DisplayName("a later round keeps the match number and the tallies; the looks come from the room alone")
    void laterRound() throws Exception {
        RoomHost room = open();
        Guest a = new Guest().join(room.code(), "עומר", 0, DICE);
        until(() -> a.lobby.size() == 2);
        Map<PlayerColor, Tally> soFar = Map.of(PlayerColor.GREEN, new Tally(3, List.of(Tally.key("a")), false),
                PlayerColor.YELLOW, new Tally(1, List.of(), true));
        for (int round = 0; round < 2; round++) {
            a.extras = null;
            dealOnly(WHO, new SaveFile.Extras(4242, Map.of(PlayerColor.RED, ALL), soFar));
            until(() -> a.extras != null);
            assertEquals(new SaveFile.Extras(4242, Map.of(PlayerColor.YELLOW, DICE), soFar), a.extras);
        }
    }

    @Test
    @DisplayName("who comes back gets the running game's looks, match and tallies; new clothes count from the next game")
    void looksAfterReturn() throws Exception {
        RoomHost room = open();
        Guest a = new Guest().join(room.code(), "עומר", 0, DICE);
        until(() -> a.lobby.size() == 2);
        SaveFile.Extras more = new SaveFile.Extras(8, Map.of(), Map.of(PlayerColor.RED, new Tally(2, List.of(), false)));
        dealOnly(WHO, more);
        until(() -> a.extras != null);
        Guest again = new Guest().join(room.code(), "עומר", 0, ALL); // the old connection isn't given up yet
        until(() -> again.extras != null && a.ended);
        assertEquals(a.extras, again.extras);
        assertEquals(1, again.seat);
        dealOnly(WHO, more);
        until(() -> again.extras.looks().equals(Map.of(PlayerColor.YELLOW, ALL)));
        assertFalse(again.ended);
    }

    @Test
    @DisplayName("an older guest, one without a token and one from a later version all come in and get the game")
    void otherGuests() throws Exception {
        RoomHost room = open();
        Raw old = new Raw(room.code(), "Dan 3 abc");
        until(() -> old.has("LOBBY"));
        Raw older = new Raw(room.code(), "Lior");
        until(() -> older.has("LOBBY"));
        Raw later = new Raw(room.code(), "%D7%A2%D7%95%D7%9E%D7%A8 3 abd royal-dice something new here");
        until(() -> later.has("LOBBY"));
        dealOnly(WHO, null);
        until(() -> old.has("GAME") && older.has("GAME 2") && later.has("GAME 1") && later.has("look YELLOW royal-dice"));
        assertFalse(older.has("look BLUE"));
        // the token alone is compared, with or without a look behind it
        Raw back = new Raw(room.code(), "Lior 3 other");
        until(() -> back.has("NO STARTED"));
        Raw same = new Raw(room.code(), "%D7%A2%D7%95%D7%9E%D7%A8 3 abd skyborn-dice");
        until(() -> same.has("GAME 1") && later.ended);
        assertFalse(old.ended || older.ended || same.ended);
    }

    @Test
    @DisplayName("an older host reads a new guest's greeting; a dealt game without looks, or with bad ones, is played")
    void otherHosts() throws Exception {
        List<String> plain = SaveFile.lines(new Recording(table(Difficulty.EASY, Mode.CLASSIC)), WHO, 0, Map.of(),
                java.util.Set.of());
        plain.removeIf(s -> s.startsWith("match "));
        List<String> bad = new ArrayList<>(plain);
        bad.addAll(List.of("match !", "look GREEN " + "royal-dice,".repeat(5000), "look YELLOW crown,%00,royal-pawns",
                "look PINK royal-dice", "look", "tally YELLOW 2000000000 0 -", "tally YELLOW 1 0 zzz"));
        for (List<String> game : List.of(plain, bad)) {
            try (ServerSocket door = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
                Guest g = new Guest();
                closing.add(g.room::close);
                Socket to = new Socket(InetAddress.getLoopbackAddress(), door.getLocalPort());
                Raw oldHost = new Raw(door.accept());
                SocketLine line = new SocketLine(to, 200_000);
                screen.submit(() -> {
                    g.room.enter(line, 7, "Omer", 5, ALL);
                    return null;
                }).get();
                until(() -> oldHost.has("HELLO"));
                String[] f = oldHost.got.get(0).split(" ", 6); // as the versions before the store did
                assertEquals(List.of("HELLO", "4", "7", "Omer", "5"), List.of(f).subList(0, 5));
                assertTrue(f[5].endsWith(" " + ALL.toWord()), "the same for the same computer: " + f[5]);
                oldHost.say("LOBBY Noa Omer");
                oldHost.say("GAME 1 " + game.size());
                oldHost.say(String.join("\n", game));
                until(() -> g.extras != null);
                assertEquals(11, g.extras.match());
                assertEquals(Map.of(), g.extras.tallies());
                assertTrue(g.extras.looks().getOrDefault(PlayerColor.GREEN, Loadout.NONE).isNone());
                Loadout own = g.extras.looks().getOrDefault(PlayerColor.YELLOW, Loadout.NONE);
                assertEquals(game == bad ? java.util.Set.of(Item.Kind.PAWNS) : java.util.Set.of(), own.items().keySet());
                assertFalse(g.ended);
            }
        }
    }

    @Test
    @DisplayName("whatever a guest claims to wear, nobody is disconnected and the others see the plain look")
    void badLooks() throws Exception {
        for (String look : new String[]{"crown", "x".repeat(1400), "royal-dice".repeat(20), "%0A%00", ",,,,", "", "-"}) {
            RoomHost room = open();
            Guest a = new Guest().join(room.code(), "Lior", 0, DICE);
            until(() -> a.lobby.size() == 2);
            Raw r = new Raw(room.code(), "%D7%A2%D7%95%D7%9E%D7%A8 3 abc " + look);
            until(() -> r.has("LOBBY"));
            dealOnly(WHO, null);
            until(() -> r.has("GAME 1") && a.extras != null);
            assertEquals(Map.of(PlayerColor.BLUE, DICE), a.extras.looks(), look);
            assertFalse(r.ended || a.ended);
            room.close();
            until(() -> a.ended);
        }
    }

    @Test
    @DisplayName("nonsense and endless lines close that connection and nothing else")
    void nonsense() throws Exception {
        RoomHost room = open();
        for (String s : new String[]{"GET / HTTP/1.1\r\n", "D 0 R\n", "HELLO 1 x y\n", "SAY hello\n", "x".repeat(5000)}) {
            try (Socket raw = new Socket(room.code().host(), room.code().port())) {
                raw.setSoTimeout(5000);
                raw.getOutputStream().write(s.getBytes());
                raw.getOutputStream().flush();
                int n;
                try {
                    do {
                        n = raw.getInputStream().read();
                    } while (n >= 0);
                } catch (java.net.SocketException reset) {
                    n = -1;
                }
                assertEquals(-1, n);
            }
        }
        Guest a = new Guest().join(room.code(), "Lior");
        until(() -> a.lobby.size() == 2);
    }
}
