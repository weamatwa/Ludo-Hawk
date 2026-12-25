package Controller.skybound;

import javafx.scene.input.KeyCode;

/** What a key does during a game. Keys that work everywhere, like F11, aren't here. */
enum GameKey {
    PAUSE, CONFIRM, NEXT_PIECE, PREVIOUS_PIECE, VISION, CHAT, HELP, FLAT_BOARD, FIRST_VIEW, SPEED, SKIP, ANSWER, NONE;

    static GameKey of(KeyCode k) {
        return switch (k) {
            case ESCAPE -> PAUSE;
            case SPACE, ENTER -> CONFIRM;
            case TAB, RIGHT, DOWN -> NEXT_PIECE;
            case LEFT, UP -> PREVIOUS_PIECE;
            case V -> VISION;
            case T -> CHAT;
            case H -> HELP;
            case B -> FLAT_BOARD;
            case C -> FIRST_VIEW;
            case F -> SPEED;
            case S -> SKIP;
            case DIGIT1, DIGIT2, DIGIT3, DIGIT4, NUMPAD1, NUMPAD2, NUMPAD3, NUMPAD4 -> ANSWER;
            default -> NONE;
        };
    }

    /** The answer an {@link #ANSWER} key chooses, from 0. */
    static int answer(KeyCode k) {
        return k.getName().charAt(k.getName().length() - 1) - '1';
    }
}
