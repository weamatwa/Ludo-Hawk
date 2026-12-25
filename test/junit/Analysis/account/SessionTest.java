package Analysis.account;

import Analysis.account.Session.Kind;
import Analysis.league.League;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Whose coins, ranks and trophies count. */
class SessionTest {

    private final Session s = new Session();

    @Test
    @DisplayName("no name counts for nobody or for a guest")
    void guest() {
        assertEquals(Kind.NONE, s.kind());
        assertFalse(s.keeps("Noa"));
        s.guest();
        assertEquals(Kind.GUEST, s.kind());
        assertEquals("", s.name());
        assertFalse(s.keeps(""));
        assertFalse(s.keeps(null));
        assertFalse(s.keeps("Noa"));
        assertFalse(s.isAdmin(""));
    }

    @Test
    @DisplayName("finished games of a player and of a guest go to the history, the admin's don't")
    void history() {
        s.guest();
        assertTrue(s.recordsGames());
        s.player("Noa");
        assertTrue(s.recordsGames());
        s.admin("Dana");
        s.unlock("Noa");
        assertFalse(s.recordsGames());
        s.signOut();
        s.guest();
        assertTrue(s.recordsGames());
    }

    @Test
    @DisplayName("the player's own name counts, and others once they signed in to their seat")
    void player() {
        s.player("Noa Bar");
        assertTrue(s.keeps(" noa  BAR"));
        assertFalse(s.keeps("Omer"));
        s.unlock("Omer");
        s.unlock("OMER");
        s.unlock("noa bar");
        s.unlock(" ");
        assertTrue(s.keeps("omer"));
        assertEquals(List.of("Noa Bar", "OMER"), s.unlocked());
        s.signOut();
        assertEquals(Kind.NONE, s.kind());
        assertTrue(s.keeps("Omer"), "a seat stays signed in until the program closes");
        s.player("Dana");
        assertEquals(List.of("Dana", "OMER", "noa bar"), s.unlocked());
    }

    @Test
    @DisplayName("a player who signs out doesn't count any more")
    void signedOut() {
        s.player("Noa");
        s.signOut();
        assertFalse(s.keeps("Noa"));
        assertEquals(List.of(), s.unlocked());
    }

    @Test
    @DisplayName("the admin keeps nothing, and only the admin chooses a league to show")
    void admin() {
        s.player("Noa");
        s.showLeague(League.GOLD);
        assertNull(s.shownLeague());
        s.admin("Boss");
        assertTrue(s.isAdmin("boss"));
        assertFalse(s.isAdmin("Noa"));
        assertFalse(s.keeps("Boss"));
        assertFalse(s.keeps("Noa"));
        assertEquals(List.of(), s.unlocked());
        s.showLeague(League.UNREAL);
        assertEquals(League.UNREAL, s.shownLeague());
        s.showLeague(null);
        assertNull(s.shownLeague());
        s.showLeague(League.GOLD);
        s.unlock("Boss");
        assertTrue(s.keeps("Boss"), "a player's account of that name, signed in to a seat");
        s.player("Noa");
        assertNull(s.shownLeague());
        assertFalse(s.isAdmin("Boss"));
    }
}
