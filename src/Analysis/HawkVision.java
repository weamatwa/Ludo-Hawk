package Analysis;

import Controller.record.Mode;
import Controller.record.Recording;
import Controller.record.ScriptedRandom;
import Controller.record.TableSetup;
import Model.Board;
import Model.Cell;
import Model.DiceRoll;
import Model.DiceStrategy;
import Model.Game;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Square;
import Model.TurnPhase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hawk Vision: what the next roll can do, worked out with the game's own rules.
 * <p>
 * Every number marked exact comes from the model itself. For each face of each die the next roll uses, the game is
 * rebuilt on a private copy from its recording, the copy's dice are pinned to that face, and the copy rolls and makes
 * each of its legal moves. Each face is equally likely, so counting the faces that lead to a capture gives the exact
 * chance, as a fraction. The live game is never touched.
 * <p>
 * One number is an estimate and is labelled so: the danger to each of your pieces on the opponents' next turn. It
 * assumes the board stays as it is and counts each opponent piece's single roll; it ignores what happens in between.
 */
public final class HawkVision {

    /** One way the roll can fall, and its chance. */
    public record Face(DiceRoll roll, Fraction chance) { }

    /** Where a piece can end up this roll, and the exact chance it can get there. */
    public record Reach(Cell cell, int steps, Fraction chance, boolean captures, boolean home) { }

    /** One of the legal moves on the table now (after the roll). */
    public record Option(Move move, Cell target, Piece captures, boolean safe, boolean home, Fraction danger) { }

    /**
     * The whole picture.
     *
     * @param captureChance exact: the chance this roll gives at least one move that captures
     * @param victims exact: for each opponent piece, the chance this roll can capture it
     * @param reach exact: for each of the current player's pieces, where it can land
     * @param danger estimate: for each of the current player's pieces on the track, the chance an opponent's next
     *     single roll can land on it
     * @param options after a roll: the legal moves and what each does
     */
    public record Report(Player player, boolean beforeRoll, List<Face> faces, Fraction captureChance,
                         Map<Piece, Fraction> victims, Map<Piece, List<Reach>> reach, Map<Piece, Fraction> danger,
                         List<Option> options, List<Cell> safeCells) { }

    private HawkVision() {
    }

    /** Every way the given dice can fall, each with its exact chance. */
    public static List<Face> faces(DiceStrategy dice) {
        int stepFaces = 6;
        int multFaces = dice.multiplierFaces();
        List<Face> out = new ArrayList<>();
        int total = stepFaces * Math.max(1, multFaces);
        for (int s = 1; s <= stepFaces; s++) {
            if (multFaces == 0) {
                out.add(new Face(new DiceRoll(s), Fraction.of(1, total)));
            } else {
                for (int m = 1; m <= multFaces; m++) {
                    out.add(new Face(new DiceRoll(s, m), Fraction.of(1, total)));
                }
            }
        }
        return out;
    }

    /** A copy of the recorded game with its next roll pinned to {@code face}. */
    static Game copyWithNextRoll(Recording recording, DiceRoll face) {
        TableSetup table = recording.table();
        ScriptedRandom rules = new ScriptedRandom(table.seed());
        ScriptedRandom surprises = new ScriptedRandom(TableSetup.surpriseSeed(table.seed()));
        Game copy = recording.replay(recording.size(), Recording.FIXED_CLOCK, rules, surprises);
        if (face.hasMultiplier()) {
            rules.force(face.step() - 1, face.multiplier() - 1);
        } else {
            rules.force(face.step() - 1);
        }
        return copy;
    }

    /** The piece in {@code game} matching {@code piece} of another copy. */
    static Piece same(Game game, Piece piece) {
        for (Player p : game.getPlayers()) {
            if (p.getColor() == piece.getColor()) {
                return p.getPiece(piece.getNumber());
            }
        }
        throw new IllegalArgumentException("no " + piece.getColor() + " player");
    }

