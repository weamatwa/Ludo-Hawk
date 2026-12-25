package Controller.flow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.SaveFile;
import Controller.record.TableSetup;
import Model.Difficulty;
import Model.Game;
import Model.GameEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** A game saved in the middle of a turn, read back from the file and played on through the turn flow. */
class ResumeMidTurnTest {

    @TempDir
    Path dir;

    /** What a prompt asks, of whom and about which piece, as text. */
    private static String text(Prompt p) {
        if (p instanceof Prompt.Roll r) {
            return "roll " + r.player().getName() + " " + r.dice().multiplierName() + " " + r.hint();
        }
        if (p instanceof Prompt.PickMove m) {
            return "move " + m.player().getName() + " " + m.moves().stream().map(Decision.MovePiece::of).toList();
        }
        if (p instanceof Prompt.Answer a) {
            return "answer " + a.player().getName() + " " + a.piece().getColor() + a.piece().getNumber() + " "
                    + a.question();
        }
        if (p instanceof Prompt.PickOpponent o) {
            return "push " + o.player().getName() + " " + o.pieces().stream().map(Decision.PickOpponent::of).toList();
        }
        return "over " + ((Prompt.Over) p).result().standings().stream().map(x -> x.getName()).toList();
    }

    /** The recording as it comes back from a save file. */
    private Recording saved(Recording rec) throws IOException {
        Path file = dir.resolve("skybound_save.txt");
        List<String> who = rec.table().seats().stream().map(s -> "PERSON").toList();
        SaveFile.write(file, rec, who, 1000);
        return SaveFile.read(file).recording();
    }

    private static TurnFlow open(Recording rec, Stage stage) {
        return new TurnFlow(rec.replay(), new Recording(rec.table(), rec.decisions()), stage);
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("saved at prompts all along a whole game, the game asks the same player for the same thing again")
    void samePromptEverywhere(Difficulty level) throws IOException {
        TableSetup table = FlowTestKit.table(8, level, 4);
        Game game = table.newGame(Recording.FIXED_CLOCK);
        TurnFlow flow = new TurnFlow(game, new Recording(table), new FlowTestKit.RecordingStage());
        Random policy = new Random(8);
        List<String> prompts = new ArrayList<>();
        List<Integer> at = new ArrayList<>();
        flow.watchPrompts(p -> {
            prompts.add(text(p));
            at.add(flow.recording().size());
            FlowTestKit.answer(flow, p, policy);
        });
        flow.begin();
        assertTrue(prompts.size() > 100);
        for (int i = 0; i < prompts.size(); i += 7) {
            FlowTestKit.RecordingStage stage = new FlowTestKit.RecordingStage();
            open(saved(flow.recording().prefix(at.get(i))), stage).begin();
            assertEquals(1, stage.prompts.size());
            assertEquals(prompts.get(i), text(stage.prompts.get(0)), level + " after " + at.get(i) + " decisions");
        }
    }

    @Test
    @DisplayName("saved while the owner of a pushed piece has a question (D1): the same owner is asked again, and the "
            + "rest of the game is the one that was not interrupted")
    void pushedPieceQuestion() throws IOException {
        int found = 0;
        int pusherRollsAgain = 0;
        // pushed pieces are rare, so games are played until enough of them were seen
        for (long seed = 1; seed <= 200 && (found < 8 || pusherRollsAgain == 0); seed++) {
            for (Difficulty level : List.of(Difficulty.MEDIUM, Difficulty.HARD)) {
                Recording whole = FlowTestKit.playOut(FlowTestKit.table(seed, level, 4),
                        new FlowTestKit.RecordingStage(), seed).recording();
                int at = firstPushedQuestion(whole);
                if (at < 0) {
                    continue;
                }
                found++;
                String name = level + " seed " + seed + " after " + at + " decisions";
                Recording back = saved(whole.prefix(at));
                FlowTestKit.RecordingStage stage = new FlowTestKit.RecordingStage();
                TurnFlow flow = open(back, stage);
                Game game = flow.game();
                flow.begin();
                Prompt.Answer asked = (Prompt.Answer) stage.prompts.get(0);
                assertEquals(game.getActingPlayer(), asked.player(), name);
                assertEquals(asked.player().getColor(), asked.piece().getColor(), name + ": the owner is asked");
                assertTrue(asked.player() != game.getCurrentPlayer(), name + ": the turn is still the pusher's");

                String pusher = game.getCurrentPlayer().getName();
                List<GameEvent.Type> resumedEvents = new ArrayList<>();
                game.addListener(e -> resumedEvents.add(e.type()));
                Game straight = whole.replay(at);
                List<GameEvent.Type> straightEvents = new ArrayList<>();
                straight.addListener(e -> straightEvents.add(e.type()));
                List<Decision> rest = whole.decisions().subList(at, whole.size());
                for (Decision d : rest) {
                    if (!(d instanceof Decision.TakeSurprise)) { // the flow takes these by itself
                        assertTrue(flow.play(d), name + ": " + d + " did not fit the resumed game");
                    }
                    d.applyTo(straight);
                }
                if (rest.size() > 1 && rest.get(1) instanceof Decision.Roll
                        && whole.replay(at + 1).getCurrentPlayer().getName().equals(pusher)) {
                    pusherRollsAgain++;
                }
                assertEquals(straightEvents, resumedEvents, name);
                assertEquals(whole.decisions(), flow.recording().decisions(), name);
                assertEquals(FlowTestKit.positions(whole.replay()), FlowTestKit.positions(game), name);
            }
        }
        assertTrue(found >= 8, "only " + found + " games had a pushed piece on a question square");
        assertTrue(pusherRollsAgain > 0, "in no game did the player who pushed the piece still have a roll for a 6");
    }

    /** How many decisions were made when a pushed piece's owner was first asked a question, or -1. */
    private static int firstPushedQuestion(Recording rec) {
        Game g = rec.table().newGame(Recording.FIXED_CLOCK);
        for (int i = 0; i < rec.size(); i++) {
            if (g.getPendingQuestion() != null && g.getActingPlayer() != g.getCurrentPlayer()) {
                return i;
            }
            rec.decisions().get(i).applyTo(g);
        }
        return -1;
    }
}
