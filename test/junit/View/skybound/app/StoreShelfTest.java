package View.skybound.app;

import View.skybound.app.StoreScreen.Card;
import View.skybound.app.StoreScreen.Kind;
import View.skybound.app.StoreScreen.State;
import View.skybound.app.StoreShelf.Offer;
import View.skybound.art.Look;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** What the store offers for an item, how it reads it out, and where the arrow keys go. */
class StoreShelfTest {

    private static final Card DICE = new Card("skyborn-dice", "Skyborn Dice", "Skyborn", Kind.DICE,
            Look.Style.SKYBORN, 800);
    private static final Card PAWNS = new Card("skyborn-pawns", "Skyborn Pawns", "Skyborn", Kind.PAWNS,
            Look.Style.SKYBORN, 2200);
    private static final Card ROYAL = new Card("royal-dice", "Royal Hawk Dice", "Royal Hawk", Kind.DICE,
            Look.Style.ROYAL, 800);

    private static State has(int coins, Set<String> owned, Set<String> equipped) {
        return new State("Noa", List.of("Noa"), coins, owned, equipped);
    }

    @Test
    @DisplayName("exactly enough coins buy it, one less does not, and what is owned is worn or taken off")
    void offers() {
        assertEquals(Offer.BUY, StoreShelf.offer(DICE, has(800, Set.of(), Set.of())));
        assertEquals(Offer.TOO_FEW, StoreShelf.offer(DICE, has(799, Set.of(), Set.of())));
        assertEquals(Offer.EQUIP, StoreShelf.offer(DICE, has(0, Set.of("skyborn-dice"), Set.of())));
        assertEquals(Offer.TAKE_OFF, StoreShelf.offer(DICE, has(0, Set.of("skyborn-dice"), Set.of("skyborn-dice"))));
        assertEquals(Offer.SIGN_UP, StoreShelf.offer(DICE, new State(" ", List.of(), 9000, Set.of(), Set.of())));
        assertEquals(Offer.SIGN_UP, StoreShelf.offer(DICE, new State(null, List.of(), 0, Set.of(), Set.of())));
    }

    @Test
    @DisplayName("a guest is asked to sign up, whatever the price; the administrator owns everything")
    void guestAndAdmin() {
        assertEquals(Offer.SIGN_UP, StoreShelf.offer(DICE, State.guest()));
        assertEquals("", StoreShelf.standing(DICE, State.guest()));
        State admin = State.admin("Dana", List.of("Dana"), Set.of("skyborn-dice"));
        assertEquals(Offer.TAKE_OFF, StoreShelf.offer(DICE, admin));
        assertEquals(Offer.EQUIP, StoreShelf.offer(PAWNS, admin));
        assertEquals("∞", StoreShelf.coins(admin));
        assertEquals("1,250", StoreShelf.coins(has(1250, Set.of(), Set.of())));
    }

    @Test
    @DisplayName("a screen reader hears the name, the price and how the item stands")
    void said() {
        assertEquals("Skyborn Pawns, 2,200 coins, You need 1,200 more coins",
                StoreShelf.said(PAWNS, has(1000, Set.of(), Set.of()), false));
        assertEquals("Skyborn Dice, 800 coins, Equipped, Selected",
                StoreShelf.said(DICE, has(0, Set.of("skyborn-dice"), Set.of("skyborn-dice")), true));
    }

    @Test
    @DisplayName("the sets hold everything, set by set; a category only its own kind")
    void categories() {
        List<Card> mixed = List.of(DICE, ROYAL, PAWNS);
        assertEquals(List.of(DICE, PAWNS, ROYAL), StoreShelf.in(mixed, null));
        assertEquals(List.of(DICE, ROYAL), StoreShelf.in(mixed, Kind.DICE));
        assertEquals(List.of(), StoreShelf.in(mixed, Kind.TRAIL));
    }

