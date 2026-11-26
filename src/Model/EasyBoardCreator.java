package Model;

/** Makes the Easy board, {@link EasyBoard}. */
public final class EasyBoardCreator extends BoardCreator {

    @Override
    public Difficulty getDifficulty() {
        return Difficulty.EASY;
    }

    @Override
    protected EasyBoard createBoard() {
        return new EasyBoard();
    }
}
