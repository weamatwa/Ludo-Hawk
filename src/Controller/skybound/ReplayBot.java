package Controller.skybound;

import Analysis.flock.Bot;
import Analysis.flock.Personality;
import Controller.flow.Prompt;
import Controller.record.Decision;
import Controller.record.Recording;
import Model.Move;
import Model.Piece;

/**
 * A seat that plays back a recording: for each prompt it picks exactly the decision that was made at that point. Used
 * by the replay theatre and the demo scenarios. It only ever picks from the prompt's own options, so a recording that
 * doesn't fit the game is caught at once instead of played wrongly.
 */
final class ReplayBot implements Bot {

    private final Recording script;
    private final int until;
    private final String title;

    /** Plays {@code script}'s decisions up to (not including) decision {@code until}. */
    ReplayBot(Recording script, int until, String title) {
        this.script = script;
        this.until = Math.min(until, script.size());
        this.title = title;
    }

    @Override
    public Personality personality() {
        return null;
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public boolean active(Recording recording) {
        return recording.size() < until;
    }

    @Override
    public Choice choose(Prompt prompt, Recording recording) {
        Decision next = script.decisions().get(recording.size());
        if (prompt instanceof Prompt.PickMove m && next instanceof Decision.MovePiece mp) {
            for (int i = 0; i < m.moves().size(); i++) {
                Move move = m.moves().get(i);
                if (move.piece().getColor() == mp.color() && move.piece().getNumber() == mp.number()
                        && move.from() == mp.from() && move.to() == mp.to()) {
                    return new Choice(prompt, i, "");
                }
            }
        } else if (prompt instanceof Prompt.Answer && next instanceof Decision.Answer a) {
            return new Choice(prompt, a.chosen(), "");
        } else if (prompt instanceof Prompt.PickOpponent o && next instanceof Decision.PickOpponent po) {
            for (int i = 0; i < o.pieces().size(); i++) {
                Piece p = o.pieces().get(i);
                if (p.getColor() == po.color() && p.getNumber() == po.number()) {
                    return new Choice(prompt, i, "");
                }
            }
        } else if (prompt instanceof Prompt.Roll && next instanceof Decision.Roll) {
            return new Choice(prompt, 0, "");
        }
        throw new IllegalStateException("the recording doesn't fit the game at decision " + recording.size());
    }
}
