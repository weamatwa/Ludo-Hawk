package Controller.record;

import Model.Board;
import Model.Cell;
import Model.Game;
import Model.GameResult;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.Square;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * How a game is won. The rules of a turn are always the model's; a mode only says when the game is decided and in what
 * order the players come in (Strategy pattern). So the course's own game, {@link #CLASSIC}, is exactly what it was.
 */
public enum Mode {
    /** The course's game: it ends when only one player isn't home (FR-39). */
    CLASSIC("Classic", "First to bring all four pieces home wins."),
    /** Two against two, opposite corners together. */
    TEAMS("2v2", "Opposite corners play together. The first team with all eight pieces home wins.") {
        @Override
        public boolean decided(Game game) {
            return winningTeam(game) >= 0;
        }

        @Override
        public List<Player> standings(Game game) {
            int won = winningTeam(game);
            List<Player> players = game.getPlayers();
            List<Player> out = new ArrayList<>(byProgress(game));
            // a stable sort: inside a team the better one stays first
            out.sort(Comparator.comparingInt(p -> players.indexOf(p) % 2 == won ? 0 : 1));
            return out;
        }

        @Override
        public boolean partners(Game game, Player a, Player b) {
            return a != b && (game.getPlayers().indexOf(a) - game.getPlayers().indexOf(b)) % 2 == 0;
        }
    },
    /** Short rounds; after each one the player furthest behind is out. */
    KNOCKOUT("Knockout", "The first piece home ends the round, and the player furthest behind is out.") {
        @Override
        public boolean decided(Game game) {
            return anyoneHas(game, 1);
        }
    },
    /** A short race. */
    QUICK("Quick", "A short game: the first with two pieces home wins.") {
        @Override
        public boolean decided(Game game) {
            return anyoneHas(game, 2);
        }
    };

    private final String title;
    private final String text;

    Mode(String title, String text) {
        this.title = title;
        this.text = text;
    }

    public String title() {
        return title;
    }

    /** One line that says how it is won. */
    public String text() {
        return text;
    }

    /** The fewest players it makes sense with. */
    public int fewest() {
        return this == TEAMS ? 4 : this == KNOCKOUT ? 3 : 2;
    }

    /** How many pieces a player needs at home to win. */
    public int piecesToWin() {
        return this == KNOCKOUT ? 1 : this == QUICK ? 2 : Player.PIECES;
    }

    /** Whether the mode ends {@code game} now, before the model would. */
    public boolean decided(Game game) {
        return false;
    }

    /** The players, best first. */
    public List<Player> standings(Game game) {
        return byProgress(game);
    }

    /** Whether the two play together. */
    public boolean partners(Game game, Player a, Player b) {
        return false;
    }

    /** The result of a game that is over: the model's own in the classic game. */
    public final GameResult result(Game game) {
        return this == CLASSIC ? game.getResult()
                : new GameResult(game.getDifficulty(), game.getEndTime(), game.getElapsed(), standings(game));
    }

    /**
     * The moves to choose from: those that would take a partner's piece are left out, unless there is nothing else.
     * Every move that is left is the model's own legal move.
     */
    public final List<Move> offered(Game game, List<Move> legal) {
        List<Move> kind = legal.stream().filter(m -> !takesPartner(game, m)).toList();
        return kind.isEmpty() ? legal : kind;
    }

    /** The pieces a surprise may send back: a partner's only when there is no other. */
    public final List<Piece> targets(Game game, List<Piece> movable) {
        Player me = game.getActingPlayer();
        List<Piece> others = movable.stream().filter(p -> !partners(game, me, ownerOf(game, p))).toList();
        return others.isEmpty() ? movable : others;
    }

    private boolean takesPartner(Game game, Move move) {
        if (move.leavesCastle() || this != TEAMS) {
            return false; // a start square is safe
        }
        Player me = game.getActingPlayer();
        Board board = game.getBoard();
        Square to = board.squareAt(move.piece().getColor(), move.to());
        if (to == null || to.getType().isSafe()) {
            return false;
        }
        Cell cell = board.cellAt(move.piece().getColor(), move.to());
        return game.getPlayers().stream().filter(p -> partners(game, me, p)).flatMap(p -> p.getPieces().stream())
                .anyMatch(p -> p.isOnBoard() && board.cellAt(p.getColor(), p.getSteps()).equals(cell));
    }

    private static Player ownerOf(Game game, Piece piece) {
        return game.getPlayers().stream().filter(p -> p.getColor() == piece.getColor()).findFirst().orElseThrow();
    }

    /** 0 or 1 for the team that is home, -1 while neither is. Seats 1 and 3 are a team, and seats 2 and 4. */
    private static int winningTeam(Game game) {
        List<Player> p = game.getPlayers();
        for (int team = 0; team < 2 && p.size() == 4; team++) {
            if (p.get(team).countHome() == Player.PIECES && p.get(team + 2).countHome() == Player.PIECES) {
                return team;
            }
        }
        return -1;
    }

    private static boolean anyoneHas(Game game, int home) {
        return game.getPlayers().stream().anyMatch(p -> p.countHome() >= home);
    }

    /**
     * Those with a place first; then more pieces home, then more of the way done. Who is level with another and had
     * the later turn comes first: they had no more turns than the other.
     */
    private static List<Player> byProgress(Game game) {
        List<Player> out = new ArrayList<>(game.getPlayers());
        Collections.reverse(out);
        out.sort(Comparator.<Player>comparingInt(p -> p.getPlace() == 0 ? Integer.MAX_VALUE : p.getPlace())
                .thenComparing(Comparator.<Player>comparingInt(Player::countHome).reversed())
                .thenComparing(Comparator.<Player>comparingDouble(p -> way(game.getBoard(), p)).reversed()));
        return out;
    }

    private static double way(Board board, Player player) {
        double finish = board.stepsToFinish(player.getColor());
        return player.getPieces().stream().mapToDouble(p -> p.isHome() ? 1 : p.isOnBoard() ? p.getSteps() / finish : 0)
                .sum();
    }
}
