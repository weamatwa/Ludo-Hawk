package View.skybound.app;

import Model.Difficulty;
import Model.PlayerColor;
import View.skybound.art.ArtKit;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Setting up a game: the level, and for each of the four seats whether it plays, the name, and who plays it (a person
 * or one of the four birds). The setup is checked by the model's own rules before the game starts.
 */
public final class SetupScreen extends Pane {

    /** Who plays a seat. */
    public enum Seat { EMPTY, PERSON, SPARROW, FALCON, OWL, HAWK }

    /** What the screen hands over when Start is pressed. */
    public record Choice(Difficulty level, String mode, List<SeatChoice> seats) {
        public boolean isRanked() {
            return mode.startsWith(RANKED);
        }
    }

    /** The mode with leagues; a {@link Choice} says which of its two kinds. */
    public static final String RANKED = "RANKED";
    public static final String RANKED_SOLO = "RANKED_SOLO";
    public static final String RANKED_DUO = "RANKED_DUO";

    /** A way to win: its name in the game's own list, what the button says, one line about it, the fewest players. */
    public record ModeChoice(String id, String title, String text, int fewest) { }

    public record SeatChoice(String name, PlayerColor color, Seat who) { }

    private static final PlayerColor[] COLORS = {PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE,
        PlayerColor.RED};
    private static final String[] DEFAULT_NAMES = {"Noa", "Omer", "Lior", "Yael"};

    private final Supplier<ViewSettings> settings;
    private final VBox card = new VBox();
    private final List<TextField> names = new ArrayList<>();
    private static final List<Seat> TWO_PEOPLE = List.of(Seat.PERSON, Seat.PERSON, Seat.EMPTY, Seat.EMPTY);
    private final List<Seat> who = new ArrayList<>(TWO_PEOPLE);
    private final List<HBox> rows = new ArrayList<>();
    private final List<RiderFace> faces = new ArrayList<>();
    private final List<Label> kinds = new ArrayList<>();
    private final List<Label> styles = new ArrayList<>();
    /** Beside each person's name: signed in, or a guest with the way to sign in. */
    private final List<Label> signedIn = new ArrayList<>();
    private final List<HBox> guests = new ArrayList<>();
    private final HBox levels = new HBox(6);
    private final Label problem = Ui.label("");
    private Difficulty level = Difficulty.MEDIUM;
    /** Watching: the ways to win to choose from. Playing: the one chosen before, with the way back to change it. */
    private final HBox modes = new HBox(6);
    private final Label chosen = Ui.label("", "h3");
    private final Button change = Ui.button("Change", "link", this::back);
    private final Label lobbyText = Ui.label("", "small");
    private final HBox chosenRow = new HBox(10, chosen, change, Ui.spacer(), lobbyText);
    private final Label title = Ui.label("New Game", "h2");
    private List<ModeChoice> all = List.of();
    private boolean watching;
    /** The seats of the last New Game while Watch a Game is open. */
    private List<Seat> playing = TWO_PEOPLE;
    private boolean airy = true;
    private final Label modeText = Ui.label("", "small", "muted");
    private ModeChoice mode;
    /** Ranked: Solo or Duo, and what the lobby is like. Only people and the lobby's computer players sit there. */
    private boolean duo;
    private java.util.function.Function<List<String>, String> lobbyOf = p -> "";
    /** Who sat where before Ranked was chosen. */
    private List<Seat> before;
    /** Empty seats a mode has given to a computer player; they are empty again when the mode doesn't need them. */
    private final java.util.Set<Integer> filled = new java.util.HashSet<>();
    private Consumer<Choice> onStart = c -> { };
    private Runnable onBack = () -> { };

    private java.util.function.Function<String, String> rankOf = n -> "";
    private final Button abilities = Ui.button("League abilities", "chip", () -> setAbilities(!this.withAbilities));
    private boolean withAbilities = true;
    private final HBox top;
    private Consumer<Boolean> onAbilities = on -> { };
    /** Null while the program has no accounts: then no seat says anything about them. */
    private Predicate<String> isSignedIn;
    private Consumer<String> onSeatSignIn = n -> { };
    private String me = "";
    private final Label needs = Ui.label("Ranked needs everyone signed in", "small", "bad");

