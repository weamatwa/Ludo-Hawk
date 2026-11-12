package Model;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** How a finished game ended: players in place order, the level and how long it took. */
public record GameResult(Difficulty difficulty, Instant endTime, Duration duration, List<Player> standings) {

    public GameResult {
        standings = List.copyOf(standings);
    }

    public Player winner() {
        return standings.get(0);
    }
}
