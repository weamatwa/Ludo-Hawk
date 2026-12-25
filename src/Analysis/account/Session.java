package Analysis.account;

import Analysis.league.Careers;
import Analysis.league.League;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Who is using the game now, and whose coins, ranks and trophies count. It only remembers what it is told: passwords
 * are checked before ({@link Accounts}, or the admin login). Used on the screen's thread only.
 */
public final class Session {

    public enum Kind {
        /** Nobody has chosen yet: the sign-in screen is showing. */
        NONE,
        /** Plays without coins, ranks or trophies; only finished games go to the history. */
        GUEST,
        PLAYER,
        /** Has everything, but earns and records nothing. */
        ADMIN
    }

    private Kind kind = Kind.NONE;
    private String name = "";
    private League shown;
    /** Others who signed in to their seat, by key; they stay until the program closes. */
    private final Map<String, String> others = new LinkedHashMap<>();

    public void guest() {
        become(Kind.GUEST, "");
    }

    public void player(String name) {
        become(Kind.PLAYER, name);
    }

    public void admin(String name) {
        become(Kind.ADMIN, name);
    }

    /** Back to nobody. The others at this computer stay signed in to their seats. */
    public void signOut() {
        become(Kind.NONE, "");
    }

    private void become(Kind kind, String name) {
        this.kind = kind;
        this.name = name;
        shown = null;
    }

    public Kind kind() {
        return kind;
    }

    /** The player's or the admin's name; empty for a guest and for nobody. */
    public String name() {
        return name;
    }

    /** Another account at this computer has signed in: it counts until the program closes. */
    public void unlock(String name) {
        if (!Careers.key(name).isEmpty()) {
            others.put(Careers.key(name), name);
        }
    }

    /** The accounts that count now, the player's own first. The admin isn't one of them. */
    public List<String> unlocked() {
        List<String> all = new ArrayList<>();
        if (kind == Kind.PLAYER) {
            all.add(name);
        }
        others.forEach((key, written) -> {
            if (kind != Kind.PLAYER || !key.equals(Careers.key(name))) {
                all.add(written);
            }
        });
        return all;
    }

    /**
     * Whether coins, ranks and trophies of this name count now: the player's own, and those of accounts that signed
     * in to their seat. Never a guest's or the admin's.
     */
    public boolean keeps(String name) {
        String key = Careers.key(name);
        return !key.isEmpty() && (others.containsKey(key) || kind == Kind.PLAYER && key.equals(Careers.key(this.name)));
    }

    /** Whether a finished game goes to the history: everybody's does, a guest's too, but never the admin's. */
    public boolean recordsGames() {
        return kind != Kind.ADMIN;
    }

    /** Whether the admin is signed in under this name. */
    public boolean isAdmin(String name) {
        String key = Careers.key(name);
        return kind == Kind.ADMIN && !key.isEmpty() && key.equals(Careers.key(this.name));
    }

    /** The league the admin has chosen to show, or null: the real one. It changes no real rank. */
    public League shownLeague() {
        return shown;
    }

    /** Only the admin can choose one, and it ends with the sign-out; null shows the real one again. */
    public void showLeague(League league) {
        shown = kind == Kind.ADMIN ? league : null;
    }
}
