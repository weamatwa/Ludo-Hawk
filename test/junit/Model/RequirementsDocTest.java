package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** docs/REQUIREMENTS.md names only code and tests that exist, and leaves no requirement out. */
class RequirementsDocTest {

    private static final Path DOC = Path.of("docs", "REQUIREMENTS.md");
    private static final Pattern NAME = Pattern.compile("`([^`]+)`");

    private static Map<String, String> sources(String folder) throws IOException {
        Map<String, String> all = new HashMap<>();
        try (Stream<Path> files = Files.walk(Path.of(folder))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                all.merge(f.getFileName().toString().replace(".java", ""), Files.readString(f, StandardCharsets.UTF_8),
                        String::concat);
            }
        }
        return all;
    }

    @Test
    @DisplayName("every class, method and file named in the table exists")
    void namesExist() throws IOException {
        Map<String, String> code = sources("src");
        Map<String, String> tests = sources("test");
        List<String> gone = new ArrayList<>();
        int checked = 0;
        for (String line : Files.readAllLines(DOC, StandardCharsets.UTF_8)) {
            if (!line.startsWith("| ")) {
                continue;
            }
            String[] cells = line.split("\\|");
            for (int i = cells.length - 2; i < cells.length; i++) {
                for (Matcher m = NAME.matcher(cells[i]); m.find(); ) {
                    checked++;
                    if (!exists(m.group(1), i == cells.length - 1 ? tests : code)) {
                        gone.add(cells[1].strip() + ": " + m.group(1));
                    }
                }
            }
        }
        assertEquals(List.of(), gone);
        assertTrue(checked > 150, "only " + checked + " names were found");
    }

    /** A file or folder, an option of a script, {@code Class}, {@code Class.method} or {@code Class$Nested}. */
    private static boolean exists(String name, Map<String, String> sources) {
        if (name.startsWith("--")) {
            return true;
        }
        if (name.contains("/") || name.endsWith(".bat")) {
            return Files.exists(Path.of(name));
        }
        String[] part = name.split("[.$]");
        String text = sources.get(part[0]);
        return text != null && (part.length == 1 || Pattern.compile(name.contains("$")
                ? "class " + part[1] + "\\b" : "[\\w>\\]] " + part[1] + "\\(").matcher(text).find());
    }

    @Test
    @DisplayName("every requirement of the detailed table has a row, once")
    void complete() throws IOException {
        Pattern row = Pattern.compile("(?m)^\\| ((?:FR|NFR|CON|DATA)-\\d+) ");
        List<String> here = row.matcher(Files.readString(DOC)).results().map(r -> r.group(1)).toList();
        assertEquals(here.size(), new TreeSet<>(here).size(), "a requirement comes twice");
        assertEquals(new TreeSet<>(row.matcher(Files.readString(Path.of("docs", "testing", "T3.13_traceability.md")))
                .results().map(r -> r.group(1)).toList()), new TreeSet<>(here));
    }
}
