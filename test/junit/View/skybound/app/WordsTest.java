package View.skybound.app;

import Controller.flow.SurpriseText;
import Controller.record.Mode;
import Model.Surprise;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The interface in three languages. */
class WordsTest {

    @AfterEach
    void english() {
        Words.use("en");
    }

    @Test
    @DisplayName("every line has the three languages, no text comes twice, and every gap is filled in both")
    void list() {
        Set<String> seen = new HashSet<>();
        for (String part : WordList.parts()) {
            part.lines().filter(l -> !l.isBlank()).forEach(line -> {
                String[] f = line.split("\\|");
                assertEquals(3, f.length, line);
                assertTrue(seen.add(f[0].toLowerCase()), "twice: " + f[0]);
                int gaps = 0;
                for (Matcher m = Pattern.compile("\\{}|#").matcher(f[0]); m.find(); ) {
                    gaps++;
                }
                for (int l = 1; l < 3; l++) {
                    for (int g = 1; g <= gaps; g++) {
                        assertTrue(f[l].contains("{" + g + "}"), line);
                    }
                    assertTrue(!f[l].contains("{" + (gaps + 1) + "}") && !f[l].contains("{}"), line);
                }
            });
        }
    }

    @Test
    @DisplayName("English is what the game wrote, and an unknown language is English")
    void untouched() {
        Words.use("xx");
        assertEquals("en", Words.language());
        assertEquals("Noa captured Omer", Words.t("Noa captured Omer"));
    }

    @Test
    @DisplayName("names stay as typed inside a sentence, and parts between dots are looked up one by one")
    void sentences() {
        Words.use("he");
        assertEquals("Noa אכל את עומר", Words.t("Noa captured עומר"));
        assertEquals("קל  ·  2 נגד 2  ·  00:01:12", Words.t("EASY  ·  2V2  ·  00:01:12"));
        assertEquals("מדורג זוגי  ·  זהב II  ·  00:01:12", Words.t("RANKED DUO  ·  GOLD II  ·  00:01:12"));
        assertEquals("ראיית הנץ  ·  3", Words.t("Hawk Vision  ·  3"));
        assertEquals("אפשר לאכול את Noa או Yael, אבל אחד הכלים שלך בסכנה.",
                Words.t("You can capture Noa or Yael, but one of your pieces is in danger."));
        assertEquals("Something nobody translated", Words.t("Something nobody translated"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"he", "ar"})
    @DisplayName("every mode and every surprise has its words")
    void complete(String language) {
        Words.use(language);
        for (Mode m : Mode.values()) {
            assertNotEquals(m.title(), Words.t(m.title()));
            assertNotEquals(m.text(), Words.t(m.text()));
        }
        for (Surprise s : Surprise.values()) {
            assertNotEquals(SurpriseText.title(s), Words.t(SurpriseText.title(s)));
            assertNotEquals(SurpriseText.text(s), Words.t(SurpriseText.text(s)));
        }
    }
}
