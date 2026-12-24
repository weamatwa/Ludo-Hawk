package Controller.skybound;

import View.skybound.app.ViewSettings;
import View.skybound.art.ArtKit;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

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
            return new ViewSettings(
                    ArtKit.Mode.valueOf(p.getProperty("mode", d.mode().name())),
                    ArtKit.Quality.valueOf(p.getProperty("quality", d.quality().name())),
                    Boolean.parseBoolean(p.getProperty("reducedMotion", "false")),
                    Boolean.parseBoolean(p.getProperty("colorBlind", "false")),
                    Boolean.parseBoolean(p.getProperty("highContrast", "false")),
                    Double.parseDouble(p.getProperty("speed", "1")),
                    Double.parseDouble(p.getProperty("uiScale", "1")),
                    Boolean.parseBoolean(p.getProperty("sound", "true")),
                    Boolean.parseBoolean(p.getProperty("opening", "true")),
                    Boolean.parseBoolean(p.getProperty("solid", "true")),
                    Boolean.parseBoolean(p.getProperty("fullScreen", "true")),
                    new ViewSettings.More(p.getProperty("language", "en"),
                            Integer.parseInt(p.getProperty("turnSeconds", "0")),
                            Boolean.parseBoolean(p.getProperty("readAloud", "false")),
                            Boolean.parseBoolean(p.getProperty("tips", "true")),
                            Boolean.parseBoolean(p.getProperty("music", "false")),
                            Boolean.parseBoolean(p.getProperty("hearChat", "true"))));
        } catch (IOException | RuntimeException e) {
            return d; // a damaged settings file falls back to the defaults
        }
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
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            p.store(w, "HAWK Skybound display settings");
        } catch (IOException ignored) {
            // settings are a convenience; the game runs without them
        }
    }
}
