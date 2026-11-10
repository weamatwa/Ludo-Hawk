package Model;

/** One square of the shared track. {@code owner} is set only for start and arrow squares. */
public class Square {

    private final int index;
    private final Cell cell;
    private SquareType type = SquareType.NORMAL;
    private PlayerColor owner;

    public Square(int index, Cell cell) {
        this.index = index;
        this.cell = cell;
    }

    /** Position on the track, counted clockwise from the green start square. */
    public int getIndex() {
        return index;
    }

    public Cell getCell() {
        return cell;
    }

    public SquareType getType() {
        return type;
    }

    public PlayerColor getOwner() {
        return owner;
    }

    public boolean isNormal() {
        return type == SquareType.NORMAL;
    }

    void mark(SquareType type, PlayerColor owner) {
        this.type = type;
        this.owner = owner;
    }

    @Override
    public String toString() {
        return index + ":" + type + (owner != null ? "(" + owner + ")" : "");
    }
}
