package Controller.skybound;

import Analysis.academy.Insight;
import Analysis.academy.Nest;
import Model.Question;
import View.skybound.app.AnswerList;
import View.skybound.app.FitScroll;
import View.skybound.app.InsightBox;
import View.skybound.app.SkyboundShell;
import View.skybound.app.SoundBank;
import View.skybound.app.Ui;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;

/** The Nest: practice with the questions a player missed, one at a time, each with its insight. No game, no score. */
final class NestSheet {

    /** How many questions a round from the whole question file has. */
    private static final int MIXED = 10;

    private final SkyboundShell shell;
    private final SoundBank sound;
    private final Nest nest;
    private final List<Question> bank;
    private final BiConsumer<Question, Boolean> answered;
    private final VBox body = new VBox(14);
    private final Region sheet;

    private List<Question> round = List.of();
    private int at;
    private int right;
    private AnswerList answers;
    private VBox reading;
    private FitScroll scroll;

    /** @param answered told about every answer; it keeps the Nest up to date */
    static NestSheet show(SkyboundShell shell, SoundBank sound, Nest nest, List<Question> bank,
                          BiConsumer<Question, Boolean> answered) {
        return new NestSheet(shell, sound, nest, bank, answered);
    }

    private NestSheet(SkyboundShell shell, SoundBank sound, Nest nest, List<Question> bank,
                      BiConsumer<Question, Boolean> answered) {
        this.shell = shell;
        this.sound = sound;
        this.nest = nest;
        this.bank = bank;
        this.answered = answered;
        body.setMinHeight(Region.USE_PREF_SIZE);
        body.addEventHandler(KeyEvent.KEY_PRESSED, this::key);
        sheet = shell.sheet("Practice", body);
        intro();
    }

    private void intro() {
        List<Question> missed = nest.waiting(bank);
        int n = missed.size();
        Label text = Ui.label(bank.isEmpty() ? "The question file has no questions to practise."
                : n == 0 ? "No missed questions. When you get one wrong in a game, it waits here for you."
                : n + (n == 1 ? " question is" : " questions are") + " waiting. Answer one right "
                + (Nest.GOAL == 2 ? "twice" : Nest.GOAL + " times") + " in a row and it is done.", "muted");
        text.setWrapText(true);
        List<Button> actions = new ArrayList<>();
        actions.add(Ui.button("Close", "quiet", this::close));
        if (!bank.isEmpty()) {
            actions.add(Ui.button("Any " + Math.min(MIXED, bank.size()) + " questions", n == 0 ? "primary" : "quiet",
                    () -> start(bank, MIXED)));
        }
        if (n > 0) {
            actions.add(Ui.button("Practise " + n, "primary", () -> start(missed, n)));
        }
        fill(actions.get(actions.size() - 1), text, row(actions));
    }

    private void start(List<Question> from, int most) {
        List<Question> shuffled = new ArrayList<>(from);
        Collections.shuffle(shuffled);
        begin(shuffled.subList(0, Math.min(most, shuffled.size())));
    }

    void begin(List<Question> questions) {
        round = List.copyOf(questions);
        at = 0;
        right = 0;
        ask();
    }

    private void ask() {
        Question q = round.get(at);
        Label caps = Ui.label("QUESTION " + (at + 1) + " OF " + round.size() + "  ·  "
                + q.level().getCsvName().toUpperCase(), "caps");
        Label text = Ui.auto(q.text(), "h3");
        text.setWrapText(true);
        text.setMaxWidth(Double.MAX_VALUE);
        text.setMinHeight(Region.USE_PREF_SIZE);
        answers = new AnswerList(q, true, i -> answer(q, i));
        reading = new VBox(14, caps, text, answers);
        // in a low window a long question scrolls, and the line with the button stays in view
        scroll = new FitScroll(reading, () -> shell.getHeight() - 212);
        fill(null, scroll, Ui.label("Keys 1–4  ·  Esc to leave", "caps"));
        Platform.runLater(answers::focusFirst);
    }

    private void answer(Question q, int chosen) {
        boolean correct = chosen == q.correctAnswer();
        if (correct) {
            right++;
        }
        boolean waited = nest.waiting(List.of(q)).size() == 1;
        answered.accept(q, correct);
        boolean waits = nest.waiting(List.of(q)).size() == 1;
        sound.play(correct ? SoundBank.Cue.CHIME : SoundBank.Cue.SOFT);
        answers.mark(q.correctAnswer(), chosen);
        body.getChildren().remove(body.getChildren().size() - 1);
        Insight insight = Insight.of(q);
        if (insight != null) {
            reading.getChildren().add(new InsightBox(new InsightBox.Text(insight.why(), insight.source())));
        }
        String what = !correct ? "Not quite  ·  " + (waited ? "it stays in Practice" : "it goes to Practice")
                : waited && !waits ? "Correct  ·  you know it now"
                : waited ? "Correct  ·  once more to let it go" : "Correct";
        Label line = Ui.label(what, correct ? "good" : "bad");
        Button next = Ui.button(at + 1 < round.size() ? "Next" : "Finish", "primary", this::next);
        HBox row = row(List.of(next));
        row.getChildren().add(0, line);
        body.getChildren().add(row);
        FitScroll seen = scroll;
        Platform.runLater(() -> {
            next.requestFocus();
            seen.toEnd();
        });
    }

    private void next() {
        if (++at < round.size()) {
            ask();
            return;
        }
        int left = nest.waiting(bank).size();
        Label score = Ui.label(right + " of " + round.size() + " right", "h3");
        Label rest = Ui.label(left == 0 ? "No question is waiting any more." : left + (left == 1 ? " question is" : " questions are")
                + " still waiting for practice.", "muted");
        Button again = Ui.button("Practise again", left > 0 ? "primary" : "quiet", this::intro);
        Button close = Ui.button("Close", left > 0 ? "quiet" : "primary", this::close);
        List<Button> actions = left > 0 ? List.of(close, again) : List.of(again, close);
        fill(actions.get(1), score, rest, row(actions));
    }

    /** The keys 1 to 4 answer, as in a game. */
    private void key(KeyEvent e) {
        String name = e.getCode().getName();
        if (e.getCode().isDigitKey() && answers != null && body.getChildren().contains(scroll)
                && answers.choose(name.charAt(name.length() - 1) - '1')) {
            e.consume();
        }
    }

    void close() {
        shell.closeSheet(sheet);
    }

    /** For the screenshot script. */
    AnswerList answers() {
        return answers;
    }

    private void fill(Button focus, Node... nodes) {
        body.getChildren().setAll(nodes);
        if (focus != null) {
            Platform.runLater(focus::requestFocus);
        }
    }

    private static HBox row(List<Button> buttons) {
        HBox row = new HBox(10, Ui.spacer());
        row.getChildren().addAll(buttons);
        row.setAlignment(Pos.CENTER_RIGHT);
        return row;
    }
}
