package Model;

/**
 * What came of sending an opponent's piece back with a surprise (FR-35).
 *
 * @param rolled what the step die showed, 1 to 6
 * @param steps half of {@code rolled}, rounded up
 * @param move the move the piece made. It can be shorter than {@code steps} (a block in the way, or its start square).
 */
public record OpponentMove(int rolled, int steps, Move move) {
}
