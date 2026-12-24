package Controller.flow;

import Model.Surprise;

/** The name and one-line description of each surprise, as the screen shows them (FR-33 to FR-37). */
public final class SurpriseText {

    private SurpriseText() {
    }

    public static String title(Surprise surprise) {
        return switch (surprise) {
            case GO_TO_FINISH -> "Straight to the finish";
            case MOVE_OPPONENT_BACK -> "Move an opponent back";
            case BACK_TO_CASTLE -> "Back to the castle";
            case BACK_THREE -> "Back 3 squares";
            case LOSE_TURN -> "Lose a turn";
            case ULTRA_BOOST_ROLL -> "UltraBoost roll";
        };
    }

    public static String text(Surprise surprise) {
        return switch (surprise) {
            case GO_TO_FINISH -> "This piece flies straight to the finish.";
            case MOVE_OPPONENT_BACK -> "Pick an opponent's piece. The step die is rolled, and it goes back half the "
                    + "roll, rounded up.";
            case BACK_TO_CASTLE -> "This piece returns to its castle.";
            case BACK_THREE -> "This piece goes back 3 squares.";
            case LOSE_TURN -> "A turn is lost.";
            case ULTRA_BOOST_ROLL -> "Roll again now, with the step die and the UltraBoost die.";
        };
    }
}
