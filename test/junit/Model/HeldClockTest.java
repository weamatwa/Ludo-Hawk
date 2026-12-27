package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** A break isn't part of the game's time. */
class HeldClockTest {

    private final ManualClock clock = new ManualClock();
    private final Game game = new Game(Difficulty.EASY, List.of(new Player("Noa", PlayerColor.GREEN),
            new Player("Omer", PlayerColor.BLUE)), clock);

    @BeforeEach
    void playTenSeconds() {
        game.start();
        clock.advance(Duration.ofSeconds(10));
    }

    @Test
    @DisplayName("the time before and after a break counts, the break doesn't")
    void breakIsLeftOut() {
        game.holdClock(true);
        clock.advance(Duration.ofMinutes(3));
        assertEquals(Duration.ofSeconds(10), game.getElapsed());
        game.holdClock(false);
        clock.advance(Duration.ofSeconds(5));
        assertEquals(Duration.ofSeconds(15), game.getElapsed());
    }

    @Test
    @DisplayName("holding twice, or letting go of a clock that runs, changes nothing")
    void twice() {
        game.holdClock(false);
        clock.advance(Duration.ofSeconds(1));
        game.holdClock(true);
        clock.advance(Duration.ofSeconds(1));
        game.holdClock(true);
        clock.advance(Duration.ofSeconds(1));
        game.holdClock(false);
        assertEquals(Duration.ofSeconds(11), game.getElapsed());
    }

    @Test
    @DisplayName("a game stopped during a break ends with the time played, and its end is the real time")
    void stoppedInBreak() {
        game.holdClock(true);
        clock.advance(Duration.ofMinutes(1));
        game.stop();
        assertEquals(Duration.ofSeconds(10), game.getElapsed());
        assertEquals(clock.instant(), game.getEndTime());
        game.holdClock(false);
        clock.advance(Duration.ofMinutes(1));
        assertEquals(Duration.ofSeconds(10), game.getElapsed());
    }
}
