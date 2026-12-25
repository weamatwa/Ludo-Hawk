package Controller.skybound;

import java.util.Arrays;
import javax.swing.JOptionPane;

/**
 * Starts the game. {@code --classic} opens the original Swing screens; anything else (or {@code --skybound}) opens
 * the Skybound screens. The rules are the same model either way. Where the Skybound screens can't run, because JavaFX
 * isn't beside the jar or this Java is too old for it, the game says so and opens the original screens.
 */
public final class SkyboundMain {

    /** The first Java that runs the JavaFX in lib/javafx-sdk. */
    static final int JAVA_FOR_SKYBOUND = 21;

    private SkyboundMain() {
    }

    public static void main(String[] args) {
        if (Arrays.asList(args).contains("--classic")) {
            Controller.Main.main(args);
            return;
        }
        String missing = whyNotSkybound(Runtime.version().feature(), hasJavaFx());
        if (missing == null) {
            Skybound.launch(args);
            return;
        }
        System.err.println(missing);
        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            JOptionPane.showMessageDialog(null, missing, "HAWK", JOptionPane.INFORMATION_MESSAGE);
        }
        Controller.Main.main(new String[0]);
    }

    /** What keeps the Skybound screens from opening, in words for the player, or null when they can. */
    static String whyNotSkybound(int java, boolean javaFx) {
        if (java < JAVA_FOR_SKYBOUND) {
            return "The 3D screens need Java " + JAVA_FOR_SKYBOUND + " or newer, and this is Java " + java
                    + ".\nThe classic screens open instead, with the same rules.";
        }
        if (!javaFx) {
            return "The 3D screens need the folder lib\\javafx-sdk next to the game. Extract the whole zip."
                    + "\nThe classic screens open instead, with the same rules.";
        }
        return null;
    }

    private static boolean hasJavaFx() {
        try {
            for (String c : new String[]{"javafx.application.Application", "javafx.scene.control.Button",
                    "javafx.scene.media.AudioClip"}) {
                Class.forName(c, false, SkyboundMain.class.getClassLoader());
            }
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    /** Apart, so that the class above loads without JavaFX. */
    private static final class Skybound {
        static void launch(String[] args) {
            javafx.application.Application.launch(SkyboundApp.class, args);
        }
    }
}
