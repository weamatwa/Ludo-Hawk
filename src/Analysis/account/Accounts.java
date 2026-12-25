package Analysis.account;

import Analysis.league.Careers;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.Predicate;

/**
 * The players' accounts on this computer: a name and a password. Names are compared like the ranks compare them
 * ({@link Careers#key}) and kept as they were written.
 * <p>
 * Five wrong passwords in a row for one name block it for a minute, like the admin login. A name without an account
 * is treated exactly like one with an account: the same answer, the same work and the same wait, so signing in never
 * tells which names exist.
 * <p>
 * {@link #signUp}, {@link #signIn} and {@link #changePassword} take about 0.2 s each, so they belong on a background
 * thread; they run one at a time. The other methods never wait for them. Every password array given is cleared.
 */
public final class Accounts {

    public static final int MAX_NAME = 20;
    public static final int MIN_PASSWORD = 6;
    public static final int MAX_PASSWORD = 100;
    public static final int MAX_FAILURES = 5;
    public static final Duration LOCKOUT = Duration.ofSeconds(60);

    private static final String LINE = "account";

    /** Why it didn't work. */
    public enum Problem {
        NONE, NAME_EMPTY,
        /** More than {@link #MAX_NAME} characters. */
        NAME_LONG,
        NAME_TAKEN,
        /** Nobody can sign up with this name: it is the admin's, or it has control characters or damaged letters. */
        NAME_RESERVED,
        /** Fewer than {@link #MIN_PASSWORD} characters. */
        PASSWORD_SHORT,
        /** More than {@link #MAX_PASSWORD} characters. */
        PASSWORD_LONG,
        /** The name or the password is wrong; which one isn't said. */
        WRONG,
        /** Too many wrong passwords: see {@link #secondsLeft}. */
        WAIT,
        /** Only for the admin, whose password isn't checked here: it couldn't be checked now. */
        UNCHECKED
    }

    /** Not a record: a record's text would show what is in it. */
    private static final class Account {
        private final String written;
        private final PasswordHash hash;

        Account(String written, PasswordHash hash) {
            this.written = written;
            this.hash = hash;
        }
    }

    /** Wrong passwords in a row, and until when the name is blocked (null: it isn't). */
    private record Tries(int wrong, Instant until) { }

    private final Clock clock;
    private final int rounds;
    private final PasswordHash nobody;
    private final Map<String, Account> accounts = new ConcurrentSkipListMap<>();
    private final Map<String, Tries> tries = new ConcurrentHashMap<>();
    /** Held while a password is worked out, so tries made at the same time are all counted. */
    private final Object work = new Object();
    private int damaged;

    public Accounts() {
        this(Clock.systemUTC());
    }

    /** The tests move the clock by hand. */
    public Accounts(Clock clock) {
        this(clock, PasswordHash.ROUNDS);
    }

    /** Fewer rounds make the tests quick. */
    Accounts(Clock clock, int rounds) {
        this.clock = clock;
        this.rounds = rounds;
        this.nobody = PasswordHash.nobody(rounds);
    }

    /** Makes an account. {@code reserved} says which names can't be used, like the admin's. */
    public Problem signUp(String name, char[] password, Predicate<String> reserved) {
        try {
            String written = clean(name);
            Problem p = nameProblem(written);
            if (p == Problem.NONE) {
                p = reserved.test(written) ? Problem.NAME_RESERVED
                        : exists(written) ? Problem.NAME_TAKEN : passwordProblem(password);
            }
            if (p != Problem.NONE) {
                return p;
            }
            String key = Careers.key(written);
            synchronized (work) {
                if (accounts.containsKey(key)) {
                    return Problem.NAME_TAKEN;
                }
                accounts.put(key, new Account(written, PasswordHash.of(password, rounds)));
                tries.remove(key);
            }
            return Problem.NONE;
        } finally {
            wipe(password);
        }
    }

    /** NONE when the password is right; else NAME_EMPTY, WRONG or WAIT. An empty password isn't counted as a try. */
    public Problem signIn(String name, char[] password) {
        try {
            return check(name, password);
        } finally {
            wipe(password);
        }
    }

    /** Needs the old password, and a wrong one counts like a wrong sign-in. */
    public Problem changePassword(String name, char[] old, char[] next) {
        try {
            Problem p = passwordProblem(next);
            if (p != Problem.NONE) {
                return p;
            }
            synchronized (work) {
                p = check(name, old);
                if (p == Problem.NONE) {
                    accounts.put(Careers.key(name), new Account(written(name), PasswordHash.of(next, rounds)));
                }
                return p;
            }
        } finally {
            wipe(old);
            wipe(next);
        }
    }

