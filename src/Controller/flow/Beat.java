package Controller.flow;

import Model.AnswerResult;
import Model.Cell;
import Model.Difficulty;
import Model.DiceRoll;
import Model.GameEvent;
import Model.Piece;
import Model.Player;
import Model.Surprise;

import java.util.List;

/**
 * One thing the screen shows after the game changed: a roll, a walk, a capture and so on. The turn flow turns the
 * game's events into beats, in the order they happened, and hands them to the {@link Stage} one at a time. A beat only
 * describes what the model already decided; showing it can never change the game.
 */
public sealed interface Beat {

    /** The player the beat is about. */
    Player player();

    /** The dice settled on {@code roll}, the model's roll. */
    record Roll(Player player, DiceRoll roll, String dieName) implements Beat { }

    /**
     * A piece walks {@code path}, one cell after another, ending where the model put it. {@code fromCastle} is true
     * when it comes out of its castle onto its start square.
     */
    record Walk(Player player, Piece piece, List<Cell> path, GameEvent.MoveCause cause, boolean fromCastle)
            implements Beat {
        public Walk {
            path = List.copyOf(path);
        }
    }

    /**
     * {@code captured} was taken by {@code by} and is back in its castle (FR-18). {@code way} is how much of its way
     * home it had done, 0 to 1.
     */
    record Capture(Player player, Piece captured, Piece by, Cell at, double way) implements Beat { }

    /** How the answer went, and how far it moves the piece (FR-30, FR-31). */
    record Answer(Player player, Piece piece, AnswerResult result) implements Beat { }

    /** The bank has no question of this level, so the square asks nothing (FR-32). */
    record NoQuestion(Player player, Difficulty level) implements Beat { }

    /** A surprise square drew {@code surprise} (FR-33). {@code text} says what it does. */
    record SurpriseDrawn(Player player, Piece piece, Surprise surprise, String title, String text) implements Beat { }

    /** A surprise sent the player's own piece back to its castle. */
    record BackToCastle(Player player, Piece piece, Cell from) implements Beat { }

    /** A piece reached the finish. */
    record PieceHome(Player player, Piece piece, int homeCount) implements Beat { }

    /** The player's last piece got home and they took {@code place}. */
    record Finished(Player player, int place) implements Beat { }

    /** The turn moved to {@code player}. */
    record TurnChanged(Player player) implements Beat { }

    /**
     * A short message the table should read before play goes on, for example "No move, turn passes".
     *
     * @param block a piece of the double block the message is about, or null
     */
    record Notice(Player player, String text, Piece block) implements Beat {
        public Notice(Player player, String text) {
            this(player, text, null);
        }

        /** Whether it only says why the turn goes on to the next player. */
        public boolean passesTurn() {
            return text.endsWith("turn passes");
        }
    }
}
