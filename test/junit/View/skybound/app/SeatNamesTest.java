package View.skybound.app;

import View.skybound.app.SetupScreen.Seat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Where the signed-in player's name goes when a game is set up. */
class SeatNamesTest {

    private static final List<String> NAMES = List.of("Noa", "Omer", "Lior", "Yael");
    private static final List<Seat> TWO = List.of(Seat.PERSON, Seat.PERSON, Seat.EMPTY, Seat.OWL);

    @Test
    @DisplayName("the player gets the first person's seat, also when a computer player sits before it")
    void first() {
        assertEquals(List.of("Dana", "Omer", "Lior", "Yael"), SetupScreen.seated(NAMES, TWO, "Dana"));
        assertEquals(List.of("Noa", "Dana", "Lior", "Yael"), SetupScreen.seated(NAMES,
                List.of(Seat.OWL, Seat.PERSON, Seat.PERSON, Seat.EMPTY), "Dana"));
    }

    @Test
    @DisplayName("no name comes twice: who already plays stays there, and a name of another seat changes places")
    void once() {
        assertEquals(NAMES, SetupScreen.seated(NAMES, TWO, "omer"));
        assertEquals(List.of("Yael", "Omer", "Lior", "Noa"), SetupScreen.seated(NAMES, TWO, "Yael"));
    }

    @Test
    @DisplayName("a guest, or a game without people, changes nothing")
    void nobody() {
        assertEquals(NAMES, SetupScreen.seated(NAMES, TWO, ""));
        assertEquals(NAMES, SetupScreen.seated(NAMES, List.of(Seat.OWL, Seat.OWL, Seat.OWL, Seat.OWL), "Dana"));
    }
}
