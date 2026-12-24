package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Analysis.HuntReport;
import Analysis.fork.Fork;
import Analysis.fork.ForkRun;
import Analysis.flock.Bot;
import Controller.flow.Beat;
import Controller.flow.FlowTestKitAccess;
import Controller.flow.Prompt;
import Controller.flow.Stage;
import Controller.flow.TurnFlow;
import Controller.record.Recording;
import Model.Difficulty;
import Model.Game;
import Model.GameEvent;
import Model.PlayerColor;
import Model.TurnPhase;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The Skybound parts keep MVC, the demo is repeatable, and replays and reports agree with the model. */
class SkyboundStructureTest {

    private static List<String> violations(String folder, Pattern forbidden) throws IOException {
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src", folder))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                int n = 0;
                for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                    n++;
                    String code = line.strip();
                    if (code.startsWith("*") || code.startsWith("//") || code.startsWith("/*")) {
                        continue;
                    }
                    if (forbidden.matcher(code).find()) {
                        found.add(f + ":" + n + "  " + code);
                    }
                }
            }
        }
        return found;
    }

    @Test
    @DisplayName("MVC in every subpackage: the model imports no screen or controller code, the Skybound view no "
            + "controller code, the analysis no screen code")
    void boundaries() throws IOException {
        assertEquals(List.of(), violations("Model", Pattern.compile("\\b(import|new)\\s+(View|Controller|Analysis|"
                + "javafx|javax\\.swing|java\\.awt)\\.")));
        assertEquals(List.of(), violations("View/skybound", Pattern.compile("\\bimport\\s+(Controller|Analysis)\\.")));
        assertEquals(List.of(), violations("Analysis", Pattern.compile("\\bimport\\s+(View|javafx|javax\\.swing)\\.")));
        assertEquals(List.of(), violations("Controller/flow", Pattern.compile("\\bimport\\s+(View|javafx|javax)\\.")));
        assertEquals(List.of(), violations("Controller/record", Pattern.compile("\\bimport\\s+(View|javafx|javax)\\.")));
    }

    @Test
    @DisplayName("the demo scenarios are found for every moment, and the same ones every time")
    void scenariosRepeatable() {
        List<DemoScenarios.Scenario> a = DemoScenarios.all();
        List<DemoScenarios.Scenario> b = DemoScenarios.all();
        assertEquals(11, a.size(), "capture, question, vision, six surprises, a revenge and a victory: " + a.stream()
                .map(DemoScenarios.Scenario::name).toList());
        for (int i = 0; i < a.size(); i++) {
            assertEquals(a.get(i).name(), b.get(i).name());
            assertEquals(a.get(i).startAt(), b.get(i).startAt());
            assertEquals(a.get(i).full().decisions(), b.get(i).full().decisions());
            assertTrue(a.get(i).until() >= a.get(i).startAt());
        }
    }

    @Test
    @DisplayName("a scenario's scripted turn really reaches its moment: the capture scenario captures")
    void scenarioReachesMoment() {
        DemoScenarios.Scenario capture = DemoScenarios.all().get(0);
        Game g = capture.full().prefix(capture.startAt()).replay();
        List<GameEvent.Type> seen = new ArrayList<>();
        g.addListener(e -> seen.add(e.type()));
        for (int i = capture.startAt(); i < capture.until(); i++) {
            capture.full().decisions().get(i).applyTo(g);
        }
        assertTrue(seen.contains(GameEvent.Type.PIECE_CAPTURED));
    }

    @Test
    @DisplayName("every scenario starts at a roll of a running game and its scripted turn reaches its moment; the "
            + "fork is a walk where a capture was possible")
    void scenariosValid() {
        List<DemoScenarios.Scenario> all = DemoScenarios.all();
        List<GameEvent.Type> moments = new ArrayList<>(Collections.nCopies(all.size(), GameEvent.Type.SURPRISE_DRAWN));
        moments.set(0, GameEvent.Type.PIECE_CAPTURED);
        moments.set(1, GameEvent.Type.QUESTION_ASKED);
        moments.set(2, null); // Hawk Vision only looks, nothing is played
        moments.set(all.size() - 2, GameEvent.Type.PIECE_CAPTURED);
        moments.set(all.size() - 1, GameEvent.Type.GAME_OVER);
        for (int i = 0; i < all.size(); i++) {
            DemoScenarios.Scenario s = all.get(i);
            Game g = s.full().prefix(s.startAt()).replay();
            assertFalse(g.isOver(), s.name());
            assertEquals(TurnPhase.ROLL, g.getPhase(), s.name());
            List<GameEvent.Type> seen = new ArrayList<>();
            g.addListener(e -> seen.add(e.type()));
            s.full().decisions().subList(s.startAt(), s.until()).forEach(d -> d.applyTo(g));
            assertTrue(moments.get(i) == null || seen.contains(moments.get(i)), s.name() + ": " + seen);
        }
        Recording victory = all.get(all.size() - 1).full();
        int at = DemoScenarios.missedCapture(victory);
        assertTrue(Fork.places(victory).contains(at), "a real choice: " + at);
        assertEquals(at, DemoScenarios.missedCapture(victory), "the same one every time");
        Fork fork = Fork.at(victory, at);
        assertEquals("Noa", fork.player(), "the menu names her");
        assertFalse(fork.options().get(0).text().startsWith("Take "));
        assertTrue(fork.options().stream().anyMatch(o -> o.text().startsWith("Take ")));
    }

    @Test
    @DisplayName("the replay seats play a recorded game back through the turn flow exactly")
    void replayBotsReproduce() {
        Recording full = DemoScenarios.play(DemoScenarios.table(5, Difficulty.HARD), 9);
        Game game = full.table().newGame(Recording.FIXED_CLOCK);
        Map<PlayerColor, Bot> bots = new EnumMap<>(PlayerColor.class);
        full.table().seats().forEach(s -> bots.put(s.color(), new ReplayBot(full, full.size(), "Replay")));
        TurnFlow flow = new TurnFlow(game, new Recording(full.table()), new Stage() {
            @Override
            public void play(Beat beat, Runnable done) {
                done.run();
            }

            @Override
            public void await(Prompt prompt) {
            }
        });
        flow.watchPrompts(p -> {
            if (p instanceof Prompt.Over) {
                return;
            }
            Bot.Choice c = bots.get(flow.game().getCurrentPlayer().getColor()).choose(p, flow.recording());
            if (p instanceof Prompt.Roll) {
                flow.roll();
            } else if (p instanceof Prompt.PickMove m) {
                flow.move(m.moves().get(c.index()));
            } else if (p instanceof Prompt.Answer) {
                flow.answer(c.index());
            } else if (p instanceof Prompt.PickOpponent o) {
                flow.pickOpponent(o.pieces().get(c.index()));
            }
        });
        flow.begin();
        assertEquals(full.decisions(), flow.recording().decisions());
        assertEquals(FlowTestKitAccess.positions(full.replay()), FlowTestKitAccess.positions(game));
    }

    @Test
    @DisplayName("the Hunt Report counts exactly the captures and answers the model reported")
    void huntReportMatchesEvents() {
        Recording rec = DemoScenarios.play(DemoScenarios.table(8, Difficulty.MEDIUM), 2);
        Game g = rec.table().newGame(Recording.FIXED_CLOCK);
        int[] captures = new int[4];
        int[] asked = new int[4];
        g.addListener(e -> {
            if (e.type() == GameEvent.Type.PIECE_CAPTURED) {
                captures[e.player().getColor().ordinal()]++;
            }
            if (e.type() == GameEvent.Type.QUESTION_ANSWERED) {
                asked[e.player().getColor().ordinal()]++;
            }
        });
        rec.decisions().forEach(d -> d.applyTo(g));
        HuntReport r = HuntReport.of(rec);
        for (HuntReport.Line l : r.lines().values()) {
            assertEquals(captures[l.color.ordinal()], l.captures, l.name);
            assertEquals(asked[l.color.ordinal()], l.asked, l.name);
            assertTrue(l.progress.size() == r.rolls());
            assertEquals(g.getPlayers().stream().filter(p -> p.getColor() == l.color).findFirst().get().getPlace(),
                    l.place);
        }
        assertTrue(r.turningPoint() >= 0);
    }

    @Test
    @DisplayName("the demo's fork is a real choice with a clear answer: taking the piece was better")
    void demoFork() throws InterruptedException {
        List<DemoScenarios.Scenario> all = DemoScenarios.all();
        Recording victory = all.get(all.size() - 1).full();
        Fork fork = Fork.at(victory, DemoScenarios.missedCapture(victory));
        try (ForkRun run = ForkRun.start(fork, 500)) {
            assertTrue(run.await(60_000));
            int best = run.odds().best();
            assertTrue(best > 0, "best option: " + best);
            assertTrue(fork.options().get(best).text().startsWith("Take "));
        }
    }

    @Test
    @DisplayName("Hawk Vision says one plain sentence; the exact fractions and the estimates (≈) stay behind the i")
    void visionLabels() {
        Recording rec = DemoScenarios.all().get(2).full();
        DemoScenarios.Scenario vision = DemoScenarios.all().get(2);
        Recording prefix = rec.prefix(vision.startAt());
        var report = Analysis.HawkVision.look(prefix, prefix.replay());
        var view = GameDirector.toView(report, c -> "Noa");
        assertTrue(view.exact().contains("exact"));
        assertTrue(view.exact().contains(report.captureChance().toString()));
        assertTrue(view.headline().startsWith("You can capture"), view.headline());
        assertTrue(view.headline().chars().noneMatch(Character::isDigit), "one plain sentence, no numbers");
        assertTrue(view.threats().keySet().containsAll(view.danger()));
        view.threats().values().forEach(t -> assertTrue(t.startsWith("≈")));
        assertTrue(!report.captureChance().isZero(), "the vision scenario has a capture chance to show");
    }
}
