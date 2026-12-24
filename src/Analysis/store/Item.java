package Analysis.store;

/**
 * One thing the store sells. It changes only how a player's things look, never how the game plays.
 *
 * @param id for example "frozen-pawns" or "symbol-crown"; the part after the first '-' is what the screens go by
 * @param collection the set it belongs to, or null
 * @param title its name in the store
 */
public record Item(String id, Kind kind, Collection collection, String title, int price) {

    /** What it changes. A player wears at most one item of each kind. */
    public enum Kind {
        PAWNS("Pawns"), DICE("Dice"), TRAIL("Trail"), SYMBOL("Symbol"), CAPTURE("Capture"), VICTORY("Victory"),
        FRAME("Frame"), TITLE("Title"), BOARD("Board");

        private final String title;

        Kind(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    /** Items that match each other. */
    public enum Collection {
        SKYBORN("Skyborn"), ROYAL("Royal Hawk"), FROZEN("Frozen Kingdom"), CELESTIAL("Celestial"),
        EMBER("Ember Phoenix"), EMERALD("Emerald Forest");

        private final String title;

        Collection(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    /** "crown" of "symbol-crown". */
    public String look() {
        return id.substring(id.indexOf('-') + 1);
    }
}
