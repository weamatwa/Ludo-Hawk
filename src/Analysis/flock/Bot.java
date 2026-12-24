package Analysis.flock;

import Controller.flow.Prompt;
import Controller.record.Recording;

/**
 * A computer player (Strategy pattern). A bot never makes a move of its own: it picks one of the options the prompt
 * offers, which are the model's legal moves, answers or pieces. It works on copies of the game rebuilt from the
 * recording, so thinking can run off the screen's thread and can never change the live game.
 */
public interface Bot {

    /** The bird's name, shown at the table. */
    Personality personality();

    /**
     * What to do for {@code prompt}. The recording holds the game up to this prompt.
     *
     * @return the choice, with a short line explaining it
     */
    Choice choose(Prompt prompt, Recording recording);

    /**
     * Whether this bot plays the next decision of {@code recording}. A bird always does; a scripted seat (a replay, a
     * demo) hands the seat back to a person when its script ends.
     */
    default boolean active(Recording recording) {
        return true;
    }

    /** The name shown at the table. */
    default String title() {
        return personality().title();
    }

    /**
     * One pick: {@code index} is the option's position in the prompt's list (the move, the answer 0 to 3, or the
     * opponent piece), or 0 for a roll.
     */
    record Choice(Prompt prompt, int index, String line) { }

    /** The bot for {@code personality}, with its own seeded choices (it never draws from the game's dice). */
    static Bot of(Personality personality, long seed) {
        return switch (personality) {
            case HAWK -> new HawkBot(seed);
            default -> new FlockBot(personality, seed);
        };
    }
}
