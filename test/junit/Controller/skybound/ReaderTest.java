package Controller.skybound;

import Model.Difficulty;
import Model.Question;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the voice is given to read. Nothing is read aloud here. */
class ReaderTest {

    private static String textOf(String line) {
        return new String(Base64.getDecoder().decode(line.split(" ")[2]), StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("a question is read with its answers, numbered like the keys that choose them")
    void question() {
        Question q = new Question(1, "What is a test?", Difficulty.EASY, List.of("A", "B", "C", "D"), 2);
        String line = Reader.asking(q);
        assertTrue(line.startsWith("ASK en "));
        assertEquals("What is a test?. 1: A. 2: B. 3: C. 4: D", textOf(line));
    }

    @Test
    @DisplayName("the voice follows the language of the text, and Hebrew and Arabic arrive unharmed")
    void languages() {
        String hebrew = Reader.saying("Noa", "שלום לכולם");
        assertTrue(hebrew.startsWith("CHAT he "));
        assertEquals("Noa. שלום לכולם", textOf(hebrew));
        String arabic = Reader.saying(null, "مرحبا");
        assertTrue(arabic.startsWith("CHAT ar "));
        assertEquals("مرحبا", textOf(arabic));
        assertTrue(Reader.saying("Noa", "hello").startsWith("CHAT en "));
    }

    @Test
    @DisplayName("whatever somebody writes in the chat stays text: one line, and no command for the helper")
    void onlyText() {
        for (String text : List.of("hi\nQUIET", "\r\nHUSH", "'; Remove-Item x; '", "$(calc)", "a b c \"d\"", "")) {
            String line = Reader.saying("Noa", text);
            assertTrue(line.matches("CHAT [a-z]{2} [A-Za-z0-9+/=]+"), line);
            assertEquals("Noa. " + text, textOf(line));
        }
    }
}
