package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.AdminDesk;
import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Question;
import Model.QuestionBankFile;
import View.skybound.app.QuestionsScreen;
import View.skybound.app.Styles;
import View.skybound.app.ViewSettings;
import View.skybound.art.SkyboundArt;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.text.Text;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The administrator's question screen of Skybound, on a question file in a folder of its own. */
class QuestionsScreenTest {

    @TempDir
    Path dir;

    private QuestionBankFile bank;
    private QuestionsScreen screen;
    private boolean left;
    private boolean in = true;

    interface Steps {
        void run() throws Exception;
    }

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

    /** Runs {@code steps} on the screen's thread with the questions open. */
    private void withScreen(double scale, Steps steps) throws Exception {
        bank = new QuestionBankFile(dir.resolve("questions.csv"));
        bank.createIfMissing(BuiltInQuestions.all());
        CompletableFuture<Void> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ViewSettings settings = ViewSettings.defaults().withUiScale(scale);
                screen = new QuestionsScreen(() -> settings);
                Scene scene = new Scene(screen, 1366, 768);
                scene.getStylesheets().add(Styles.dataUri(Styles.css(new SkyboundArt().palette(), settings)));
                open();
                layout();
                steps.run();
                done.complete(null);
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        done.get(60, TimeUnit.SECONDS);
    }

    private AdminDesk open() {
        return AdminDesk.open(login(), bank, screen.signIn(), screen, on -> screen.showLogin(!on), () -> left = true,
                Runnable::run);
    }

    private AdminAuth login() {
        return new AdminAuth((AdminAccountFile) null) {
            @Override
            public boolean isLoggedIn() {
                return in;
            }

            @Override
            public void requireLoggedIn() {
                if (!in) {
                    throw new SecurityException();
                }
            }
        };
    }

    private void layout() {
        for (int i = 0; i < 3; i++) {
            screen.applyCss();
            screen.layout();
        }
    }

    private <T extends Node> List<T> find(Class<T> type, String style) {
        List<T> out = new ArrayList<>();
        find(screen, type, style, out);
        return out;
    }

    private static <T extends Node> void find(Node n, Class<T> type, String style, List<T> out) {
        if (type.isInstance(n) && (style == null || n.getStyleClass().contains(style))) {
            out.add(type.cast(n));
        }
        if (n instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(c -> find(c, type, style, out));
        }
    }

    private void press(String text) {
        find(Button.class, null).stream().filter(b -> b.getText().equals(text) && b.isVisible()
                && b.getParent().isVisible() && !b.isDisabled()).findFirst()
                .orElseThrow(() -> new AssertionError("no button " + text)).fire();
    }

    private boolean says(String part) {
        return find(Label.class, null).stream().anyMatch(l -> l.isVisible() && l.getText().contains(part));
    }

    private void write(String question, String... answers) {
        List<TextArea> fields = find(TextArea.class, null);
        fields.get(0).setText(question);
        for (int i = 0; i < answers.length; i++) {
            fields.get(i + 1).setText(answers[i]);
        }
    }

    @Test
    @DisplayName("every question is listed, and a level shows only its own")
    void list() throws Exception {
        withScreen(1, () -> {
            assertEquals(40, find(Button.class, "tile").size());
            press("Hard");
            assertEquals(BuiltInQuestions.all().stream().filter(q -> q.level() == Difficulty.HARD).count(),
                    find(Button.class, "tile").size());
            find(Button.class, "tile").get(0).fire();
            Question first = BuiltInQuestions.all().stream().filter(q -> q.level() == Difficulty.HARD).findFirst()
                    .orElseThrow();
            assertEquals(first.text(), screen.getQuestionText(), "the row opens its own question, also in a filtered list");
            assertEquals(first.answers(), screen.getAnswers());
            assertEquals(first.correctAnswer(), screen.getCorrectAnswer());
        });
    }

    @Test
    @DisplayName("a question is added, changed and deleted, and each change is in the bank")
    void addChangeDelete() throws Exception {
        withScreen(1, () -> {
            write("Which test is run on one method?", "Unit test", "System test", "Release test", "Alpha test");
            press("Add Question");
            assertTrue(says("isn't") || says("choose which"), "it says that no answer is marked");
            assertEquals(40, bank.load().records().size());

            find(Button.class, "mark").get(0).fire();
            press("Add Question");
            assertEquals(41, bank.load().records().size());
            Question added = bank.load().records().get(40);
            assertEquals("Unit test", added.answers().get(added.correctAnswer()));
            assertTrue(says("was added"));

            write("Which test is run on one class?");
            press("Save Changes");
            assertEquals("Which test is run on one class?", bank.load().records().get(40).text());

            Platform.runLater(() -> press("Keep")); // the answer comes while the delete waits for it
            press("Delete");
            assertEquals(41, bank.load().records().size());

            Platform.runLater(() -> press("Delete"));
            press("Delete");
            assertEquals(40, bank.load().records().size());
            assertTrue(says("was deleted"));
        });
    }

    @Test
    @DisplayName("Esc on \"are you sure\" means no and stays; the next one leaves, and nothing stays on the screen")
    void leaving() throws Exception {
        withScreen(1, () -> {
            find(Button.class, "tile").get(0).fire();
            Platform.runLater(screen::back);
            press("Delete");
            assertEquals(40, bank.load().records().size());
            assertFalse(left);
            screen.back();
            assertTrue(left);
            assertEquals(0, find(Button.class, "tile").size());
            assertEquals("", screen.getQuestionText());
        });
    }

    @Test
    @DisplayName("without the administrator's sign-in nothing opens")
    void notSignedIn() throws Exception {
        withScreen(1, () -> {
            screen.clearQuestions();
            in = false;
            assertNull(open());
            assertEquals(0, find(Button.class, "tile").size());
        });
    }

    @Test
    @DisplayName("no question and no answer is cut off, at the usual and the largest size")
    void wholeTexts() throws Exception {
        for (double scale : new double[]{1, 1.4}) {
            withScreen(scale, () -> {
                List<String> cut = new ArrayList<>();
                for (Button row : find(Button.class, "tile")) {
                    row.fire();
                    layout();
                    List<Label> labels = new ArrayList<>();
                    find(row, Label.class, null, labels);
                    for (Label l : labels) {
                        List<Text> shown = new ArrayList<>();
                        find(l, Text.class, null, shown);
                        if (!shown.get(0).getText().equals(l.getText())) {
                            cut.add(shown.get(0).getText());
                        }
                    }
                    for (TextArea f : find(TextArea.class, null)) {
                        List<Text> shown = new ArrayList<>();
                        find(f, Text.class, null, shown);
                        double needs = shown.stream().filter(t -> t.getText().equals(f.getText()))
                                .mapToDouble(t -> t.getLayoutBounds().getHeight()).max().orElse(0);
                        if (needs > f.getHeight()) {
                            cut.add(f.getText());
                        }
                    }
                }
                assertEquals(List.of(), cut);
            });
        }
    }
}
