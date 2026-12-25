package Controller.record;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * The clock of a saved game that goes on. While the saved decisions are replayed it stands behind by the time already
 * played, so the game starts in the past; after {@link #catchUp} it shows the real time. The game then counts the
 * played time in between, instead of starting again from zero.
 */
public final class ResumeClock extends Clock {

    private final Clock real;
    private volatile Duration behind;

    public ResumeClock(Clock real, Duration played) {
        this.real = real;
        this.behind = played;
    }

    /** The replay is done: from now on this is the real clock. */
    public void catchUp() {
        behind = Duration.ZERO;
    }

    @Override
    public Instant instant() {
        return real.instant().minus(behind);
    }

    @Override
    public ZoneId getZone() {
        return real.getZone();
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new ResumeClock(real.withZone(zone), behind);
    }
}
