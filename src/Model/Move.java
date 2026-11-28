package Model;

/**
 * One move the current player can make: which piece, and its steps before and after.
 * {@code from} is -1 for a piece leaving the castle.
 */
public record Move(Piece piece, int from, int to) {

    /** What kind of move it is, see {@link Game#kindOf(Move)}. The screen can use it to tell the moves apart. */
    public enum Kind {
        /** A piece comes out of the castle onto its start square. Takes a 6 on the step die (FR-10). */
        LEAVE_CASTLE,
        /** A piece on the track walks the whole roll, the multiplier included (FR-09). */
        TRACK,
        /** A piece already in its home lane walks the step die only (FR-22). */
        HOME_LANE
    }

    public static Move leaveCastle(Piece piece) {
        return new Move(piece, -1, 0);
    }

    public boolean leavesCastle() {
        return from < 0;
    }

    /**
     * How many squares the piece walks: below 0 for a move back ({@link Game#moveBackward}), 0 for leaving the
     * castle, which isn't a walk.
     */
    public int steps() {
        return leavesCastle() ? 0 : to - from;
    }
}
