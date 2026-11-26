package Model;

/** Makes the Medium board, {@link MediumBoard}. */
public final class MediumBoardCreator extends BoardCreator {

    @Override
    public Difficulty getDifficulty() {
        return Difficulty.MEDIUM;
    }

    @Override
    protected MediumBoard createBoard() {
        return new MediumBoard();
    }
}
