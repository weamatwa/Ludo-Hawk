package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import Analysis.league.Lobby;
import Analysis.league.Rank;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Who sits where in a ranked game. */
class RankedTableTest {

    @Test
    @DisplayName("two people are partners in opposite corners; four are two duos; one or three can't play a duo")
    void duoSeats() {
        assertEquals(Arrays.asList("A", null, "B", null), RankedTable.seats(List.of("A", "B"), true));
        assertEquals(List.of("A", "B", "C", "D"), RankedTable.seats(List.of("A", "B", "C", "D"), true));
        assertNull(RankedTable.seats(List.of("A"), true));
        assertNull(RankedTable.seats(List.of("A", "B", "C"), true));
        assertEquals(Arrays.asList("A", "B", "C", null), RankedTable.seats(List.of("A", "B", "C"), false));
    }

    @Test
    @DisplayName("the lobby fills the empty seats, and no two names at the table are alike, whatever a person is called")
    void names() {
        for (int i = 0; i <= Rank.TOP; i++) {
            for (String person : new String[]{"Noa", "owl", "HAWK", "Hawk 2", "Falcon", "sparrow"}) {
                RankedTable t = RankedTable.of(Arrays.asList(null, person, null, null), Lobby.at(i));
                assertEquals(person, t.names().get(1));
                assertEquals("PERSON", t.who().get(1));
                assertEquals(4, new HashSet<>(t.names().stream().map(n -> n.toLowerCase(Locale.ROOT)).toList()).size());
                assertEquals(3, t.who().stream().filter(w -> !w.equals("PERSON")).count());
            }
        }
    }
}
