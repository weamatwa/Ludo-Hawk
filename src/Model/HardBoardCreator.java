package Model;

/** Makes the Hard board, {@link HardBoard}. */
public final class HardBoardCreator extends BoardCreator {

    @Override
    public Difficulty getDifficulty() {
        return Difficulty.HARD;
    }

    @Override
    protected HardBoard createBoard() {
        return new HardBoard();
    }
}
