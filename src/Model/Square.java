package Model;

/**
 * One square of a track. {@code owner} is set only for start and arrow squares.
 * The Easy board has one track (ring 0). Medium adds ring 1 around it, Hard adds ring 2 around that.
 */
public class Square {

    private final int ring;
    private final int index;
    private final Cell cell;
    private SquareType type = SquareType.NORMAL;
    private PlayerColor owner;
    private Difficulty questionLevel;

    /** A square on the shared track, ring 0. */
    public Square(int index, Cell cell) {
        this(0, index, cell);
    }

    public Square(int ring, int index, Cell cell) {
        this.ring = ring;
        this.index = index;
        this.cell = cell;
    }

    /** Which track the square is on: 0 is the shared track in the middle, higher numbers are further out. */
    public int getRing() {
        return ring;
    }

    /** Position on its track, counted clockwise. On ring 0 it starts from the green start square. */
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

    /** The level of the question asked on a question square (FR-05), or null on any other square. */
    public Difficulty getQuestionLevel() {
        return questionLevel;
    }

    public boolean isNormal() {
        return type == SquareType.NORMAL;
    }

    void mark(SquareType type, PlayerColor owner) {
        this.type = type;
        this.owner = owner;
        this.questionLevel = null;
    }

    /** Turns this square into a question square that asks a question of the given level. */
    void markQuestion(Difficulty level) {
        if (level == null) {
            throw new IllegalArgumentException("a question square needs a level");
        }
        mark(SquareType.QUESTION, null);
        this.questionLevel = level;
    }

    @Override
    public String toString() {
        return (ring > 0 ? "r" + ring + "/" : "") + index + ":" + type + (owner != null ? "(" + owner + ")" : "")
                + (questionLevel != null ? "(" + questionLevel + ")" : "");
    }
}
