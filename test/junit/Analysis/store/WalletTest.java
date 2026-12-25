package Analysis.store;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a game pays, that it pays once, and that buying and saving never lose or invent anything. */
class WalletTest {

    private static final String A = Tally.key("a?");
    private static final String B = Tally.key("b?");

    private static Tally tally(int captures, String... answered) {
        return new Tally(captures, List.of(answered), false);
    }

    /** A wallet where Noa has this many coins. */
    private static Wallet rich(int coins) {
        return Wallet.fromLines(List.of("coins " + coins + " noa"));
    }

    @Test
    @DisplayName("finish 100, win 500 or 800 on Hard, 50 for an answer, 25 for a capture")
    void full() {
        assertEquals(new Receipt(100, 500, 2, 100, 3, 75, false, 775),
                new Wallet().pay("Noa", 1, tally(3, A, B), true, false, false));
        assertEquals(new Receipt(100, 800, 0, 0, 0, 0, false, 900),
                new Wallet().pay("Noa", 1, Tally.NONE, true, true, false));
        assertEquals(new Receipt(100, 0, 0, 0, 1, 25, false, 125),
                new Wallet().pay("Noa", 1, tally(1), false, true, false), "Hard pays more only for the win");
    }

    @Test
    @DisplayName("half coins: every part is halved, captures rounded down, and the parts add up")
    void half() {
        assertEquals(new Receipt(50, 250, 1, 25, 3, 37, true, 362),
                new Wallet().pay("Noa", 1, tally(3, A), true, false, true));
        assertEquals(400, new Wallet().pay("Noa", 1, Tally.NONE, true, true, true).win());
        for (int c = 0; c < 9; c++) {
            Wallet w = new Wallet();
            Receipt r = w.pay("Noa", 1, tally(c, A, B), c % 2 == 0, c % 3 == 0, true);
            assertEquals(r.total(), r.finish() + r.win() + r.answerCoins() + r.captureCoins());
            assertEquals(r.total(), w.coins("Noa"));
        }
    }

    @Test
    @DisplayName("helped by a computer player: only the finish coins, and the questions can still pay later")
    void helped() {
        Wallet w = new Wallet();
        Tally t = new Tally(4, List.of(A), true);
        assertEquals(new Receipt(100, 0, 0, 0, 0, 0, false, 100), w.pay("Noa", 1, t, true, true, false));
        assertEquals(50, w.pay("Omer", 1, t, true, true, true).total());
        assertEquals(1, w.pay("Noa", 2, tally(0, A), false, false, false).answers());
    }

    @Test
    @DisplayName("a match pays a name once, also after a reload; another player and another match are paid")
    void once() {
        Wallet w = new Wallet();
        assertNotNull(w.pay("Noa", -7, Tally.NONE, false, false, false));
        assertNull(w.pay("  NOA ", -7, tally(5), true, false, false));
        w = Wallet.fromLines(w.toLines());
        assertNull(w.pay("Noa", -7, Tally.NONE, true, false, false));
        assertEquals(100, w.coins("Noa"));
        assertNotNull(w.pay("Omer", -7, Tally.NONE, false, false, false));
        assertNotNull(w.pay("Noa", 8, Tally.NONE, false, false, false));
    }

    @Test
    @DisplayName("a question pays each player only the first time, also after a reload")
    void questionsOnce() {
        Wallet w = new Wallet();
        assertEquals(1, w.pay("Noa", 1, tally(0, A, A), false, false, false).answers());
        w = Wallet.fromLines(w.toLines());
        assertEquals(new Receipt(100, 0, 1, 50, 0, 0, false, 150),
                w.pay("Noa", 2, tally(0, A, B), false, false, false));
        assertEquals(2, w.pay("Omer", 2, tally(0, A, B), false, false, false).answers());
    }

    @Test
    @DisplayName("nobody without a name is paid, and capitals and spaces do not make another player")
    void names() {
        Wallet w = new Wallet();
        assertNull(w.pay("  ", 1, Tally.NONE, true, false, false));
        assertNull(w.pay(null, 1, Tally.NONE, true, false, false));
        w.pay("Noa Bar", 1, Tally.NONE, false, false, false);
        w.pay(" noa   BAR", 2, Tally.NONE, false, false, false);
        assertEquals(200, w.coins("NOA BAR"));
        assertEquals(0, w.coins("Yael"));
        assertFalse(w.buy("Yael", "royal-dice"));
        w.takeOff("Yael", Item.Kind.DICE);
        assertEquals(List.of("noa bar"), w.names(), "looking adds nobody");
        assertEquals(200, Wallet.fromLines(w.toLines()).coins("Noa Bar"));
    }

    @Test
    @DisplayName("buying takes the price once, and not for an unknown item or with too few coins")
    void buy() {
        Wallet w = rich(1599);
        assertFalse(w.buy("Noa", "gold-dice"));
        assertFalse(w.buy("Noa", null));
        assertFalse(w.buy("Noa", "royal-pawns"));
        assertTrue(w.buy("Noa", "royal-dice"));
        assertFalse(w.buy("NOA", "royal-dice"), "already owned");
        assertFalse(w.buy("Noa", "skyborn-dice"), "one coin too few");
        assertEquals(799, w.coins("Noa"));
        assertEquals(Set.of("royal-dice"), w.owned("noa"));
        assertThrows(UnsupportedOperationException.class, () -> w.owned("noa").add("royal-pawns"));
        Wallet exact = rich(800);
        assertTrue(exact.buy("Noa", "royal-dice"));
        assertEquals(0, exact.coins("Noa"));
    }

