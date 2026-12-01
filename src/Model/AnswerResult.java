package Model;

/**
 * What came of answering a question square's question (FR-30, FR-31).
 *
 * @param question the question that was asked
 * @param chosen index of the answer the player picked, 0 to 3
 * @param correct whether that was the correct answer
 * @param steps how many squares the answer is worth: 1 for an easy question, 2 for medium, 3 for hard
 * @param move the move the piece made because of the answer: forward for a correct answer, back for a wrong one.
 *     It can be shorter than {@code steps} (a block in the way, or the start square when going back), and it is null
 *     when the piece couldn't move at all.
 */
public record AnswerResult(Question question, int chosen, boolean correct, int steps, Move move) {

    /** How many squares the piece really moved. */
    public int moved() {
        return move == null ? 0 : Math.abs(move.to() - move.from());
    }
}
