package View.skybound.art.rider;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;

/**
 * Everything that all figures of one bird in one colour share: its shape, pictures, materials and stiff meshes. It is
 * made once, on any thread; a figure only copies the few meshes that it bends.
 */
final class Blueprint {

    /** Colours change with the theme and the palette, so only the last ones are kept. */
    static final int KEPT = 12;

    /** One place in the store, so that two birds can be made at the same time but never the same one twice. */
    private static final class Slot {
        private Blueprint made;

        synchronized Blueprint get(Rider rider, Color own) {
            if (made == null) {
                made = new Blueprint(rider, own);
            }
            return made;
        }
    }

    private static final Map<String, Slot> STORE = new LinkedHashMap<>(16, .75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Slot> eldest) {
            return size() > KEPT;
        }
    };

    final BirdShape shape;
    final Plumage colors;
    final Feathering feathers;
    final Skin skin;
    final Plumes[] wings = {new Plumes(), new Plumes()};
    final Plumes tail = new Plumes();
    final Plumes crest = new Plumes();
    /** The materials of the skin and of the feathers. */
    final PhongMaterial down;
    final PhongMaterial vane;
    private final Map<String, Object> parts = new ConcurrentHashMap<>();

    private Blueprint(Rider rider, Color own) {
        shape = new BirdShape(rider);
        colors = new Plumage(rider, own);
        feathers = new Feathering(shape);
        skin = new Skin(shape);
        down = plumage(colors.bodyPicture(shape, skin), colors.shimmer, .16);
        vane = plumage(colors.featherPicture(), colors.light, .24);
        double[] calm = new double[Feelings.COUNT];
        Feelings.blend(Mood.CALM, Mood.CALM, 1, 0, calm);
        for (int i = 0; i < 2; i++) {
            feathers.wing(wings[i], i == 0 ? -1 : 1, calm[Feelings.LEFT + i], calm[Feelings.LEFT_LIFT + i], calm[Feelings.DROOP]);
        }
        feathers.tail(tail, calm[Feelings.FAN], calm[Feelings.TAIL]);
        feathers.crest(crest, calm[Feelings.CREST]);
        new Face(this);
        Trimmings.collar(this);
        Trimmings.legs(this);
    }

    static Blueprint of(Rider rider, Color own) {
        Slot slot;
        synchronized (STORE) {
            slot = STORE.computeIfAbsent(rider + " " + Plumage.pack(own == null ? Color.GRAY : own), k -> new Slot());
        }
        return slot.get(rider, own);
    }

    static int kept() {
        synchronized (STORE) {
            return STORE.size();
        }
    }

    /** A shared part by its name, made the first time it is asked for. */
    @SuppressWarnings("unchecked")
    <T> T once(String name, Supplier<T> make) {
        Object part = parts.get(name);
        if (part == null) {
            part = make.get();
            parts.put(name, part);
        }
        return (T) part;
    }

    private static PhongMaterial plumage(Image picture, int gleam, double light) {
        PhongMaterial m = new PhongMaterial(Color.WHITE, picture, null, null, null);
        m.setSpecularColor(Color.BLACK.interpolate(Plumage.color(gleam), light * 1.6));
        m.setSpecularPower(16);
        return m;
    }
}
