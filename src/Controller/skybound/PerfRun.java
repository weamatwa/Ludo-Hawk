package Controller.skybound;

import Controller.record.Recording;
import Model.Difficulty;
import View.skybound.art.ArtKit;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.util.Duration;

/**
 * Measures frame times on this machine (started with {@code --perf}): a four-bird game on the Hard board plays at
 * normal speed for a while, and the frame statistics of each phase are printed. No screenshots are taken, so the
 * numbers are not disturbed.
 */
final class PerfRun {

    private PerfRun() {
    }

    static void run(SkyboundApp app, boolean low, boolean openingOnly) {
        if (Boolean.getBoolean("perf.flat")) {
            app.setSettings(app.settings().withSolid(false));
        }
        if (low) {
            app.setSettings(app.settings().withQuality(ArtKit.Quality.LOW));
        }
        Recording rec = DemoScenarios.play(DemoScenarios.table(99, Difficulty.HARD), 3);
        String[][] phases = {{"opening 1366 rise", "8.8"}, {"opening 1366 end", "6.6"},
                {"opening 1080p rise", "8.8"}, {"opening 1080p end", "6.6"}, {"menu 1366x768", "5"}, {"menu 1920x1080", "6"}, {"game 1366x768", "12"}, {"game 1920x1080", "12"},
                {"cam 1366", "8"}, {"cam 1920", "8"}};
        if (openingOnly) {
            // the opening twice in a full-size window: the second time everything is already loaded
            phases = new String[][]{phases[2], phases[3], phases[2], phases[3]};
        }
        if (Boolean.getBoolean("perf.cam")) {
            phases = new String[][]{{"cam 1920", "7"}, {"game 1920x1080", "8"}, {"cam 1920", "7"}, {"cam 1920", "7"}};
        }
        if (Boolean.getBoolean("perf.looks")) { // everyone wears a whole set
            phases = new String[][]{{"game 1366x768", "14"}, {"game 1920x1080", "14"}};
        }
        if (Boolean.getBoolean("perf.scenes")) { // needs -Dshots.draw=true, or no scene plays
            phases = new String[][]{{"scene draw 1366", "7"}, {"scene strike 1366", "6"}, {"scene podium 1366", "11"},
                {"scene draw 1920", "7"}, {"scene strike 1920", "6"}, {"scene podium 1920", "11"}};
        }
        app.loop().add(new CamMeter(app));
        step(app, rec, phases, 0);
    }

    /** Collects the frame times of every Hawk Cam flight and prints them when it is over. */
    private static final class CamMeter implements View.skybound.app.FrameLoop.Part {
        private final SkyboundApp app;
        private final java.util.List<Double> frames = new java.util.ArrayList<>();
        private long before;

        CamMeter(SkyboundApp app) {
            this.app = app;
        }

        @Override
        public void tick(double now, double dt) {
            long t = System.nanoTime();
            if (app.gameScreen() != null && (app.gameScreen().board().isCovered() || app.gameScreen().hasScene())) {
                frames.add((t - before) / 1e6);
            } else if (frames.size() > 1) {
                frames.remove(0); // the way to the first one is not a frame of the scene
                double[] ms = frames.stream().mapToDouble(d -> d).toArray();
                java.util.Arrays.sort(ms);
                double sum = java.util.Arrays.stream(ms).sum();
                System.out.printf("PERF %-18s %5.1f fps  avg %5.2f ms  p95 %5.2f ms  worst %6.2f ms%n",
                        (Boolean.getBoolean("perf.scenes") ? "only the scene " : "hawk cam ") + (int) app.window().getWidth(), 1000 * ms.length / sum, sum / ms.length,
                        ms[(int) (0.95 * (ms.length - 1))], ms[ms.length - 1]);
                frames.clear();
            }
            before = t;
        }
    }

    private static void step(SkyboundApp app, Recording rec, String[][] phases, int i) {
        if (i >= phases.length) {
            Platform.exit();
            System.exit(0);
            return;
        }
        String name = phases[i][0];
        if (name.startsWith("opening")) {
            boolean small = name.contains("1366");
            app.window().setWidth(small ? 1366 : 1920);
            app.window().setHeight(small ? 768 : 1080);
            if (name.endsWith("rise")) {
                app.opening().play(app.settings());
            }
        } else if (name.equals("menu 1366x768")) {
            app.window().setWidth(1366);
            app.window().setHeight(768);
        } else if (name.startsWith("game 1366")) {
            app.window().setWidth(1366);
            app.window().setHeight(768);
            app.startScripted(rec, 40, rec.size(), DemoScenarios.table(99, Difficulty.HARD).seats().stream()
                    .map(s -> "PERSON").toList(), true);
            if (Boolean.getBoolean("perf.looks")) {
                java.util.Map<Model.PlayerColor, View.skybound.art.Look> looks =
                        new java.util.EnumMap<>(Model.PlayerColor.class);
                for (Model.PlayerColor c : Model.PlayerColor.values()) {
                    var s = View.skybound.art.Look.Style.valueOf(
                            java.util.List.of("FROZEN", "CELESTIAL", "EMBER", "EMERALD").get(c.ordinal() % 4));
                    looks.put(c, new View.skybound.art.Look(s, s, s, "crown", "lightning", "phoenix", "gold",
                            "Sky Captain"));
                }
                app.gameScreen().setTheme(System.getProperty("perf.theme", "stars"));
                app.gameScreen().setLooks(looks);
            }
        } else if (name.startsWith("scene")) {
            app.window().setWidth(name.endsWith("1366") ? 1366 : 1920);
            app.window().setHeight(name.endsWith("1366") ? 768 : 1080);
            java.util.function.Function<String, DemoScenarios.Scenario> demo = wanted -> DemoDirector.scenarios()
                    .stream().filter(s -> s.name().equals(wanted)).findFirst().orElseThrow();
            if (name.contains("draw")) {
                app.startGame(new Recording(DemoScenarios.table(7, Difficulty.MEDIUM)),
                        java.util.List.of("PERSON", "PERSON", "PERSON", "PERSON"), 0);
            } else if (name.contains("strike")) {
                DemoDirector.launch(app, demo.apply("The Hawk Dive"));
            } else {
                DemoScenarios.Scenario win = demo.apply("Victory");
                app.startScripted(win.full(), win.full().size(), win.full().size(), DemoDirector.people(win), false);
                Victory.play(app, app.director().flow(), win.full().replay().getResult(), DemoDirector.people(win),
                        java.util.Map.of());
            }
        } else if (name.startsWith("cam")) {
            app.window().setWidth(name.endsWith("1366") ? 1366 : 1920);
            app.window().setHeight(name.endsWith("1366") ? 768 : 1080);
            DemoDirector.launch(app, DemoDirector.scenarios().stream()
                    .filter(s -> s.name().equals("The Hawk Cam")).findFirst().orElseThrow());
        } else {
            app.window().setWidth(1920);
            app.window().setHeight(1080);
        }
        PauseTransition warm = new PauseTransition(Duration.seconds(1.5));
        warm.setOnFinished(e -> {
            PauseTransition p = new PauseTransition(Duration.seconds(Double.parseDouble(phases[i][1]) - 1.5));
            p.setOnFinished(e2 -> {
                System.out.printf("PERF %-18s %5.1f fps  avg %5.2f ms  p95 %5.2f ms  worst %6.2f ms%n", name,
                        app.loop().fps(), app.loop().averageFrameMs(), app.loop().p95FrameMs(),
                        app.loop().worstFrameMs());
                step(app, rec, phases, i + 1);
            });
            p.play();
        });
        warm.play();
    }
}
