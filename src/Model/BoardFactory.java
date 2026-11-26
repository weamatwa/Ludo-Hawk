package Model;

import java.util.Random;

/**
 * Gives the game the board of a level. It picks the level's {@link BoardCreator} and lets that creator build the
 * board (Factory Method), so the game itself never depends on how a board is laid out.
 */
public final class BoardFactory {

    private BoardFactory() {
    }

    public static Board create(Difficulty difficulty) {
        return create(difficulty, new Random());
    }

    /** Same as {@link #create(Difficulty)}, with a given random source so a board can be repeated in tests. */
    public static Board create(Difficulty difficulty, Random random) {
        return creatorFor(difficulty).newBoard(random);
    }

    /** The creator that builds boards for a level. */
    public static BoardCreator creatorFor(Difficulty difficulty) {
        return switch (difficulty) {
            case EASY -> new EasyBoardCreator();
            case MEDIUM -> new MediumBoardCreator();
            case HARD -> new HardBoardCreator();
        };
    }

    /** Marks {@code count} random normal track squares. Start and arrow squares are never picked, nor one square twice. */
    static void placeAtRandom(Board board, SquareType type, int count, Random random) {
        BoardCreator.placeAtRandom(board, type, count, random);
    }
}
