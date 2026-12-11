package Model;

/** The six events a surprise square can give (FR-33). */
public enum Surprise {
    /** The piece goes straight to the finish (FR-34). */
    GO_TO_FINISH,
    /** The player picks an opponent's piece, which goes back half a step die roll (FR-35). */
    MOVE_OPPONENT_BACK,
    /** The piece goes back to its castle. */
    BACK_TO_CASTLE,
    /** The piece goes back 3 squares. */
    BACK_THREE,
    /** The player loses a turn (FR-36). */
    LOSE_TURN,
    /** The player rolls the step die and the UltraBoost die at once (FR-37). */
    ULTRA_BOOST_ROLL
}
