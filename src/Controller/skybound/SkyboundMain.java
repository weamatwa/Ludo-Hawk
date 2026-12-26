package Controller.skybound;

import java.net.URL;
import java.util.Arrays;
import java.util.function.Function;
import javax.swing.JOptionPane;

/**
 * Starts the game. {@code --classic} opens the original Swing screens; anything else (or {@code --skybound}) opens
 * the Skybound screens. The rules are the same model either way. JavaFX for Windows, Linux and Mac is inside the jar;
 * where it isn't there, is for another system, or can't start, the game says so and opens the original screens.
 */
public final class SkyboundMain {

    private static final String CLASSIC = "\nThe classic screens open instead, with the same rules.";

    /** The library that opens windows, under the name it has on each system. */
    private static final String[] PARTS = {"/glass.dll", "/libglass.so", "/libglass.dylib"};

    /** Whether the Skybound screens came as far as opening their window. */
    private static volatile boolean begun;

    private SkyboundMain() {
    }

    /** The Skybound screens have started: what goes wrong from here on is not a missing part of this computer. */
    static void begin() {
        begun = true;
    }

    public static void main(String[] args) {
        if (Arrays.asList(args).contains("--classic")) {
            Controller.Main.main(args);
            return;
        }
        String missing = whyNotSkybound(hasJavaFx(), hasPart(SkyboundMain.class::getResource,
                System.mapLibraryName("glass"), System.getProperty("os.arch", "")));
        if (missing == null) {
            try {
                Skybound.launch(args);
                return;
            } catch (RuntimeException | LinkageError e) {
                if (begun) {
                    throw e;
                }
                e.printStackTrace(); // for whoever wants to know what is missing on this computer
                missing = "The 3D screens can't start on this computer." + CLASSIC;
            }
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
        return (javaFx ? "The 3D screens are for Windows, Linux and Mac computers, and this one is of another kind."
                : "The 3D screens need JavaFX, and it isn't here.") + CLASSIC;
    }

    /**
     * Whether JavaFX can draw on this computer. The jar has the parts for Intel and AMD processors, and for Apple's own.
     * A JavaFX from elsewhere has none of them here and brings its own.
     *
     * @param files     finds a file in the jar, or null
     * @param library   what the window library is called on this system
     * @param processor Java's name for the processor
     */
    static boolean hasPart(Function<String, URL> files, String library, String processor) {
        if (Arrays.stream(PARTS).allMatch(p -> files.apply(p) == null)) {
            return true;
        }
        boolean fits = processor.equals("amd64") || processor.equals("x86_64")
                || processor.equals("aarch64") && library.endsWith(".dylib");
        return fits && files.apply("/" + library) != null;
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
