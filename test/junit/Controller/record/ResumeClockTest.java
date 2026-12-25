package Controller.record;

import static org.junit.jupiter.api.Assertions.assertEquals;

import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.ManualClock;
import Model.PlayerColor;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** A saved game that goes on keeps the time it was played before. */
class ResumeClockTest {

    private static final Duration PLAYED = Duration.ofMinutes(5);

    private final ManualClock real = new ManualClock();
    private final Instant now = real.instant();

    private Game resume(Duration played) {
        TableSetup table = new TableSetup(7, Difficulty.EASY, List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
                new TableSetup.Seat("Omer", PlayerColor.BLUE)), BuiltInQuestions.all());
        Recording saved = new Recording(table, List.of(new Decision.Roll()));
        ResumeClock clock = new ResumeClock(real, played);
        Game game = saved.replay(saved.size(), clock, new ScriptedRandom(table.seed()),
                new ScriptedRandom(TableSetup.surpriseSeed(table.seed())));
        clock.catchUp();
        return game;
    }

    @Test
    @DisplayName("Continue goes on from the saved time, and the time after it is added")
    void keepsPlayedTime() {
        Game game = resume(PLAYED);
        assertEquals(PLAYED, game.getElapsed());
        assertEquals(now.minus(PLAYED), game.getStartTime());
        real.advance(Duration.ofSeconds(90));
        assertEquals(PLAYED.plusSeconds(90), game.getElapsed());
    }

    @Test
    @DisplayName("a game that ends after Continue has the right end time and its whole duration")
    void endOfGame() {
        Game game = resume(PLAYED);
        real.advance(Duration.ofSeconds(30));
        game.stop();
        assertEquals(now.plusSeconds(30), game.getEndTime());
        assertEquals(PLAYED.plusSeconds(30), game.getElapsed());
    }

    @Test
    @DisplayName("a new game starts at zero")
    void newGame() {
        assertEquals(Duration.ZERO, resume(Duration.ZERO).getElapsed());
    }
}
