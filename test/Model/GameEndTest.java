package Model;

import static Model.TestKit.check;
import static Model.TestKit.section;
import static Model.TestKit.throwsIllegalState;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** FR-38 and FR-39: places, the end of the game and the result. */
public final class GameEndTest {

    private GameEndTest() {
    }

    public static void run() {
        section("finishing order (FR-38)");
        firstToFinishGetsFirstPlace();
        placesFollowFinishingOrderNotEntryOrder();
        finishedPlayerGetsNoMoreTurns();
        finishingOnASixDoesNotRollAgain();

        section("end of the game (FR-39)");
        twoPlayerGameEndsWithTheFirstFinisher();
        threePlayerGameEndsAfterTwoFinish();
        fourPlayerGameRanksEveryone();
        lastPlayerTakesTheLastPlace();
        nothingHappensAfterTheEnd();
        clockStopsAtTheEnd();

        section("result");
        resultOnlyOnceTheGameIsOver();
        resultHasLevelTimeAndStandings();
        restartClearsPlaces();
        randomGamesAlwaysEndWithEveryPlaceGiven();
    }

    private static void firstToFinishGetsFirstPlace() {
        Game g = started(3, 1);
        Player noy = g.getPlayers().get(0);
        nearlyDone(noy);
        g.roll(noy);
        g.move(noy, g.getLegalMoves().get(0));
        check(noy.isFinished() && noy.getPlace() == 1, "the first player with all 4 home is 1st");
        check(g.getStandings().equals(List.of(noy)), "and is the only one in the standings so far");
        check(g.getOutcome() == TurnOutcome.PLAYER_FINISHED && !g.isOver(), "the game goes on");
    }

    private static void placesFollowFinishingOrderNotEntryOrder() {
        Game g = started(4, 1, 1, 1);
        List<Player> p = g.getPlayers();
        nearlyDone(p.get(1));
        nearlyDone(p.get(2));
        nearlyDone(p.get(3));
        g.roll(p.get(0));
        g.roll(p.get(1));
        g.move(p.get(1), g.getLegalMoves().get(0));
        g.roll(p.get(2));
        g.move(p.get(2), g.getLegalMoves().get(0));
        check(p.get(1).getPlace() == 1 && p.get(2).getPlace() == 2, "places are given in the order players finish");
        check(p.get(0).getPlace() == 0 && p.get(3).getPlace() == 0, "players still playing have no place yet");
    }

    private static void finishedPlayerGetsNoMoreTurns() {
        Game g = started(3, 1, 2, 3);
        Player first = g.getPlayers().get(0);
        nearlyDone(first);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        boolean skipped = true;
        for (int i = 0; i < 2; i++) {
            if (g.getCurrentPlayer() == first) {
                skipped = false;
            }
            g.roll(g.getCurrentPlayer());
        }
        check(skipped && g.getCurrentPlayer() != first, "a player with a place never gets the turn again");
        check(!g.canRoll(first), "and can't roll");
    }

    private static void finishingOnASixDoesNotRollAgain() {
        Game g = started(3, 6);
        Player first = g.getPlayers().get(0);
        homeExceptOne(first, 50);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        check(g.getOutcome() == TurnOutcome.PLAYER_FINISHED, "finishing on a 6 counts as finishing");
        check(g.getCurrentPlayer() == g.getPlayers().get(1), "the 6 doesn't give the finished player another roll");
    }

    private static void twoPlayerGameEndsWithTheFirstFinisher() {
        Game g = started(2, 1);
        Player first = g.getPlayers().get(0);
        Player second = g.getPlayers().get(1);
        nearlyDone(first);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        check(g.isOver() && g.getOutcome() == TurnOutcome.GAME_OVER, "with 2 players the game ends when one finishes");
        check(first.getPlace() == 1 && second.getPlace() == 2, "the other player is 2nd");
        check(!second.isFinished(), "even though their pieces aren't home");
    }

