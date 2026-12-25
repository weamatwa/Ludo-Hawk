package Controller.skybound;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;

/** One line of help the first time each thing comes up. Which ones were shown is kept in a small file. */
final class Tips {

    enum Tip {
        ROLL("Press Space or the Roll button. A 6 brings a piece out of the castle."),
        MOVE("Click a lit piece to see where it lands, and click it again to move."),
        PRESS("Click a lit piece to move it. Point at it first to see where it lands."),
        CAPTURE("You can capture: landing on a lone opponent sends it back to its castle."),
        SIX("A 6 gives you another roll. A third 6 in a row ends the turn."),
        HAWK("The hawk leans forward when a piece can be captured. Look where he looks."),
        QUESTION("A right answer moves your piece forward, a wrong one moves it back."),
        SEND_BACK("Click the opponent's piece that should go back."),
        VISION("Hawk Vision (V) shows chances and dangers on the board, three times a game.");

        final String text;

        Tip(String text) {
            this.text = text;
        }
    }

    private final Path file;
    private final Set<Tip> shown = EnumSet.noneOf(Tip.class);

    Tips(Path file) {
        this.file = file;
        try {
            if (Files.isRegularFile(file)) {
                for (String s : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    for (Tip t : Tip.values()) {
                        if (t.name().equals(s.strip())) {
                            shown.add(t);
                        }
                    }
                }
            }
        } catch (IOException ignored) {
            // then they are shown once more
        }
    }

    boolean isNew(Tip t) {
        return !shown.contains(t);
    }

    void shown(Tip t) {
        if (shown.add(t)) {
            save();
        }
    }

    /** All of them again, from the start. */
    void again() {
        shown.clear();
        save();
    }

    private void save() {
        try {
            Files.write(file, shown.stream().map(Enum::name).toList(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // a convenience only
        }
    }
}
