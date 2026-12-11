package Model;

/**
 * One thing that happened in a game, sent to every {@link GameListener} (Observer pattern, T2.10). Events are
 * immutable. Each type fills in only the fields it needs; the others are null (or 0 for {@code place}).
 *
 * @param type what happened
 * @param player the player it happened to: who rolled, moved, answered, captured, got a piece home or finished, or
 *     whose turn it now is
 * @param piece the piece that moved, got home, was asked a question, or, for {@link Type#PIECE_CAPTURED}, the piece
 *     that was captured and sent back to its castle
 * @param by for {@link Type#PIECE_CAPTURED}: the piece that captured it
 * @param roll for {@link Type#DICE_ROLLED}: both dice
 * @param move for {@link Type#PIECE_MOVED}: the move made
 * @param cause for {@link Type#PIECE_MOVED}: why the piece moved
 * @param question for {@link Type#QUESTION_ASKED}: the question waiting for an answer
 * @param answer for {@link Type#QUESTION_ANSWERED}: how the answer went
 * @param level for {@link Type#NO_QUESTION}: the level the bank has no question of
 * @param place for {@link Type#PLAYER_FINISHED}: the place the player took (1 is first)
 * @param surprise for {@link Type#SURPRISE_DRAWN}: the surprise the player has to take
 */
public record GameEvent(Type type, Player player, Piece piece, Piece by, DiceRoll roll, Move move, MoveCause cause,
                        Question question, AnswerResult answer, Difficulty level, int place, Surprise surprise) {

    /** What happened. */
    public enum Type {
        /** The current player rolled; {@code roll} has the step die and the Boost or UltraBoost die (FR-08, FR-09). */
        DICE_ROLLED,
        /** A piece moved: out of the castle, along its way, or because of an answer or a surprise. */
        PIECE_MOVED,
        /** A lone piece was captured and went back to its castle (FR-18), after a roll's move or an answer's move. */
        PIECE_CAPTURED,
        /** A piece landed on a question square, and its player has to answer (FR-28, FR-29). */
        QUESTION_ASKED,
        /** The waiting question was answered (FR-30, FR-31). */
        QUESTION_ANSWERED,
        /** A question square was reached, but the bank has no question of its level (FR-32). */
        NO_QUESTION,
        /** A piece landed on a surprise square and its surprise was drawn (FR-33). */
        SURPRISE_DRAWN,
        /** A surprise sent the player's own piece back to its castle. Nobody captured it. */
        BACK_IN_CASTLE,
        /** A player who had lost a turn was skipped just now (FR-36). */
        TURN_SKIPPED,
        /** A piece reached the finish (FR-23, FR-24). */
        PIECE_HOME,
        /** A player's last piece got home and the player took a place (FR-38). */
        PLAYER_FINISHED,
        /** The game is over (FR-39). */
        GAME_OVER,
        /** The turn went to another player (FR-13). Another roll for the same player is not a turn change. */
        TURN_CHANGED
    }

    /** Why a piece moved. */
    public enum MoveCause {
        /** The move the player picked after a roll. */
        ROLL,
        /** A right answer moved it forward. */
        ANSWER_FORWARD,
        /** A wrong answer, or anything else that sends a piece back (FR-26), moved it back. */
        BACKWARD,
        /** A surprise took it straight to the finish (FR-34). */
        STRAIGHT_TO_FINISH
    }

    /** Every event except a drawn surprise. */
    private GameEvent(Type type, Player player, Piece piece, Piece by, DiceRoll roll, Move move, MoveCause cause,
                      Question question, AnswerResult answer, Difficulty level, int place) {
        this(type, player, piece, by, roll, move, cause, question, answer, level, place, null);
    }

    static GameEvent rolled(Player player, DiceRoll roll) {
        return new GameEvent(Type.DICE_ROLLED, player, null, null, roll, null, null, null, null, null, 0);
    }

    static GameEvent moved(Player player, Move move, MoveCause cause) {
        return new GameEvent(Type.PIECE_MOVED, player, move.piece(), null, null, move, cause, null, null, null, 0);
    }

    static GameEvent captured(Player player, Piece captured, Piece by) {
        return new GameEvent(Type.PIECE_CAPTURED, player, captured, by, null, null, null, null, null, null, 0);
    }

    static GameEvent asked(Player player, Piece piece, Question question) {
        return new GameEvent(Type.QUESTION_ASKED, player, piece, null, null, null, null, question, null, null, 0);
    }

    static GameEvent answered(Player player, Piece piece, AnswerResult answer) {
        return new GameEvent(Type.QUESTION_ANSWERED, player, piece, null, null, null, null, answer.question(), answer,
                null, 0);
    }

    static GameEvent noQuestion(Player player, Piece piece, Difficulty level) {
        return new GameEvent(Type.NO_QUESTION, player, piece, null, null, null, null, null, null, level, 0);
    }

    static GameEvent surprise(Player player, Piece piece, Surprise surprise) {
        return new GameEvent(Type.SURPRISE_DRAWN, player, piece, null, null, null, null, null, null, null, 0, surprise);
    }

    static GameEvent backInCastle(Player player, Piece piece) {
        return new GameEvent(Type.BACK_IN_CASTLE, player, piece, null, null, null, null, null, null, null, 0);
    }

    static GameEvent skipped(Player player) {
        return new GameEvent(Type.TURN_SKIPPED, player, null, null, null, null, null, null, null, null, 0);
    }

    static GameEvent home(Player player, Piece piece) {
        return new GameEvent(Type.PIECE_HOME, player, piece, null, null, null, null, null, null, null, 0);
    }

    static GameEvent finished(Player player, int place) {
        return new GameEvent(Type.PLAYER_FINISHED, player, null, null, null, null, null, null, null, null, place);
    }

    static GameEvent over() {
        return new GameEvent(Type.GAME_OVER, null, null, null, null, null, null, null, null, null, 0);
    }

    static GameEvent turn(Player player) {
        return new GameEvent(Type.TURN_CHANGED, player, null, null, null, null, null, null, null, null, 0);
    }
}
