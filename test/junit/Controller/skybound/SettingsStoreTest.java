package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import View.skybound.app.ViewSettings;
import View.skybound.art.ArtKit;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The display settings survive a restart, also from files written by older versions. */
class SettingsStoreTest {

    @TempDir
    Path dir;

    @Test
    @DisplayName("every setting comes back as it was saved")
    void roundTrip() {
        SettingsStore store = new SettingsStore(dir.resolve("s.properties"));
        ViewSettings s = ViewSettings.defaults().withMode(ArtKit.Mode.NIGHT).withQuality(ArtKit.Quality.LOW)
                .withOpening(false).withSound(false).withUiScale(1.2).withSolid(false).withFullScreen(false)
                .withLanguage("he").withTurnSeconds(30).withReadAloud(true).withTips(false).withMusic(true).withHearChat(false).withScenes(false)
                .withOnePress(false);
        store.save(s);
        assertEquals(s, store.load());
        assertFalse(store.load().opening());
    }

    @Test
    @DisplayName("a file from before the opening existed turns the opening on and keeps the rest")
    void olderFile() throws IOException {
        Path f = dir.resolve("old.properties");
        Files.writeString(f, "mode=NIGHT\nsound=false\n");
        ViewSettings s = new SettingsStore(f).load();
        assertTrue(s.opening());
        assertEquals(ArtKit.Mode.NIGHT, s.mode());
        assertFalse(s.sound());
        assertEquals(ViewSettings.More.DEFAULT, s.more());
    }

    @Test
    @DisplayName("a damaged value costs only its own setting, and one nobody can play with isn't used")
    void damagedValues() throws IOException {
        Path f = dir.resolve("damaged.properties");
        Files.writeString(f, "mode=NIGHT\nquality=???\nspeed=fast\nuiScale=1.2\nsound=false\nopening=maybe\n"
                + "language=he\nturnSeconds=soon\nmusic=true\n");
        ViewSettings s = new SettingsStore(f).load();
        ViewSettings d = ViewSettings.defaults();
        assertEquals(ArtKit.Mode.NIGHT, s.mode());
        assertEquals(d.quality(), s.quality());
        assertEquals(1, s.speed());
        assertEquals(1.2, s.uiScale());
        assertFalse(s.sound());
        assertTrue(s.opening());
        assertEquals("he", s.more().language());
        assertEquals(0, s.more().turnSeconds());
        assertTrue(s.more().music());

        Files.writeString(f, "speed=0\nuiScale=NaN\nturnSeconds=-5\nlanguage=xx\nmode=NIGHT\n");
        assertEquals(d.withMode(ArtKit.Mode.NIGHT), new SettingsStore(f).load());
        Files.writeString(f, "speed=1.75\n");
        assertEquals(2, new SettingsStore(f).load().times(), "an older file's speed still counts");
    }

    @Test
    @DisplayName("a save that fails leaves the old settings, and a good one leaves no other file")
    void failedSave() throws IOException {
        Path f = dir.resolve("s.properties");
        SettingsStore store = new SettingsStore(f);
        ViewSettings night = ViewSettings.defaults().withMode(ArtKit.Mode.NIGHT);
        store.save(night);
        try (var all = Files.list(dir)) {
            assertEquals(1, all.count());
        }
        Path inTheWay = Files.createDirectory(dir.resolve("s.properties.new"));
        store.save(night.withSound(false));
        assertEquals(night, store.load());
        Files.delete(inTheWay);
        store.save(night.withSound(false));
        assertEquals(night.withSound(false), store.load());
    }

    @Test
    @DisplayName("the opening plays only when wanted, and never with reduced motion")
    void whenItPlays() {
        ViewSettings d = ViewSettings.defaults();
        assertTrue(d.playsOpening());
        assertFalse(d.withOpening(false).playsOpening());
        assertFalse(d.withReducedMotion(true).playsOpening());
    }
}
