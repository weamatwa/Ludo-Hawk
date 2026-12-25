package View.skybound.app;

import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * What a mouse press on the board means while a move is chosen. With one press a lit pawn moves at once; with two, the
 * first press shows where it lands and the second moves it.
 */
final class PawnPress {

    /** A second press this soon after a move, in seconds, is the rest of a double-click: it does nothing. */
    static final double DOUBLE_CLICK = 0.5;

    enum Act {
        /** Move the pawn. */
        MOVE,
        /** Show where the pawn lands and wait for the second press. */
        SHOW,
        /** The press means nothing. */
        IGNORE
    }

    private PawnPress() {
    }

    /**
     * A press on a pawn that can move.
     *
     * @param onePress the setting "Move with one press"
     * @param shown whether this pawn's landing square is already shown by an earlier press or key
     * @param clicks how many presses followed each other quickly, this one included
     */
    static Act onLitPawn(boolean onePress, boolean shown, int clicks) {
        if (onePress) {
            // the first press of a double-click decided already, or it ended an animation and chose nothing
            return clicks >= 2 ? Act.IGNORE : Act.MOVE;
        }
        return shown || clicks >= 2 ? Act.MOVE : Act.SHOW;
    }

    /**
     * The pawn that a press on the square {@code at} moves, or null for none: the pawn whose landing square is shown,
     * or with one press the only pawn that lands there. Two pawns that land on the same square are never guessed.
     */
    static <P, C> P byLanding(boolean onePress, P shown, Map<P, ?> offers, Function<P, C> landing, C at) {
        if (at == null) {
            return null;
        }
        if (shown != null && offers.containsKey(shown) && at.equals(landing.apply(shown))) {
            return shown;
        }
        if (!onePress) {
            return null;
        }
        P only = null;
        for (P p : offers.keySet()) {
            if (Objects.equals(at, landing.apply(p))) {
                if (only != null) {
                    return null;
                }
                only = p;
            }
        }
        return only;
    }
}
