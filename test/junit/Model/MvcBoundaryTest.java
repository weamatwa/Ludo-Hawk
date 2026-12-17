package Model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * CON-02 (SRS §3.4): the code is split by MVC, so the game rules and data stay apart from the screens and the
 * controllers. This reads the source files (the test scripts run from the project folder) and checks the direction of
 * every dependency: the model uses no screen code and no controller, and the views use no controller.
 */
@DisplayName("MVC boundaries in the source (CON-02)")
class MvcBoundaryTest {

    /** An import of a package, or a fully qualified use of Swing or AWT outside a comment. */
    private static Pattern uses(String... packages) {
        return Pattern.compile("^\\s*(import\\s+(static\\s+)?(" + String.join("|", packages) + ")\\.|(?!\\s*(\\*|//|/\\*)).*\\b("
                + String.join("|", packages) + ")\\.[A-Za-z])");
    }

    private static List<String> offending(String folder, Pattern forbidden) throws IOException {
        Path dir = Path.of("src", folder);
        assertTrue(Files.isDirectory(dir), "run the tests from the project folder: " + dir.toAbsolutePath() + " is missing");
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    if (forbidden.matcher(lines.get(i)).find()) {
                        found.add(file.getFileName() + ":" + (i + 1) + "  " + lines.get(i).strip());
                    }
                }
            }
        }
        return found;
    }

    @Test
    @DisplayName("the model uses no Swing, no AWT, no view and no controller")
    void modelStandsAlone() throws IOException {
        List<String> found = offending("Model", uses("javax\\.swing", "java\\.awt", "View", "Controller"));
        assertTrue(found.isEmpty(), "model code that depends on screens or controllers: " + found);
    }

    @Test
    @DisplayName("the views use no controller")
    void viewsDoNotUseControllers() throws IOException {
        List<String> found = offending("View", uses("Controller"));
        assertTrue(found.isEmpty(), "view code that depends on a controller: " + found);
    }

    @Test
    @DisplayName("the check itself finds a forbidden import and a fully qualified use, and ignores comments")
    void patternFindsWhatItShould() {
        Pattern p = uses("javax\\.swing", "java\\.awt", "View", "Controller");
        assertTrue(p.matcher("import javax.swing.JPanel;").find());
        assertTrue(p.matcher("import View.GamePanel;").find());
        assertTrue(p.matcher("        java.awt.Color c = null;").find());
        assertFalse(p.matcher(" * shown by {@link View.GamePanel}").find(), "a Javadoc line is not code");
        assertFalse(p.matcher("        // the View. draws it").find(), "a comment is not code");
        assertFalse(p.matcher("import java.util.List;").find(), "an import of another package is not the View");
    }
}