    @Test
    @DisplayName("the arrows go to the neighbour, or the nearest card of the next row, and stop at the ends")
    void arrows() {
        // two sets of three in two columns
        List<double[]> at = List.of(new double[]{100, 100}, new double[]{300, 100}, new double[]{100, 300},
                new double[]{100, 600}, new double[]{300, 600}, new double[]{100, 800});
        assertEquals(1, StoreShelf.step(at, 0, 1, 0));
        assertEquals(0, StoreShelf.step(at, 0, -1, 0));
        assertEquals(5, StoreShelf.step(at, 5, 1, 0));
        assertEquals(2, StoreShelf.step(at, 1, 0, 1));
        assertEquals(3, StoreShelf.step(at, 2, 0, 1));
        assertEquals(2, StoreShelf.step(at, 4, 0, -1));
        assertEquals(1, StoreShelf.step(at, 1, 0, -1));
        assertEquals(5, StoreShelf.step(at, 5, 0, 1));
    }

    private static final Card CROWN = new Card("symbol-crown", "Crown", "", Kind.SYMBOL, Look.Style.PLAIN, 1200);

    @Test
    @DisplayName("what belongs to no set is in its category and never among the sets")
    void single() {
        List<Card> mixed = List.of(DICE, CROWN, ROYAL, PAWNS);
        assertEquals(List.of(DICE, PAWNS, ROYAL), StoreShelf.in(mixed, null));
        assertEquals(List.of(CROWN), StoreShelf.in(mixed, Kind.SYMBOL));
        assertEquals("crown", StoreShelf.word(CROWN));
    }

    @Test
    @DisplayName("a set says how much of it the player owns; the administrator owns all, a guest is told nothing")
    void owned() {
        List<Card> all = List.of(DICE, PAWNS, ROYAL, CROWN);
        assertEquals("1 of 2 owned", StoreShelf.owned(all, "Skyborn",
                has(0, Set.of("skyborn-dice", "royal-dice", "symbol-crown"), Set.of())));
        assertEquals("0 of 1 owned", StoreShelf.owned(all, "Royal Hawk", has(0, Set.of(), Set.of())));
        assertEquals("2 of 2 owned", StoreShelf.owned(all, "Skyborn", State.admin("Dana", List.of("Dana"), Set.of())));
        assertEquals("", StoreShelf.owned(all, "Skyborn", State.guest()));
    }

    @Test
    @DisplayName("Page Down goes on by what is seen at once, at least one row, and ends at the last")
    void pages() {
        // six sets of three
        List<double[]> at = new java.util.ArrayList<>();
        for (int i = 0; i < 18; i++) {
            at.add(new double[]{100 + i % 3 * 200, 100 + i / 3 * 300});
        }
        assertEquals(7, StoreShelf.page(at, 1, 1, 700));
        assertEquals(4, StoreShelf.page(at, 1, 1, 50));
        assertEquals(17, StoreShelf.page(at, 14, 1, 700));
        assertEquals(2, StoreShelf.page(at, 5, -1, 700));
        assertEquals(2, StoreShelf.page(at, 2, -1, 700));
    }

    @Test
    @DisplayName("the shelf scrolls only as far as needed to show a card, and never past its ends")
    void scrolling() {
        assertEquals(100, StoreShelf.scrollTo(150, 300, 100, 500, 2000));
        assertEquals(50, StoreShelf.scrollTo(50, 200, 100, 500, 2000));
        assertEquals(400, StoreShelf.scrollTo(750, 900, 100, 500, 2000));
        assertEquals(1500, StoreShelf.scrollTo(1900, 2100, 100, 500, 2000));
        assertEquals(0, StoreShelf.scrollTo(-40, 100, 100, 500, 2000));
        assertEquals(600, StoreShelf.scrollTo(600, 1300, 100, 500, 2000), "taller than the view: its top");
        assertEquals(0, StoreShelf.scrollTo(200, 300, 0, 500, 400), "nothing to scroll");
    }

    @Test
    @DisplayName("the store of pictures never outgrows its limit; what was asked for longest ago goes first")
    void kept() {
        StoreShelf.Kept<String> kept = new StoreShelf.Kept<>(10, String::length);
        kept.put("a", "1234");
        kept.put("b", "1234");
        kept.get("a");
        kept.put("c", "1234");
        assertEquals("1234", kept.get("a"));
        assertNull(kept.get("b"));
        kept.put("a", "12");
        kept.put("d", "1234");
        assertEquals("1234", kept.get("c"), "a new one in place of an old one is counted once");
        kept.put("huge", "123456789012");
        assertEquals("123456789012", kept.get("huge"), "the newest is always kept");
        assertNull(kept.get("d"));
        kept.clear();
        assertNull(kept.get("huge"));
    }
}
