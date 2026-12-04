package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A player: name, color, four pieces and the final place once all pieces are home. */
public class Player {

    public static final int PIECES = 4;

    private final String name;
    private final PlayerColor color;
    private final List<Piece> pieces = new ArrayList<>();
    private int place;

    /** Trims the name, keeping a leading tab or lone carriage return in the line-based history (DATA-02). */
    static String cleanName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (!trimmed.isEmpty() && name.indexOf('\n') < 0 && (name.startsWith("\t") || name.startsWith("\r"))) {
            return name.stripTrailing();
        }
        return trimmed;
    }

    public Player(String name, PlayerColor color) {
        this.name = name;
        this.color = color;
        for (int i = 1; i <= PIECES; i++) {
            pieces.add(new Piece(color, i));
        }
    }

    public String getName() {
        return name;
    }

    public PlayerColor getColor() {
        return color;
    }

    public List<Piece> getPieces() {
        return Collections.unmodifiableList(pieces);
    }

    public Piece getPiece(int number) {
        return pieces.get(number - 1);
    }

    public int countInCastle() {
        return (int) pieces.stream().filter(Piece::isInCastle).count();
    }

    public int countHome() {
        return (int) pieces.stream().filter(Piece::isHome).count();
    }

    public boolean hasPiecesOnBoard() {
        return pieces.stream().anyMatch(Piece::isOnBoard);
    }

    public boolean isFinished() {
        return countHome() == PIECES;
    }

    /** 0 until the player finishes. */
    public int getPlace() {
        return place;
    }

    public void setPlace(int place) {
        this.place = place;
    }

    /** Back to the starting position: all pieces in the castle, no place. */
    public void reset() {
        pieces.forEach(Piece::sendToCastle);
        place = 0;
    }

    @Override
    public String toString() {
        return name + " (" + color + ")";
    }
}
