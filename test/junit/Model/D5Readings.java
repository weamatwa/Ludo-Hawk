package Model;

/**
 * Test helper for tests outside package Model: switches one game to the team's earlier reading of D5
 * ({@link Game.LoseTurnAfterSix#KEEP_EXTRA_ROLL}), so the screen text for that reading stays tested. The game itself
 * follows the staff's answers 57 and 95.
 */
public final class D5Readings {

    private D5Readings() {
    }

    /** "lose a turn" after a 6 keeps the extra roll and skips the next regular turn once, in this game only. */
    public static void useTeamReading(Game game) {
        game.setLoseTurnAfterSix(Game.LoseTurnAfterSix.KEEP_EXTRA_ROLL);
    }
}
