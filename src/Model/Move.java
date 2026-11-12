package Model;

/**
 * One move the current player can make: which piece, and its steps before and after.
 * {@code from} is -1 for a piece leaving the castle.
 */
public record Move(Piece piece, int from, int to) {

    public static Move leaveCastle(Piece piece) {
        return new Move(piece, -1, 0);
    }

    public boolean leavesCastle() {
        return from < 0;
    }
}
