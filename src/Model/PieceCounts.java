package Model;

/**
 * Where a player's four pieces are right now: still in the castle, on the shared track, in their own home
 * lane, or finished. Worked out from the pieces each time, so it can never drift from the game.
 */
public record PieceCounts(int castle, int track, int lane, int finished) {

    /**
     * Counts one player's pieces. A piece on the board is on the track while the board still has a track
     * square for it, and in its lane once it has turned off at its arrow. Only a piece that made the exact
     * roll into the finish counts as finished.
     */
    public static PieceCounts of(Player player, Board board) {
        int castle = 0;
        int track = 0;
        int lane = 0;
        int finished = 0;
        for (Piece piece : player.getPieces()) {
            if (piece.isInCastle()) {
                castle++;
            } else if (piece.isHome()) {
                finished++;
            } else if (board.squareAt(piece.getColor(), piece.getSteps()) != null) {
                track++;
            } else {
                lane++;
            }
        }
        return new PieceCounts(castle, track, lane, finished);
    }

    public int total() {
        return castle + track + lane + finished;
    }
}
