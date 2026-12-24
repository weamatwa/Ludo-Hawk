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
                .withLanguage("he").withTurnSeconds(30).withReadAloud(true).withTips(false).withMusic(true).withHearChat(false);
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
    @DisplayName("the opening plays only when wanted, and never with reduced motion")
    void whenItPlays() {
        ViewSettings d = ViewSettings.defaults();
        assertTrue(d.playsOpening());
        assertFalse(d.withOpening(false).playsOpening());
        assertFalse(d.withReducedMotion(true).playsOpening());
    }
}