    private static void threePlayerGameEndsAfterTwoFinish() {
        Game g = started(3, 1, 1);
        List<Player> p = g.getPlayers();
        nearlyDone(p.get(0));
        nearlyDone(p.get(1));
        g.roll(p.get(0));
        g.move(p.get(0), g.getLegalMoves().get(0));
        check(!g.isOver(), "one player out of 3 finished, the game goes on");
        g.roll(p.get(1));
        g.move(p.get(1), g.getLegalMoves().get(0));
        check(g.isOver(), "two out of 3 finished, the game is over");
        check(g.getStandings().equals(List.of(p.get(0), p.get(1), p.get(2))), "standings: 1st, 2nd, and the one left 3rd");
    }

    private static void fourPlayerGameRanksEveryone() {
        Game g = started(4, 2, 1, 1, 1, 2, 1, 1);
        List<Player> p = g.getPlayers();
        nearlyDone(p.get(3));
        nearlyDone(p.get(1));
        nearlyDone(p.get(0));
        g.roll(p.get(0));
        g.roll(p.get(1));
        g.move(p.get(1), g.getLegalMoves().get(0));
        g.roll(p.get(2));
        g.roll(p.get(3));
        g.move(p.get(3), g.getLegalMoves().get(0));
        check(!g.isOver(), "2 of 4 finished, still going");
        g.roll(p.get(0));
        check(g.getCurrentPlayer() == p.get(2), "a 2 is no move for the last piece, turn passes");
        g.roll(p.get(2));
        g.roll(p.get(0));
        g.move(p.get(0), g.getLegalMoves().get(0));
        check(g.isOver(), "3 of 4 finished, the game is over");
        check(g.getStandings().equals(List.of(p.get(1), p.get(3), p.get(0), p.get(2))), "places are 2nd entered, 4th, 1st, then 3rd");
        Set<Integer> places = new HashSet<>();
        p.forEach(x -> places.add(x.getPlace()));
        check(places.equals(Set.of(1, 2, 3, 4)), "every place 1 to 4 is given exactly once");
    }

    private static void lastPlayerTakesTheLastPlace() {
        Game g = started(3, 1, 1, 1);
        List<Player> p = g.getPlayers();
        nearlyDone(p.get(1));
        nearlyDone(p.get(2));
        g.roll(p.get(0));
        g.roll(p.get(1));
        g.move(p.get(1), g.getLegalMoves().get(0));
        g.roll(p.get(2));
        g.move(p.get(2), g.getLegalMoves().get(0));
        check(p.get(0).getPlace() == 3, "the player left gets the last place");
        check(p.get(0).countHome() == 0, "whatever their pieces are doing");
    }

    private static void nothingHappensAfterTheEnd() {
        Game g = started(2, 1, 6);
        Player first = g.getPlayers().get(0);
        Player second = g.getPlayers().get(1);
        nearlyDone(first);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        check(!g.canRoll(first) && !g.canRoll(second), "nobody can roll after the end");
        throwsIllegalState(() -> g.roll(g.getCurrentPlayer()), "a roll after the end is refused");
        throwsIllegalState(() -> g.move(second, Move.leaveCastle(second.getPiece(1))), "a move after the end is refused");
        check(g.getStandings().size() == 2, "standings don't change");
    }

    private static void clockStopsAtTheEnd() {
        Instant t0 = Instant.parse("2026-11-12T10:00:00Z");
        MutableClock clock = new MutableClock(t0);
        Game g = new Game(Difficulty.EASY, players(2), clock, new Random(1));
        g.setStepDie(new TestKit.FixedDie(1));
        g.start();
        Player first = g.getPlayers().get(0);
        nearlyDone(first);
        clock.now = t0.plusSeconds(754);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        clock.now = t0.plusSeconds(5000);
        check(g.getElapsed().equals(Duration.ofSeconds(754)), "the clock stops when the game ends (FR-39)");
        check(g.getEndTime().equals(t0.plusSeconds(754)), "the end time is when the last place was given");
    }

    private static void resultOnlyOnceTheGameIsOver() {
        Game g = started(3, 1);
        Player first = g.getPlayers().get(0);
        check(g.getResult() == null, "no result before anyone finished");
        nearlyDone(first);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        check(g.getResult() == null, "no result while players are still playing");
        Game left = started(2, 3);
        left.roll(left.getCurrentPlayer());
        left.stop();
        check(left.getResult() == null, "a game stopped part way has no result");
    }

