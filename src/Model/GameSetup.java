package Model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What the players chose before the game starts, plus the rules for it (FR-01, FR-02).
 * The setup screen fills this in and shows whatever {@link #validate()} returns.
 */
public class GameSetup {

    public static final int MIN_PLAYERS = 2;
    public static final int MAX_PLAYERS = 4;
    public static final int MAX_NAME_LENGTH = 30;

    /** A problem with one field. {@code player} is the row index, or -1 for the whole form. */
    public record Problem(int player, Field field, String message) { }

    /** Which input the problem belongs to. */
    public enum Field { PLAYERS, DIFFICULTY, NAME, COLOR }

    private Difficulty difficulty = Difficulty.EASY;
    private final List<String> names = new ArrayList<>();
    private final List<PlayerColor> colors = new ArrayList<>();

    public void setDifficulty(Difficulty difficulty) {
        this.difficulty = difficulty;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public void addPlayer(String name, PlayerColor color) {
        names.add(name);
        colors.add(color);
    }

    public void clearPlayers() {
        names.clear();
        colors.clear();
    }

    public int playerCount() {
        return names.size();
    }

    /** Empty list means the game can start. */
    public List<Problem> validate() {
        List<Problem> problems = new ArrayList<>();
        if (difficulty == null) {
            problems.add(new Problem(-1, Field.DIFFICULTY, "Pick a difficulty."));
        }
        if (names.size() < MIN_PLAYERS || names.size() > MAX_PLAYERS) {
            problems.add(new Problem(-1, Field.PLAYERS, "A game needs 2 to 4 players."));
        }

        Set<String> seenNames = new HashSet<>();
        Set<PlayerColor> seenColors = new HashSet<>();
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i) == null ? "" : names.get(i).trim();
            if (name.isEmpty()) {
                problems.add(new Problem(i, Field.NAME, "Enter a name or nickname."));
            } else if (name.length() > MAX_NAME_LENGTH) {
                problems.add(new Problem(i, Field.NAME, "Keep the name to 30 characters or less."));
            } else if (!seenNames.add(name.toLowerCase(Locale.ROOT))) {
                problems.add(new Problem(i, Field.NAME, "Another player already has this name."));
            }

            PlayerColor color = colors.get(i);
            if (color == null) {
                problems.add(new Problem(i, Field.COLOR, "Pick a color."));
            } else if (!seenColors.add(color)) {
                problems.add(new Problem(i, Field.COLOR, "This color is taken, pick another one."));
            }
        }
        return problems;
    }

    /** Builds the game in entry order. Call only after validate() came back empty. */
    public Game createGame() {
        if (!validate().isEmpty()) {
            throw new IllegalStateException("setup has problems, check validate() first");
        }
        List<Player> players = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            players.add(new Player(Player.cleanName(names.get(i)), colors.get(i)));
        }
        return new Game(difficulty, players);
    }
}
