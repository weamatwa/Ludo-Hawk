package Controller.record;

import Model.Game;
import Model.Move;
import Model.OpponentMove;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;

/**
 * One choice a player made (Command pattern). The dice are not decisions: they come from the game's seeded random
 * source, so a seed plus the list of decisions rebuilds the whole game exactly.
 */
public sealed interface Decision {

    /** Carries the decision out on {@code game}, for its current player, through the model's own checks. */
    void applyTo(Game game);

    /** The current player rolled. */
    record Roll() implements Decision {
        @Override
        public void applyTo(Game game) {
            game.roll(game.getActingPlayer());
        }
    }

    /** The current player made the legal move of piece {@code color}/{@code number} from {@code from} to {@code to}. */
    record MovePiece(PlayerColor color, int number, int from, int to) implements Decision {
        public static MovePiece of(Move move) {
            return new MovePiece(move.piece().getColor(), move.piece().getNumber(), move.from(), move.to());
        }

        /** The legal move of {@code game} this decision names, or null if there is none. */
        public Move find(Game game) {
            for (Move move : game.getLegalMoves()) {
                Piece p = move.piece();
                if (p.getColor() == color && p.getNumber() == number && move.from() == from && move.to() == to) {
                    return move;
                }
            }
            return null;
        }

        @Override
        public void applyTo(Game game) {
            Player player = game.getActingPlayer();
            Move move = find(game);
            if (move == null) {
                throw new IllegalStateException("not a legal move now: " + this);
            }
            game.move(player, move);
        }
    }

    /** The current player answered the waiting question with answer {@code chosen} (0 to 3). */
    record Answer(int chosen) implements Decision {
        @Override
        public void applyTo(Game game) {
            game.answer(game.getActingPlayer(), chosen);
        }
    }

    /** The current player took the waiting surprise. */
    record TakeSurprise() implements Decision {
        @Override
        public void applyTo(Game game) {
            game.takeSurprise(game.getActingPlayer());
        }
    }

    /** The current player picked opponent piece {@code color}/{@code number} to send back (FR-35). */
    record PickOpponent(PlayerColor color, int number) implements Decision {
        public static PickOpponent of(Piece piece) {
            return new PickOpponent(piece.getColor(), piece.getNumber());
        }

        @Override
        public void applyTo(Game game) {
            apply(game);
        }

        /** Same as {@link #applyTo}, returning what the model did. */
        public OpponentMove apply(Game game) {
            for (Piece p : game.getMovableOpponentPieces()) {
                if (p.getColor() == color && p.getNumber() == number) {
                    return game.moveOpponentBack(game.getActingPlayer(), p);
                }
            }
            throw new IllegalStateException("not a movable opponent piece now: " + this);
        }
    }
}
