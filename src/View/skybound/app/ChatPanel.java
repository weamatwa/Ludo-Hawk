package View.skybound.app;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;
import java.util.function.Consumer;

/**
 * The chat of an online room: what was said, a line to write in, and a few things to say with one click. It stands in
 * the room's card and, during the game, under the players, where it can be folded into one button.
 * <p>
 * What players write is shown exactly as they wrote it and is never translated.
 */
public final class ChatPanel extends VBox {

    private static final int MOST = 80;
    private static final List<String> QUICK = List.of("Good luck!", "Nice move!", "Your turn!", "Well played!");

    private final VBox said = new VBox(7);
    private final ScrollPane scroll = new ScrollPane(said);
    private final TextField field = new TextField();
    private final Button send;
    private final Button voice;
    private final Button hide;
    private final Button unfold;
    private final Label empty = Ui.label("Everyone in the room sees what you write and can hear it.", "small", "muted");
    private final Label last = Ui.plain("", "small");
    private final HBox line;
    private final VBox open;
    private final VBox folded;
    private final Consumer<String> onSend;
    private boolean inGame;
    private boolean unfolded = true;
    private int unread;
    /** The key that opened the chat must not be its first letter. */
    private boolean swallow;

    /**
     * @param longest the most characters in one message
     * @param onSend gets what the player wrote
     * @param onVoice turns reading aloud on or off; null when this computer can't read aloud
     */
    public ChatPanel(int longest, Consumer<String> onSend, Runnable onVoice) {
        this.onSend = onSend;
        send = Ui.button("Send", "chip", this::send);
        voice = Ui.button("", "link", onVoice == null ? () -> { } : onVoice);
        hide = Ui.button("Hide", "link", () -> fold(true));
        unfold = Ui.button("Chat", "quiet", this::write);
        voice.setVisible(onVoice != null);
        voice.setManaged(onVoice != null);
        for (Button b : List.of(send, voice, hide, unfold)) {
            b.setFocusTraversable(false); // Space rolls the dice, it must not press these
            b.setMinWidth(Region.USE_PREF_SIZE);
        }
        Ui.tip(voice, "Whether messages of the others are read aloud on this computer");

        HBox head = new HBox(2, Ui.label("Chat", "caps"), Ui.spacer(), voice, hide);
        head.setAlignment(Pos.CENTER_LEFT);
        empty.setWrapText(true);
        said.getChildren().add(empty);
        said.setPadding(new Insets(2, 8, 2, 0));
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setFocusTraversable(false);
        scroll.setMinHeight(40);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        field.setPromptText(Words.t("Write a message"));
        field.setTextFormatter(new TextFormatter<>(c -> c.getControlNewText().length() <= longest ? c : null));
        field.setOnAction(e -> send());
        field.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            swallow = false;
            if (e.getCode() == KeyCode.ESCAPE) {
                requestFocus(); // the keys belong to the game again
                e.consume();
            }
        });
        field.addEventFilter(KeyEvent.KEY_TYPED, e -> {
            if (swallow) {
                swallow = false;
                e.consume();
            }
        });
        HBox.setHgrow(field, Priority.ALWAYS);
        field.setMinWidth(60);
        line = new HBox(6, field, send);
        line.setAlignment(Pos.CENTER_LEFT);

        javafx.scene.layout.FlowPane quick = new javafx.scene.layout.FlowPane(2, 0);
        for (String q : QUICK) {
            Button b = Ui.button(q, "link", () -> say(Words.t(q)));
            b.setFocusTraversable(false);
            quick.getChildren().add(b);
        }
        open = new VBox(8, head, scroll, quick, line);
        open.getStyleClass().add("glass");
        open.setPadding(new Insets(12, 14, 12, 14));
        VBox.setVgrow(open, Priority.ALWAYS);

        unfold.setMaxWidth(Double.MAX_VALUE);
        last.setMaxWidth(Double.MAX_VALUE);
        last.setPadding(new Insets(0, 8, 0, 8));
        folded = new VBox(4, last, unfold);
        Words.turns(this);
        place(false);
    }

    /** Whether {@code text} is one of the ready-made phrases, in any language. */
    public static boolean isReady(String text) {
        return QUICK.stream().anyMatch(q -> Words.all(q).contains(text));
    }

    /** Among people who don't know each other there are only the ready-made phrases. */
    public void onlyReady() {
        line.setVisible(false);
        line.setManaged(false);
        empty.setText(Words.t("Here you can say these with one click."));
    }

    /** During the game the chat can be folded; in the room's card it always stands open with a height of its own. */
    public void place(boolean game) {
        inGame = game;
        hide.setVisible(game);
        hide.setManaged(game);
        scroll.setPrefHeight(game ? Region.USE_COMPUTED_SIZE : 110);
        fold(!unfolded);
    }

    public boolean isOpen() {
        return unfolded || !inGame;
    }

    private void fold(boolean away) {
        unfolded = !away;
        if (isOpen()) {
            unread = 0;
        }
        last.setText("");
        unfold.setText("Chat");
        getChildren().setAll(isOpen() ? open : folded);
        toEnd();
        requestLayout();
        if (getParent() != null) {
            getParent().requestLayout();
        }
    }

    /** Opens the chat with the cursor in its line. */
    public void write() {
        if (!isOpen()) {
            fold(false);
        }
        swallow = true;
        field.requestFocus();
        Platform.runLater(() -> Platform.runLater(() -> swallow = false));
    }

    public boolean isWriting() {
        return field.getScene() != null && field.getScene().getFocusOwner() == field; // also while another window is in front
    }

    /** Whether {@code n} is part of the chat. */
    boolean holds(Object n) {
        for (Node at = n instanceof Node x ? x : null; at != null; at = at.getParent()) {
            if (at == this) {
                return true;
            }
        }
        return false;
    }

    public void setVoice(boolean on) {
        voice.setText(on ? "Voice on" : "Voice off");
    }

    private void send() {
        if (field.getText().isBlank()) {
            requestFocus();
        } else if (!send.isDisabled()) {
            String text = field.getText();
            field.clear();
            say(text);
        }
    }

    private void say(String text) {
        if (send.isDisabled()) {
            return;
        }
        onSend.accept(text);
        send.setDisable(true); // a short breath between two messages
        PauseTransition breath = new PauseTransition(Duration.millis(700));
        breath.setOnFinished(e -> send.setDisable(false));
        breath.play();
    }

    /** Shows a message; {@code name} is null for the player's own. */
    public void add(String name, String text) {
        VBox one = new VBox(0, name == null ? Ui.label("You", "small", "muted") : Ui.auto(name, "small", "muted"),
                message(text));
        one.setMinHeight(Region.USE_PREF_SIZE);
        put(one);
        if (!isOpen() && name != null) {
            unread++;
            unfold.setText("Chat  ·  " + unread + " new");
            last.setText(name + ": " + text);
        }
    }

    /** A line from the game itself, not from a player. */
    public void note(String text) {
        Label l = Ui.label(text, "small", "muted");
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        put(l);
    }

    private void put(Node n) {
        said.getChildren().remove(empty);
        said.getChildren().add(n);
        if (said.getChildren().size() > MOST) {
            said.getChildren().remove(0);
        }
        toEnd();
    }

    private static Label message(String text) {
        Label l = Ui.plain(text);
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setNodeOrientation(Ui.languageOf(text).equals("en") ? NodeOrientation.LEFT_TO_RIGHT
                : NodeOrientation.RIGHT_TO_LEFT);
        return l;
    }

    private void toEnd() {
        Platform.runLater(() -> {
            scroll.applyCss();
            scroll.layout();
            scroll.setVvalue(1);
        });
    }
}
