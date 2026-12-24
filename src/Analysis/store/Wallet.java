package Analysis.store;

import Analysis.league.Careers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The coins and store items of everyone who has played on this computer, by name (the same names as {@link Careers}:
 * capitals and extra spaces do not matter).
 * <p>
 * It also remembers which matches and which questions have already paid a player, so neither pays twice. That record
 * changes together with the coins and is kept in the same file.
 */
public final class Wallet {

    /** The most coins a player can have. */
    static final int MOST = 10_000_000;
    /** How many paid matches are remembered for each player, the newest. */
    static final int MATCHES = 500;
    /** How many matches or questions one line of the file holds, so a damaged line loses little. */
    private static final int PER_LINE = 20;
    private static final String HEADER = "HAWK-COINS 1";

    private static final class Account {
        int coins;
        final Set<String> owned = new LinkedHashSet<>();
        final Map<Item.Kind, Item> worn = new EnumMap<>(Item.Kind.class);
        final Set<String> questions = new TreeSet<>();
        /** The oldest first. */
        final Set<Long> matches = new LinkedHashSet<>();

        void remember(long match) {
            matches.add(match);
            if (matches.size() > MATCHES) {
                Iterator<Long> oldest = matches.iterator();
                oldest.next();
                oldest.remove();
            }
        }
    }

    private final Map<String, Account> accounts = new TreeMap<>();
    private int damaged;
    /** Whose coins were read. */
    private final Set<String> counted = new java.util.HashSet<>();

    public int coins(String name) {
        return look(name).coins;
    }

    /** The ids of everything {@code name} has bought, first bought first. */
    public Set<String> owned(String name) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(look(name).owned));
    }

    /** What {@code name} wears now. */
    public Loadout loadout(String name) {
        return new Loadout(look(name).worn);
    }

    /** Everyone with a wallet, in the form of {@link Careers#key}, in alphabetical order. */
    public List<String> names() {
        return List.copyOf(accounts.keySet());
    }

    /** Buys an item for {@code name}. False, and nothing changes: no such item, already owned, or too few coins. */
    public boolean buy(String name, String id) {
        Item item = Catalogue.find(id).orElse(null);
        Account a = look(name);
        if (item == null || a.owned.contains(id) || a.coins < item.price()) {
            return false;
        }
        a.coins -= item.price();
        a.owned.add(id);
        return true;
    }

    /** Puts on an item {@code name} owns, instead of the one of the same kind. */
    public boolean equip(String name, String id) {
        Item item = Catalogue.find(id).orElse(null);
        Account a = look(name);
        if (item == null || !a.owned.contains(id)) {
            return false;
        }
        a.worn.put(item.kind(), item);
        return true;
    }

    /** Goes back to the plain look of this kind. */
    public void takeOff(String name, Item.Kind kind) {
        look(name).worn.remove(kind);
    }

    /**
     * Pays {@code name} for a finished match, once.
     *
     * @param match the number of the whole match: for a knockout the seed of its first round
     * @param tally what the player did in the whole match
     * @param half whether the match pays half ({@link Earnings#isHalf})
     * @return what was paid, or null when this match has already paid this name, or the name is empty
     */
    public Receipt pay(String name, long match, Tally tally, boolean won, boolean hard, boolean half) {
        String key = Careers.key(name);
        if (key.isEmpty() || look(name).matches.contains(match)) {
            return null;
        }
        Account a = accounts.computeIfAbsent(key, k -> new Account());
        Set<String> fresh = new TreeSet<>();
        if (!tally.helped()) {
            tally.answered().stream().filter(Wallet::isQuestion).forEach(fresh::add);
            fresh.removeAll(a.questions);
        }
        Receipt r = Receipt.of(tally, fresh.size(), won, hard, half);
        a.remember(match);
        a.questions.addAll(fresh);
        a.coins = (int) Math.min(MOST, (long) a.coins + r.total());
        return r;
    }

    /** The wallet of {@code name}; an empty one that isn't kept when there is none, so looking adds nobody. */
    private Account look(String name) {
        Account a = accounts.get(Careers.key(name));
        return a == null ? new Account() : a;
    }

    private static boolean isQuestion(String key) {
        return key.matches("[0-9a-f]{12}");
    }

    /**
     * A first line that names the file, then for each player lines of a word, a value and the name: coins, owns, wears,
     * paid (matches, oldest first) and knows (questions that have paid).
     */
    public List<String> toLines() {
        List<String> out = new ArrayList<>();
        out.add(HEADER);
        accounts.forEach((name, a) -> {
            out.add("coins " + a.coins + " " + name);
            a.owned.forEach(id -> out.add("owns " + id + " " + name));
            a.worn.values().forEach(i -> out.add("wears " + i.id() + " " + name));
            addLines(out, "paid", a.matches, name);
            addLines(out, "knows", a.questions, name);
        });
        return out;
    }

    private static void addLines(List<String> out, String word, Collection<?> values, String name) {
        List<String> all = values.stream().map(String::valueOf).toList();
        for (int i = 0; i < all.size(); i += PER_LINE) {
            out.add(word + " " + String.join(",", all.subList(i, Math.min(all.size(), i + PER_LINE))) + " " + name);
        }
    }

    /** Reads the lines back; whatever is damaged is left out and counted, and the rest is kept. Never throws. */
    public static Wallet fromLines(List<String> lines) {
        Wallet w = new Wallet();
        List<String[]> wears = new ArrayList<>();
        for (String line : lines) {
            if (line == null || line.isBlank() || line.equals(HEADER)) {
                continue;
            }
            String[] f = line.split(" ", 3);
            if (f.length < 3 || Careers.key(f[2]).isEmpty()) {
                w.damaged++;
            } else if (f[0].equals("wears")) {
                wears.add(f); // after everything that is owned
            } else {
                w.read(f[0], f[1], Careers.key(f[2]));
            }
        }
        for (String[] f : wears) {
            if (!w.equip(f[2], f[1])) {
                w.damaged++;
            }
        }
        return w;
    }

    private void read(String word, String value, String key) {
        switch (word) {
            case "coins" -> {
                if (value.matches("\\d{1,18}")) {
                    counted.add(key);
                    account(key).coins = (int) Math.min(MOST, Long.parseLong(value));
                } else {
                    damaged++;
                }
            }
            case "owns" -> {
                if (Catalogue.find(value).isPresent()) {
                    account(key).owned.add(value);
                } else {
                    damaged++;
                }
            }
            case "paid" -> {
                for (String match : value.split(",")) {
                    try {
                        account(key).remember(Long.parseLong(match));
                    } catch (NumberFormatException e) {
                        damaged++;
                    }
                }
            }
            case "knows" -> {
                for (String question : value.split(",")) {
                    if (isQuestion(question)) {
                        account(key).questions.add(question);
                    } else {
                        damaged++;
                    }
                }
            }
            default -> damaged++;
        }
    }

    private Account account(String key) {
        return accounts.computeIfAbsent(key, k -> new Account());
    }

    /** Takes over from {@code backup} everyone whose coins were damaged or missing here. */
    public void fillFrom(Wallet backup) {
        if (backup != null) {
            backup.accounts.forEach((name, a) -> {
                if (!counted.contains(name)) {
                    accounts.put(name, a);
                }
            });
        }
    }

    /** How many things {@link #fromLines} had to leave out; 0 for a file that is in order. */
    public int damaged() {
        return damaged;
    }
}
