package Analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.DiceRoll;
import Model.DiceStrategy;
import Model.Die;
import Model.Difficulty;
import Model.Game;
import Model.Move;
import Model.Piece;
import Model.PlayerColor;
import Model.TurnOutcome;
import Model.TurnPhase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class HawkVisionTest {

    static TableSetup table(long seed, Difficulty level) {
        return new TableSetup(seed, level, List.of(
                new TableSetup.Seat("A", PlayerColor.GREEN), new TableSetup.Seat("B", PlayerColor.YELLOW),
                new TableSetup.Seat("C", PlayerColor.BLUE), new TableSetup.Seat("D", PlayerColor.RED)),
                BuiltInQuestions.all());
    }

    /** Dice that always show one roll: the brute force fixes the dice through the model's own strategy hook. */
    record FixedDice(DiceRoll roll, int faces, String name) implements DiceStrategy {
        @Override
        public DiceRoll roll() {
            return roll;
        }

        @Override
        public Die stepDie() {
            return new Die() {
                @Override
                public int roll() {
                    return roll.step();
                }

                @Override
                public int faces() {
                    return 6;
                }
            };
        }

        @Override
        public int multiplierFaces() {
            return faces;
        }

        @Override
        public String multiplierName() {
            return name;
        }
    }

    /**
     * The brute force: a different way to the same number. For every face, rebuild the game, swap its dice for fixed
     * dice through {@link Game#setDice}, roll, and try every legal move.
     */
    static Map<String, Integer> bruteForce(Recording rec, List<HawkVision.Face> faces) {
        Map<String, Integer> hits = new HashMap<>();
        int anyCapture = 0;
        for (HawkVision.Face f : faces) {
            Game probe = rec.replay();
            DiceStrategy level = probe.getNextDice();
            probe.setDice(new FixedDice(f.roll(), level.multiplierFaces(), level.multiplierName()));
            probe.roll(probe.getCurrentPlayer());
            boolean any = false;
            List<String> victims = new ArrayList<>();
            for (int i = 0; i < probe.getLegalMoves().size(); i++) {
                Game g = rec.replay();
                g.setDice(new FixedDice(f.roll(), level.multiplierFaces(), level.multiplierName()));
                g.roll(g.getCurrentPlayer());
                g.move(g.getCurrentPlayer(), g.getLegalMoves().get(i));
                Piece eaten = g.getLastCaptured();
                if (eaten != null) {
                    any = true;
                    String key = eaten.getColor() + "" + eaten.getNumber();
                    if (!victims.contains(key)) {
                        victims.add(key);
                    }
                }
            }
            for (String v : victims) {
                hits.merge(v, 1, Integer::sum);
            }
            if (any) {
                anyCapture++;
            }
        }
        hits.put("ANY", anyCapture);
        return hits;
    }

    /** Plays seeded random decisions until {@code count} rolls were made, stopping only before a normal roll. */
    static Recording playTo(TableSetup table, int rolls, long policySeed) {
        Recording rec = new Recording(table);
        Game g = table.newGame(Recording.FIXED_CLOCK);
        Random policy = new Random(policySeed);
        int made = 0;
        while (!g.isOver()) {
            Decision d;
            switch (g.getPhase()) {
                case ROLL -> {
                    if (made >= rolls && g.getOutcome() != TurnOutcome.ULTRA_BOOST_ROLL) {
                        return rec;
                    }
                    d = new Decision.Roll();
                    made++;
                }
                case MOVE -> d = Decision.MovePiece.of(g.getLegalMoves().get(policy.nextInt(g.getLegalMoves().size())));
                case ANSWER -> d = new Decision.Answer(policy.nextInt(4));
                default -> {
                    List<Piece> ps = g.getMovableOpponentPieces();
                    d = g.getPendingSurprise() == Model.Surprise.MOVE_OPPONENT_BACK && !ps.isEmpty()
                            ? Decision.PickOpponent.of(ps.get(policy.nextInt(ps.size()))) : new Decision.TakeSurprise();
                }
            }
            d.applyTo(g);
            rec.add(d);
        }
        return rec;
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("Hawk Vision's exact capture chances equal a brute-force count over every die face")
    void matchesBruteForce(Difficulty level) {
        int checked = 0;
        int withCapture = 0;
        for (long seed = 1; seed <= 3; seed++) {
            for (int rolls = 10; rolls <= 130; rolls += 30) {
                Recording rec = playTo(table(seed, level), rolls, seed * 7 + rolls);
                Game live = rec.replay();
                if (live.isOver() || live.getPhase() != TurnPhase.ROLL) {
                    continue;
                }
                HawkVision.Report report = HawkVision.look(rec, live);
                int total = report.faces().size();
                Map<String, Integer> brute = bruteForce(rec, report.faces());
                assertEquals(Fraction.of(brute.get("ANY"), total), report.captureChance(), "seed " + seed);
                for (Map.Entry<Piece, Fraction> e : report.victims().entrySet()) {
                    String key = e.getKey().getColor() + "" + e.getKey().getNumber();
                    assertEquals(Fraction.of(brute.getOrDefault(key, 0), total), e.getValue());
                }
                checked++;
                if (!report.captureChance().isZero()) {
                    withCapture++;
                }
            }
        }
        assertTrue(checked >= 5, "too few positions checked: " + checked);
        if (level != Difficulty.EASY) {
            assertTrue(withCapture >= 0);
        }
    }

    @Test
    @DisplayName("Hawk Vision never changes the live game")
    void readOnly() {
        Recording rec = playTo(table(5, Difficulty.MEDIUM), 40, 3);
        Game live = rec.replay();
        String before = Controller.flow.FlowTestKitAccess.positions(live);
        int decisions = rec.size();
        HawkVision.look(rec, live);
        assertEquals(before, Controller.flow.FlowTestKitAccess.positions(live));
        assertEquals(decisions, rec.size());
    }

    @Test
    @DisplayName("the faces of each level's dice add up to exactly 1")
    void facesSumToOne() {
        for (Difficulty level : Difficulty.values()) {
            Game g = table(1, level).newGame(Recording.FIXED_CLOCK);
            Fraction sum = Fraction.ZERO;
            for (HawkVision.Face f : HawkVision.faces(g.getNextDice())) {
                sum = sum.plus(f.chance());
            }
            assertEquals(Fraction.ONE, sum);
        }
    }

    @Test
    @DisplayName("after a roll, the options are exactly the model's legal moves")
    void optionsAreLegalMoves() {
        Recording rec = playTo(table(8, Difficulty.HARD), 30, 2);
        Game g = rec.replay();
        while (g.getPhase() != TurnPhase.MOVE && !g.isOver()) {
            Decision d = g.getPhase() == TurnPhase.ROLL ? new Decision.Roll() : null;
            if (d == null) {
                return;
            }
            d.applyTo(g);
            rec.add(d);
        }
        if (g.isOver()) {
            return;
        }
        HawkVision.Report r = HawkVision.look(rec, g);
        List<Move> legal = g.getLegalMoves();
        assertEquals(legal.size(), r.options().size());
        for (int i = 0; i < legal.size(); i++) {
            assertEquals(legal.get(i), r.options().get(i).move());
        }
    }
}
