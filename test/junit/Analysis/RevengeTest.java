package Analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import Analysis.Revenge.Kind;
import Model.PlayerColor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Which captures are a revenge, which are big, and which are ordinary. */
class RevengeTest {

    private static final PlayerColor A = PlayerColor.values()[0];
    private static final PlayerColor B = PlayerColor.values()[1];
    private static final PlayerColor C = PlayerColor.values()[2];

    private final Revenge r = new Revenge();

    @Test
    @DisplayName("taking a piece from the player who hurt you is a revenge, once")
    void once() {
        assertEquals(Kind.ORDINARY, r.capture(A, B, 0.5));
        assertEquals(A, r.owedBy(B));
        assertEquals(Kind.REVENGE, r.capture(B, A, 0.1));
        assertNull(r.owedBy(B));
        assertEquals(Kind.ORDINARY, r.capture(B, A, 0.1));
    }

    @Test
    @DisplayName("a loss near the start is not worth a revenge")
    void small() {
        r.capture(A, B, Revenge.HURTS - 0.01);
        assertEquals(Kind.ORDINARY, r.capture(B, A, 0.2));
    }

    @Test
    @DisplayName("the revenge is on the last one who hurt you, and taking from someone else does not settle it")
    void last() {
        r.capture(A, B, 0.5);
        r.capture(C, B, 0.5);
        assertEquals(Kind.ORDINARY, r.capture(B, A, 0.2));
        assertEquals(Kind.REVENGE, r.capture(B, C, 0.2));
    }

    @Test
    @DisplayName("a revenge that hurts is owed back, and a piece almost home is a big capture")
    void chain() {
        assertEquals(Kind.BIG, r.capture(A, B, Revenge.BIG));
        assertEquals(Kind.REVENGE, r.capture(B, A, 0.8));
        assertEquals(Kind.REVENGE, r.capture(A, B, 0.2));
    }
}
