package Controller.skybound;

import Analysis.flock.Bot;
import Analysis.flock.Personality;
import Analysis.league.Lobby;
import Analysis.store.Loadout;
import Analysis.store.Tally;
import Controller.flow.TurnFlow;
import Controller.online.ChatText;
import Controller.online.MatchSearch;
import Controller.online.RoomCode;
import Controller.online.RoomGuest;
import Controller.online.RoomHost;
import Controller.online.Seats;
import Controller.online.Server;
import Controller.online.WebCode;
import Controller.record.Decision;
import Controller.record.Mode;
import Controller.record.Recording;
import Controller.record.SaveFile;
import Controller.record.Seating;
import Controller.record.TableSetup;
import Model.Difficulty;
import Model.GameSetup;
import Model.PlayerColor;
import View.skybound.app.ChatPanel;
import View.skybound.app.SetupScreen;
import View.skybound.app.SoundBank;
import View.skybound.app.Ui;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Playing online: one player opens a room, the others type its code, and everyone sees the same game on their own
 * computer. Or the game server finds opponents near one's rank. Without the server there are still rooms on one Wi-Fi. This class shows the room and connects it with the {@link GameDirector}; the talking between the computers
 * is {@link RoomHost} and {@link RoomGuest}.
 */
final class OnlinePlay {

    private static final PlayerColor[] COLORS = {PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE,
        PlayerColor.RED};
    private static final Personality[] FILL = {Personality.OWL, Personality.FALCON, Personality.SPARROW};

    private final SkyboundApp app;
    private RoomHost host;
    private RoomGuest guest;
    /** On the way into a room that hasn't answered yet. */
    private RoomGuest joining;
    private String me = "";
    /** The room's code as the players see it. */
    private String code = "";
    /** The same without the dash, for a room on the game server; null for one on this network. */
    private String web;
    /** Looks for opponents: one player alone, or two friends in their room. */
    private MatchSearch search;
    /** Not only friends are in the room. */
    private boolean strangers;
    /** The four seats the server gave out, null for a computer player; null when the host decides. */
    private List<String> arranged;
    /** For a guest: the host looks for opponents. */
    private boolean looking;
    private int found;
    private Label searchText;
    /** Counts the doors that were opened, so that an old one that answers late is not used any more. */
    private int attempt;
    private List<String> names = List.of();
    private Region sheet;
    private VBox lobby;
    /** The room's chat, the same one in the lobby and in every game of this room. */
    private ChatPanel chat;
    /** The last online game this computer started, also while a replay is on screen. */
    private TurnFlow live;

    // what the host chooses
    private Mode mode = Mode.CLASSIC;
    /** A ranked game, for one or for two together; {@link #mode} waits for the other games. */
    private boolean ranked;
    private boolean duo;
    /** What the last search was for, to look again; null when two friends looked together. */
    private Kind looked;
    private List<Integer> ranks = List.of();
    private Difficulty level = Difficulty.MEDIUM;
    private boolean fill = true;
    private int turn;
    private TableSetup table;
    private List<String> wire = List.of();
    private java.util.function.Function<String, Loadout> wardrobe = name -> Loadout.NONE;
    private SaveFile.Extras extras;
    private int ownSeat = -1;
    private Long helpedIn;
    private final Map<Integer, Long> dealt = new java.util.HashMap<>();
    private final Set<Integer> waitingForDeal = new java.util.HashSet<>();

    OnlinePlay(SkyboundApp app) {
        this.app = app;
    }

    /** Where to look up what the player of this computer wears, by name. Asked on every way into a room or game. */
    void setWardrobe(java.util.function.Function<String, Loadout> wardrobe) {
        this.wardrobe = wardrobe;
    }

    private Loadout ownLook() {
        Loadout l = wardrobe.apply(me);
        return l == null ? Loadout.NONE : l;
    }

    /**
     * The match number, looks and earlier tallies of the last online game, the same on every computer. Known before
     * {@link SkyboundApp#startGame} runs, and still there after the room has closed. Null before the first.
     */
    SaveFile.Extras extras() {
        if (extras == null || table == null) {
            return extras;
        }
        // the host's list can't tell this computer's player from the other people who are out
        Map<PlayerColor, String> fallen = new EnumMap<>(PlayerColor.class);
        for (TableSetup.Seat s : table.fallen()) {
            String by = extras.fallen().getOrDefault(s.color(), "");
            fallen.put(s.color(), !by.equals(Seats.PERSON) && !by.equals(Seats.FRIEND) ? by
                    : s.name().equalsIgnoreCase(me) ? Seats.PERSON : Seats.FRIEND);
        }
        Map<PlayerColor, Tally> tallies = new EnumMap<>(PlayerColor.class);
        tallies.putAll(extras.tallies());
        if (helpedIn != null && helpedIn == extras.match()) { // the host doesn't hear of a guest's Step Away
            java.util.stream.Stream.concat(table.seats().stream(), table.fallen().stream())
                    .filter(s -> s.name().equalsIgnoreCase(me))
                    .forEach(s -> tallies.merge(s.color(), new Tally(0, List.of(), true), Tally::plus));
        }
        return new SaveFile.Extras(extras.match(), extras.looks(), tallies, fallen);
    }

    /** A computer player played for this computer's player in a round of the present match. */
    void wasHelped() {
        helpedIn = extras == null ? null : (Long) extras.match();
    }

