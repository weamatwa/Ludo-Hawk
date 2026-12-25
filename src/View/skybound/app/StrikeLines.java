package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.rider.Rider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * What a rider says when it captures. The peacock is vain, the hoopoe witty, the kingfisher precise and the cardinal
 * fiery; each speaks of itself and never of the other player, so nobody is laughed at.
 */
public final class StrikeLines {

    /** The longest line, so that it always fits in the band. */
    static final int LONGEST = 32;

    private StrikeLines() {
    }

    /** Everything {@code rider} can say. */
    static List<String> all(Rider rider) {
        return switch (rider) {
            case PEACOCK -> List.of("Please admire my entrance.", "Elegance always finds a way.",
                    "My feathers stay perfect.", "This square suits me well.", "I do this with style.",
                    "Beauty is never in a hurry.");
            case HOOPOE -> List.of("Knock knock, it is only me.", "I believe this seat is mine.",
                    "Surprise is my best trick.", "You blinked and I landed.", "I took a small shortcut.",
                    "My crest told me to do it.");
            case KINGFISHER -> List.of("One dive is enough.", "I wait, and then I dive.", "I measured that twice.",
                    "Patience makes a clean dive.", "I never miss the moment.", "That went exactly as planned.");
            case CARDINAL -> List.of("Red never backs down.", "I answer every challenge.",
                    "I fly straight through fire.", "My heart beats like a drum.", "Make way for the red wing.",
                    "The sky burns red today.");
        };
    }

    /**
     * A line for a capture. A bird says all six in an order of its own before it says one again, so two captures in a
     * row never sound the same.
     *
     * @param captureNumber which capture of this player it is in this game: 1, 2, 3...
     * @param seed the same for the whole game; another seed gives another order
     */
    public static String of(PlayerColor by, int captureNumber, long seed) {
        Rider rider = Rider.of(by);
        List<String> order = new ArrayList<>(all(rider));
        Collections.shuffle(order, new Random(seed * 31 + rider.ordinal()));
        return order.get(Math.floorMod(captureNumber, order.size()));
    }
}
