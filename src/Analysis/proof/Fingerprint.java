package Analysis.proof;

import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.ScriptedRandom;
import Controller.record.TableSetup;
import Model.Game;
import Model.GameEvent;
import Model.Piece;
import Model.Player;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * A whole game as one short code: SHA-256 over every event the model reported, in order, and the place of every piece
 * after every decision. Two games with the same code went the same way, roll by roll and step by step.
 */
public final class Fingerprint {

    private final MessageDigest digest;

    private Fingerprint() {
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every Java has SHA-256
        }
    }

    /** Replays {@code recording} on a new game and returns its code, 64 hexadecimal digits. */
    public static String of(Recording recording) {
        Fingerprint f = new Fingerprint();
        Game game = recording.table().newGame(Recording.FIXED_CLOCK);
        game.addListener(f::read);
        for (Decision d : recording.decisions()) {
            d.applyTo(game);
            f.positions(game);
        }
        return HexFormat.of().withUpperCase().formatHex(f.digest.digest());
    }

    /**
     * The control: the same decisions with other dice. Returns how many of them could be carried out before one was no
     * longer possible, or the size of the recording if all were.
     */
    public static int breaksWithOtherDice(Recording recording) {
        TableSetup t = recording.table();
        Game game = t.newGame(Recording.FIXED_CLOCK, new ScriptedRandom(t.seed() + 1),
                new ScriptedRandom(TableSetup.surpriseSeed(t.seed() + 1)));
        for (int i = 0; i < recording.size(); i++) {
            try {
                recording.decisions().get(i).applyTo(game);
            } catch (IllegalStateException | IllegalArgumentException e) {
                return i;
            }
        }
        return recording.size();
    }

    private void read(GameEvent e) {
        add(e.type().name());
        add(e.player() == null ? "" : e.player().getColor().name());
        add(name(e.piece()));
        add(name(e.by()));
        add(e.roll() == null ? "" : e.roll().step() + "x" + e.roll().multiplier());
        add(e.move() == null ? "" : name(e.move().piece()) + e.move().from() + ">" + e.move().to());
        add(String.valueOf(e.cause()));
        add(e.question() == null ? "" : e.question().toString());
        add(e.answer() == null ? "" : String.valueOf(e.answer().correct()));
        add(String.valueOf(e.level()));
        add(String.valueOf(e.place()));
        add(String.valueOf(e.surprise()));
    }

    private void positions(Game game) {
        for (Player p : game.getPlayers()) {
            for (Piece piece : p.getPieces()) {
                add(name(piece) + (piece.isHome() ? "home" : piece.isOnBoard() ? "" + piece.getSteps() : "castle"));
            }
        }
    }

    private static String name(Piece p) {
        return p == null ? "" : p.getColor().name() + p.getNumber() + ":";
    }

    /** The separator keeps "ab" + "c" different from "a" + "bc". */
    private void add(String s) {
        digest.update(s.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
    }
}
