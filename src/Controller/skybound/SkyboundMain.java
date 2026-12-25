package Controller.skybound;

import java.util.Arrays;
import javax.swing.JOptionPane;

/**
 * Starts the game. {@code --classic} opens the original Swing screens; anything else (or {@code --skybound}) opens
 * the Skybound screens. The rules are the same model either way. JavaFX for Windows is inside the jar; where it isn't
 * there or is for another system, the game says so and opens the original screens.
 */
public final class SkyboundMain {

    private SkyboundMain() {
    }

    public static void main(String[] args) {
        if (Arrays.asList(args).contains("--classic")) {
            Controller.Main.main(args);
            return;
        }
        String missing = whyNotSkybound(hasJavaFx(), hasWindowsPart());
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
    static String whyNotSkybound(boolean javaFx, boolean forThisSystem) {
        if (javaFx && forThisSystem) {
            return null;
        }
        return (javaFx ? "The 3D screens in this file are for Windows." : "The 3D screens need JavaFX, and it isn't here.")
                + "\nThe classic screens open instead, with the same rules.";
    }

    /** Whether JavaFX can draw here: the jar has its Windows part, and a JavaFX from elsewhere brings its own. */
    private static boolean hasWindowsPart() {
        return System.getProperty("os.name", "").startsWith("Windows")
                || SkyboundMain.class.getResource("/glass.dll") == null;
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
