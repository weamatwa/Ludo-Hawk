package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The game clock (FR-39), also when the computer's clock is set back during a game. */
@DisplayName("Game time")
class GameTimeTest {

    private final ManualClock clock = new ManualClock();

    private Game started() {
        Game game = new Game(Difficulty.EASY,
                List.of(new Player("Mor", PlayerColor.GREEN), new Player("Noy", PlayerColor.YELLOW)), clock);
        game.start();
        return game;
    }

    @Test
    @DisplayName("an ordinary game: the time runs with the clock and stops when the game stops")
    void ordinaryGame() {
        Game game = started();
        clock.advance(Duration.ofSeconds(90));
        assertEquals(Duration.ofSeconds(90), game.getElapsed());
        clock.advance(Duration.ofSeconds(664));
        game.stop();
        clock.advance(Duration.ofHours(1));
        assertEquals(Duration.ofSeconds(754), game.getElapsed(), "frozen once stopped");
    }

    @Test
    @DisplayName("the clock set back an hour mid-game: the time keeps going from where it was and the game can be saved")
    void clockSetBack() {
        Game game = started();
        clock.advance(Duration.ofMinutes(10));
        assertEquals(Duration.ofMinutes(10), game.getElapsed());
        clock.advance(Duration.ofHours(-1));
        assertEquals(Duration.ofMinutes(10), game.getElapsed(), "the jump back isn't counted");
        clock.advance(Duration.ofMinutes(5));
        game.stop();
        assertEquals(Duration.ofMinutes(15), game.getElapsed());
        HistoryRecord row = new HistoryRecord(1, Difficulty.EASY, LocalDateTime.of(2026, 12, 1, 10, 0),
                List.of("Mor", "Noy"), game.getElapsed());
        assertNull(row.problem(), "the game can be saved");
    }

    @Test
    @DisplayName("the clock set back with nothing reading the time in between: never below zero")
    void setBackBeforeAnyReading() {
        Game game = started();
        clock.advance(Duration.ofMinutes(-30));
        game.stop();
        assertEquals(Duration.ZERO, game.getElapsed());
    }

    @Test
    @DisplayName("a new game starts its time from zero")
    void restartCountsFromZero() {
        Game game = started();
        clock.advance(Duration.ofMinutes(7));
        game.getElapsed();
        game.start();
        clock.advance(Duration.ofMinutes(2));
        assertEquals(Duration.ofMinutes(2), game.getElapsed());
    }
}
