package Controller.record;

import Controller.flow.Beat;
import Controller.flow.Prompt;
import Controller.flow.Stage;
import Controller.flow.TurnFlow;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.GameEvent;
import Model.GameResult;
import Model.Move;
import Model.Player;
import Model.PlayerColor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The ways to win: every mode ends by its own rule, on every level, with moves the model allows. */
class ModeTest {

    private static final List<TableSetup.Seat> FOUR = List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
            new TableSetup.Seat("Omer", PlayerColor.YELLOW), new TableSetup.Seat("Lior", PlayerColor.BLUE),
            new TableSetup.Seat("Yael", PlayerColor.RED));

    /** A game played to its end by a seeded player that picks anything it is offered. */
    private static final class Played implements Stage {
        final TurnFlow flow;
        GameResult result;
        int partnerTaken;
        int partnerForced;

        Played(TableSetup table, long policy) {
            Random r = new Random(policy);
            Game game = table.newGame(Recording.FIXED_CLOCK);
            flow = new TurnFlow(game, new Recording(table), this);
            flow.watchPrompts(p -> {
                if (p instanceof Prompt.Roll) {
                    flow.roll();
                } else if (p instanceof Prompt.PickMove m) {
                    assertTrue(game.getLegalMoves().containsAll(m.moves()));
                    Move move = m.moves().get(r.nextInt(m.moves().size()));
                    int before = partnerTaken;
                    boolean all = m.moves().size() == game.getLegalMoves().size();
                    flow.move(move);
                    if (partnerTaken > before && all) {
                        partnerForced++;
                    }
                } else if (p instanceof Prompt.Answer) {
                    flow.answer(r.nextInt(4));
                } else if (p instanceof Prompt.PickOpponent o) {
                    flow.pickOpponent(o.pieces().get(r.nextInt(o.pieces().size())));
                } else if (p instanceof Prompt.Over over) {
                    result = over.result();
                }
            });
            game.addListener(e -> {
                if (e.type() == GameEvent.Type.PIECE_CAPTURED) {
                    Player by = owner(game, e.by().getColor());
                    if (table.mode().partners(game, by, owner(game, e.piece().getColor()))) {
                        partnerTaken++;
                    }
                }
            });
            flow.begin();
        }

        private static Player owner(Game g, PlayerColor c) {
            return g.getPlayers().stream().filter(p -> p.getColor() == c).findFirst().orElseThrow();
        }

        @Override
        public void play(Beat beat, Runnable done) {
            done.run();
        }

        @Override
        public void await(Prompt prompt) {
        }
    }

    private static TableSetup table(long seed, Difficulty level, Mode mode) {
        return new TableSetup(seed, level, FOUR, BuiltInQuestions.all(), mode);
    }

    @ParameterizedTest
    @EnumSource(Mode.class)
    @DisplayName("every mode ends on every level, names every player once, and replays to the same end")
    void ends(Mode mode) {
        for (Difficulty level : Difficulty.values()) {
            for (int seed = 1; seed <= 8; seed++) {
                Played p = new Played(table(seed, level, mode), seed);
                assertNotNull(p.result, mode + " " + level + " " + seed);
                assertEquals(4, p.result.standings().stream().distinct().count());
                Game again = p.flow.recording().replay();
                assertTrue(again.isOver());
                assertEquals(p.result.standings().stream().map(Player::getName).toList(),
                        mode.result(again).standings().stream().map(Player::getName).toList());
            }
        }
    }

    @Test
    @DisplayName("Quick ends at two pieces home, Knockout at one, and nobody has more")
    void shortModes() {
        for (int seed = 1; seed <= 20; seed++) {
            Played quick = new Played(table(seed, Difficulty.EASY, Mode.QUICK), seed);
            assertEquals(2, quick.result.winner().countHome());
            assertTrue(quick.result.standings().stream().skip(1).allMatch(p -> p.countHome() < 2));
            Played round = new Played(table(seed, Difficulty.EASY, Mode.KNOCKOUT), seed);
            assertEquals(1, round.result.winner().countHome());
            assertTrue(round.result.standings().stream().skip(1).allMatch(p -> p.countHome() == 0));
            assertTrue(round.flow.recording().size() <= quick.flow.recording().size());
        }
    }

    @Test
    @DisplayName("a whole Knockout: the last one of each round is out, the others keep their seats, two play the final")
    void knockoutRounds() {
        for (int seed = 1; seed <= 10; seed++) {
            TableSetup table = table(seed, Difficulty.MEDIUM, Mode.KNOCKOUT);
            List<String> who = List.of("FRIEND", "OWL", "HAWK", "FALCON");
            for (int players = 4; players > 2; players--) {
                assertTrue(KnockoutRound.isNext(table));
                GameResult result = new Played(table, seed).result;
                Player last = result.standings().get(players - 1);
                KnockoutRound round = KnockoutRound.after(table, result, who);

                assertEquals(last.getColor(), round.out().getColor());
                List<TableSetup.Seat> stay = new ArrayList<>(table.seats());
                int seat = stay.stream().map(TableSetup.Seat::color).toList().indexOf(last.getColor());
                assertEquals(who.get(seat), round.outPlayedBy());
                TableSetup.Seat gone = stay.remove(seat);
                List<String> others = new ArrayList<>(who);
                others.remove(seat);
                assertEquals(stay, round.seats());
                assertEquals(others, round.playedBy());
                assertEquals(gone, round.fallen().get(round.fallen().size() - 1), "the last one out is at the end");

                TableSetup next = round.table(table, seed + 100L * players);
                assertEquals(Mode.KNOCKOUT, next.mode());
                assertEquals(table.difficulty(), next.difficulty());
                assertEquals(table.questions(), next.questions());
                table = next;
                who = round.playedBy();
            }
            assertEquals(2, table.fallen().size());
            assertFalse(KnockoutRound.isNext(table), "the winner of the final has won the game");
        }
        assertFalse(KnockoutRound.isNext(table(1, Difficulty.EASY, Mode.QUICK)));
    }

    @Test
    @DisplayName("Teams ends when both partners are home, and they take the first two places")
    void teams() {
        for (int seed = 1; seed <= 20; seed++) {
            Played p = new Played(table(seed, Difficulty.MEDIUM, Mode.TEAMS), seed);
            List<Player> s = p.result.standings();
            assertTrue(s.get(0).isFinished() && s.get(1).isFinished());
            assertTrue(Mode.TEAMS.partners(p.flow.game(), s.get(0), s.get(1)));
            assertTrue(Mode.TEAMS.partners(p.flow.game(), s.get(2), s.get(3)));
            assertFalse(s.get(2).isFinished() && s.get(3).isFinished());
        }
    }

    @Test
    @DisplayName("a partner is never taken by choice, only when every move or a chain after it does so")
    void sparesPartners() {
        int withRule = 0;
        int chosenMoves = 0;
        for (int seed = 1; seed <= 40; seed++) {
            Played p = new Played(table(seed, Difficulty.EASY, Mode.TEAMS), seed);
            withRule += p.partnerTaken - p.partnerForced;
            chosenMoves += p.partnerForced;
        }
        // Easy has no questions or surprises, so no chain moves a piece onto a partner
        assertEquals(0, withRule, "forced: " + chosenMoves);
    }

    @Test
    @DisplayName("Classic is the course's game: the same decisions as a table without a mode")
    void classicUntouched() {
        for (Difficulty level : Difficulty.values()) {
            Played with = new Played(table(5, level, Mode.CLASSIC), 9);
            Played without = new Played(new TableSetup(5, level, FOUR, BuiltInQuestions.all()), 9);
            assertEquals(without.flow.recording().decisions(), with.flow.recording().decisions());
            assertEquals(without.result.standings().stream().map(Player::getName).toList(),
                    with.result.standings().stream().map(Player::getName).toList());
        }
    }

    @Test
    @DisplayName("the mode and who is out are saved with the game")
    void saved(@TempDir Path dir) throws Exception {
        TableSetup t = new TableSetup(3, Difficulty.EASY, FOUR.subList(0, 3), BuiltInQuestions.all(), Mode.KNOCKOUT,
                List.of(new TableSetup.Seat("יעל", PlayerColor.RED)));
        Path f = dir.resolve("s.txt");
        SaveFile.write(f, new Recording(t, new ArrayList<>(List.of(new Decision.Roll()))),
                List.of("PERSON", "OWL", "HAWK"), 5);
        TableSetup back = SaveFile.read(f).recording().table();
        assertEquals(Mode.KNOCKOUT, back.mode());
        assertEquals(t.fallen(), back.fallen());
    }
}
