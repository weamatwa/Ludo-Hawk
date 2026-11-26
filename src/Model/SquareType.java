package Model;

/** What kind of square a track square is. Question and surprise squares are on the Medium and Hard boards only. */
public enum SquareType {
    NORMAL,
    /** Where a player's pieces enter from the castle (marked #). Fixed position, protected. */
    START,
    /** Sends a piece of the same color one ring inward, or into its home lane from the last ring. Fixed position. */
    ARROW,
    /** Protected square (marked with a star). Placed at random every game. */
    PROTECTED,
    /** Asks a question of the square's level (marked ?). Placed at random every game, Medium and Hard only. */
    QUESTION,
    /** Gives a random surprise (marked with a gift). Placed at random every game, Medium and Hard only. */
    SURPRISE;

    /** Pieces on these squares can't be eaten (FR-19). Surprise squares are protected too (answer 54). */
    public boolean isSafe() {
        return this == START || this == PROTECTED || this == SURPRISE;
    }
}
