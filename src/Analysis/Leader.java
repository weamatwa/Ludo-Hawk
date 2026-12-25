package Analysis;

import Controller.record.Decision;
import Controller.record.Recording;
import Model.Board;
import Model.Game;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;

import java.util.EnumMap;
import java.util.Map;

/**
 * Who is ahead, for the hawk that sits on the leader's island. The lead changes hands only when someone is clearly
 * ahead, so it does not jump back and forth between two players who are level. Reads the game, never changes it.
 */
public final class Leader {

    /** How much further along the way home someone must be to take the lead, as a share of the whole way. */
    public static final double MARGIN = 0.04;

    private PlayerColor color;

    /** The leader after the decisions of {@code recording}, found the way a live game finds it: turn by turn. */
    public static Leader of(Recording recording) {
        Leader leader = new Leader();
        Game game = recording.table().newGame(Recording.FIXED_CLOCK);
        for (Decision d : recording.decisions()) {
            Player before = game.getCurrentPlayer();
            d.applyTo(game);
            if (game.isOver() || game.getCurrentPlayer() != before) {
                leader.update(game);
            }
        }
        return leader;
    }

    /** The present leader, or null while nobody is clearly ahead. */
    public PlayerColor color() {
        return color;
    }

    public PlayerColor update(Game game) {
        if (!game.getStandings().isEmpty()) {
            // whoever came home first keeps the hawk, also when others finish after them
            color = game.getStandings().get(0).getColor();
            return color;
        }
        Map<PlayerColor, Double> way = new EnumMap<>(PlayerColor.class);
        for (Player p : game.getPlayers()) {
            way.put(p.getColor(), wayHome(game.getBoard(), p));
        }
        return update(way);
    }

    /** Takes in how far everyone is now (0 to 1) and returns the leader. */
    public PlayerColor update(Map<PlayerColor, Double> way) {
        PlayerColor best = null;
        for (Map.Entry<PlayerColor, Double> e : way.entrySet()) {
            if (best == null || e.getValue() > way.get(best)) {
                best = e.getKey();
            }
        }
        if (best == null || best == color) {
            return color;
        }
        double toBeat = 0;
        if (color != null) {
            toBeat = way.getOrDefault(color, 0.0);
        } else {
            for (Map.Entry<PlayerColor, Double> e : way.entrySet()) {
                if (e.getKey() != best) {
                    toBeat = Math.max(toBeat, e.getValue());
                }
            }
        }
        if (way.get(best) - toBeat >= MARGIN - 1e-9) {
            color = best;
        }
        return color;
    }

    /** How much of the way home {@code player}'s four pieces have done together, 0 to 1. */
    public static double wayHome(Board board, Player player) {
        int finish = board.stepsToFinish(player.getColor());
        double sum = 0;
        for (Piece piece : player.getPieces()) {
            sum += piece.isHome() ? 1 : piece.isOnBoard() ? (double) piece.getSteps() / finish : 0;
        }
        return sum / Player.PIECES;
    }
}
