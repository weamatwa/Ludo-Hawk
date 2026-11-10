package Model;

/**
 * One of a player's four pieces.
 * While on the board, {@code steps} counts how far the piece walked from its start square (0 = on the start square).
 */
public class Piece {

    /** Where the piece is right now. */
    public enum State { CASTLE, BOARD, HOME }

    private final PlayerColor color;
    private final int number;
    private State state = State.CASTLE;
    private int steps = -1;

    public Piece(PlayerColor color, int number) {
        this.color = color;
        this.number = number;
    }

    public PlayerColor getColor() {
        return color;
    }

    /** 1 to 4, used to tell a player's pieces apart on screen. */
    public int getNumber() {
        return number;
    }

    public State getState() {
        return state;
    }

    /** -1 while in the castle. */
    public int getSteps() {
        return steps;
    }

    public boolean isInCastle() {
        return state == State.CASTLE;
    }

    public boolean isOnBoard() {
        return state == State.BOARD;
    }

    public boolean isHome() {
        return state == State.HOME;
    }

    /** Puts the piece on its start square. */
    public void enterBoard() {
        state = State.BOARD;
        steps = 0;
    }

    public void moveTo(int newSteps) {
        if (state != State.BOARD) {
            throw new IllegalStateException("piece " + this + " is not on the board");
        }
        steps = newSteps;
    }

    public void reachHome() {
        state = State.HOME;
    }

    public void sendToCastle() {
        state = State.CASTLE;
        steps = -1;
    }

    @Override
    public String toString() {
        return color + " " + number;
    }
}
