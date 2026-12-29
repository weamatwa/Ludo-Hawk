package Controller.record;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.PlayerColor;

import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The opening draw really decides who starts, and changes nothing else at the table. */
class SeatingTest {

    private static final List<TableSetup.Seat> FOUR = List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
            new TableSetup.Seat("Owl", PlayerColor.YELLOW), new TableSetup.Seat("Omer", PlayerColor.BLUE),
            new TableSetup.Seat("Hawk", PlayerColor.RED));
    private static final List<String> WHO = List.of("PERSON", "OWL", "PERSON", "HAWK");

    private static Game game(Seating at, Mode mode) {
        return new TableSetup(7, Difficulty.EASY, at.seats(), BuiltInQuestions.all(), mode).newGame(Clock.systemUTC());
    }

    @ParameterizedTest(name = "place {0}")
    @ValueSource(ints = {0, 1, 2, 3})
    @DisplayName("whoever wins the draw has the first turn, with their own colour and player")
    void starts(int starter) {
        Seating drawn = new Seating(FOUR, WHO).startingWith(starter);
        Game game = game(drawn, Mode.CLASSIC);
        assertEquals(FOUR.get(starter).name(), game.getCurrentPlayer().getName());
        assertEquals(FOUR.get(starter).color(), game.getCurrentPlayer().getColor());
        for (int i = 0; i < 4; i++) {
            int was = FOUR.indexOf(drawn.seats().get(i));
            assertEquals(WHO.get(was), drawn.who().get(i), "the same player still plays this seat");
            assertEquals((starter + i) % 4, was, "the turns go round the table as before");
        }
    }

    @ParameterizedTest(name = "place {0}")
    @ValueSource(ints = {0, 1, 2, 3})
    @DisplayName("in 2v2 the partners stay the same")
    void partners(int starter) {
        Game game = game(new Seating(FOUR, WHO).startingWith(starter), Mode.TEAMS);
        var players = game.getPlayers();
        for (var a : players) {
            for (var b : players) {
                boolean opposite = a != b && Math.abs(place(a.getName()) - place(b.getName())) == 2;
                assertEquals(opposite, Mode.TEAMS.partners(game, a, b), a.getName() + " and " + b.getName());
            }
        }
    }

    private static int place(String name) {
        for (int i = 0; i < 4; i++) {
            if (FOUR.get(i).name().equals(name)) {
                return i;
            }
        }
        throw new AssertionError(name);
    }

    @Test
    @DisplayName("a place that isn't at the table is refused")
    void wrong() {
        Seating two = new Seating(FOUR.subList(0, 2), WHO.subList(0, 2));
        assertThrows(IllegalArgumentException.class, () -> two.startingWith(2));
        assertThrows(IllegalArgumentException.class, () -> two.startingWith(-1));
        assertThrows(IllegalArgumentException.class, () -> new Seating(FOUR, WHO.subList(0, 2)));
        assertTrue(two.startingWith(1).seats().containsAll(two.seats()));
    }
}
