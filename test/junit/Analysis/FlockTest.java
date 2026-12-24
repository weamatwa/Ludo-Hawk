package Analysis;

import static org.junit.jupiter.api.Assertions.assertTrue;

import Analysis.flock.Bot;
import Analysis.flock.Personality;
import Controller.flow.Prompt;
import Controller.flow.Stage;
import Controller.flow.TurnFlow;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.Difficulty;
import Model.PlayerColor;
import Model.BuiltInQuestions;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class FlockTest {

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("four bots play a whole game; every pick is one of the model's own options and is accepted")
    void botsPlayOnlyLegalMoves(Difficulty level) {
        TableSetup table = new TableSetup(77, level, List.of(
                new TableSetup.Seat("Sparrow", PlayerColor.GREEN), new TableSetup.Seat("Falcon", PlayerColor.YELLOW),
                new TableSetup.Seat("Owl", PlayerColor.BLUE), new TableSetup.Seat("Hawk", PlayerColor.RED)),
                BuiltInQuestions.all());
        Bot[] bots = {Bot.of(Personality.SPARROW, 1), Bot.of(Personality.FALCON, 2), Bot.of(Personality.OWL, 3),
                Bot.of(Personality.HAWK, 4)};
        Stage silent = new Stage() {
            @Override
            public void play(Controller.flow.Beat beat, Runnable done) {
                done.run();
            }

            @Override
            public void await(Prompt prompt) {
            }
        };
        TurnFlow flow = new TurnFlow(table.newGame(Recording.FIXED_CLOCK), new Recording(table), silent);
        int[] picks = {0};
        flow.watchPrompts(p -> {
            if (p instanceof Prompt.Over) {
                return;
            }
            int seat = flow.game().getCurrentIndex();
            Bot.Choice c = bots[seat].choose(p, flow.recording());
            boolean accepted;
            if (p instanceof Prompt.PickMove m) {
                assertTrue(c.index() >= 0 && c.index() < m.moves().size());
                accepted = flow.move(m.moves().get(c.index()));
            } else if (p instanceof Prompt.Answer) {
                accepted = flow.answer(c.index());
            } else if (p instanceof Prompt.PickOpponent o) {
                assertTrue(c.index() >= 0 && c.index() < o.pieces().size());
                accepted = flow.pickOpponent(o.pieces().get(c.index()));
            } else {
                accepted = flow.roll();
            }
            assertTrue(accepted, "the flow refused a bot's pick: " + c);
            picks[0]++;
        });
        flow.begin();
        assertTrue(flow.game().isOver());
        assertTrue(picks[0] > 20);
    }
}