    public SetupScreen(ArtKit art, Supplier<ViewSettings> settings) {
        this.settings = settings;
        card.getStyleClass().add("glass");
        Words.turns(card);
        card.setPadding(new Insets(30, 36, 30, 36));
        card.setSpacing(16);

        for (Difficulty d : Difficulty.values()) {
            Button b = Ui.button(levelText(d), "chip", () -> {
                level = d;
                refreshLevels();
                showProblem("");
            });
            b.setUserData(d);
            levels.getChildren().add(b);
        }
        refreshLevels();

        VBox seats = new VBox(10);
        for (int i = 0; i < 4; i++) {
            int seat = i;
            TextField name = new TextField(DEFAULT_NAMES[i]);
            name.setPrefColumnCount(12);
            names.add(name);
            name.textProperty().addListener((o, was, is) -> {
                showProblem(""); // it was about the names or seats as they were
                refreshSeats();
            });
            Label kind = Ui.label("", "h3");
            Label style = Ui.label("", "small", "muted");
            VBox text = new VBox(-1, kind, style);
            text.setAlignment(Pos.CENTER);
            text.setMinWidth(170 * settings.get().uiScale());
            kinds.add(kind);
            styles.add(style);
            HBox whoRow = new HBox(4, Ui.icon(Ui.Icon.LEFT, "Previous kind of player", () -> turn(seat, -1)), text,
                    Ui.icon(Ui.Icon.RIGHT, "Next kind of player", () -> turn(seat, 1)));
            whoRow.setAlignment(Pos.CENTER);
            whoRow.setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT); // the arrows point outwards
            RiderFace face = new RiderFace(art, COLORS[i], 46 * settings.get().uiScale());
            faces.add(face);
            HBox row = new HBox(14, face, name, state(name), Ui.spacer(), whoRow);
            row.setMinHeight(50 * settings.get().uiScale());
            rows.add(row);
            row.setAlignment(Pos.CENTER_LEFT);
            seats.getChildren().add(row);
        }
        refreshSeats();
        Ui.tip(abilities, "Off: a fair game, nobody has extra help");
        top = new HBox(levels, Ui.spacer(), abilities);
        top.setAlignment(Pos.CENTER_LEFT);
        shown(lobbyText, false);
        chosenRow.setAlignment(Pos.BASELINE_LEFT);
        shown(modes, false);

