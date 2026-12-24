package Controller.skybound;

import java.util.Arrays;

/**
 * Starts the game. {@code --classic} opens the original Swing screens; anything else (or {@code --skybound}) opens
 * the Skybound screens. The rules are the same model either way.
 */
public final class SkyboundMain {

    private SkyboundMain() {
    }

    public static void main(String[] args) {
        if (Arrays.asList(args).contains("--classic")) {
            Controller.Main.main(args);
            return;
        }
        javafx.application.Application.launch(SkyboundApp.class, args);
    }
}
