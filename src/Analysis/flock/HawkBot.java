package Analysis.flock;

import Analysis.HawkVision;
import Controller.record.Mode;
import Controller.record.Recording;
import Controller.record.ScriptedRandom;
import Controller.record.TableSetup;
import Model.Game;
import Model.Move;
import Model.PlayerColor;
import Model.TurnPhase;

import java.util.List;

/**
 * The Hawk: expectimax over the dice. For each legal move it looks at every face of the next opponent's roll, lets
 * that opponent answer with its own best move, and averages the result by the faces' exact chances. When the game is
 * long and thinking would take too long, it falls back to the one-move look of the other birds.
 */
final class HawkBot extends FlockBot {

    /** Above this much thinking per move the Hawk stops looking ahead for the remaining moves. */
    static final long BUDGET_NANOS = 1_200_000_000L;

    HawkBot(long seed) {
        super(Personality.HAWK, seed);
    }

    @Override
    protected double scoreMove(Recording recording, int index, PlayerColor me) {
        long start = System.nanoTime();
        Game after = after(recording, index);
        double now = evaluate(after, me, personality, recording.table().mode()) + (after.getLastCaptured() != null ? personality.capture : 0);
        if (after.isOver() || after.getActingPlayer().getColor() == me || after.getPhase() != TurnPhase.ROLL) {
            return now; // still our turn, or a question or surprise first: no opponent roll to average over
        }
        Recording next = plus(recording, index);
        List<HawkVision.Face> faces = HawkVision.faces(after.getNextDice());
        double expected = 0;
        for (HawkVision.Face face : faces) {
            if (System.nanoTime() - start > BUDGET_NANOS) {
                return now;
            }
            expected += face.chance().value() * replyValue(next, face, me);
        }
        return 0.5 * now + 0.5 * expected;
    }

    /** The value for {@code me} after the opponent rolls {@code face} and makes the move best for them. */
    private double replyValue(Recording next, HawkVision.Face face, PlayerColor me) {
        Game game = pinned(next, face);
        game.roll(game.getActingPlayer());
        if (game.getPhase() != TurnPhase.MOVE) {
            return evaluate(game, me, personality, next.table().mode());
        }
        Mode mode = next.table().mode();
        PlayerColor them = game.getActingPlayer().getColor();
        double worst = Double.POSITIVE_INFINITY;
        double bestForThem = Double.NEGATIVE_INFINITY;
        int count = game.getLegalMoves().size();
        for (int i = 0; i < count; i++) {
            Game reply = pinned(next, face);
            reply.roll(reply.getActingPlayer());
            Move m = reply.getLegalMoves().get(i);
            reply.move(reply.getActingPlayer(), m);
            double forThem = evaluate(reply, them, Personality.FALCON, mode)
                    + (reply.getLastCaptured() != null ? Personality.FALCON.capture : 0);
            if (forThem > bestForThem) {
                bestForThem = forThem;
                worst = evaluate(reply, me, personality, mode);
            }
        }
        return worst;
    }

    private static Game pinned(Recording recording, HawkVision.Face face) {
        TableSetup table = recording.table();
        ScriptedRandom rules = new ScriptedRandom(table.seed());
        Game game = recording.replay(recording.size(), Recording.FIXED_CLOCK, rules,
                new ScriptedRandom(TableSetup.surpriseSeed(table.seed())));
        if (face.roll().hasMultiplier()) {
            rules.force(face.roll().step() - 1, face.roll().multiplier() - 1);
        } else {
            rules.force(face.roll().step() - 1);
        }
        return game;
    }
}