    private Problem check(String name, char[] password) {
        String key = Careers.key(name);
        if (key.isEmpty()) {
            return Problem.NAME_EMPTY;
        }
        synchronized (work) {
            if (secondsLeft(key) > 0) {
                return Problem.WAIT;
            }
            if (password == null || password.length == 0) {
                return Problem.WRONG;
            }
            Account a = accounts.get(key);
            // no early way out for an unknown name: it has to take as long as a known one
            boolean right = (a == null ? nobody : a.hash).matches(password);
            if (right && a != null) {
                tries.remove(key);
                return Problem.NONE;
            }
            Tries before = tries.get(key);
            int wrong = 1 + (before == null || before.until() != null ? 0 : before.wrong());
            boolean block = wrong >= MAX_FAILURES;
            tries.put(key, new Tries(wrong, block ? clock.instant().plus(LOCKOUT) : null));
            return block ? Problem.WAIT : Problem.WRONG;
        }
    }

    /** How long this name is still blocked, in whole seconds; 0 when it isn't. */
    public long secondsLeft(String name) {
        Tries t = tries.get(Careers.key(name));
        if (t == null || t.until() == null) {
            return 0;
        }
        return Math.max(0, (Duration.between(clock.instant(), t.until()).toMillis() + 999) / 1000);
    }

    public boolean exists(String name) {
        return accounts.containsKey(Careers.key(name));
    }

    /** The name as its owner wrote it, or null when there is no such account. */
    public String written(String name) {
        Account a = accounts.get(Careers.key(name));
        return a == null ? null : a.written;
    }

    /** Everyone with an account, as written. */
    public List<String> names() {
        return accounts.values().stream().map(a -> a.written).toList();
    }

    /** Takes over accounts another window of the game has saved: its passwords are the newer ones. */
    public void take(Accounts saved) {
        synchronized (work) {
            accounts.putAll(saved.accounts);
        }
    }

    /** Fills in accounts that are missing here, like those of damaged lines. */
    public void fillFrom(Accounts older) {
        synchronized (work) {
            older.accounts.forEach(accounts::putIfAbsent);
        }
    }

    /** How many lines {@link #fromLines} couldn't use. */
    public int damaged() {
        return damaged;
    }

    /** One line for each account, for the accounts file only: it holds the hashes. */
    public List<String> toLines() {
        return accounts.values().stream().map(a -> LINE + " " + a.hash.toText() + " " + a.written).toList();
    }

    /** Reads the lines back. A damaged line, or a second one for the same name, is left out and counted. */
    public static Accounts fromLines(List<String> lines) {
        return fromLines(lines, new Accounts());
    }

    static Accounts fromLines(List<String> lines, Accounts into) {
        for (String line : lines) {
            if (line == null || line.isBlank()) {
                continue;
            }
            String[] f = line.split(" ", 3);
            PasswordHash hash = f.length == 3 && f[0].equals(LINE) ? PasswordHash.parse(f[1]) : null;
            String written = hash == null ? "" : clean(f[2]);
            if (hash == null || nameProblem(written) != Problem.NONE
                    || into.accounts.putIfAbsent(Careers.key(written), new Account(written, hash)) != null) {
                into.damaged++;
            }
        }
        return into;
    }

    /** Without spaces at the ends, and one space where there are several; other control characters stay. */
    private static String clean(String name) {
        return name == null ? "" : name.strip().replaceAll(" +", " ");
    }

    /** The game's own rules for a name ({@link Model.GameSetup#validate}, and 20 characters as in online rooms). */
    private static Problem nameProblem(String name) {
        if (name.isEmpty()) {
            return Problem.NAME_EMPTY;
        }
        if (name.length() > MAX_NAME) {
            return Problem.NAME_LONG;
        }
        // half a letter (a lone surrogate) can't be saved, and U+FFFD is what a damaged file gives
        boolean bad = name.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0xFFFD
                || c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE);
        return bad ? Problem.NAME_RESERVED : Problem.NONE;
    }

    private static Problem passwordProblem(char[] password) {
        int n = password == null ? 0 : password.length;
        return n < MIN_PASSWORD ? Problem.PASSWORD_SHORT : n > MAX_PASSWORD ? Problem.PASSWORD_LONG : Problem.NONE;
    }

    private static void wipe(char[] password) {
        if (password != null) {
            Arrays.fill(password, '\0');
        }
    }

    /** Never shows a name or a hash. */
    @Override
    public String toString() {
        return accounts.size() + " accounts";
    }
}
