package Controller.flow;

import Model.DiceStrategy;
import Model.GameResult;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.Question;

import java.util.List;

/**
 * What the game waits for now. After every beat of an action is shown, the turn flow asks the {@link Stage} for
 * exactly one of these, and accepts only the matching input until the next prompt.
 */
public sealed interface Prompt {

    /** {@code player} rolls {@code dice} next. {@code hint} is the short line the turn indicator shows. */
    record Roll(Player player, DiceStrategy dice, String hint) implements Prompt { }

    /** {@code player} picks one of {@code moves}, the model's legal moves for this roll (FR-14, FR-16). */
    record PickMove(Player player, List<Move> moves) implements Prompt {
        public PickMove {
            moves = List.copyOf(moves);
        }
    }

    /** {@code player} answers {@code question}; {@code piece} stands on the question square (FR-28). */
    record Answer(Player player, Piece piece, Question question) implements Prompt { }

    /** {@code player} picks one of {@code pieces} to send back, for the surprise that moves an opponent (FR-35). */
    record PickOpponent(Player player, List<Piece> pieces) implements Prompt {
        public PickOpponent {
            pieces = List.copyOf(pieces);
        }
    }

    /** The game is over (FR-39). */
    record Over(GameResult result) implements Prompt { }
}
