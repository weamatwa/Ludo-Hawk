package View.skybound.app;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToLongFunction;

/** What the store screen works out before it draws anything: which button an item gets, and how it is read out. */
final class StoreShelf {

    /** What the player can do with an item. */
    enum Offer { SIGN_UP, BUY, TOO_FEW, EQUIP, TAKE_OFF }

    private StoreShelf() {
    }

    static Offer offer(StoreScreen.Card c, StoreScreen.State s) {
        if (s.isGuest()) {
            return Offer.SIGN_UP;
        }
        if (s.admin() || s.owned().contains(c.id())) {
            return s.equipped().contains(c.id()) ? Offer.TAKE_OFF : Offer.EQUIP;
        }
        return s.coins() >= c.price() ? Offer.BUY : Offer.TOO_FEW;
    }

    /** "1,250": the same digits and comma in every language. */
    static String number(int n) {
        return String.format(Locale.ROOT, "%,d", n);
    }

    /** The coins as they are shown; the administrator's never end. */
    static String coins(StoreScreen.State s) {
        return s.admin() ? "∞" : number(s.coins());
    }

    /** The word on an item: how it stands with this player, or nothing when it is not theirs. */
    static String standing(StoreScreen.Card c, StoreScreen.State s) {
        return switch (offer(c, s)) {
            case TAKE_OFF -> "Equipped";
            case EQUIP -> "Owned";
            default -> "";
        };
    }

    /** What a screen reader says for a card, in the language of the interface. */
    static String said(StoreScreen.Card c, StoreScreen.State s, boolean selected) {
        List<String> parts = new ArrayList<>(List.of(c.title(), number(c.price()) + " coins"));
        switch (offer(c, s)) {
            case TAKE_OFF -> parts.add("Equipped");
            case EQUIP -> parts.add("Owned");
            case TOO_FEW -> parts.add(missing(c, s));
            default -> { }
        }
        if (selected) {
            parts.add("Selected");
        }
        return String.join(", ", parts.stream().map(Words::t).toList());
    }

    static String missing(StoreScreen.Card c, StoreScreen.State s) {
        return "You need " + number(c.price() - s.coins()) + " more coins";
    }

    /** The end of an item's id, which says how it looks: "crown" of "symbol-crown". */
    static String word(StoreScreen.Card c) {
        return c.id().substring(c.id().indexOf('-') + 1);
    }

    /** "2 of 3 owned" for a set; nothing for a guest. */
    static String owned(List<StoreScreen.Card> all, String set, StoreScreen.State s) {
        List<StoreScreen.Card> in = all.stream().filter(c -> c.collection().equals(set)).toList();
        return s.isGuest() ? "" : in.stream().filter(c -> s.admin() || s.owned().contains(c.id())).count() + " of "
                + in.size() + " owned";
    }

    /** How many cards at most stand side by side; what is wide by nature gets only two. */
    static int across(StoreScreen.Kind kind) {
        return kind == null ? 3 : switch (kind) {
            case VICTORY, FRAME, TITLE, BOARD -> 2;
            default -> 3;
        };
    }

    /** The cards of a category; {@code null} is the sets, set by set, without the things that belong to none. */
    static List<StoreScreen.Card> in(List<StoreScreen.Card> all, StoreScreen.Kind kind) {
        if (kind != null) {
            return all.stream().filter(c -> c.kind() == kind).toList();
        }
        return all.stream().map(StoreScreen.Card::collection).filter(set -> !set.isEmpty()).distinct()
                .flatMap(set -> all.stream().filter(c -> c.collection().equals(set))).toList();
    }

    /**
     * Which card the arrow keys go to.
     *
     * @param at the middle of every card, in reading order
     * @param dx 1 to the next, -1 to the one before, or 0
     * @param dy 1 down, -1 up, or 0
     * @return the card's place, {@code from} when there is none that way
     */
    static int step(List<double[]> at, int from, int dx, int dy) {
        if (dy == 0) {
            return Math.max(0, Math.min(at.size() - 1, from + dx));
        }
        int best = from;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < at.size(); i++) {
            double down = (at.get(i)[1] - at.get(from)[1]) * dy;
            // the nearest row first, and in it the nearest card
            double far = down * 1000 + Math.abs(at.get(i)[0] - at.get(from)[0]);
            if (down > 1 && far < least) {
                least = far;
                best = i;
            }
        }
        return best;
    }

    /**
     * The card a screenful up or down, the last one that way when there is less.
     *
     * @param seen how much of the shelf is seen at once
     */
    static int page(List<double[]> at, int from, int dy, double seen) {
        int to = from;
        while (true) {
            int next = step(at, to, 0, dy);
            if (next == to || to != from && Math.abs(at.get(next)[1] - at.get(from)[1]) > seen) {
                return to;
            }
            to = next;
        }
    }

    /** How far to scroll so that {@code top} to {@code bottom} is seen; {@code y}, where it is, if it is already. */
    static double scrollTo(double top, double bottom, double y, double seen, double all) {
        double to = top < y ? top : bottom > y + seen ? Math.min(top, bottom - seen) : y;
        return Math.max(0, Math.min(Math.max(0, all - seen), to));
    }

    /** Things by name that are quick to have again. Beyond the limit those go first that nobody asked for longest. */
    static final class Kept<V> {
        private final Map<String, V> all = new LinkedHashMap<>(16, 0.75f, true);
        private final long limit;
        private final ToLongFunction<V> weight;
        private long total;

        Kept(long limit, ToLongFunction<V> weight) {
            this.limit = limit;
            this.weight = weight;
        }

        /** Null when it is not there (any more). */
        V get(String key) {
            return all.get(key);
        }

        void put(String key, V v) {
            V old = all.put(key, v);
            total += weight.applyAsLong(v) - (old == null ? 0 : weight.applyAsLong(old));
            for (Iterator<V> i = all.values().iterator(); total > limit && all.size() > 1;) {
                total -= weight.applyAsLong(i.next());
                i.remove();
            }
        }

        void clear() {
            all.clear();
            total = 0;
        }
    }
}
