package Model;

import java.util.Objects;
import java.util.Random;

/**
 * Factory Method (T2.2): the creator of a game board. {@link #createBoard()} is the factory method. Every level has
 * its own creator, and each one makes its own kind of board:
 * <ul>
 *   <li>{@link EasyBoardCreator} makes an {@link EasyBoard},</li>
 *   <li>{@link MediumBoardCreator} makes a {@link MediumBoard},</li>
 *   <li>{@link HardBoardCreator} makes a {@link HardBoard}.</li>
 * </ul>
 * The game only asks for a {@link Board} through {@link #newBoard(Random)} (see {@link BoardFactory}), so it never
 * knows which board class it gets or how that board is laid out.
 */
public abstract class BoardCreator {

    /** The factory method: makes a new, empty board of this creator's level. */
    protected abstract Board createBoard();

    /** The level this creator makes boards for. */
    public abstract Difficulty getDifficulty();

    /**
     * Makes a new board of this level and draws its special squares from {@code random}, so the same random source
     * gives the same board in tests (FR-06).
     */
    public final Board newBoard(Random random) {
        Objects.requireNonNull(random, "random");
        Board board = createBoard();
        if (board.getDifficulty() != getDifficulty()) {
            throw new IllegalStateException(getClass().getSimpleName() + " made a " + board.getDifficulty() + " board");
        }
        board.drawSpecialSquares(random);
        return board;
    }
}
