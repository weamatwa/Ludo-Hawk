package View.skybound.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.scene.paint.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;
import java.util.Set;

/** The bursts and celebrations, checked by what they place; nothing is painted. */
class EffectArtTest {

    private static final List<String> BURSTS = List.of("feathers", "ice", "stars", "embers", "lightning");
    private static final List<String> PARTIES = List.of("fireworks", "feathers", "aurora", "phoenix");
    private static final Color OWN = Color.web("#2E9E6B");

    private record Placed(EffectSprites.Pic pic, Color tint, double x, double y, double halfW, double halfH,
                          double angle, double alpha) { }

    private static List<Placed> burst(String id, double age, boolean low) {
        List<Placed> all = new ArrayList<>();
        EffectArt.burst((p, t, x, y, w, h, a, o) -> all.add(new Placed(p, t, x, y, w, h, a, o)), id, OWN, 500, 400, 50,
                age, low);
        return all;
    }

    private static List<Placed> party(String id, double at, boolean low) {
        List<Placed> all = new ArrayList<>();
        EffectArt.party((p, t, x, y, w, h, a, o) -> all.add(new Placed(p, t, x, y, w, h, a, o)), id, OWN, 1600, 900, at,
                low);
        return all;
    }

    @Test
    @DisplayName("the same arguments give the same moment, whatever was asked before")
    void deterministic() {
        for (String id : BURSTS) {
            List<Placed> first = burst(id, 0.3, false);
            burst(id, 0.8, true);
            assertEquals(first, burst(id, 0.3, false), id);
        }
        for (String id : PARTIES) {
            List<Placed> first = party(id, 3.1, false);
            party(id, 0.4, true);
            assertEquals(first, party(id, 3.1, false), id);
        }
    }

    @Test
    @DisplayName("nothing for no effect, an unknown one, or a time outside of it")
    void nothing() {
        for (String id : new String[]{"", "confetti", null}) {
            assertTrue(burst(id, 0.2, false).isEmpty());
            assertTrue(party(id, 2, false).isEmpty());
        }
        for (double age : new double[]{-0.1, 1, 5, Double.NaN}) {
            BURSTS.forEach(id -> assertTrue(burst(id, age, false).isEmpty(), id + age));
        }
        for (double at : new double[]{-0.1, EffectArt.PARTY, 100, Double.NaN}) {
            PARTIES.forEach(id -> assertTrue(party(id, at, false).isEmpty(), id + at));
        }
    }

    @Test
    @DisplayName("a frame never places more pictures than the quality allows, and fewer on LOW")
    void caps() {
        for (String id : BURSTS) {
            int high = 0;
            int low = 0;
            for (double age = 0; age < 1; age += 0.01) {
                high = Math.max(high, burst(id, age, false).size());
                low = Math.max(low, burst(id, age, true).size());
            }
            assertTrue(high <= EffectArt.BURST_HIGH && low <= EffectArt.BURST_LOW && low < high, id + high + "/" + low);
        }
        for (String id : PARTIES) {
            int high = 0;
            int low = 0;
            for (double at = 0; at < EffectArt.PARTY; at += 0.02) {
                high = Math.max(high, party(id, at, false).size());
                low = Math.max(low, party(id, at, true).size());
            }
            assertTrue(high <= EffectArt.PARTY_HIGH && low <= EffectArt.PARTY_LOW && low < high, id + high + "/" + low);
        }
    }

    @Test
    @DisplayName("a burst is there at the hit, stays within its reach and fades to nothing")
    void burstShape() {
        for (String id : BURSTS) {
            assertTrue(burst(id, 0, false).size() > 8, id);
            for (double age = 0; age < 1; age += 0.05) {
                for (Placed p : burst(id, age, false)) {
                    double far = Math.hypot(p.x() - 500, p.y() - 400);
                    double reach = p.pic() == EffectSprites.Pic.BOLT ? far + p.halfW() * 0.98 : far + p.halfW() * 0.9;
                    assertTrue(reach <= EffectArt.REACH * 50, id + " " + p);
                }
            }
            assertTrue(burst(id, 0.99, false).stream().allMatch(p -> p.alpha() < 0.05), id);
        }
    }

    @Test
    @DisplayName("light in a burst comes once: it only fades, so lightning does not flicker")
    void noFlicker() {
        for (String id : BURSTS) {
            double before = Double.MAX_VALUE;
            for (double age = 0; age < 1; age += 0.01) {
                double light = burst(id, age, false).stream().filter(p -> p.pic() == EffectSprites.Pic.GLOW
                        || p.pic() == EffectSprites.Pic.BOLT || p.pic() == EffectSprites.Pic.ARC)
                        .mapToDouble(Placed::alpha).sum();
                assertTrue(light <= before + 1e-9, id + " at " + age);
                before = light;
            }
        }
    }

    @Test
    @DisplayName("fireworks never open more than three times in any second")
    void slowFireworks() {
        Set<List<Double>> seen = new HashSet<>();
        List<Double> opened = new ArrayList<>();
        for (double at = 0; at < EffectArt.PARTY; at += 0.01) {
            for (Placed p : party("fireworks", at, false)) {
                if (p.pic() == EffectSprites.Pic.GLOW && seen.add(List.of(p.x(), p.y()))) {
                    opened.add(at);
                }
            }
        }
        assertTrue(opened.size() > 8);
        for (int i = 3; i < opened.size(); i++) {
            assertTrue(opened.get(i) - opened.get(i - 3) > 1, "at " + opened.get(i));
        }
    }

    @Test
    @DisplayName("a celebration comes softly and is gone at its end")
    void fades() {
        assertEquals(0, EffectArt.shown(0));
        assertEquals(1, EffectArt.shown(EffectArt.PARTY / 2));
        assertTrue(EffectArt.shown(EffectArt.PARTY - 0.05) < 0.02);
        assertFalse(party("phoenix", 3, false).isEmpty());
    }
}
