package Model;

/** What the current player has to do next. */
public enum TurnPhase {
    /** Waiting for the roll. */
    ROLL,
    /** Rolled, now has to pick a piece. No new roll until the move is done (FR-07). */
    MOVE,
    /** The piece landed on a question square: the player who moved it has to answer first (FR-28, FR-30). */
    ANSWER
}
