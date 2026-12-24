package Analysis.store;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** What a player wears: at most one item of each kind. Also travels between computers, as one word. */
public record Loadout(Map<Item.Kind, Item> items) {

    public static final Loadout NONE = new Loadout(Map.of());

    public Loadout {
        Map<Item.Kind, Item> own = new EnumMap<>(Item.Kind.class);
        items.forEach((k, i) -> {
            if (i.kind() == k) {
                own.put(k, i);
            }
        });
        items = Collections.unmodifiableMap(own);
    }

    public boolean isNone() {
        return items.isEmpty();
    }

    /** The set of the worn item of this kind, or null for the plain look. */
    public Item.Collection of(Item.Kind kind) {
        Item i = items.get(kind);
        return i == null ? null : i.collection();
    }

    /** One word of a-z, '-' and ','; "-" when nothing is worn. */
    public String toWord() {
        return isNone() ? "-" : String.join(",", items.values().stream().map(Item::id).toList());
    }

    /** Reads a word from anywhere, also from a stranger: whatever isn't an item of the store is left out. Never throws. */
    public static Loadout parse(String word) {
        if (word == null || word.length() > 300) {
            return NONE;
        }
        Map<Item.Kind, Item> all = new EnumMap<>(Item.Kind.class);
        for (String id : word.split(",")) {
            Catalogue.find(id).ifPresent(i -> all.putIfAbsent(i.kind(), i));
        }
        return new Loadout(all);
    }
}
