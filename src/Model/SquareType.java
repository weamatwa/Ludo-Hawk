package Model;

/** What kind of square a track square is. Question and surprise squares come with the medium and hard boards. */
public enum SquareType {
    NORMAL,
    /** Where a player's pieces enter from the castle (marked #). Fixed position, protected. */
    START,
    /** Sends a piece of the same color into its home lane. Fixed position. */
    ARROW,
    /** Protected square (marked with a star). Placed at random every game. */
    PROTECTED;

    /** Pieces on these squares can't be eaten (FR-19). */
    public boolean isSafe() {
        return this == START || this == PROTECTED;
    }
}