    /** What everyone in the last online game wears; who isn't in it has the plain look. */
    Map<PlayerColor, Loadout> looks() {
        return extras == null ? Map.of() : extras.looks();
    }

    /** The seat of this computer's own player in the last online game, or -1 for one who only watches. */
    int ownSeat() {
        return ownSeat;
    }

    boolean isOn() {
        return host != null || guest != null;
    }

    boolean isHost() {
        return host != null;
    }

    String hostName() {
        return names.isEmpty() ? "The host" : names.get(0);
    }

    String leavingCode() {
        return code;
    }

    String leavingText() {
        return isHost() ? "You opened this room: when you leave, it closes. The others can finish the game with "
                + "computer players."
                : "The Owl plays for you when you leave. You can come back with the same name and the code " + code + ".";
    }

    // ---- the door --------------------------------------------------------------------------------------------------

    /** What a room begins with; the host may change it there. */
    record Kind(Mode mode, boolean ranked, boolean duo) {

        /** {@code id} is a {@link Mode}'s name, or RANKED_SOLO or RANKED_DUO. */
        static Kind of(String id) {
            boolean ranked = id.startsWith(SetupScreen.RANKED);
            return new Kind(ranked ? Mode.CLASSIC : Mode.valueOf(id), ranked, id.equals(SetupScreen.RANKED_DUO));
        }
    }

    /** What is wrong with the way {@code text} is written as a room's code, or "". */
    static String codeProblem(String text) {
        return RoomCode.parse(text) != null || WebCode.parse(text) != null ? ""
                : "A room code has six letters and digits, like K7M-3QX, or nine on the same Wi-Fi.";
    }

    /** Asks for the name, then opens a room whose lobby has this mode chosen (see {@link Kind#of}). */
    void friends(String modeId) {
        Kind kind = Kind.of(modeId);
        door("Play with friends", title(kind),
                Server.isKnown() ? "Open a room and tell your friends its code. They can be anywhere."
                        : "One player opens a room and tells the others its code. All computers must be on the same "
                        + "Wi-Fi or phone hotspot.", null, "Open a Room", problem -> {
                    if (!kind.ranked() || mayRank(problem)) {
                        openRoom(kind, problem);
                    }
                });
    }

    private static String title(Kind kind) {
        return kind.ranked() ? kind.duo() ? "Ranked Duo" : "Ranked Solo" : kind.mode().title();
    }

    private boolean mayRank(Label problem) {
        if (!app.mayRank(me)) {
            problem.setText("Ranked is played with the name of your account.");
            return false;
        }
        return true;
    }

    /** Asks for the name, then looks for players near this one's rank. */
    void match(String modeId) {
        Kind kind = Kind.of(modeId);
        door("Find a match", title(kind), kind.ranked() ? "Players near your rank, from anywhere. After 30 "
                + "seconds computer players take the empty seats." : "Players from anywhere. After 30 seconds computer "
                + "players take the empty seats.", null, "Find a match", problem -> {
                    if (!kind.ranked() || mayRank(problem)) {
                        findMatch(kind);
                    }
                });
    }

    /** Asks for the name, then goes into the room with this code; it can still be corrected here. */
    void join(String text) {
        TextField where = new TextField(text);
        where.setPromptText("Room code");
        where.setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        door("Join a room", null, "The host has already chosen what you play.", where, "Join", problem -> {
            problem.setText(codeProblem(where.getText()));
            if (problem.getText().isEmpty()) {
                app.playScreen().showCode(where.getText());
                joinRoom(RoomCode.parse(where.getText()), WebCode.parse(where.getText()), problem);
            }
        });
    }

    /** Every way into a room asks who is playing. {@code what} and {@code where} may be null. */
    private void door(String title, String what, String text, TextField where, String go,
                      java.util.function.Consumer<Label> then) {
        leave();
        TextField name = new TextField(me);
        name.setPromptText("Your name");
        Label problem = problem();
        Button on = Ui.button(go, "primary", () -> {
            if (named(name, problem)) {
                then.accept(problem);
            }
        });
        on.setMinWidth(Region.USE_PREF_SIZE);
        VBox body = SkyboundApp.column(14);
        if (what != null) {
            body.getChildren().add(Ui.label(what, "h3"));
        }
        body.getChildren().addAll(wrapped(text), name);
        name.setOnAction(e -> on.fire());
        if (where != null) {
            where.setOnAction(e -> on.fire());
            body.getChildren().add(where);
        }
        body.getChildren().add(problem);
        show(title, body, on);
        Platform.runLater(name::requestFocus);
    }

    /** The name the door begins with: the signed-in player's. */
    void setName(String name) {
        me = name;
    }

    private boolean named(TextField name, Label problem) {
        String n = name.getText().strip().replaceAll("\\s+", " ");
        GameSetup check = new GameSetup(); // the model's own rules for a name
        check.addPlayer(n, PlayerColor.GREEN);
        check.addPlayer(n.equals("x") ? "y" : "x", PlayerColor.BLUE);
        List<GameSetup.Problem> all = check.validate();
        problem.setText(!all.isEmpty() ? all.get(0).message() : n.length() > 20 ? "Keep the name to 20 characters or less."
                : "");
        if (problem.getText().isEmpty() && app.isAdminName(n)) {
            problem.setText("Choose another name for playing online."); // a login's name isn't shown to others
        }
        me = n;
        return problem.getText().isEmpty();
    }

