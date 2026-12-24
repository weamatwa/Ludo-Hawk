package View.skybound.art;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Analysis.store.Catalogue;
import Analysis.store.Item;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import javafx.geometry.BoundingBox;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.transform.Affine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The symbols of the pawns' medallions, without a screen. */
@DisplayName("Symbols")
class SymbolArtTest {

    @Test
    @DisplayName("every symbol of the store is drawn, and nothing else is")
    void all() {
        Set<String> sold = Catalogue.ALL.stream().filter(i -> i.kind() == Item.Kind.SYMBOL).map(Item::look)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(new TreeSet<>(SymbolArt.ALL), sold);
        assertEquals(10, SymbolArt.ALL.size());
        assertTrue(SymbolArt.ALL.stream().allMatch(SymbolArt::known));
        for (String none : new String[]{"", "hat", null}) {
            assertFalse(SymbolArt.known(none));
        }
    }

    @Test
    @DisplayName("drawing one, small or large, leaves the brush as it was")
    void clean() {
        GraphicsContext g = new Canvas(200, 200).getGraphicsContext2D();
        g.translate(3, 4);
        g.setLineWidth(7);
        g.setFill(Color.RED);
        Affine before = g.getTransform();
        for (String s : List.of("", "hat", "feather", "star", "moon", "shield", "snowflake", "flame", "lightning",
                "wings", "eye", "crown")) {
            for (double size : new double[]{0, 10, 14, 200}) {
                assertDoesNotThrow(() -> SymbolArt.paint(g, s, 100, 100, size, Color.GOLD), s);
                assertTrue(before.similarTo(g.getTransform(), new BoundingBox(0, 0, 200, 200), 1e-9), s);
                assertEquals(7, g.getLineWidth());
                assertEquals(Color.RED, g.getFill());
            }
        }
    }
}
