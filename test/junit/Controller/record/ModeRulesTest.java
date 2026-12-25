package Controller.record;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.flow.Beat;
import Controller.flow.Prompt;
import Controller.flow.Stage;
import Controller.flow.TurnFlow;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.GameResult;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** What the modes add to {@link ModeTest}: Medium and Hard, small tables, and surprises between partners. */
class ModeRulesTest {

    private static final PlayerColor[] COLORS = {PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE,
        PlayerColor.RED};

    private static TableSetup table(long seed, Difficulty level, Mode mode, int players) {
        List<TableSetup.Seat> seats = new ArrayList<>();
        for (int i = 0; i < players; i++) {
            seats.add(new TableSetup.Seat("P" + (i + 1), COLORS[i]));
        }
        return new TableSetup(seed, level, seats, BuiltInQuestions.all(), mode);
    }

    /** Plays a whole game; {@code look} sees every prompt before it is answered. Returns the result. */
    private static GameResult play(TableSetup table, BiConsumer<Game, Prompt> look) {
        Game game = table.newGame(Recording.FIXED_CLOCK);
        Random r = new Random(table.seed());
        GameResult[] result = new GameResult[1];
        TurnFlow flow = new TurnFlow(game, new Recording(table), new Stage() {
            @Override
            public void play(Beat beat, Runnable done) {
                done.run();
            }

            @Override
            public void await(Prompt prompt) {
                look.accept(game, prompt);
            }
        });
        flow.watchPrompts(p -> {
            if (p instanceof Prompt.Roll) {
                flow.roll();
            } else if (p instanceof Prompt.PickMove m) {
                flow.move(m.moves().get(r.nextInt(m.moves().size())));
            } else if (p instanceof Prompt.Answer) {
                flow.answer(r.nextInt(4));
            } else if (p instanceof Prompt.PickOpponent o) {
                flow.pickOpponent(o.pieces().get(r.nextInt(o.pieces().size())));
            } else if (p instanceof Prompt.Over over) {
                result[0] = over.result();
            }
        });
        flow.begin();
        return result[0];
    }

    private static int mostHome(Game g) {
        return g.getPlayers().stream().mapToInt(Player::countHome).max().orElseThrow();
    }

    @ParameterizedTest
    @EnumSource(value = Mode.class, names = {"QUICK", "KNOCKOUT"})
    @DisplayName("a short mode stops as soon as somebody has the pieces it needs, never earlier or later, with every "
            + "number of players")
    void shortModesStopInTime(Mode mode) {
        for (Difficulty level : Difficulty.values()) {
            for (int players = mode.fewest(); players <= 4; players++) {
                for (long seed = 1; seed <= 10; seed++) {
                    GameResult result = play(table(seed, level, mode, players), (game, p) -> {
                        if (p instanceof Prompt.Over) {
                            assertTrue(mostHome(game) >= mode.piecesToWin());
                        } else {
                            assertTrue(mostHome(game) < mode.piecesToWin(), "the game went on after it was won");
                        }
                    });
                    assertEquals(players, result.standings().size());
                    assertEquals(mode.piecesToWin(), result.winner().countHome(), mode + " " + level + " " + seed);
                }
            }
        }
    }

    @Test
    @DisplayName("2v2: a surprise may send a partner's piece back only when no other piece can go")
    void surpriseSparesPartner() {
        int choices = 0;
        int spared = 0;
        for (Difficulty level : List.of(Difficulty.MEDIUM, Difficulty.HARD)) {
            for (long seed = 1; seed <= 30; seed++) {
                int[] n = new int[2];
                play(table(seed, level, Mode.TEAMS, 4), (game, p) -> {
                    if (p instanceof Prompt.PickOpponent o) {
                        List<Piece> all = game.getMovableOpponentPieces();
                        List<Piece> partners = all.stream().filter(x -> isPartner(game, o.player(), x)).toList();
                        List<Piece> others = all.stream().filter(x -> !partners.contains(x)).toList();
                        assertFalse(o.pieces().isEmpty());
                        assertEquals(others.isEmpty() ? partners : others, o.pieces());
                        n[0]++;
                        n[1] += !partners.isEmpty() && !others.isEmpty() ? 1 : 0;
                    }
                });
                choices += n[0];
                spared += n[1];
            }
        }
        assertTrue(choices > 0);
        assertTrue(spared > 0, "no choice had both a partner's and an opponent's piece");
    }

    /** Opposite corners are two seats apart; worked out here without asking the mode. */
    private static boolean isPartner(Game game, Player me, Piece piece) {
        List<Player> all = game.getPlayers();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).getColor() == piece.getColor()) {
                return Math.abs(i - all.indexOf(me)) == 2;
            }
        }
        return false;
    }

    @ParameterizedTest
    @EnumSource(Mode.class)
    @DisplayName("a player with a legal move always gets one to choose, and only 2v2 hides any")
    void offeredMoves(Mode mode) {
        int hidden = 0;
        for (Difficulty level : Difficulty.values()) {
            for (long seed = 1; seed <= 10; seed++) {
                int[] n = new int[1];
                play(table(seed, level, mode, 4), (game, p) -> {
                    if (p instanceof Prompt.PickMove m) {
                        List<Move> legal = game.getLegalMoves();
                        assertFalse(m.moves().isEmpty(), "a legal move must be made (FR-14)");
                        assertTrue(legal.containsAll(m.moves()));
                        n[0] += legal.size() - m.moves().size();
                    }
                });
                hidden += n[0];
            }
        }
        assertEquals(mode == Mode.TEAMS, hidden > 0);
    }
}