    /** Something that takes a moment and may fail, away from the screen's thread. */
    private interface Slow {
        void run() throws IOException;
    }

    private static void away(Slow work, java.util.function.Consumer<IOException> failed) {
        Thread t = new Thread(() -> {
            try {
                work.run();
            } catch (IOException e) {
                Platform.runLater(() -> failed.accept(e));
            }
        }, "room door");
        t.setDaemon(true);
        t.start();
    }

    /** Whatever was on its way isn't wanted any more. */
    private int newAttempt() {
        if (joining != null) {
            joining.close();
            joining = null;
        }
        return ++attempt;
    }

    /** Opens a room on the game server; when that can't be reached, one for this Wi-Fi. */
    private void openRoom(Kind kind, Label problem) {
        mode = kind.mode();
        ranked = kind.ranked();
        duo = kind.duo();
        if (!Server.isKnown()) {
            openNear(problem);
            return;
        }
        problem.setText("Opening the room…");
        openFar(WebCode.random(), this::showLobby, () -> openNear(problem));
    }

    private void openNear(Label problem) {
        newAttempt();
        try {
            host = new RoomHost(me, Platform::runLater, new HostEars());
        } catch (IOException e) {
            problem.setText("The room couldn't be opened: " + e.getMessage());
            return;
        }
        web = null;
        code = host.code().toString();
        opened();
        showLobby();
    }

    /** Opens the room {@code c} on the game server, then runs {@code then}. */
    private void openFar(String c, Runnable then, Runnable failed) {
        int mine = newAttempt();
        String name = me;
        away(() -> {
            RoomHost h = new RoomHost(name, Platform::runLater, new HostEars(), c);
            Platform.runLater(() -> {
                if (mine != attempt) {
                    h.close(); // the player went elsewhere meanwhile
                    return;
                }
                host = h;
                web = c;
                code = WebCode.show(c);
                if (strangers) {
                    h.setStrangers(); // before anybody who waits at the door comes in
                }
                opened();
                then.run();
            });
        }, e -> {
            if (mine == attempt) {
                failed.run();
            }
        });
    }

    private void opened() {
        host.setRank(ownRank());
        names = host.names();
        turn = 0;
    }

    /** Exactly one of the two codes is given: a room on this network, or one on the game server. */
    private void joinRoom(RoomCode near, String far, Label problem) {
        problem.setText("Looking for the room…");
        web = far;
        code = far == null ? near.toString() : WebCode.show(far);
        enter(near, far, 0, problem, e -> problem.setText(far == null
                ? "No room answers at this code. Check the code, that both computers are on the same Wi-Fi or hotspot, "
                + "and that Windows allowed the host's game."
                : e instanceof Server.Refused ? "There is no room with this code now. Check it with the host."
                : "The game server can't be reached. Check your internet connection."));
    }

    private void enter(RoomCode near, String far, int patience, Label problem,
                       java.util.function.Consumer<IOException> failed) {
        int mine = newAttempt();
        int rank = ownRank();
        Loadout look = ownLook();
        String name = me;
        GuestEars ears = new GuestEars(problem);
        RoomGuest g = new RoomGuest(Platform::runLater, ears);
        ears.own = g;
        joining = g;
        away(() -> {
            if (far == null) {
                g.join(near, name, rank, look);
            } else {
                g.join(far, name, rank, look, patience);
            }
            Platform.runLater(() -> {
                if (mine != attempt) {
                    g.close(); // the player went elsewhere meanwhile
                }
            });
        }, e -> {
            if (mine == attempt) {
                failed.accept(e);
            }
        });
    }

    // ---- finding opponents -----------------------------------------------------------------------------------------

    /** One player looks for others who want to play the same. */
    private void findMatch(Kind kind) {
        leave();
        looked = kind;
        mode = kind.mode();
        ranked = kind.ranked();
        duo = kind.duo();
        level = Difficulty.MEDIUM; // of a match nobody chooses the level
        searchText = Ui.label("", "h3");
        Label state = wrapped(ranked ? "Looking for players near your rank…" : "Looking for opponents…");
        show(title(kind), SkyboundApp.column(12, searchText, state));
        startSearch(List.of(me), WebCode.random(), state);
    }

    private void startSearch(List<String> who, String own, Label state) {
        newAttempt();
        found = 0;
        MatchSearch s = new MatchSearch(Platform::runLater, new MatchSearch.Listener() {
            @Override
            public void waiting(int people) {
                found = people;
            }

            @Override
            public void host(String c, List<String> seats) {
                search = null;
                arranged = seats;
                boolean others = seats.stream().anyMatch(n -> n != null && !who.contains(n));
                if (host != null) { // two friends: the others come into their room
                    host.setLooking(false);
                    if (others) {
                        meet();
                        host.setStrangers();
                    }
                    await(host);
                    fillLobby();
                    return;
                }
                state.setText("Match found");
                if (others) {
                    meet();
                }
                openFar(c, () -> await(host), () -> lostMatch(state));
            }

            @Override
            public void join(String c) {
                search = null;
                if (host != null) { // two friends go into the others' room together
                    host.move(c);
                    host = null;
                    goOn(c);
                } else {
                    follow(c, state);
                }
            }

            @Override
            public void failed() {
                noServer(state);
            }
        });
        search = s;
        // without ranks everybody fits everybody
        int rank = !ranked ? 0 : host == null ? ownRank() : rankedLobby().rank().index();
        boolean two = pairs();
        String queue = ranked ? MatchSearch.RANKED : MatchSearch.queue(mode);
        away(() -> s.start(queue, two, who, rank, own), e -> {
            if (search == s) {
                noServer(state);
            }
        });
        clock(s, System.nanoTime());
    }

