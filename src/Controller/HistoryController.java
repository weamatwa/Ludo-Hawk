package Controller;

import Model.GameResult;
import Model.HistoryException;
import Model.HistoryFile;
import Model.HistoryRecord;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.FileSystemException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Saves finished games to the history file, each one once, and says how it went. */
public class HistoryController {

    /**
     * What happened when a game was saved, ready to show on the results screen.
     * {@code file} is the full path of the history file, so players can find it.
     */
    public record Saved(boolean ok, String message, String file) { }

    private final HistoryFile file;
    private final Set<GameResult> saved = Collections.newSetFromMap(new IdentityHashMap<>());

    public HistoryController(HistoryFile file) {
        this.file = file;
    }

    public HistoryFile getFile() {
        return file;
    }

    /** Reads every saved game from the same file games are saved to (FR-41). */
    public HistoryFile.Loaded load() {
        return file.load();
    }

    /** Full path of the history file. */
    public String fullPath() {
        return file.getPath().toAbsolutePath().toString();
    }

    /**
     * Writes the game to the history (FR-40). Asking again for the same game doesn't add a second row. Saves run on a
     * background thread; synchronized so two of them never overlap (CR-9).
     */
    public synchronized Saved save(GameResult result) {
        String where = file.getPath().toAbsolutePath().toString();
        if (result == null) {
            return new Saved(false, "Only finished games are saved.", where);
        }
        if (saved.contains(result)) {
            return new Saved(true, "Already saved to history (" + shortName() + ")", where);
        }
        try {
            HistoryRecord row = file.save(result);
            saved.add(result);
            return new Saved(true, "Saved to history as game " + row.gameId() + " (" + shortName() + ")", where);
        } catch (HistoryException e) {
            return new Saved(false, withAdvice(e), where);
        }
    }

    /**
     * The message of a failed save, with what to do before pressing Retry (FR-42, NFR-08). When the file couldn't be
     * read or written, the usual causes are named as possibilities, since the system doesn't say which one it was.
     */
    private String withAdvice(HistoryException e) {
        Throwable cause = e.getCause();
        if (cause instanceof CharacterCodingException) {
            return e.getMessage() + " After saving it that way, press Retry.";
        }
        if (aboutTheFile(cause)) {
            String name = file.getPath().getFileName().toString();
            return e.getMessage() + " If " + name + " is open in another program, such as Excel, close it there. Check "
                    + "that " + name + " and " + name + ".bak aren't read-only, then press Retry.";
        }
        return e.getMessage();
    }

    /**
     * Whether reading or replacing history.csv or its backup failed. A folder that can't be written to is reported by
     * the file itself, with its own advice, so nothing is added then.
     */
    private boolean aboutTheFile(Throwable cause) {
        if (cause instanceof FileSystemException f) {
            Path target = file.getPath().toAbsolutePath().normalize();
            Path backup = target.resolveSibling(target.getFileName() + ".bak");
            for (String named : new String[] {f.getFile(), f.getOtherFile()}) {
                if (named != null) {
                    Path p = Path.of(named).toAbsolutePath().normalize();
                    if (p.equals(target) || p.equals(backup)) {
                        return true;
                    }
                }
            }
            return false;
        }
        return cause instanceof IOException || cause instanceof SecurityException;
    }

    /**
     * The file's folder and name, like "ludo-review\history.csv". The file sits next to the jar that was
     * started, so with more than one copy of the game this is how players tell which file got the game.
     */
    String shortName() {
        Path full = file.getPath().toAbsolutePath();
        Path folder = full.getParent() == null ? null : full.getParent().getFileName();
        return folder == null ? full.getFileName().toString() : folder.resolve(full.getFileName()).toString();
    }
}
