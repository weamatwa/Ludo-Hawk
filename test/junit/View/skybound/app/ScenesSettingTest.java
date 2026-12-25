package View.skybound.app;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScenesSettingTest {

    @Test
    @DisplayName("the short scenes are on at first, can be turned off, and stay out with reduced motion")
    void scenes() {
        ViewSettings s = ViewSettings.defaults();
        assertTrue(s.showsScenes());
        assertFalse(s.withScenes(false).showsScenes());
        assertFalse(s.withReducedMotion(true).showsScenes());
    }

    @Test
    @DisplayName("changing another setting keeps the choice about the scenes")
    void kept() {
        ViewSettings s = ViewSettings.defaults().withScenes(false).withLanguage("he").withTips(false).withMusic(true)
                .withReadAloud(true).withHearChat(false).withTurnSeconds(30);
        assertFalse(s.more().scenes());
        assertEquals("he", s.more().language());
        assertFalse(s.more().hearChat());
        assertTrue(s.more().music());
    }
}