    private void noServer(Label state) {
        search = null;
        searchText.setText("");
        state.setText("The game server can't be reached. Check your internet connection.");
        if (host != null) {
            host.setLooking(false);
            fillLobby();
            lobby.getChildren().add(wrapped(state.getText()));
        }
    }

    /** Shows how long the search takes, as long as it goes on. */
    private void clock(MatchSearch s, long start) {
        if (search != s) {
            return;
        }
        long sec = (System.nanoTime() - start) / 1_000_000_000L;
        if (searchText != null) {
            searchText.setText(String.format("%d:%02d", sec / 60, sec % 60)
                    + (found > 0 ? "  ·  " + (found == 1 ? "1 player is looking" : found + " players are looking") : ""));
        }
        javafx.animation.PauseTransition tick = new javafx.animation.PauseTransition(javafx.util.Duration.millis(500));
        tick.setOnFinished(e -> clock(s, start));
        tick.play();
    }

    /** Two friends in their room look for another duo. */
    private void findOpponents(Label state) {
        looked = null;
        host.setLooking(true);
        startSearch(List.copyOf(names), web, state);
        fillLobby();
    }

    private void stopSearch() {
        if (search != null) {
            search.cancel();
            search = null;
            if (host != null) {
                host.setLooking(false);
            }
        }
    }

    /** The same for two friends: their own room is over. */
    private void goOn(String c) {
        looked = null; // only the host of the two knows what they were looking for
        Label state = wrapped("");
        show("Find a match", SkyboundApp.column(12, state));
        follow(c, state);
    }

