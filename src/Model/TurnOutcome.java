package Model;

/** What happened after the last roll or move, so the screen can tell the players. */
public enum TurnOutcome {
    /** There is at least one legal move and the player has to make one (FR-14). */
    MUST_MOVE,
    /** The roll was a 6: same player rolls again (FR-11). */
    ROLL_AGAIN,
    /** No legal move for this roll, the turn went to the next player (FR-13). */
    NO_MOVE,
    /** Third 6 in a row: that roll doesn't count and the turn went to the next player (FR-11). */
    THIRD_SIX,
    /** The player moved and the turn went to the next player. */
    MOVED,
    /**
     * The piece landed on a question square and the same player has to answer {@link Game#getPendingQuestion()}
     * before anything else happens (FR-28). The roll again or the next player's turn comes after the answer.
     */
    QUESTION,
    /**
     * The piece landed on a surprise square and the same player has to take {@link Game#getPendingSurprise()}
     * before anything else happens (FR-33).
     */
    SURPRISE,
    /** The surprise gave the same player a roll of the step die and the UltraBoost die, right now (FR-37). */
    ULTRA_BOOST_ROLL,
    /** The player's last piece got home: they have a place and no more turns (FR-38). */
    PLAYER_FINISHED,
    /** Everyone but one player finished, the game is over (FR-39). */
    GAME_OVER;

    /** True when the turn is now someone else's. */
    public boolean passedTurn() {
        return this == NO_MOVE || this == THIRD_SIX || this == MOVED || this == PLAYER_FINISHED;
    }
}
