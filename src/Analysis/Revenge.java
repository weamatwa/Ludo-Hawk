package Analysis;

import Controller.record.Decision;
import Controller.record.Recording;
import Model.Game;
import Model.GameEvent;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Remembers who owes whom a capture, to tell the few captures that deserve a great moment from the many ordinary ones.
 * A revenge is taking a piece from the player who took the last one from you, when that loss really hurt. Watches the
 * game, never changes it.
 */
public final class Revenge {

    /** What a capture means to the players. */
    public enum Kind { ORDINARY, BIG, REVENGE }

    /** A lost piece hurts, and is worth avenging, from this share of the way home on. */
    public static final double HURTS = 0.4;
    /** A capture is big when the piece had done at least this share of the way home. */
    public static final double BIG = 0.7;

    /** For every player, who took a piece from them last and has not been paid back. */
    private final Map<PlayerColor, PlayerColor> owedBy = new EnumMap<>(PlayerColor.class);

    /** What is owed after the decisions of {@code recording}. */
    public static Revenge of(Recording recording) {
        return read(recording, new EnumMap<>(PlayerColor.class));
    }

    /** How many times each player took revenge in {@code recording}. */
    public static Map<PlayerColor, Integer> count(Recording recording) {
        Map<PlayerColor, Integer> count = new EnumMap<>(PlayerColor.class);
        read(recording, count);
        return count;
    }

    private static Revenge read(Recording recording, Map<PlayerColor, Integer> revenges) {
        Revenge r = new Revenge();
        Game game = recording.table().newGame(Recording.FIXED_CLOCK);
        List<GameEvent> events = new ArrayList<>();
        game.addListener(events::add);
        for (Decision d : recording.decisions()) {
            Map<Piece, Double> way = ways(game);
            events.clear();
            d.applyTo(game);
            for (GameEvent e : events) {
                if (e.type() == GameEvent.Type.PIECE_CAPTURED) {
                    if (r.capture(e.by().getColor(), e.piece().getColor(), way.get(e.piece())) == Kind.REVENGE) {
                        revenges.merge(e.by().getColor(), 1, Integer::sum);
                    }
                }
            }
        }
        return r;
    }

    /** How much of its way home every piece has done now, 0 to 1. */
    public static Map<Piece, Double> ways(Game game) {
        Map<Piece, Double> way = new HashMap<>();
        for (Player p : game.getPlayers()) {
            for (Piece piece : p.getPieces()) {
                way.put(piece, piece.isOnBoard()
                        ? (double) piece.getSteps() / game.getBoard().stepsToFinish(p.getColor()) : 0.0);
            }
        }
        return way;
    }

    /** {@code by} took a piece of {@code victim} that had done {@code way} (0 to 1) of its way home. */
    public Kind capture(PlayerColor by, PlayerColor victim, double way) {
        boolean paidBack = owedBy.get(by) == victim;
        if (paidBack) {
            owedBy.remove(by);
        }
        if (way >= HURTS) {
            owedBy.put(victim, by);
        }
        return paidBack ? Kind.REVENGE : way >= BIG ? Kind.BIG : Kind.ORDINARY;
    }

    /** The player {@code color} still has to pay back, or null. */
    public PlayerColor owedBy(PlayerColor color) {
        return owedBy.get(color);
    }
}