    /** Goes into the room of a match; its host may need a moment to open it. */
    private void follow(String c, Label state) {
        meet();
        web = c;
        code = WebCode.show(c);
        state.setText("Match found");
        enter(null, c, 12_000, state, e -> lostMatch(state));
        int mine = attempt;
        javafx.animation.PauseTransition late = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(30));
        late.setOnFinished(e -> {
            if (mine == attempt && live == null) {
                lostMatch(state); // the host has stopped looking just as we were sent there
            }
        });
        late.play();
    }

    private void lostMatch(Label state) {
        Kind again = looked;
        leave();
        app.shell().confirm("The match fell through", "Somebody's connection was lost before the game began.",
                "Look Again", "Main Menu", () -> {
                    if (again == null) {
                        app.showPlay();
                    } else {
                        findMatch(again);
                    }
                }, app::showMenu);
    }

    /** From now on not only friends are in the room: ready-made phrases only. */
    private void meet() {
        strangers = true;
        chat = null;
    }

    /** Starts when everyone the server named is here, or without those who don't come. */
    private void await(RoomHost h) {
        javafx.animation.PauseTransition enough = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(12));
        enough.setOnFinished(e -> {
            if (host == h && live == null) {
                again();
            }
        });
        enough.play();
        startIfAll();
    }

    private void startIfAll() {
        if (host != null && arranged != null && live == null && host.names().containsAll(
                arranged.stream().filter(java.util.Objects::nonNull).toList())) {
            again();
        }
    }

    private int ownRank() {
        return app.rank(me).index();
    }

    /** Tells the room this player's rank after a ranked game. */
    void rankChanged(int rank) {
        if (host != null) {
            host.setRank(rank);
        } else if (guest != null) {
            guest.setRank(rank);
        }
    }

    /** The lobby of everyone who is in the room. */
    private Lobby rankedLobby() {
        return Lobby.of(host.ranks().stream().map(i -> Lobby.at(i).rank()).toList());
    }

    /** Leaves or closes the room, if there is one. */
    void leave() {
        newAttempt();
        stopSearch();
        app.questions().stop();
        strangers = false;
        arranged = null;
        looking = false;
        if (host != null) {
            host.close();
            host = null;
        }
        if (guest != null) {
            guest.close();
            guest = null;
        }
        live = null;
        table = null;
        chat = null;
        app.gameScreen().setChat(null);
        close();
    }

    // ---- the chat --------------------------------------------------------------------------------------------------

    private ChatPanel chat() {
        if (chat == null) {
            chat = new ChatPanel(ChatText.LONGEST, text -> {
                if (host != null) {
                    host.say(text);
                } else if (guest != null) {
                    guest.say(text);
                }
            }, Reader.isPossible() ? () -> app.setSettings(app.settings().withHearChat(
                    !app.settings().more().hearChat())) : null);
            showVoice();
            if (strangers) {
                chat.onlyReady();
            }
        }
        return chat;
    }

    private void said(String name, String text) {
        boolean own = name.equalsIgnoreCase(me);
        if (strangers && !ChatPanel.isReady(text)) {
            return; // whatever the other computers let through
        }
        chat().add(own ? null : name, text);
        if (!own) {
            app.sound().play(SoundBank.Cue.SOFT);
        }
        app.readChat(own ? null : name, text); // one's own too: that way everyone knows how it sounds to the others
    }

    /** The chat's button follows the setting. */
    void showVoice() {
        if (chat != null) {
            chat.setVoice(app.settings().more().hearChat());
        }
    }

    /** Tells the player something in the chat; false when there is none. */
    boolean note(String text) {
        if (chat != null) {
            chat.note(text);
        }
        return chat != null;
    }

    boolean isWriting() {
        return chat != null && chat.isWriting();
    }

    /** Puts the cursor in the chat's line; false when there is no chat. */
    boolean write() {
        if (chat != null) {
            chat.write();
        }
        return chat != null;
    }

    // ---- the lobby -------------------------------------------------------------------------------------------------

    private void showLobby() {
        VBox inner = SkyboundApp.column(14);
        app.gameScreen().setChat(null);
        chat().place(false);
        // the chat stays while the list beside it is made anew, so nobody loses the cursor when a player comes in
        Region list = new View.skybound.app.FitScroll(inner, () -> app.shell().getHeight() - 210);
        HBox.setHgrow(list, javafx.scene.layout.Priority.ALWAYS);
        double k = app.settings().uiScale();
        chat().setMinWidth(280 * k);
        chat().setPrefWidth(320 * k);
        HBox body = new HBox(26, list, chat());
        show(isHost() ? "Your Room" : hostName() + "'s Room", body);
        ((Region) sheet.getChildrenUnmodifiable().get(0)).setMaxWidth(Math.min(1060 * k, app.shell().getWidth() - 40));
        lobby = inner;
        fillLobby();
    }

    private void fillLobby() {
        if (lobby == null) {
            return;
        }
        lobby.getChildren().clear();
        if (isHost()) {
            Label big = Ui.plain(code, "h1");
            // plain digits: the title font's old-style 0 and 1 look like o and I
            big.setStyle("-fx-font-family: 'Segoe UI Semibold';");
            big.setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
            Button copy = Ui.button("Copy", "quiet", () -> {
                var text = new javafx.scene.input.ClipboardContent();
                text.putString(code);
                javafx.scene.input.Clipboard.getSystemClipboard().setContent(text);
            });
            lobby.getChildren().addAll(SkyboundApp.row(big, Ui.spacer(), copy),
                    wrapped(web != null ? "Your friends choose Play and type this code. They can be anywhere."
                            : (Server.isKnown() ? "The game server can't be reached, so this room is only for "
                            + "computers on the same Wi-Fi.\n" : "")
                            + "The others choose Play and type this code. If Windows asks, allow access."));
        }
        VBox people = SkyboundApp.column(6);
        List<Integer> of = isHost() ? host.ranks() : ranks;
        List<String[]> seats = isHost() ? seating() : names.stream().map(n -> new String[]{n, ""}).toList();
        for (int i = 0; i < seats.size(); i++) {
            String[] s = seats.get(i);
            int at = names.indexOf(s[0]);
            String rank = at >= 0 && at < of.size() ? Lobby.at(of.get(at)).rank().title() : "";
            HBox line = isHost() ? SkyboundApp.row(Ui.emblem(app.art(), colorAt(i, seats.size()), 22),
                    Ui.auto(s[0], "h3"), Ui.label(s[1].equals(Seats.PERSON) ? rank : "computer player", "muted"))
                    : SkyboundApp.row(Ui.auto(s[0], "h3"), Ui.label(rank, "muted"));
            people.getChildren().add(line);
        }
        lobby.getChildren().add(people);
        if (!isHost()) {
            lobby.getChildren().add(Ui.label(looking ? "Looking for opponents…" : "Waiting for " + hostName()
                    + " to start", "muted"));
            return;
        }
        List<String> kinds = new ArrayList<>(java.util.Arrays.stream(Mode.values()).map(Mode::title).toList());
        if (ranked || app.mayRank(me)) {
            kinds.add("Ranked");
        }
        HBox modes = chips(kinds.toArray(new String[0]), ranked ? "Ranked" : mode.title(), k -> k, k -> {
            ranked = k.equals("Ranked");
            java.util.Arrays.stream(Mode.values()).filter(m -> m.title().equals(k)).forEach(m -> mode = m);
        });
        if (arranged != null && live == null) {
            lobby.getChildren().addAll(Ui.label("Match found", "h3"), wrapped("The game starts by itself."));
            return;
        }
        if (search != null) {
            searchText = Ui.label("", "h3");
            Button stop = Ui.button("Stop", "quiet", () -> {
                stopSearch();
                fillLobby();
            });
            lobby.getChildren().addAll(SkyboundApp.row(searchText, Ui.spacer(), stop),
                    wrapped("Looking for opponents…"));
            return;
        }
        HBox levels = chips(Difficulty.values(), level,
                d -> d.name().charAt(0) + d.name().substring(1).toLowerCase(), d -> level = d);
        HBox empty = chips(new Boolean[]{true, false}, fill, b -> b ? "Computer players" : "Nobody", b -> fill = b);
        var g = SkyboundApp.grid();
        g.addRow(0, Ui.label("Mode", "muted"), modes);
        if (ranked) {
            g.addRow(1, Ui.label("Kind", "muted"), chips(new Boolean[]{false, true}, duo, d -> d ? "Duo" : "Solo",
                    d -> duo = d));
            g.addRow(2, Ui.label("Lobby", "muted"), Ui.label(SkyboundApp.lobbyText(rankedLobby())));
        } else {
            g.addRow(1, Ui.label("Level", "muted"), levels);
            g.addRow(2, Ui.label("Empty seats", "muted"), empty);
        }
        lobby.getChildren().addAll(g, wrapped(ranked ? SkyboundApp.RANKED_TEXT : mode.text()));
        if (pairs() && seats.size() == 4 && (!ranked || names.size() == 4)) {
            Button other = Ui.button("Change teams", "quiet", () -> {
                turn++;
                fillLobby();
            });
            lobby.getChildren().add(SkyboundApp.row(Ui.label(seats.get(0)[0] + " & " + seats.get(2)[0] + "  against  "
                    + seats.get(1)[0] + " & " + seats.get(3)[0]), Ui.spacer(), other));
        }
        boolean enough = enough(seats);
        Button start = Ui.button("Start", "primary", this::again);
        start.setDisable(!enough);
        HBox last = SkyboundApp.row(Ui.label(enough ? "" : missing(), "muted"), Ui.spacer(), start);
        if (pairs() && web != null && names.size() == 2) {
            Label state = problem();
            Button find = Ui.button("Find Opponents", "primary", () -> findOpponents(state));
            find.setMinWidth(Region.USE_PREF_SIZE);
            start.setText("Play the Computer");
            start.getStyleClass().setAll("quiet");
            last.getChildren().add(find);
            lobby.getChildren().add(state);
        }
        lobby.getChildren().add(last);
    }

    /** Whether opposite corners play together. */
    private boolean pairs() {
        return ranked ? duo : mode == Mode.TEAMS;
    }

    private boolean enough(List<String[]> seats) {
        return ranked ? seats.size() == 4 : seats.size() >= Math.max(2, mode.fewest());
    }

    private String missing() {
        return ranked ? "Duo is for two players, or for two against two" : mode.title() + " needs " + mode.fewest()
                + " players";
    }

    private <T> HBox chips(T[] all, T on, java.util.function.Function<T, String> text,
                           java.util.function.Consumer<T> pick) {
        HBox row = new HBox(4);
        for (T t : all) {
            Button b = Ui.button(text.apply(t), "chip", () -> {
                pick.accept(t);
                fillLobby();
            });
            if (t.equals(on)) {
                b.getStyleClass().add("on");
            }
            row.getChildren().add(b);
        }
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** Who sits where: the name, and PERSON or a bird. The host is first; "Change teams" turns the others. */
    private List<String[]> seating() {
        List<String[]> all = new ArrayList<>();
        List<String> people = arranged != null ? arranged.stream().map(n -> names.contains(n) ? n : null).toList()
                : ranked ? RankedTable.seats(names, duo) : null;
        if (people != null) {
            RankedTable at = ranked ? RankedTable.of(people, rankedLobby()) : RankedTable.of(people, List.of(FILL));
            for (int i = 0; i < 4; i++) {
                all.add(new String[]{at.names().get(i), at.who().get(i)});
            }
            if (arranged == null && duo && names.size() == 4) {
                Collections.rotate(all.subList(1, 4), turn % 3);
            }
            return all;
        }
        names.forEach(n -> all.add(new String[]{n, Seats.PERSON}));
        for (int i = 0; fill && !ranked && all.size() < 4; i++) {
            String bird = FILL[i].name().charAt(0) + FILL[i].name().substring(1).toLowerCase();
            boolean taken = names.stream().anyMatch(bird::equalsIgnoreCase);
            all.add(new String[]{taken ? bird + " (computer)" : bird, FILL[i].name()});
        }
        if (all.size() == 4 && mode == Mode.TEAMS) {
            Collections.rotate(all.subList(1, 4), turn % 3);
        }
        return all;
    }

    /** Two players sit opposite each other. */
    private static PlayerColor colorAt(int seat, int of) {
        return COLORS[of == 2 ? seat * 2 : seat];
    }

    // ---- games -----------------------------------------------------------------------------------------------------

    /** Starts a new game with everyone who is in the room now. Only for the host. */
    void again() {
        if (host == null) {
            return; // the room has closed meanwhile
        }
        names = host.names();
        List<String[]> seats = seating();
        if (!enough(seats)) {
            app.shell().confirm("Not enough players", missing() + ".", "OK",
                    "Main Menu", () -> { }, app::showMenu);
            return;
        }
        app.questions().forGame(ranked ? rankedLobby().level() : level, this::startWith);
    }

    /** The questions are here: the game starts with everyone who is in the room by now. */
    private void startWith(QuestionDesk.Bank bank) {
        if (host == null) {
            return;
        }
        names = host.names();
        List<String[]> seats = seating();
        if (!enough(seats)) {
            again(); // somebody left while they were loading: it says so
            return;
        }
        List<TableSetup.Seat> at = new ArrayList<>();
        for (int i = 0; i < seats.size(); i++) {
            at.add(new TableSetup.Seat(seats.get(i)[0], colorAt(i, seats.size())));
        }
        Lobby in = ranked ? rankedLobby() : null;
        long seed = new SecureRandom().nextLong();
        Seating drawn = app.drawStarter(at, seats.stream().map(s -> s[1]).toList());
        start(ranked ? TableSetup.ranked(seed, in.level(), drawn.seats(), bank.questions(), duo, in.rank().index())
                        : new TableSetup(seed, level, drawn.seats(), bank.questions(), mode),
                drawn.who());
        app.warn(bank);
    }

    /** Starts this table on every computer. {@code who} may call the others friends; they are all people. */
    void start(TableSetup next, List<String> who) {
        start(next, who, SaveFile.Extras.of(next));
    }

    /** The same for a later round: {@code more} has the match and the tallies so far; the room fills in the looks. */
    void start(TableSetup next, List<String> who, SaveFile.Extras more) {
        if (host == null) {
            app.showMenu(); // the room has closed meanwhile
            return;
        }
        table = next;
        wire = who.stream().map(w -> w.equals(Seats.FRIEND) ? Seats.PERSON : w).toList();
        host.setLook(ownLook());
        host.start(new Recording(next), wire, more);
        extras = host.extras();
        int own = -1;
        for (int i = 0; i < next.seats().size(); i++) {
            if (wire.get(i).equals(Seats.PERSON) && next.seats().get(i).name().equalsIgnoreCase(me)) {
                own = i;
            }
        }
        play(new Recording(next), own, 0);
        for (int i = 0; i < next.seats().size(); i++) {
            if (i != own && wire.get(i).equals(Seats.PERSON) && !host.isGuest(i)) {
                app.director().friendGone(next.seats().get(i).color(), owl(i));
            }
        }
    }

    /** Shows the game here, with every seat but {@code own} (and, for the host, the birds) played elsewhere. */
    private void play(Recording game, int own, int done) {
        Map<PlayerColor, String> remote = new EnumMap<>(PlayerColor.class);
        List<String> who = new ArrayList<>(wire);
        TableSetup t = game.table();
        for (int i = 0; i < t.seats().size(); i++) {
            boolean person = wire.get(i).equals(Seats.PERSON);
            if (i != own && (person || !isHost())) {
                remote.put(t.seats().get(i).color(), person ? "online" : Personality.valueOf(wire.get(i)).title());
            }
            if (i != own && person) {
                who.set(i, Seats.FRIEND);
            }
        }
        table = t;
        ownSeat = own;
        boolean hosting = isHost();
        // the same game dealt again keeps its marks; one who comes back to it was played for meanwhile
        boolean again = live != null && live.recording().table().seed() == t.seed();
        Set<PlayerColor> helped = again ? app.director().helped()
                : done > 0 && own >= 0 ? Set.of(t.seats().get(own).color()) : Set.of();
        close();
        app.shell().closeAllSheets();
        app.startGame(game, who, 0, Map.of(), helped, new GameDirector.Link(remote, (index, d) -> {
            if (hosting && host != null) {
                host.send(index, d);
            } else if (guest != null && actingSeat(app.director().flow().game()) == own) {
                guest.send(index, d);
            }
        }, seat -> {
            if (host != null && seat >= 0) {
                deal(seat); // their game went another way: give them this one
            }
        }));
        live = app.director().flow();
        app.gameScreen().setChat(chat());
    }

    /** The seat that decides now: the owner of a pushed piece while its square is played, else whose turn it is. */
    static int actingSeat(Model.Game game) {
        return game.getPlayers().indexOf(game.getActingPlayer());
    }

    private void deal(int seat) {
        // the whole game is long: a seat that keeps asking gets it once a second
        long now = System.nanoTime();
        Long last = dealt.get(seat);
        if (last != null && now - last < 1_000_000_000L) {
            if (waitingForDeal.add(seat)) {
                TurnFlow then = live;
                javafx.animation.PauseTransition later = new javafx.animation.PauseTransition(
                        javafx.util.Duration.seconds(1));
                later.setOnFinished(e -> {
                    waitingForDeal.remove(seat);
                    if (host != null && live == then) {
                        deal(seat);
                    }
                });
                later.play();
            }
            return;
        }
        dealt.put(seat, now);
        host.welcomeBack(seat, new Recording(live.recording().table(), live.recording().decisions()), wire);
    }

    private Bot owl(int seat) {
        return Bot.of(Personality.OWL, table.seed() + seat + 17);
    }

    private boolean playing() {
        return live != null && live == app.director().flow() && !live.isStopped() && !live.game().isOver();
    }

    private final class HostEars implements RoomHost.Listener {
        @Override
        public void said(String name, String text) {
            OnlinePlay.this.said(name, text);
        }

        @Override
        public void lobby(List<String> now) {
            if (search != null && host != null && !now.equals(names)) {
                stopSearch(); // the friend has gone, or another one has come
            }
            names = now;
            fillLobby();
            startIfAll();
        }

        @Override
        public void closed() {
            if (playing()) {
                app.gameScreen().setLastEvent("The connection was lost, the Owl plays for the others");
            } else {
                leave();
                app.shell().confirm("The room is closed", "The connection to the game server was lost.", "Main Menu",
                        "Stay here", app::showMenu, () -> { });
            }
        }

        @Override
        public void decided(int seat, int index, Decision decision) {
            if (live == null) {
                return;
            }
            List<Decision> done = live.recording().decisions();
            if (index < done.size()) {
                if (!done.get(index).equals(decision)) {
                    deal(seat); // the Owl or the clock was faster
                }
            } else if (playing()) {
                app.director().hear(index, seat, decision);
            }
        }

        @Override
        public void left(int seat, String name) {
            if (playing() && seat >= 0) {
                app.director().friendGone(table.seats().get(seat).color(), owl(seat));
                app.gameScreen().setLastEvent(name + " left, the Owl plays for them");
            }
        }

        @Override
        public void back(int seat, String name) {
            if (live != null && seat < 0) { // out of a knockout, and watching it
                host.welcomeBack(name, new Recording(live.recording().table(), live.recording().decisions()), wire);
                return;
            }
            if (live != null && seat >= 0) {
                deal(seat);
                if (playing()) {
                    app.director().friendBack(table.seats().get(seat).color(), "online");
                    app.gameScreen().setLastEvent(name + " is back");
                }
            }
        }
    }

    private final class GuestEars implements RoomGuest.Listener {
        private final Label problem;
        private RoomGuest own;

        GuestEars(Label problem) {
            this.problem = problem;
        }

        /** The room has let this player in. */
        private void in() {
            guest = own;
            joining = null;
            app.playScreen().showCode(code);
        }

        @Override
        public void said(String name, String text) {
            OnlinePlay.this.said(name, text);
        }

        @Override
        public void ranks(List<Integer> now) {
            ranks = now;
        }

        @Override
        public void strangers() {
            if (!strangers) {
                meet();
            }
        }

        @Override
        public void looking(boolean on) {
            looking = on;
            fillLobby();
        }

        @Override
        public void move(String c) {
            guest = null;
            goOn(c);
        }

        @Override
        public void lobby(List<String> now) {
            boolean first = guest == null;
            in();
            names = now;
            if (strangers && live == null) {
                return; // the game starts by itself
            }
            if (first) {
                showLobby();
            } else {
                fillLobby();
            }
        }

        @Override
        public void game(SaveFile.Saved game, int seat) {
            in();
            Recording r = game.recording();
            wire = game.players();
            extras = game.extras();
            if (names.isEmpty()) { // back in a running game: there was no lobby
                names = List.of("The host");
            }
            if (r.replay().isOver()) {
                showLobby(); // it has just ended; the next one comes by itself
                return;
            }
            if (r.table().isRanked() && !app.mayRank(me)) { // the room didn't say so before
                leave();
                app.showPlay();
                app.shell().confirm("Ranked", "The host chose Ranked, and that needs an account. Sign in to play it.",
                        "Sign In", "Close", app::showSignIn, () -> { });
                return;
            }
            play(r, seat, r.size());
        }

        @Override
        public void decided(int index, Decision decision) {
            if (playing()) {
                app.director().hear(index, -1, decision);
            }
        }

        @Override
        public void refused(String why) {
            problem.setText(switch (why) {
                case "CODE" -> "That room has another code. Check it with the host.";
                case "VERSION" -> "The host has another version of the game.";
                case "TAKEN" -> "Somebody in the room already has this name.";
                case "FULL" -> "The room is full.";
                case "STARTED" -> "This game has already started. To come back, use the name you had in it.";
                default -> "The room didn't accept this name.";
            });
        }

        @Override
        public void ended() {
            if (guest != own) {
                if (guest == null) {
                    problem.setText("The room is closed.");
                }
                return;
            }
            app.settle();
            boolean cut = playing();
            Recording r = cut ? new Recording(live.recording().table(), live.recording().decisions()) : null;
            long time = cut ? live.game().getElapsed().toMillis() : 0;
            List<String> who = wire.stream().map(w -> w.equals(Seats.PERSON) ? Personality.OWL.name() : w)
                    .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
            Set<PlayerColor> helped = cut ? app.director().helped() : Set.of();
            SaveFile.Extras more = extras(); // while the table is still known
            String was = code;
            leave();
            if (!cut) {
                app.shell().confirm("The room is closed", "The host left, or the connection was lost.", "Main Menu",
                        "Stay here", app::showMenu, () -> { });
                return;
            }
            for (int i = 0; i < who.size(); i++) {
                if (wire.get(i).equals(Seats.PERSON) && r.table().seats().get(i).name().equalsIgnoreCase(me)) {
                    who.set(i, Seats.PERSON);
                }
            }
            app.director().stop();
            app.shell().choose("The connection is lost", "The host left, or the network did. You can try the room "
                            + "again, or finish this game against computer players."
                            + (r.table().isRanked() ? "\nA ranked game that isn't finished counts as a loss." : ""), "Try Again", () -> {
                        app.showMenu();
                        join(was);
                    }, "Finish It Here", () -> app.finishHere(r, who, time, helped, more), "Main Menu", () -> {
                        app.quitRanked();
                        app.showMenu();
                    });
        }
    }

    // ---- sheets ----------------------------------------------------------------------------------------------------

    private void show(String title, Region body, Button... more) {
        close();
        Region[] mine = new Region[1];
        List<Button> actions = new ArrayList<>(List.of(Ui.button(isOn() ? "Leave Room" : "Close", "quiet", () -> {
            leave();
            app.shell().closeSheet(mine[0]);
        })));
        actions.addAll(List.of(more));
        mine[0] = app.shell().sheet(title, body, actions.toArray(new Button[0]));
        sheet = mine[0];
        // a click beside the sheet or Esc leaves the room too: nobody stays in one they can't see
        sheet.sceneProperty().addListener((o, was, is) -> {
            if (is == null && sheet == mine[0]) {
                sheet = null;
                leave();
            }
        });
    }

    private void close() {
        Region old = sheet;
        sheet = null;
        lobby = null;
        if (old != null) {
            app.shell().closeSheet(old);
        }
    }

    private static Label problem() {
        Label l = wrapped("");
        l.managedProperty().bind(l.textProperty().isNotEmpty());
        return l;
    }

    private static Label wrapped(String text) {
        Label l = Ui.label(text, "muted");
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        return l;
    }
}