    @Test
    @DisplayName("only owned items are worn, one of each kind, and all of it is saved")
    void equip() {
        Wallet w = rich(5000);
        assertFalse(w.equip("Noa", "royal-dice"));
        w.buy("Noa", "royal-dice");
        w.buy("Noa", "skyborn-dice");
        w.buy("Noa", "royal-trail");
        assertTrue(w.loadout("Noa").isNone(), "buying doesn't put it on");
        assertTrue(w.equip("Noa", "royal-dice"));
        assertTrue(w.equip("Noa", "royal-trail"));
        assertTrue(w.equip("noa", "skyborn-dice"));
        assertEquals(Item.Collection.SKYBORN, w.loadout("Noa").of(Item.Kind.DICE));
        w = Wallet.fromLines(w.toLines());
        assertEquals(0, w.damaged());
        assertEquals("skyborn-dice,royal-trail", w.loadout("Noa").toWord());
        assertEquals(List.of("royal-dice", "skyborn-dice", "royal-trail"), List.copyOf(w.owned("Noa")));
        w.takeOff("Noa", Item.Kind.DICE);
        assertNull(w.loadout("Noa").of(Item.Kind.DICE));
        assertEquals(3, w.owned("Noa").size());
        assertTrue(w.loadout("Omer").isNone());
    }

    @Test
    @DisplayName("damaged lines are left out and the rest is kept")
    void damagedLines() {
        Wallet w = Wallet.fromLines(Arrays.asList("HAWK-COINS 1", "", null, "coins", "coins 5", "coins 5  ",
                "coins -5 omer", "coins x omer", "coins 99999999999999999999 omer", "wears royal-dice noa",
                "wears royal-trail noa", "owns royal-dice NOA", "owns crown noa", "paid 1,x,,3 noa",
                "knows " + A + ",zz,ABCDEFABCDEF noa", "gift 5 noa", "coins 70 noa"));
        assertEquals(70, w.coins("Noa"));
        assertEquals(0, w.coins("Omer"));
        assertEquals("royal-dice", w.loadout("Noa").toWord(), "worn only when owned, in any order of lines");
        assertNull(w.pay("Noa", 1, Tally.NONE, false, false, false));
        assertNull(w.pay("Noa", 3, Tally.NONE, false, false, false));
        assertEquals(0, w.pay("Noa", 4, tally(0, A), false, false, false).answers());
        assertEquals(13, w.damaged());
    }

    @Test
    @DisplayName("any rubbish is read without an error, and never gives a negative balance")
    void rubbish() {
        Wallet w = rich(3000);
        w.buy("Noa", "royal-dice");
        w.equip("Noa", "royal-dice");
        w.pay("Noa", 1, tally(1, A, B), true, false, false);
        String text = String.join("\n", w.toLines());
        Random r = new Random(5);
        for (int i = 0; i < 3000; i++) {
            StringBuilder s = new StringBuilder(text);
            for (int j = r.nextInt(12); j >= 0; j--) {
                s.setCharAt(r.nextInt(s.length()), (char) (r.nextBoolean() ? r.nextInt(128) : r.nextInt(65536)));
            }
            Wallet read = Wallet.fromLines(s.toString().lines().toList());
            for (String name : read.names()) {
                assertTrue(read.coins(name) >= 0 && read.coins(name) <= Wallet.MOST);
                read.loadout(name).items().values().forEach(item ->
                        assertTrue(read.owned(name).contains(item.id())));
            }
        }
    }

    @Test
    @DisplayName("the balance has a top, also against an impossible number of captures")
    void capped() {
        assertEquals(Wallet.MOST, rich(999_999_999).coins("Noa"));
        Wallet w = rich(Wallet.MOST - 10);
        w.pay("Noa", 1, Tally.NONE, true, false, false);
        assertEquals(Wallet.MOST, w.coins("Noa"));
        Receipt r = w.pay("Noa", 2, tally(Integer.MAX_VALUE), true, true, false);
        assertTrue(r.total() > 0);
        assertEquals(Wallet.MOST, w.coins("Noa"));
    }

    @Test
    @DisplayName("the newest 500 matches are remembered, in order; every question is")
    void bounds() {
        Wallet w = new Wallet();
        List<String> all = new ArrayList<>();
        for (int i = 0; i < 700; i++) {
            String q = Tally.key("question " + i);
            all.add(q);
            w.pay("Noa", i, tally(0, q), false, false, false);
        }
        w = Wallet.fromLines(w.toLines());
        assertEquals(0, w.damaged());
        for (int i = 200; i < 700; i++) {
            assertNull(w.pay("Noa", i, Tally.NONE, false, false, false));
        }
        assertEquals(0, w.pay("Noa", 1000, tally(0, all.toArray(String[]::new)), false, false, false).answers());
        assertNotNull(w.pay("Noa", 200, Tally.NONE, false, false, false), "the oldest made room, also after a reload");
        assertNull(w.pay("Noa", 202, Tally.NONE, false, false, false));
        String long_ = "paid " + String.join(",", IntStream.range(0, 900).mapToObj(String::valueOf).toList()) + " noa";
        Wallet read = Wallet.fromLines(List.of(long_));
        assertNotNull(read.pay("Noa", 399, Tally.NONE, false, false, false));
        assertNull(read.pay("Noa", 899, Tally.NONE, false, false, false));
    }
}
