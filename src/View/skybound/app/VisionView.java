package View.skybound.app;

import Model.Cell;
import Model.Piece;

import java.util.List;
import java.util.Map;

/**
 * What Hawk Vision shows on the board, already worked out by the controller. The board only draws it.
 *
 * @param reach where each of the current player's pieces can land this roll, with the exact chance
 * @param targets opponent pieces this roll can capture, with the exact chance
 * @param threats the current player's pieces in danger next turn, with the estimated chance
 * @param safe the safe squares
 * @param danger the current player's pieces that are in real danger, a part of {@code threats}
 * @param headline one plain sentence, for example "You can capture Lior."
 * @param exact the numbers behind it, shown only when asked for
 */
public record VisionView(List<Reach> reach, Map<Piece, String> targets, Map<Piece, String> threats, List<Cell> safe,
                         java.util.Set<Piece> danger, String headline, String exact) {

    /** What a landing square means for the player: its colour on the board. */
    public enum Tone { CAPTURE, DANGER, SAFE, PLAIN }

    /** One landing square: {@code piece} can reach {@code cell} with chance {@code label}. */
    public record Reach(Piece piece, Cell cell, String label, Tone tone) {
        public boolean captures() {
            return tone == Tone.CAPTURE;
        }
    }
}
