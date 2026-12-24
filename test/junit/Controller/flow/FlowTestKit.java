package Controller.flow;

import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.PlayerColor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Helpers for the turn flow tests: tables, a stage that records beats, and simple players. */
final class FlowTestKit {

    private FlowTestKit() {
    }

    static TableSetup table(long seed, Difficulty difficulty, int players) {
        PlayerColor[] colors = {PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE, PlayerColor.RED};
        String[] names = {"Noa", "Omer", "Lior", "Yael"};
        List<TableSetup.Seat> seats = new ArrayList<>();
        for (int i = 0; i < players; i++) {
            seats.add(new TableSetup.Seat(names[i], colors[i]));
        }
        return new TableSetup(seed, difficulty, seats, BuiltInQuestions.all());
    }

    /** A stage that records every beat and prompt and finishes each beat at once. */
    static final class RecordingStage implements Stage {
        final List<Beat> beats = new ArrayList<>();
        final List<Prompt> prompts = new ArrayList<>();

        @Override
        public void play(Beat beat, Runnable done) {
            beats.add(beat);
            done.run();
        }

        @Override
        public void await(Prompt prompt) {
            prompts.add(prompt);
        }
    }

    /**
     * Plays the whole game through the flow with a seeded simple player: it always rolls, picks a seeded move,
     * answers at random and picks a seeded opponent piece.
     */
    static TurnFlow playOut(TableSetup table, Stage stage, long policySeed) {
        Game game = table.newGame(Recording.FIXED_CLOCK);
        TurnFlow flow = new TurnFlow(game, new Recording(table), stage);
        Random policy = new Random(policySeed);
        flow.watchPrompts(p -> answer(flow, p, policy));
        flow.begin();
        return flow;
    }

    static void answer(TurnFlow flow, Prompt p, Random policy) {
        if (p instanceof Prompt.Roll) {
            flow.roll();
        } else if (p instanceof Prompt.PickMove m) {
            flow.move(m.moves().get(policy.nextInt(m.moves().size())));
        } else if (p instanceof Prompt.Answer) {
            flow.answer(policy.nextInt(4));
        } else if (p instanceof Prompt.PickOpponent o) {
            flow.pickOpponent(o.pieces().get(policy.nextInt(o.pieces().size())));
        }
    }

    /** Where every piece is, as text, to compare two games. */
    static String positions(Game game) {
        StringBuilder sb = new StringBuilder();
        game.getPlayers().forEach(pl -> pl.getPieces().forEach(pc ->
                sb.append(pc.getColor()).append(pc.getNumber()).append(':').append(pc.getState())
                        .append(pc.getSteps()).append(' ')));
        sb.append("| standings ").append(game.getStandings());
        sb.append(" | current ").append(game.isOver() ? "-" : game.getCurrentPlayer().getName());
        return sb.toString();
    }
}
