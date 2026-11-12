package Model;

import static Model.TestKit.check;
import static Model.TestKit.section;
import static Model.TestKit.throwsIllegalState;

import java.time.Clock;
import java.util.List;
import java.util.Random;

/** FR-07 and FR-08: the step die, who may roll, and how the turn moves on. */
public final class DiceAndTurnsTest {

    private DiceAndTurnsTest() {
    }

    public static void run() {
        section("step die (FR-08)");
        stepDieStaysInRange();
        stepDieIsFair();
        diceRollValues();

        section("who may roll and move (FR-07)");
        nothingBeforeStart();
        onlyCurrentPlayerRolls();
        rollThenMove();
        noSecondRollBeforeMove();

        section("passing the turn");
        turnFollowsEntryOrder();
        finishedPlayersAreSkipped();
        lastPlayerLeftKeepsTheTurn();
        nothingAfterStop();
        restartResetsTurn();
        easyGameUsesOnlyTheStepDie();
    }

    private static void stepDieStaysInRange() {
        StepDie die = new StepDie(new Random(1));
        boolean inRange = true;
        boolean[] seen = new boolean[7];
        for (int i = 0; i < 10_000; i++) {
            int v = die.roll();
            if (v < 1 || v > 6) {
                inRange = false;
            } else {
                seen[v] = true;
            }
        }
        check(inRange, "10,000 rolls all between 1 and 6");
        check(seen[1] && seen[2] && seen[3] && seen[4] && seen[5] && seen[6], "every face shows up");
        check(die.faces() == 6, "die has 6 faces");
    }

    private static void stepDieIsFair() {
        StepDie die = new StepDie(new Random(2026));
        int rolls = 60_000;
        int[] count = new int[7];
        for (int i = 0; i < rolls; i++) {
            count[die.roll()]++;
        }
        boolean even = true;
        for (int face = 1; face <= 6; face++) {
            if (Math.abs(count[face] - rolls / 6) > 500) {
                even = false;
            }
        }
        check(even, "60,000 rolls: each face within 5% of 10,000");
    }

    private static void diceRollValues() {
        DiceRoll four = new DiceRoll(4);
        check(four.steps() == 4 && !four.isSix(), "a 4 moves 4 steps on easy");
        check(new DiceRoll(6).isSix(), "a 6 is recognised");
        check(rejected(0) && rejected(7), "results outside 1-6 are rejected");
    }

    private static boolean rejected(int value) {
        try {
            new DiceRoll(value);
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    private static void nothingBeforeStart() {
        Game g = game(2);
        Player first = g.getPlayers().get(0);
        check(!g.canRoll(first), "nobody rolls before the game starts");
        throwsIllegalState(() -> g.roll(first), "roll before start is refused");
    }

    private static void onlyCurrentPlayerRolls() {
        Game g = started(3, 5);
        Player first = g.getPlayers().get(0);
        Player second = g.getPlayers().get(1);
        check(g.canRoll(first), "first entered player rolls first");
        check(!g.canRoll(second), "other players can't roll");
        throwsIllegalState(() -> g.roll(second), "roll out of turn is refused");
        check(g.getPhase() == TurnPhase.ROLL && g.getLastRoll() == null, "refused roll changes nothing");
    }

    private static void rollThenMove() {
        Game g = started(2, 6);
        Player first = g.getPlayers().get(0);
        Player second = g.getPlayers().get(1);
        check(!g.canMove(first), "can't pick a piece before rolling");
        DiceRoll r = g.roll(first);
        check(r.step() == 6 && g.getLastRoll() == r, "roll shows the die result");
        check(g.getPhase() == TurnPhase.MOVE, "after a roll with a legal move the player has to move");
        check(g.canMove(first) && !g.canMove(second), "only the roller may pick a piece");
    }

    private static void noSecondRollBeforeMove() {
        Game g = started(2, 6, 4);
        Player first = g.getPlayers().get(0);
        g.roll(first);
        check(!g.canRoll(first), "no new roll while a move is pending");
        throwsIllegalState(() -> g.roll(first), "second roll is refused");
        check(g.getLastRoll().step() == 6, "first result is kept");
    }

    private static void turnFollowsEntryOrder() {
        Game g = started(4, 1, 2, 3, 4, 5);
        List<Player> p = g.getPlayers();
        boolean order = true;
        for (int round = 0; round < 5; round++) {
            Player expected = p.get(round % 4);
            if (g.getCurrentPlayer() != expected) {
                order = false;
            }
            g.roll(expected);
        }
        check(order, "4 players take turns in entry order and wrap around");
        check(g.getPhase() == TurnPhase.ROLL, "next player starts by rolling");
    }

    private static void finishedPlayersAreSkipped() {
        Game g = started(4, 2);
        finish(g.getPlayers().get(1));
        g.roll(g.getPlayers().get(0));
        check(g.getCurrentPlayer() == g.getPlayers().get(2), "player who finished gets no more turns (FR-38)");
    }

    private static void lastPlayerLeftKeepsTheTurn() {
        Game g = started(3, 2);
        finish(g.getPlayers().get(1));
        finish(g.getPlayers().get(2));
        g.roll(g.getPlayers().get(0));
        check(g.getCurrentPlayer() == g.getPlayers().get(0), "if nobody else is left the turn stays");
    }

    private static void nothingAfterStop() {
        Game g = started(2, 6);
        Player first = g.getPlayers().get(0);
        g.stop();
        check(!g.canRoll(first) && !g.canMove(first), "no rolling or moving after the game ends");
        throwsIllegalState(() -> g.roll(first), "roll after the end is refused");
        throwsIllegalState(() -> g.move(first, Move.leaveCastle(first.getPiece(1))), "move after the end is refused");
    }

    private static void restartResetsTurn() {
        Game g = started(3, 4, 6);
        g.roll(g.getCurrentPlayer());
        g.roll(g.getCurrentPlayer());
        g.start();
        check(g.getCurrentIndex() == 0 && g.getPhase() == TurnPhase.ROLL && g.getLastRoll() == null,
                "starting again goes back to player 1, before any roll");
    }

    private static void easyGameUsesOnlyTheStepDie() {
        Game g = new Game(Difficulty.EASY, players(2), Clock.systemDefaultZone(), new Random(9));
        g.start();
        boolean ok = true;
        for (int i = 0; i < 500 && !g.isOver(); i++) {
            DiceRoll r = g.roll(g.getCurrentPlayer());
            if (r.steps() != r.step() || r.step() < 1 || r.step() > 6) {
                ok = false;
            }
            if (g.getPhase() == TurnPhase.MOVE) {
                g.move(g.getCurrentPlayer(), g.getLegalMoves().get(0));
            }
        }
        check(ok, "500 easy rolls: steps always equal the step die");
    }

    private static Game game(int count) {
        return new Game(Difficulty.EASY, players(count));
    }

    private static Game started(int count, int... dieValues) {
        Game g = game(count);
        g.setStepDie(new TestKit.FixedDie(dieValues));
        g.start();
        return g;
    }

    private static List<Player> players(int count) {
        String[] names = {"Mor", "Noy", "Safa", "Muhammed"};
        PlayerColor[] colors = PlayerColor.values();
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> new Player(names[i], colors[i]))
                .toList();
    }

    private static void finish(Player p) {
        for (Piece piece : p.getPieces()) {
            piece.enterBoard();
            piece.reachHome();
        }
    }
}
