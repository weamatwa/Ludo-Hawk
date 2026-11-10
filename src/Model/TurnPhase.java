package Model;

/** What the current player has to do next. */
public enum TurnPhase {
    /** Waiting for the roll. */
    ROLL,
    /** Rolled, now has to pick a piece. No new roll until the move is done (FR-07). */
    MOVE
}