    private static void resultHasLevelTimeAndStandings() {
        Instant t0 = Instant.parse("2026-11-12T10:00:00Z");
        MutableClock clock = new MutableClock(t0);
        Game g = new Game(Difficulty.EASY, players(3), clock, new Random(1));
        g.setStepDie(new TestKit.FixedDie(1, 1));
        g.start();
        List<Player> p = g.getPlayers();
        nearlyDone(p.get(0));
        nearlyDone(p.get(1));
        clock.now = t0.plusSeconds(3725);
        g.roll(p.get(0));
        g.move(p.get(0), g.getLegalMoves().get(0));
        g.roll(p.get(1));
        g.move(p.get(1), g.getLegalMoves().get(0));
        GameResult r = g.getResult();
        check(r != null && r.difficulty() == Difficulty.EASY, "the result has the level");
        check(r != null && r.duration().equals(Duration.ofSeconds(3725)), "the game time");
        check(r != null && r.standings().equals(List.of(p.get(0), p.get(1), p.get(2))) && r.winner() == p.get(0), "and the players in place order");
        check(r != null && r.endTime().equals(t0.plusSeconds(3725)), "and when it ended");
    }

    private static void restartClearsPlaces() {
        Game g = started(2, 1, 4);
        Player first = g.getPlayers().get(0);
        nearlyDone(first);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        g.start();
        check(g.getStandings().isEmpty() && !g.isOver(), "starting again clears the standings");
        check(g.getPlayers().stream().allMatch(x -> x.getPlace() == 0 && x.countInCastle() == 4), "every player is back in the castle with no place");
    }

    private static void randomGamesAlwaysEndWithEveryPlaceGiven() {
        boolean ok = true;
        int ended = 0;
        for (int seed = 0; seed < 30; seed++) {
            int count = 2 + seed % 3;
            Game g = new Game(Difficulty.EASY, players(count), Clock.systemDefaultZone(), new Random(seed));
            g.start();
            Random pick = new Random(seed * 31);
            for (int i = 0; i < 20_000 && !g.isOver(); i++) {
                Player p = g.getCurrentPlayer();
                g.roll(p);
                if (g.getPhase() == TurnPhase.MOVE) {
                    List<Move> legal = g.getLegalMoves();
                    g.move(p, legal.get(pick.nextInt(legal.size())));
                }
            }
            if (!g.isOver()) {
                ok = false;
                continue;
            }
            ended++;
            GameResult r = g.getResult();
            Set<Integer> places = new HashSet<>();
            g.getPlayers().forEach(x -> places.add(x.getPlace()));
            long finished = g.getPlayers().stream().filter(Player::isFinished).count();
            Player last = r.standings().get(count - 1);
            if (r.standings().size() != count || places.size() != count || finished != count - 1 || last.isFinished()) {
                ok = false;
            }
        }
        check(ok && ended == 30, "30 random games with 2 to 4 players all end, places 1 to n, last place still playing");
    }

    /** All four pieces one step from the finish. */
    private static void nearlyDone(Player p) {
        homeExceptOne(p, 55);
    }

    private static void homeExceptOne(Player p, int lastSteps) {
        for (int i = 1; i <= 3; i++) {
            Piece x = p.getPiece(i);
            x.enterBoard();
            x.moveTo(56);
            x.reachHome();
        }
        Piece last = p.getPiece(4);
        last.enterBoard();
        last.moveTo(lastSteps);
    }

    private static List<Player> players(int count) {
        String[] names = {"Noy", "Mor", "Safa", "Muhammed"};
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> new Player(names[i], PlayerColor.values()[i])).toList();
    }

    private static Game started(int count, int... dieValues) {
        Game g = new Game(Difficulty.EASY, players(count));
        g.setStepDie(new TestKit.FixedDie(dieValues));
        g.start();
        return g;
    }

    private static class MutableClock extends Clock {
        Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
