package Controller.skybound;

import View.skybound.app.ViewSettings;
import View.skybound.art.ArtKit;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Properties;
import java.util.function.Function;

/** Keeps the display settings between runs, in a small properties file next to the history. */
final class SettingsStore {

    private final Path file;

    SettingsStore(Path file) {
        this.file = file;
    }

    ViewSettings load() {
        ViewSettings d = ViewSettings.defaults();
        if (!Files.isRegularFile(file)) {
            return d;
        }
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException | RuntimeException e) {
            return d; // a file that can't be read falls back to the defaults
        }
        return new ViewSettings(
                read(p, "mode", ArtKit.Mode::valueOf, d.mode()),
                read(p, "quality", ArtKit.Quality::valueOf, d.quality()),
                flag(p, "reducedMotion", false),
                flag(p, "colorBlind", false),
                flag(p, "highContrast", false),
                between(1, 3, read(p, "speed", Double::valueOf, 1.0), 1),
                between(0.9, 1.4, read(p, "uiScale", Double::valueOf, 1.0), 1),
                flag(p, "sound", true),
                flag(p, "opening", true),
                flag(p, "solid", true),
                flag(p, "fullScreen", true),
                new ViewSettings.More(oneOf(List.of("en", "he", "ar"), read(p, "language", String::strip, "en")),
                        oneOf(List.of(0, 30, 60), read(p, "turnSeconds", Integer::valueOf, 0)),
                        flag(p, "readAloud", false),
                        flag(p, "tips", true),
                        flag(p, "music", false),
                        flag(p, "hearChat", true),
                        flag(p, "scenes", true),
                        flag(p, "onePress", true)));
    }

    /** One setting; a missing or damaged value costs only that setting. */
    private static <T> T read(Properties p, String name, Function<String, T> parse, T otherwise) {
        String v = p.getProperty(name);
        if (v == null) {
            return otherwise;
        }
        try {
            return parse.apply(v.strip());
        } catch (IllegalArgumentException e) {
            return otherwise;
        }
    }

    private static boolean flag(Properties p, String name, boolean otherwise) {
        return read(p, name, v -> v.equalsIgnoreCase("true") || !v.equalsIgnoreCase("false") && otherwise, otherwise);
    }

    /** A speed of 0 or a tiny interface would leave a game nobody can play. */
    private static double between(double least, double most, double v, double otherwise) {
        return v >= least && v <= most ? v : otherwise;
    }

    /** The first choice is the usual one. */
    private static <T> T oneOf(List<T> choices, T v) {
        return choices.contains(v) ? v : choices.get(0);
    }

    void save(ViewSettings s) {
        Properties p = new Properties();
        p.setProperty("mode", s.mode().name());
        p.setProperty("quality", s.quality().name());
        p.setProperty("reducedMotion", Boolean.toString(s.reducedMotion()));
        p.setProperty("colorBlind", Boolean.toString(s.colorBlind()));
        p.setProperty("highContrast", Boolean.toString(s.highContrast()));
        p.setProperty("speed", Double.toString(s.speed()));
        p.setProperty("uiScale", Double.toString(s.uiScale()));
        p.setProperty("sound", Boolean.toString(s.sound()));
        p.setProperty("opening", Boolean.toString(s.opening()));
        p.setProperty("solid", Boolean.toString(s.solid()));
        p.setProperty("fullScreen", Boolean.toString(s.fullScreen()));
        p.setProperty("language", s.more().language());
        p.setProperty("turnSeconds", Integer.toString(s.more().turnSeconds()));
        p.setProperty("readAloud", Boolean.toString(s.more().readAloud()));
        p.setProperty("tips", Boolean.toString(s.more().tips()));
        p.setProperty("music", Boolean.toString(s.more().music()));
        p.setProperty("hearChat", Boolean.toString(s.more().hearChat()));
        p.setProperty("scenes", Boolean.toString(s.more().scenes()));
        p.setProperty("onePress", Boolean.toString(s.more().onePress()));
        // a new file first and then swapped in, so a crash can't leave half a file
        Path next = file.resolveSibling(file.getFileName() + ".new");
        try {
            try (Writer w = Files.newBufferedWriter(next, StandardCharsets.UTF_8)) {
                p.store(w, "HAWK Skybound display settings");
            }
            HeldFile.patiently(() -> Files.move(next, file, StandardCopyOption.REPLACE_EXISTING));
        } catch (IOException ignored) {
            // settings are a convenience; the game runs without them
        }
    }
}
