package Controller;

import Model.GameResult;
import Model.HistoryException;
import Model.HistoryFile;
import Model.HistoryRecord;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Saves finished games to the history file, each one once, and says how it went. */
public class HistoryController {

    /** What happened when a game was saved, ready to show on the results screen. */
    public record Saved(boolean ok, String message) { }

    private final HistoryFile file;
    private final Set<GameResult> saved = Collections.newSetFromMap(new IdentityHashMap<>());

    public HistoryController(HistoryFile file) {
        this.file = file;
    }

    public HistoryFile getFile() {
        return file;
    }

    /** Writes the game to the history (FR-40). Asking again for the same game doesn't add a second row. */
    public Saved save(GameResult result) {
        if (result == null) {
            return new Saved(false, "Only finished games are saved.");
        }
        if (saved.contains(result)) {
            return new Saved(true, "Already saved to history.");
        }
        try {
            HistoryRecord row = file.save(result);
            saved.add(result);
            return new Saved(true, "Saved to history as game " + row.gameId());
        } catch (HistoryException e) {
            return new Saved(false, e.getMessage());
        }
    }
}
