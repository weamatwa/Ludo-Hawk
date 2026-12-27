package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import Model.BuiltInQuestions;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import View.skybound.art.SkyboundArt;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.Pane;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Every answer of every built-in question can be read to its last word. */
class AnswerFitTest {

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

    @ParameterizedTest(name = "at {0} times the usual size")
    @ValueSource(doubles = {0.85, 0.9, 0.95, 1.0, 1.05, 1.1, 1.15, 1.2, 1.25, 1.3, 1.4, 1.5})
    @DisplayName("no answer on the question card ends in dots")
    void wholeAnswers(double scale) throws Exception {
        CompletableFuture<List<String>> cut = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                cut.complete(cutAnswers(scale));
            } catch (Throwable t) {
                cut.completeExceptionally(t);
            }
        });
        assertEquals(List.of(), cut.get(60, TimeUnit.SECONDS));
    }

    private static List<String> cutAnswers(double scale) {
        SkyboundArt art = new SkyboundArt();
        ViewSettings d = ViewSettings.defaults();
        ViewSettings settings = new ViewSettings(d.mode(), d.quality(), d.reducedMotion(), d.colorBlind(),
                d.highContrast(), d.speed(), scale, d.sound(), d.opening(), d.solid(), d.fullScreen(), d.more());
        SoundBank sound = new SoundBank();
        sound.setEnabled(false);
        GameScreen screen = new GameScreen(art, sound, () -> settings);
        Scene scene = new Scene(screen, 1280, 800);
        scene.getStylesheets().add(Styles.dataUri(Styles.css(art.palette(), settings)));
        Player player = new Player("Noa", PlayerColor.GREEN);
        List<String> cut = new ArrayList<>();
        for (Question q : BuiltInQuestions.all()) {
            screen.askQuestion(player, q, "Medium", false, i -> { });
            screen.applyCss();
            screen.layout();
            AnswerList answers = find(screen, AnswerList.class).get(0);
            Node card = answers;
            while (!card.getStyleClass().contains("card")) {
                card = card.getParent();
            }
            for (Button b : find(answers, Button.class)) {
                String shown = b.getChildrenUnmodifiable().stream().filter(Text.class::isInstance)
                        .map(t -> ((Text) t).getText()).findFirst().orElseThrow();
                if (!shown.equals(b.getText())) {
                    cut.add(shown);
                }
            }
            ((Pane) card.getParent()).getChildren().remove(card);
        }
        return cut;
    }

    private static <T extends Node> List<T> find(Node n, Class<T> type) {
        List<T> out = new ArrayList<>();
        if (type.isInstance(n)) {
            out.add(type.cast(n));
        }
        if (n instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(c -> out.addAll(find(c, type)));
        }
        return out;
    }
}
