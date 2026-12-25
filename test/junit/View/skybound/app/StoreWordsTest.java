package View.skybound.app;

import Analysis.store.Catalogue;
import Analysis.store.Item;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** The store, the coins of a game and the way to a game in Hebrew and Arabic. */
class StoreWordsTest {

    @AfterEach
    void english() {
        Words.use("en");
    }

    /** No English word is left, so a text that is only half translated is found too. */
    private static void translated(String en) {
        String to = Words.t(en);
        assertFalse(to.matches("(?s).*[A-Za-z]{2}.*"), en + " -> " + to);
    }

    @ParameterizedTest
    @ValueSource(strings = {"he", "ar"})
    @DisplayName("everything the store sells: its name, its set, its price, what is missing and the question before buying")
    void catalogue(String language) {
        Words.use(language);
        for (Item i : Catalogue.ALL) {
            translated(i.title());
            String set = i.collection() == null ? "" : i.collection().title();
            translated(set);
            translated("Buy " + i.title() + "?");
            translated("It costs " + i.price() + " coins. Bought items can't be sold back.");
            StoreScreen.Card c = new StoreScreen.Card(i.id(), i.title(), set,
                    StoreScreen.Kind.valueOf(i.kind().name()), null, i.price());
            for (Set<String> has : List.of(Set.<String>of(), Set.of(i.id()))) {
                for (int coins : new int[]{0, 9999}) {
                    StoreScreen.State s = new StoreScreen.State("נועה", List.of(), coins, has, Set.of());
                    translated(StoreShelf.missing(c, s));
                    String said = StoreShelf.said(c, s, true);
                    assertFalse(said.matches(".*[A-Za-z]{2}.*"), said);
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"he", "ar"})
    @DisplayName("the coins a game paid and what they were for")
    void coins(String language) {
        Words.use(language);
        for (String en : List.of("+725 coins", "נועה  ·  +12025 coins", "2,200 coins", "0 coins",
                "Finished 100  ·  Won 500  ·  1 new answer 50  ·  1 capture 25",
                "Finished 50  ·  Won 400  ·  3 new answers 75  ·  2 captures 25  ·  Half coins: no strong opponent",
                "Earn coins:  finish a game 100  ·  win 500, on Hard 800  ·  "
                        + "a question right for the first time 50  ·  a capture 25",
                "The coins couldn't be saved. Is the disk full, or the folder read-only?")) {
            translated(en);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"he", "ar"})
    @DisplayName("the buttons and notes of the store, and the steps to a game")
    void screens(String language) {
        Words.use(language);
        for (String en : List.of("Store", "Open the store", "new looks for the coins you earn", "Coins", "Sets", "Pawns",
                "Dice", "Trails", "Buy", "Cancel", "Equip", "Take Off", "Owned", "Equipped", "Selected", "Player",
                "Your name", "Choose a player", "Sign up to earn coins", "Unlimited coins",
                "Coins and what you buy are kept in your account", "Shown with the rest of the set",
                "Crystal and clouds", "Deep colours and gold feathers", "Ice and snowflakes", "Night sky and stardust",
                "Dark stone and glowing fire", "Carved wood and leaves", "Symbols", "Captures", "Victories", "Frames",
                "Titles", "Boards", "2 of 3 owned", "On the front of your pawns", "When you capture a piece",
                "When you win a game", "Around your name", "Under your name",
                "Your own board and sky; other players see theirs",
                "Trails are not shown while Reduced motion is on", "What do you want to play?", "With whom?", "Chosen",
                "Solo: everyone for themselves.", "Duo: partners in opposite corners.", "This computer",
                "Together at one screen, or against computer players.", "Friends, by room code",
                "Got a code from a friend?", "Change", "Join a room", "Room code",
                "The host has already chosen what you play.")) {
            translated(en);
        }
    }

    @Test
    @DisplayName("numbers and names stay in their places in a sentence")
    void examples() {
        Words.use("he");
        assertEquals("לקנות: כלי השמיים?", Words.t("Buy Skyborn Pawns?"));
        assertEquals("חסרים לך 1,200 מטבעות", Words.t("You need 1,200 more coins"));
        // the marks keep the plus before the number, and the coins away from a name in English letters
        assertEquals("Noa  ·  \u200F\u200E+725 מטבעות", Words.t("Noa  ·  +725 coins"));
        assertEquals("אגדת השמיים", Words.t("Legend of the Sky"));
        assertEquals("1 מתוך 3 ברשותך", Words.t("1 of 3 owned"));
        assertEquals("עם מי?", Words.t("With whom?"));
        assertEquals("עם Noa", Words.t("With Noa"));
    }
}
