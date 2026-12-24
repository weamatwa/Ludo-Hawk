package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Analysis.HuntReport;
import Controller.record.Decision;
import Controller.record.Recording;
import Model.Difficulty;
import Model.Game;
import Model.GameEvent;
import View.skybound.app.ChronicleView;
import View.skybound.app.RibbonPath;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The Sky Chronicle shows the Hunt Report's own numbers, and every moment leads to its place in the recording. */
class SkyChronicleTest {

    private static final Recording GAME = DemoScenarios.play(DemoScenarios.table(8, Difficulty.HARD), 2);
    private static final HuntReport REPORT = HuntReport.of(GAME);

    @Test
    @DisplayName("every point of every ribbon is the Hunt Report's value after that roll")
    void ribbonsMatchReport() {
        List<ChronicleView.Flight> flights = SkyChronicle.flights(REPORT);
        assertEquals(REPORT.lines().size(), flights.size());
        for (ChronicleView.Flight f : flights) {
            HuntReport.Line line = REPORT.lines().get(f.color());
            assertEquals(line.name, f.name());
            assertEquals(line.place, f.place());
            RibbonPath path = new RibbonPath(f.progress(), flights.size() * 2, REPORT.turningPoint());
            assertTrue(path.knots().size() > 50);
            for (RibbonPath.Knot k : path.knots()) {
                assertEquals(line.progress.get(k.roll()), k.value());
                assertEquals(-RibbonPath.HEIGHT * line.progress.get(k.roll()), path.y(k.roll()), 1e-9);
            }
        }
    }

    @Test
    @DisplayName("every capture mark names a decision that really captures that player's piece, and none is missing")
    void capturesAreReal() {
        List<HuntReport.Moment> captures = REPORT.moments().stream()
                .filter(m -> m.kind() == HuntReport.Kind.CAPTURE).toList();
        List<String> marked = new ArrayList<>();
        captures.forEach(m -> marked.add(m.decision() + " " + m.color() + " " + m.about()));
        List<String> real = new ArrayList<>();
        Game g = GAME.table().newGame(Recording.FIXED_CLOCK);
        int[] at = {0};
        g.addListener(e -> {
            if (e.type() == GameEvent.Type.PIECE_CAPTURED) {
                real.add(at[0] + " " + e.player().getColor() + " " + e.piece().getColor());
            }
        });
        for (Decision d : GAME.decisions()) {
            d.applyTo(g);
            at[0]++;
        }
        assertTrue(!real.isEmpty());
        assertEquals(real, marked);
    }

    @Test
    @DisplayName("Watch starts at the roll of the moment, never after it")
    void watchStartsAtTheRoll() {
        for (HuntReport.Moment m : REPORT.moments()) {
            int from = SkyChronicle.watchFrom(GAME, m.decision());
            assertTrue(from <= m.decision());
            assertTrue(GAME.decisions().get(from) instanceof Decision.Roll);
            for (int i = from + 1; i <= m.decision(); i++) {
                assertTrue(!(GAME.decisions().get(i) instanceof Decision.Roll), "a later roll is nearer");
            }
        }
    }

    @Test
    @DisplayName("the marks are the captures, the finishes and one turning point, in the order of the game")
    void marks() {
        List<HuntReport.Moment> moments = SkyChronicle.moments(REPORT);
        assertEquals(1, moments.stream().filter(m -> m.kind() == HuntReport.Kind.TURNING_POINT).count());
        assertEquals(3, moments.stream().filter(m -> m.kind() == HuntReport.Kind.FINISH).count());
        for (int i = 1; i < moments.size(); i++) {
            assertTrue(moments.get(i - 1).roll() <= moments.get(i).roll());
        }
        for (ChronicleView.Mark m : SkyChronicle.marks(REPORT)) {
            assertTrue(m.roll() >= 0 && m.roll() < REPORT.rolls(), "on the ribbon: " + m);
        }
    }
}
