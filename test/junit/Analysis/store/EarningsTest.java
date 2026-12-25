package Analysis.store;

import Analysis.HuntReport;
import Analysis.flock.Bot;
import Analysis.flock.Personality;
import Controller.flow.Beat;
import Controller.flow.Prompt;
import Controller.flow.Stage;
import Controller.flow.TurnFlow;
import Controller.record.Decision;
import Controller.record.Mode;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.GameEvent;
import Model.GameResult;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Surprise;
import Model.TurnPhase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What counts for coins is exactly what happened in the game. */
class EarningsTest {

    private static final List<TableSetup.Seat> FOUR = List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
            new TableSetup.Seat("Omer", PlayerColor.YELLOW), new TableSetup.Seat("Lior", PlayerColor.BLUE),
            new TableSetup.Seat("Yael", PlayerColor.RED));

    private static TableSetup table(long seed, Mode mode) {
        return new TableSetup(seed, Difficulty.MEDIUM, FOUR, BuiltInQuestions.all(), mode);
    }

    /** Counts what really happens in a game while it is played. */
    private static final class Counter {
        final Map<PlayerColor, Integer> captures = new EnumMap<>(PlayerColor.class);
        final Map<PlayerColor, Set<String>> right = new EnumMap<>(PlayerColor.class);
        int partners;

        Counter(Game game, Mode mode) {
            for (Player p : game.getPlayers()) {
                captures.put(p.getColor(), 0);
                right.put(p.getColor(), new HashSet<>());
            }
            List<PlayerColor> seats = game.getPlayers().stream().map(Player::getColor).toList();
            game.addListener(e -> {
                PlayerColor c = e.player() == null ? null : e.player().getColor();
                if (e.type() == GameEvent.Type.PIECE_CAPTURED) {
                    int apart = Math.abs(seats.indexOf(c) - seats.indexOf(e.piece().getColor()));
                    if (mode == Mode.TEAMS && apart == 2) {
                        partners++;
                    } else {
                        captures.merge(c, 1, Integer::sum);
                    }
                } else if (e.type() == GameEvent.Type.QUESTION_ANSWERED && e.answer().correct()) {
                    right.get(c).add(Tally.key(e.answer().question().text()));
                }
            });
        }

        void check(Map<PlayerColor, Tally> tallies) {
            assertEquals(captures.keySet(), tallies.keySet());
            tallies.forEach((c, t) -> {
                assertEquals(captures.get(c), t.captures());
                assertEquals(right.get(c), Set.copyOf(t.answered()));
            });
        }
    }

    @Test
    @DisplayName("a full game of computer players: the tallies are what the live game and the Hunt Report say")
    void botGame() {
        TableSetup table = table(11, Mode.QUICK);
        Game game = table.newGame(Recording.FIXED_CLOCK);
        Counter counter = new Counter(game, Mode.QUICK);
        Map<PlayerColor, Bot> bots = new EnumMap<>(PlayerColor.class);
        for (int i = 0; i < 4; i++) { // no Hawk: looking ahead makes a whole game slow
            bots.put(FOUR.get(i).color(), Bot.of(Personality.values()[i % 3], i));
        }
        GameResult[] result = new GameResult[1];
        TurnFlow flow = new TurnFlow(game, new Recording(table), new Stage() {
            @Override
            public void play(Beat beat, Runnable done) {
                done.run();
            }

            @Override
            public void await(Prompt prompt) {
            }
        });
        flow.watchPrompts(p -> {
            if (p instanceof Prompt.Over over) {
                result[0] = over.result();
                return;
            }
            Bot.Choice c = bots.get(game.getCurrentPlayer().getColor()).choose(p, flow.recording());
            if (p instanceof Prompt.Roll) {
                flow.roll();
            } else if (p instanceof Prompt.PickMove m) {
                flow.move(m.moves().get(c.index()));
            } else if (p instanceof Prompt.Answer) {
                flow.answer(c.index());
            } else if (p instanceof Prompt.PickOpponent o) {
                flow.pickOpponent(o.pieces().get(c.index()));
            }
        });
        flow.begin();
        Map<PlayerColor, Tally> tallies = Earnings.tallies(flow.recording(), Set.of(PlayerColor.RED));
        counter.check(tallies);
        HuntReport.of(flow.recording()).lines().forEach((c, line) -> {
            assertEquals(line.captures, tallies.get(c).captures());
            assertTrue(tallies.get(c).answered().size() <= line.right);
        });
        assertTrue(tallies.values().stream().anyMatch(t -> t.captures() > 0));
        assertTrue(tallies.values().stream().anyMatch(t -> !t.answered().isEmpty()));
        assertTrue(tallies.get(PlayerColor.RED).helped());
        assertFalse(tallies.get(PlayerColor.GREEN).helped());
        assertEquals(Set.of(result[0].winner().getColor()), Earnings.winners(table, result[0]));
    }

    @Test
    @DisplayName("2v2: capturing the partner doesn't count, and both partners win")
    void teams() {
        int partners = 0;
        for (int seed = 1; seed <= 12; seed++) {
            TableSetup table = table(seed, Mode.TEAMS);
            Game game = table.newGame(Recording.FIXED_CLOCK);
            Counter counter = new Counter(game, Mode.TEAMS);
            Recording rec = new Recording(table);
            Random r = new Random(seed);
            while (!Mode.TEAMS.decided(game)) {
                Decision d = any(game, r);
                d.applyTo(game);
                rec.add(d);
            }
            counter.check(Earnings.tallies(rec, Set.of()));
            partners += counter.partners;
            Set<PlayerColor> winners = Earnings.winners(table, Mode.TEAMS.result(game));
            assertTrue(winners.equals(Set.of(PlayerColor.GREEN, PlayerColor.BLUE))
                    || winners.equals(Set.of(PlayerColor.YELLOW, PlayerColor.RED)), winners.toString());
            game.getPlayers().stream().filter(p -> winners.contains(p.getColor()))
                    .forEach(p -> assertEquals(Player.PIECES, p.countHome()));
        }
        assertTrue(partners > 0, "these games have partners captured, or the test proves nothing");
    }

    /** Any legal choice, also one that takes a partner's piece. */
    private static Decision any(Game g, Random r) {
        if (g.getPhase() == TurnPhase.ROLL) {
            return new Decision.Roll();
        } else if (g.getPhase() == TurnPhase.MOVE) {
            return Decision.MovePiece.of(g.getLegalMoves().get(r.nextInt(g.getLegalMoves().size())));
        } else if (g.getPhase() == TurnPhase.ANSWER) {
            return new Decision.Answer(r.nextInt(4));
        }
        List<Piece> pieces = g.getMovableOpponentPieces();
        return g.getPendingSurprise() == Surprise.MOVE_OPPONENT_BACK && !pieces.isEmpty()
                ? Decision.PickOpponent.of(pieces.get(r.nextInt(pieces.size()))) : new Decision.TakeSurprise();
    }

    @Test
    @DisplayName("a knockout adds up its rounds and keeps the players who are out")
    void knockout() {
        Map<PlayerColor, Tally> first = Map.of(PlayerColor.GREEN, new Tally(2, List.of("a", "b"), false),
                PlayerColor.RED, new Tally(1, List.of("c"), true), PlayerColor.BLUE, new Tally(0, List.of(), true));
        Map<PlayerColor, Tally> second = Map.of(PlayerColor.GREEN, new Tally(3, List.of("b", "d"), false),
                PlayerColor.BLUE, new Tally(1, List.of(), false));
        Map<PlayerColor, Tally> sum = Earnings.plus(first, second);
        assertEquals(new Tally(5, List.of("a", "b", "d"), false), sum.get(PlayerColor.GREEN));
        assertEquals(first.get(PlayerColor.RED), sum.get(PlayerColor.RED));
        assertEquals(new Tally(1, List.of(), true), sum.get(PlayerColor.BLUE), "helped once is helped");
        assertEquals(first, Earnings.plus(Map.of(), first));
        assertEquals(3, first.size());
    }

    @Test
    @DisplayName("half coins only without a rank, a friend elsewhere or a bird stronger than a Sparrow")
    void half() {
        TableSetup t = table(1, Mode.CLASSIC);
        assertTrue(Earnings.isHalf(t, List.of("PERSON", "PERSON")));
        assertTrue(Earnings.isHalf(t, List.of("PERSON", "SPARROW", "SPARROW")));
        assertFalse(Earnings.isHalf(t, List.of("PERSON", "FRIEND")));
        for (Personality p : List.of(Personality.FALCON, Personality.OWL, Personality.HAWK)) {
            assertFalse(Earnings.isHalf(t, List.of("PERSON", "SPARROW", p.name())));
        }
        TableSetup ranked = TableSetup.ranked(1, Difficulty.EASY, FOUR, BuiltInQuestions.all(), false, 0);
        assertFalse(Earnings.isHalf(ranked, List.of("PERSON", "SPARROW", "SPARROW", "SPARROW")));
        TableSetup duo = table(1, Mode.TEAMS);
        assertTrue(Earnings.isHalf(duo, List.of("PERSON", "SPARROW", "HAWK", "SPARROW")), "a strong partner");
        assertFalse(Earnings.isHalf(duo, List.of("PERSON", "HAWK", "SPARROW", "SPARROW")), "a strong opponent");
        // a knockout's last round has two seats, but the first round's list is what counts
        TableSetup last = new TableSetup(2, Difficulty.EASY, FOUR.subList(0, 2), BuiltInQuestions.all(),
                Mode.KNOCKOUT, FOUR.subList(2, 4));
        assertFalse(Earnings.isHalf(last, List.of("PERSON", "SPARROW", "HAWK", "SPARROW")));
    }
}
