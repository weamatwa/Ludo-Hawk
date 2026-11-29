package Model;

import static Model.TestKit.check;
import static Model.TestKit.section;

import java.time.Clock;
import java.util.List;
import java.util.Random;

/** Where each player's pieces are: castle, track, home lane, finished. Always adds up to 4. */
public final class PieceCountsTest {

    private PieceCountsTest() {
    }

    public static void run() {
        section("piece counts per player");
        startsAllInTheCastle();
        leavingTheCastle();
        movingOnTheTrack();
        enteringTheLane();
        exactFinish();
        mixedStates();
        allFinished();
        everyColorUsesItsOwnLane();
        restartPutsEverythingBack();
        randomGamesAlwaysAddUpToFour();
    }

    private static void startsAllInTheCastle() {
        Game g = started(4);
        boolean ok = g.getPlayers().stream().allMatch(p -> counts(g, p).equals(new PieceCounts(4, 0, 0, 0)));
        check(ok, "new game: castle 4, track 0, home lane 0, finished 0 for everyone");
    }

    private static void leavingTheCastle() {
        Game g = started(2, 6);
        Player mor = g.getPlayers().get(0);
        g.roll(mor);
        g.move(mor, g.getLegalMoves().get(0));
        check(counts(g, mor).equals(new PieceCounts(3, 1, 0, 0)), "leaving the castle: castle 3, track 1");
        check(counts(g, g.getPlayers().get(1)).equals(new PieceCounts(4, 0, 0, 0)), "the other player is unchanged");
    }

    private static void movingOnTheTrack() {
        Game g = started(2, 6, 5);
        Player mor = g.getPlayers().get(0);
        g.roll(mor);
        g.move(mor, g.getLegalMoves().get(0));
        g.roll(mor);
        g.move(mor, g.getLegalMoves().stream().filter(m -> !m.leavesCastle()).findFirst().orElseThrow());
        check(counts(g, mor).equals(new PieceCounts(3, 1, 0, 0)), "walking along the track stays on the track");
        Piece p = mor.getPiece(2);
        p.enterBoard();
        p.moveTo(50);
        check(counts(g, mor).track() == 2 && counts(g, mor).lane() == 0, "standing on its own arrow is still the track");
    }

    private static void enteringTheLane() {
        Game g = started(2, 3);
        Player mor = g.getPlayers().get(0);
        Piece p = place(mor, 1, 49);
        check(counts(g, mor).equals(new PieceCounts(3, 1, 0, 0)), "two squares before the arrow: on the track");
        g.roll(mor);
        g.move(mor, g.getLegalMoves().get(0));
        check(p.getSteps() == 52 && counts(g, mor).equals(new PieceCounts(3, 0, 1, 0)), "past the arrow: in the home lane, not on the track");
        p.moveTo(55);
        check(counts(g, mor).equals(new PieceCounts(3, 0, 1, 0)), "on the last lane square: still home lane, not finished");
    }

    private static void exactFinish() {
        Game g = started(2, 2);
        Player mor = g.getPlayers().get(0);
        Piece p = place(mor, 1, 53);
        g.roll(mor);
        g.move(mor, g.getLegalMoves().get(0));
        check(p.getSteps() == 55 && counts(g, mor).finished() == 0 && counts(g, mor).lane() == 1, "a roll short of the finish keeps it in the lane");
        Game h = started(2, 3);
        Player noy = h.getPlayers().get(0);
        Piece q = place(noy, 1, 53);
        h.roll(noy);
        h.move(noy, h.getLegalMoves().get(0));
        check(q.isHome() && counts(h, noy).equals(new PieceCounts(3, 0, 0, 1)), "the exact roll into the finish counts as finished");
    }

    private static void mixedStates() {
        Game g = started(2);
        Player mor = g.getPlayers().get(0);
        place(mor, 1, 10);
        place(mor, 2, 53);
        Piece done = place(mor, 3, 56);
        done.reachHome();
        check(counts(g, mor).equals(new PieceCounts(1, 1, 1, 1)), "one in each place: castle 1, track 1, home lane 1, finished 1");
    }

    private static void allFinished() {
        Game g = started(2);
        Player mor = g.getPlayers().get(0);
        for (int i = 1; i <= 4; i++) {
            place(mor, i, 56).reachHome();
        }
        check(counts(g, mor).equals(new PieceCounts(0, 0, 0, 4)), "all four home: finished 4");
    }

    private static void everyColorUsesItsOwnLane() {
        Game g = started(4);
        boolean ok = true;
        for (Player p : g.getPlayers()) {
            Board b = g.getBoard();
            Piece onArrow = place(p, 1, b.stepsToArrow(p.getColor()));
            Piece inLane = place(p, 2, b.stepsToArrow(p.getColor()) + 1);
            PieceCounts c = counts(g, p);
            ok &= c.track() == 1 && c.lane() == 1 && onArrow.getSteps() < inLane.getSteps();
        }
        check(ok, "for every color the arrow square is track and the next square is home lane");
    }

    private static void restartPutsEverythingBack() {
        Game g = started(3);
        for (Player p : g.getPlayers()) {
            place(p, 1, 20);
            place(p, 2, 55);
            place(p, 3, 56).reachHome();
        }
        g.start();
        boolean ok = g.getPlayers().stream().allMatch(p -> counts(g, p).equals(new PieceCounts(4, 0, 0, 0)));
        check(ok, "starting again puts every count back to castle 4");
        Game fresh = started(2);
        check(counts(fresh, fresh.getPlayers().get(0)).castle() == 4, "a brand new game starts at castle 4 too");
    }

    private static void randomGamesAlwaysAddUpToFour() {
        boolean ok = true;
        int checks = 0;
        for (int seed = 0; seed < 15; seed++) {
            Game g = new Game(Difficulty.EASY, players(2 + seed % 3), Clock.systemDefaultZone(), new Random(seed));
            g.start();
            Random pick = new Random(seed + 3);
            for (int i = 0; i < 3000 && !g.isOver(); i++) {
                Player p = g.getCurrentPlayer();
                g.roll(p);
                if (g.getPhase() == TurnPhase.MOVE) {
                    List<Move> legal = g.getLegalMoves();
                    g.move(p, legal.get(pick.nextInt(legal.size())));
                }
                for (Player q : g.getPlayers()) {
                    PieceCounts c = counts(g, q);
                    checks++;
                    if (c.total() != 4 || c.finished() != q.countHome() || c.castle() != q.countInCastle()) {
                        ok = false;
                    }
                }
            }
        }
        check(ok, "15 random games, " + checks + " checks: counts always add up to 4 and match the pieces");
    }

    private static PieceCounts counts(Game g, Player p) {
        return PieceCounts.of(p, g.getBoard());
    }

    private static Piece place(Player p, int number, int steps) {
        Piece piece = p.getPiece(number);
        piece.enterBoard();
        piece.moveTo(steps);
        return piece;
    }

    private static List<Player> players(int count) {
        String[] names = {"Mor", "Noy", "Safa", "Muhammed"};
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> new Player(names[i], PlayerColor.values()[i])).toList();
    }

    private static Game started(int count, int... dieValues) {
        Game g = new Game(Difficulty.EASY, players(count));
        if (dieValues.length > 0) {
            g.setStepDie(new TestKit.FixedDie(dieValues));
        }
        g.start();
        return g;
    }
}
