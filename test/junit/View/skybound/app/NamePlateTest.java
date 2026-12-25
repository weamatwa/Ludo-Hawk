package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

/** The frame around a player's row: put on, changed, taken off, and never in the way. */
class NamePlateTest {

    /** Labels need JavaFX running; it shows no window. Without a screen (a build server) these tests are skipped. */
    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException running) {
            return; // another test has started it
        } catch (UnsupportedOperationException | UnsatisfiedLinkError noScreen) {
            Assumptions.abort("no JavaFX here");
        }
        Platform.setImplicitExit(false);
    }

    private final Region emblem = box(30, 30);
    private final Region text = box(120, 50);
    private final HBox row = new HBox(12, emblem, text);

    private static Region box(double w, double h) {
        Region r = new Region();
        r.setMinSize(w, h);
        r.setPrefSize(w, h);
        return r;
    }

    private List<Node> extra() {
        return row.getChildren().stream().filter(n -> n != emblem && n != text).toList();
    }

    @Test
    @DisplayName("a frame is added once, replaced by another and removed again")
    void addedReplacedRemoved() {
        for (String frame : List.of("gold", "ice", "stars", "ember", "leaves")) {
            NamePlate.frame(row, frame);
            assertEquals(1, extra().size(), frame);
        }
        Node leaves = extra().get(0);
        NamePlate.frame(row, "leaves");
        assertSame(leaves, extra().get(0), "the same frame stays");
        NamePlate.frame(row, "gold");
        assertNotSame(leaves, extra().get(0));
        NamePlate.frame(row, "");
        assertEquals(List.of(emblem, text), row.getChildren());
        NamePlate.frame(row, "gold");
        NamePlate.frame(row, "no such frame");
        assertEquals(List.of(emblem, text), row.getChildren());
    }

    @Test
    @DisplayName("a frame changes no sizes or places, lies under the text and lets the pointer through")
    void changesNoSizes() {
        row.resize(240, 70);
        row.layout();
        double w = row.prefWidth(-1);
        double h = row.prefHeight(-1);
        double x = text.getLayoutX();
        double y = text.getLayoutY();
        NamePlate.frame(row, "ember");
        row.resize(241, 70);
        row.layout();
        assertEquals(w, row.prefWidth(-1));
        assertEquals(h, row.prefHeight(-1));
        assertEquals(x, text.getLayoutX());
        assertEquals(y, text.getLayoutY());
        Node frame = row.getChildren().get(0);
        assertFalse(frame.isManaged());
        assertTrue(frame.isMouseTransparent());
        assertSame(frame, extra().get(0), "first, so everything else is drawn over it");
    }

    @Test
    @DisplayName("no title, no line")
    void titles() {
        assertNull(NamePlate.title(""));
        assertNotNull(NamePlate.title("Sky Captain"));
    }
}