        needs.setWrapText(true);
        needs.managedProperty().bind(needs.visibleProperty());
        problem.getStyleClass().add("small");
        problem.setStyle("-fx-text-fill: #A43249;");
        problem.setWrapText(true);
        problem.managedProperty().bind(problem.textProperty().isNotEmpty());
        Button start = Ui.button("Start", "primary", () -> onStart.accept(choice()));
        Button back = Ui.button("Back", "link", this::back);
        HBox actions = new HBox(12, back, Ui.spacer(), start);
        actions.setAlignment(Pos.CENTER_RIGHT);
        modeText.setWrapText(true);
        card.getChildren().addAll(title, new VBox(6, modes, chosenRow, modeText), top, seats, needs, problem, actions);
        getChildren().add(card);
    }

    private HBox state(TextField name) {
        Label in = Ui.label("Signed in", "small");
        in.setGraphic(Ui.glyph(Ui.Icon.LOCK_OPEN));
        in.setGraphicTextGap(6);
        in.setMinWidth(USE_PREF_SIZE);
        Label guest = Ui.label("Guest", "small", "muted");
        guest.setMinWidth(USE_PREF_SIZE);
        Button sign = Ui.button("Sign In", "small-quiet", () -> onSeatSignIn.accept(name.getText().strip()));
        sign.setMinWidth(USE_PREF_SIZE);
        name.textProperty().addListener((o, was, is) -> saySeat(sign, is));
        sign.textProperty().addListener((o, was, is) -> saySeat(sign, name.getText()));
        saySeat(sign, name.getText());
        HBox out = new HBox(8, guest, sign);
        out.setAlignment(Pos.CENTER_LEFT);
        signedIn.add(in);
        guests.add(out);
        HBox both = new HBox(in, out);
        both.setAlignment(Pos.CENTER_LEFT);
        return both;
    }

    private static void saySeat(Button sign, String name) {
        sign.setAccessibleText(sign.getText() + ", " + name);
    }

    private static String levelText(Difficulty d) {
        return switch (d) {
            case EASY -> "Easy";
            case MEDIUM -> "Medium";
            case HARD -> "Hard";
        };
    }

    private static String seatText(Seat s) {
        return switch (s) {
            case EMPTY -> "Nobody";
            case PERSON -> "Person";
            case SPARROW -> "Sparrow";
            case FALCON -> "Falcon";
            case OWL -> "Owl";
            case HAWK -> "Hawk";
        };
    }

    /** One or two words on how a computer player plays. */
    private static String styleText(Seat s) {
        return switch (s) {
            case EMPTY, PERSON -> "";
            case SPARROW -> "beginner";
            case FALCON -> "aggressive";
            case OWL -> "careful";
            case HAWK -> "strongest";
        };
    }

    /** The ways to win; the first is chosen. In Ranked at least one person plays, so it isn't there to watch. */
    public void setModes(List<ModeChoice> all) {
        this.all = List.copyOf(all);
        modes.getChildren().clear();
        for (ModeChoice m : all) {
            Button b = Ui.button(m.title(), "chip", () -> pickMode(m));
            b.setUserData(m);
            shown(b, !m.id().equals(RANKED));
            modes.getChildren().add(b);
        }
        pickMode(all.get(0));
    }

    /** The mode chosen before this screen: a {@link ModeChoice#id}, {@link #RANKED_SOLO} or {@link #RANKED_DUO}. */
    public void choose(String id) {
        boolean two = id.equals(RANKED_DUO);
        String plain = id.startsWith(RANKED) ? RANKED : id;
        boolean otherKind = isRanked() && two != duo;
        duo = two;
        pickMode(all.stream().filter(m -> m.id().equals(plain)).findFirst().orElse(all.get(0)));
        if (isRanked() && otherKind) {
            pickKind(two);
        }
        refreshSeats();
    }

    private static void shown(javafx.scene.Node n, boolean on) {
        n.setVisible(on);
        n.setManaged(on);
    }

    private boolean isRanked() {
        return mode != null && mode.id().equals(RANKED);
    }

    /** Solo: everyone for themselves. Duo: partners in opposite corners. */
    private void pickKind(boolean duo) {
        this.duo = duo;
        for (int i = 0; i < 4; i++) {
            who.set(i, i == 0 || duo && i == 2 ? Seat.PERSON : Seat.OWL);
        }
        showProblem("");
        refreshSeats();
    }

    private void pickMode(ModeChoice m) {
        boolean was = isRanked();
        mode = m;
        shown(lobbyText, isRanked());
        shown(top, !isRanked());
        for (var n : modes.getChildren()) {
            n.getStyleClass().setAll("chip");
            if (n.getUserData() == m) {
                n.getStyleClass().add("on");
            }
        }
        filled.forEach(i -> who.set(i, Seat.EMPTY));
        filled.clear();
        if (isRanked()) {
            if (!was) {
                before = List.copyOf(who);
                pickKind(duo);
            }
            return;
        }
        if (was && before != null) {
            for (int i = 0; i < 4; i++) {
                who.set(i, before.get(i));
            }
        }
        for (int i = 0; i < 4 && who.stream().filter(s -> s != Seat.EMPTY).count() < m.fewest(); i++) {
            if (who.get(i) == Seat.EMPTY) {
                who.set(i, Seat.OWL);
                filled.add(i);
            }
        }
        showProblem("");
        refreshSeats();
    }

    /** The line under the modes: how it is won, and for teams who plays with whom. */
    private void refreshModeText() {
        if (mode == null) {
            return;
        }
        chosen.setText(!isRanked() ? mode.title() : duo ? "Ranked Duo" : "Ranked Solo");
        boolean teams = (isRanked() ? duo : mode.fewest() == 4) && who.stream().noneMatch(s -> s == Seat.EMPTY);
        modeText.setText(mode.text() + (teams ? "\n" + pairText(0) + "  against  " + pairText(1) : ""));
        if (isRanked()) {
            List<String> people = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                people.add(who.get(i) == Seat.PERSON ? names.get(i).getText() : null);
            }
            lobbyText.setText(lobbyOf.apply(people));
        }
    }

    private String pairText(int first) {
        return isRanked() && who.get(first) != Seat.PERSON ? "the computer"
                : names.get(first).getText() + " & " + names.get(first + 2).getText();
    }

    /** What the lobby for these four names is like; a computer's seat is null. */
    public void setLobby(java.util.function.Function<List<String>, String> lobbyOf) {
        this.lobbyOf = lobbyOf;
        refreshSeats();
    }

    /** The next kind of player for this seat, or the one before. */
    private void turn(int seat, int step) {
        showProblem("");
        if (isRanked()) { // a person or the computer; partners come and go together, and one person stays
            Seat next = who.get(seat) == Seat.PERSON ? Seat.OWL : Seat.PERSON;
            List<Seat> old = List.copyOf(who);
            who.set(seat, next);
            if (duo) {
                who.set((seat + 2) % 4, next);
            }
            if (!who.contains(Seat.PERSON)) {
                for (int i = 0; i < 4; i++) {
                    who.set(i, old.get(i));
                }
            }
            refreshSeats();
            return;
        }
        filled.remove(seat);
        Seat[] all = Seat.values();
        who.set(seat, all[Math.floorMod(who.get(seat).ordinal() + step, all.length)]);
        refreshSeats();
    }

    private void refreshLevels() {
        for (var n : levels.getChildren()) {
            n.getStyleClass().setAll("chip");
            if (n.getUserData() == level) {
                n.getStyleClass().add("on");
            }
        }
    }

    /** Writes the seats again, for example after somebody signed in. */
    public void refreshSeats() {
        boolean allIn = true;
        for (int i = 0; i < 4; i++) {
            boolean person = who.get(i) == Seat.PERSON && isSignedIn != null;
            boolean in = person && isSignedIn.test(names.get(i).getText().strip());
            allIn &= !person || in;
            shown(signedIn.get(i), in);
            shown(guests.get(i), person && !in);
            boolean empty = who.get(i) == Seat.EMPTY;
            faces.get(i).restyle();
            boolean lobbys = isRanked() && who.get(i) != Seat.PERSON;
            kinds.get(i).setText(lobbys ? "Computer" : seatText(who.get(i)));
            names.get(i).setVisible(!lobbys);
            styles.get(i).setText(who.get(i) == Seat.PERSON ? rankOf.apply(names.get(i).getText())
                    : lobbys ? "as strong as the lobby" : styleText(who.get(i)));
            styles.get(i).setManaged(!styles.get(i).getText().isEmpty());
            names.get(i).setDisable(empty);
            rows.get(i).setOpacity(empty ? 0.5 : 1);
        }
        needs.setVisible(isRanked() && !allIn);
        refreshModeText();
    }

    /** Who is signed in at this computer; a person at a seat who isn't plays as a guest and can sign in there. */
    public void setSignedIn(Predicate<String> isSignedIn) {
        this.isSignedIn = isSignedIn;
        refreshSeats();
    }

    /** "Sign In" beside a seat, with the name written there (which may be empty). */
    public void onSeatSignIn(Consumer<String> c) {
        onSeatSignIn = c;
    }

    /** The signed-in player, who gets the first person's seat; empty or null for a guest. */
    public void setMe(String name) {
        String now = name == null ? "" : name.strip();
        for (int i = 0; i < 4 && !me.isEmpty() && !me.equalsIgnoreCase(now); i++) {
            if (names.get(i).getText().strip().equalsIgnoreCase(me)) {
                names.get(i).setText(DEFAULT_NAMES[i]); // whoever signed out doesn't stay in the seat
            }
        }
        me = now;
        seatMe();
    }

    private void seatMe() {
        List<String> now = seated(names.stream().map(TextField::getText).toList(), who, me);
        for (int i = 0; i < 4; i++) {
            if (!names.get(i).getText().equals(now.get(i))) {
                names.get(i).setText(now.get(i));
            }
        }
    }

    /** The names with {@code me} in the first person's seat; who sat there takes the seat {@code me} had, if any. */
    static List<String> seated(List<String> names, List<Seat> who, String me) {
        int first = who.indexOf(Seat.PERSON);
        List<String> out = new ArrayList<>(names);
        if (me.isEmpty() || first < 0) {
            return out;
        }
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).strip().equalsIgnoreCase(me)) {
                if (who.get(i) == Seat.PERSON) {
                    return out; // already playing
                }
                out.set(i, out.get(first));
            }
        }
        out.set(first, me);
        return out;
    }

    /** Somebody signed in at a seat under another name than was written there. */
    public void renameSeat(String was, String is) {
        for (int i = 0; i < 4; i++) {
            if (who.get(i) == Seat.PERSON && names.get(i).getText().strip().equalsIgnoreCase(was.strip())) {
                names.get(i).setText(is);
                return;
            }
        }
    }

    /** Says which rank a name has, shown under each person. */
    public void setRanks(java.util.function.Function<String, String> rankOf) {
        this.rankOf = rankOf;
        refreshSeats();
    }

    /** Whether the leagues' abilities are used, or the game is fair for all. */
    public void setAbilities(boolean on) {
        withAbilities = on;
        abilities.getStyleClass().remove("on");
        if (on) {
            abilities.getStyleClass().add("on");
        }
        abilities.setText(on ? "League abilities" : "Fair game");
        onAbilities.accept(on);
    }

    public void onAbilities(Consumer<Boolean> c) {
        this.onAbilities = c;
    }

    public void onStart(Consumer<Choice> c) {
        this.onStart = c;
    }

    public void onBack(Runnable r) {
        this.onBack = r;
    }

    /** Whether four birds were to play, without a person. */
    public boolean isWatching() {
        return watching;
    }

    public void back() {
        onBack.run();
    }

    /** A game to play, with the seats as they were the last time: whoever played against a bird does so again. */
    public void newGame() {
        preset(watching ? playing : seatsToKeep());
    }

    /** The seats as the player chose them, without what Ranked or another mode has changed. */
    private List<Seat> seatsToKeep() {
        List<Seat> own = new ArrayList<>(isRanked() && before != null ? before : who);
        filled.forEach(i -> own.set(i, Seat.EMPTY));
        return own.contains(Seat.PERSON) ? own : TWO_PEOPLE; // without a person it would be a game to watch
    }

    /** Fills the seats. Without a person among them it is a game to watch, and the mode is chosen here. */
    public void preset(List<Seat> seats) {
        if (!watching) {
            playing = seatsToKeep();
        }
        watching = !seats.contains(Seat.PERSON);
        title.setText(watching ? "Watch a Game" : "New Game");
        shown(modes, watching);
        shown(chosenRow, !watching);
        for (int i = 0; i < 4 && i < seats.size(); i++) {
            who.set(i, seats.get(i));
        }
        filled.clear();
        before = null;
        if (mode != null) {
            pickMode(isRanked() ? all.get(0) : mode);
        }
        seatMe();
        refreshSeats();
    }

    public Choice choice() {
        List<SeatChoice> list = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            if (who.get(i) != Seat.EMPTY) {
                // the lobby names its computer players; a hidden name must not stand in a person's way
                list.add(new SeatChoice(isRanked() && who.get(i) != Seat.PERSON ? "Computer " + (i + 1)
                        : names.get(i).getText(), COLORS[i], who.get(i)));
            }
        }
        return new Choice(level, mode == null ? "" : !isRanked() ? mode.id() : duo ? RANKED_DUO : RANKED_SOLO, list);
    }

    public void showProblem(String text) {
        problem.setText(text == null ? "" : text);
    }

    String problem() {
        return problem.getText();
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        double cw = Math.min((isSignedIn == null ? 600 : 700) * settings.get().uiScale(), w - 40);
        // a small window with large text: less air, so Start stays on the screen
        long gaps = card.getChildren().stream().filter(javafx.scene.Node::isManaged).count() - 1;
        double more = airy ? 0 : 34 + 8 * gaps;
        boolean room = card.prefHeight(cw) + more <= h - 24;
        if (room != airy) { // only then: a change asks for another layout
            airy = room;
            card.setSpacing(airy ? 16 : 8);
            card.setPadding(airy ? new Insets(30, 36, 30, 36) : new Insets(14, 36, 12, 36));
        }
        double ch = card.prefHeight(cw);
        card.resizeRelocate((w - cw) / 2, Math.max(8, (h - ch) / 2), cw, ch);
    }

    public void focusFirst() {
        names.get(0).requestFocus();
    }
}
