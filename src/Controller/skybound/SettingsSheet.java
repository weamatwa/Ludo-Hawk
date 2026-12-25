package Controller.skybound;

import View.skybound.app.SkyboundShell;
import View.skybound.app.Ui;
import View.skybound.app.ViewSettings;
import View.skybound.art.ArtKit;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

import java.util.function.Consumer;

/** The settings sheet. Every change applies at once and is kept for the next run. */
final class SettingsSheet {

    private SettingsSheet() {
    }

    static void show(SkyboundShell shell, ViewSettings start, Consumer<ViewSettings> apply) {
        ViewSettings[] s = {start};
        GridPane g = SkyboundApp.grid();
        int[] row = {0};
        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            g.getChildren().clear();
            row[0] = 0;
            add(g, row, "Language", choice(new String[]{"English", "עברית", "العربية"}, LANGUAGES.indexOf(s[0].more().language()), i -> {
                s[0] = s[0].withLanguage(LANGUAGES.get(i));
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            section(g, row, "Look");
            add(g, row, "Theme", choice(new String[]{"Day", "Night"}, s[0].mode().ordinal(), i -> {
                s[0] = s[0].withMode(ArtKit.Mode.values()[i]);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            add(g, row, "Graphics", choice(new String[]{"Low", "High"}, s[0].quality().ordinal(), i -> {
                s[0] = s[0].withQuality(ArtKit.Quality.values()[i]);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            add(g, row, "Board", choice(new String[]{"Flat", "3D"}, s[0].solid() ? 1 : 0, i -> {
                s[0] = s[0].withSolid(i == 1);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            add(g, row, "Full screen", toggle(s[0].fullScreen(), v -> {
                s[0] = s[0].withFullScreen(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            section(g, row, "Playing");
            add(g, row, "Game speed", choice(new String[]{"×1", "×2", "×3"}, s[0].times() - 1, i -> {
                s[0] = s[0].withSpeed(i + 1);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            add(g, row, "Turn clock", choice(new String[]{"Off", "30 s", "60 s"}, s[0].more().turnSeconds() / 30, i -> {
                s[0] = s[0].withTurnSeconds(i * 30);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            add(g, row, "Move with one press", toggle(s[0].more().onePress(), v -> {
                s[0] = s[0].withOnePress(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            add(g, row, "Short scenes", toggle(s[0].more().scenes(), v -> {
                s[0] = s[0].withScenes(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            add(g, row, "First-time tips", toggle(s[0].more().tips(), v -> {
                s[0] = s[0].withTips(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            section(g, row, "Reading and seeing");
            if (Reader.isPossible()) {
                add(g, row, "Read questions aloud", toggle(s[0].more().readAloud(), v -> {
                s[0] = s[0].withReadAloud(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
                add(g, row, "Read chat aloud", toggle(s[0].more().hearChat(), v -> {
                s[0] = s[0].withHearChat(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            }
            add(g, row, "Reduced motion", toggle(s[0].reducedMotion(), v -> {
                s[0] = s[0].withReducedMotion(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            add(g, row, "Colour-blind marks", toggle(s[0].colorBlind(), v -> {
                s[0] = s[0].withColorBlind(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            add(g, row, "High-contrast text", toggle(s[0].highContrast(), v -> {
                s[0] = s[0].withHighContrast(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            int scale = s[0].uiScale() < 0.95 ? 0 : s[0].uiScale() < 1.1 ? 1 : s[0].uiScale() < 1.3 ? 2 : 3;
            add(g, row, "Interface size", choice(new String[]{"90%", "100%", "120%", "140%"}, scale, i -> {
                s[0] = s[0].withUiScale(new double[]{0.9, 1.0, 1.2, 1.4}[i]);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            section(g, row, "Sound");
            add(g, row, "Sound", toggle(s[0].sound(), v -> {
                s[0] = s[0].withSound(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            add(g, row, "Music", toggle(s[0].more().music(), v -> {
                s[0] = s[0].withMusic(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
            add(g, row, "Opening flight", toggle(s[0].opening(), v -> {
                s[0] = s[0].withOpening(v);
                apply.accept(s[0]);
                rebuild[0].run();
            }));
        };
        rebuild[0].run();
        Region[] sheet = new Region[1];
        sheet[0] = shell.sheet("Settings", new View.skybound.app.FitScroll(g, () -> shell.getHeight() - 210), Ui.button("Done", "primary", () -> shell.closeSheet(sheet[0])));
    }

    private static final java.util.List<String> LANGUAGES = java.util.List.of("en", "he", "ar");

    private static void section(GridPane g, int[] row, String name) {
        Label l = Ui.label(name, "h3");
        l.setPadding(new javafx.geometry.Insets(8, 0, 0, 0));
        g.add(l, 0, row[0]++, 2, 1);
    }

    private static void add(GridPane g, int[] row, String name, javafx.scene.Node control) {
        Label l = Ui.label(name, "muted");
        g.add(l, 0, row[0]);
        g.add(control, 1, row[0]);
        row[0]++;
    }

    private static HBox choice(String[] names, int on, Consumer<Integer> pick) {
        HBox h = new HBox(4);
        for (int i = 0; i < names.length; i++) {
            int index = i;
            Button b = Ui.button(names[i], "chip", () -> pick.accept(index));
            if (i == on) {
                b.getStyleClass().add("on");
            }
            h.getChildren().add(b);
        }
        return h;
    }

    private static HBox toggle(boolean on, Consumer<Boolean> set) {
        return choice(new String[]{"Off", "On"}, on ? 1 : 0, i -> set.accept(i == 1));
    }
}