    /** Looks at the game as recorded. {@code live} is the live game, read only for names and pieces. */
    public static Report look(Recording recording, Game live) {
        Game base = recording.replay();
        Player player = base.getActingPlayer();
        Player livePlayer = live.getActingPlayer();
        Mode mode = recording.table().mode();
        boolean beforeRoll = base.getPhase() == TurnPhase.ROLL && !base.isOver();
        List<Face> faces = beforeRoll ? faces(base.getNextDice()) : List.of();

        Map<Piece, Fraction> victims = new LinkedHashMap<>();
        Map<Piece, List<Reach>> reach = new LinkedHashMap<>();
        Fraction capture = Fraction.ZERO;
        for (Face face : faces) {
            Game copy = copyWithNextRoll(recording, face.roll());
            copy.roll(copy.getActingPlayer());
            List<Move> moves = copy.getLegalMoves();
            List<Move> offered = mode.offered(copy, moves);
            boolean anyCapture = false;
            List<Piece> hitThisFace = new ArrayList<>();
            for (int i = 0; i < moves.size(); i++) {
                Move m = moves.get(i);
                if (!offered.contains(m)) {
                    continue;
                }
                Game after = copyWithNextRoll(recording, face.roll());
                after.roll(after.getActingPlayer());
                Move same = after.getLegalMoves().get(i);
                boolean home = after.reachesFinish(same);
                after.move(after.getActingPlayer(), same);
                Piece eaten = after.getLastCaptured();
                Piece livePiece = livePiece(live, m.piece());
                Cell cell = copy.getBoard().cellAt(m.piece().getColor(), m.to());
                if (eaten != null) {
                    anyCapture = true;
                    Piece liveVictim = livePiece(live, eaten);
                    if (!hitThisFace.contains(liveVictim)) {
                        hitThisFace.add(liveVictim);
                    }
                }
                addReach(reach, livePiece, new Reach(cell, m.to(), face.chance(), eaten != null, home));
            }
            for (Piece v : hitThisFace) {
                victims.merge(v, face.chance(), Fraction::plus);
            }
            if (anyCapture) {
                capture = capture.plus(face.chance());
            }
        }

        List<Option> options = new ArrayList<>();
        if (base.getPhase() == TurnPhase.MOVE) {
            List<Move> moves = base.getLegalMoves();
            List<Move> offered = mode.offered(base, moves);
            for (int i = 0; i < moves.size(); i++) {
                if (!offered.contains(moves.get(i))) {
                    continue;
                }
                Game after = recording.replay();
                Move same = after.getLegalMoves().get(i);
                boolean home = after.reachesFinish(same);
                after.move(after.getActingPlayer(), same);
                Piece eaten = after.getLastCaptured();
                Piece moved = same.piece();
                Square sq = after.getBoard().squareAt(moved.getColor(), moved.getSteps());
                boolean safe = sq == null || sq.getType().isSafe() || moved.isHome();
                Fraction danger = moved.isOnBoard() ? dangerTo(after, moved, mode) : Fraction.ZERO;
                Move liveMove = live.getLegalMoves().size() > i ? live.getLegalMoves().get(i) : null;
                options.add(new Option(liveMove != null ? liveMove : moves.get(i),
                        base.getBoard().cellAt(same.piece().getColor(), same.to()),
                        eaten == null ? null : livePiece(live, eaten), safe, home, danger));
            }
        }

        Map<Piece, Fraction> danger = new LinkedHashMap<>();
        for (Piece p : player.getPieces()) {
            if (p.isOnBoard()) {
                danger.put(livePiece(live, p), dangerTo(base, p, mode));
            }
        }
        List<Cell> safeCells = new ArrayList<>();
        for (Square s : base.getBoard().getTrack()) {
            if (s.getType().isSafe()) {
                safeCells.add(s.getCell());
            }
        }
        return new Report(livePlayer, beforeRoll, faces, capture, victims, reach, danger, options, safeCells);
    }

    private static void addReach(Map<Piece, List<Reach>> reach, Piece piece, Reach r) {
        List<Reach> list = reach.computeIfAbsent(piece, k -> new ArrayList<>());
        for (int i = 0; i < list.size(); i++) {
            Reach old = list.get(i);
            if (old.steps() == r.steps()) {
                list.set(i, new Reach(old.cell(), old.steps(), old.chance().plus(r.chance()),
                        old.captures() || r.captures(), old.home() || r.home()));
                return;
            }
        }
        list.add(r);
    }

    private static Piece livePiece(Game live, Piece piece) {
        return same(live, piece);
    }

    /**
     * Estimate: the chance that at least one opponent piece's next single roll lands exactly on {@code piece}, which
     * would capture it. Safe squares and blocks of two are never in danger. Each opponent piece counts on its own, as
     * if the others didn't move first.
     */
    public static Fraction dangerTo(Game game, Piece piece) {
        return dangerTo(game, piece, Mode.CLASSIC);
    }

    /** The same in {@code mode}: a partner is no danger. */
    public static Fraction dangerTo(Game game, Piece piece, Mode mode) {
        if (!piece.isOnBoard()) {
            return Fraction.ZERO;
        }
        Board board = game.getBoard();
        Square sq = board.squareAt(piece.getColor(), piece.getSteps());
        if (sq == null || sq.getType().isSafe()) {
            return Fraction.ZERO;
        }
        long mine = game.piecesOn(sq).stream().filter(p -> p.getColor() == piece.getColor()).count();
        if (mine >= 2) {
            return Fraction.ZERO;
        }
        List<Face> faces = faces(game.getDice());
        Fraction safe = Fraction.ONE;
        Player owner = game.getPlayers().stream().filter(p -> p.getColor() == piece.getColor()).findFirst()
                .orElseThrow();
        for (Player opp : game.getPlayers()) {
            if (opp == owner || opp.isFinished() || mode.partners(game, owner, opp)) {
                continue;
            }
            for (Piece op : opp.getPieces()) {
                if (!op.isOnBoard()) {
                    continue;
                }
                int target = routeIndex(board, opp.getColor(), sq, op.getSteps());
                if (target < 0) {
                    continue;
                }
                int distance = target - op.getSteps();
                Fraction hit = Fraction.ZERO;
                for (Face f : faces) {
                    if (f.roll().steps() == distance) {
                        hit = hit.plus(f.chance());
                    }
                }
                safe = safe.times(hit.complement());
            }
        }
        return safe.complement();
    }

    /** The first step after {@code from} at which {@code color}'s route passes {@code square}, or -1. */
    private static int routeIndex(Board board, PlayerColor color, Square square, int from) {
        int last = board.stepsToArrow(color);
        for (int s = from + 1; s <= last; s++) {
            if (board.squareAt(color, s) == square) {
                return s;
            }
        }
        return -1;
    }
}
