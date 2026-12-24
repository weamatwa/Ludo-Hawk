package Analysis.store;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Everything the store sells: the sets with dice, trail and pawns, and the single items. */
public final class Catalogue {

    public static final List<Item> ALL;

    static {
        List<Item> all = new ArrayList<>();
        for (Item.Collection c : Item.Collection.values()) {
            String set = c.name().toLowerCase(Locale.ROOT);
            all.add(new Item(set + "-dice", Item.Kind.DICE, c, c.title() + " Dice", 800));
            all.add(new Item(set + "-trail", Item.Kind.TRAIL, c, c.title() + " Trail", 1400));
            all.add(new Item(set + "-pawns", Item.Kind.PAWNS, c, c.title() + " Pawns", 2200));
        }
        add(all, Item.Kind.SYMBOL, "feather", "Feather", 500, "star", "Star", 500, "moon", "Moon", 500, "shield",
                "Shield", 500, "snowflake", "Snowflake", 600, "flame", "Flame", 600, "lightning", "Lightning", 600,
                "wings", "Wings", 800, "eye", "Hawk Eye", 900, "crown", "Crown", 1200);
        add(all, Item.Kind.CAPTURE, "feathers", "Feather Burst", 900, "ice", "Ice Shatter", 1000, "stars",
                "Star Burst", 1000, "embers", "Ember Blast", 1100, "lightning", "Lightning Strike", 1300);
        add(all, Item.Kind.VICTORY, "fireworks", "Fireworks", 1200, "feathers", "Golden Feathers", 1200, "aurora",
                "Northern Lights", 1500, "phoenix", "Rising Phoenix", 2000);
        add(all, Item.Kind.FRAME, "gold", "Golden Frame", 700, "ice", "Frost Frame", 600, "stars", "Star Frame", 600,
                "ember", "Ember Frame", 600, "leaves", "Leaf Frame", 600);
        add(all, Item.Kind.TITLE, "fledgling", "Fledgling", 200, "walker", "Cloud Walker", 300, "talon",
                "Sharp Talon", 400, "scholar", "Question Master", 500, "rider", "Storm Rider", 500, "captain",
                "Sky Captain", 700, "nest", "Keeper of the Nest", 900, "legend", "Legend of the Sky", 1500);
        add(all, Item.Kind.BOARD, "sunset", "Sunset Isles", 2500, "frost", "Frozen Peaks", 2500, "stars",
                "Starlit Isles", 3000);
        ALL = List.copyOf(all);
    }

    private Catalogue() {
    }

    /** Three things for each item: the end of its id, its title and its price. */
    private static void add(List<Item> all, Item.Kind kind, Object... what) {
        for (int i = 0; i < what.length; i += 3) {
            all.add(new Item(kind.name().toLowerCase(Locale.ROOT) + "-" + what[i], kind, null, (String) what[i + 1],
                    (Integer) what[i + 2]));
        }
    }

    public static Optional<Item> find(String id) {
        return ALL.stream().filter(i -> i.id().equals(id)).findFirst();
    }
}
