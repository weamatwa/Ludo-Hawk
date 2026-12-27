package Controller.skybound;

import Analysis.progress.AwayStory;
import Analysis.Fraction;
import Analysis.HawkVision;
import Analysis.Leader;
import Analysis.Revenge;
import Analysis.league.League;
import Analysis.league.Lobby;
import Analysis.league.LuckyHint;
import Analysis.league.Rank;
import Analysis.flock.Personality;
import Analysis.academy.Insight;
import Analysis.flock.Bot;
import Controller.flow.Beat;
import Controller.flow.Prompt;
import Controller.flow.Stage;
import Controller.flow.TurnFlow;
import Controller.record.Mode;
import Controller.record.Recording;
import Controller.record.SaveFile;
import Model.AnswerResult;
import Model.Board;
import Model.Cell;
import Model.Difficulty;
import Model.Game;
import Model.GameResult;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.TurnPhase;
import View.skybound.app.BoardCanvas;
import View.skybound.app.GameScreen;
import View.skybound.app.HawkActor;
import View.skybound.app.InsightBox;
import View.skybound.app.SkyDraw;
import View.skybound.app.SkyboundShell;
import View.skybound.app.SoundBank;
import View.skybound.app.Ui;
import View.skybound.app.ViewSettings;
import View.skybound.app.StrikeCutIn;
import View.skybound.app.StrikeLines;
import View.skybound.app.VisionView;
import View.skybound.art.rider.Mood;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Runs one game on the Skybound game screen (the controller of that screen, MVC). It is the {@link Stage} of the
 * {@link TurnFlow}: each beat becomes an animation, each prompt enables the matching input. Bots think on a thread of
 * their own; Hawk Vision is worked out on another, on a copy of the game.
 */
public final class GameDirector implements Stage {

    /** Vision uses each player gets per game. */
    public static final int VISION_USES = 3;
    /** So many captures of a game get the whole cut-in. */
    private static final int FULL_CUT_INS = 3;

    /** What happens when the game ends or is left. */
    public interface Exit {
        void over(TurnFlow flow, GameResult result);

        void left(TurnFlow flow, boolean save);
    }

    private final GameScreen screen;
    private final SkyboundShell shell;
    private final SoundBank sound;
    private final Supplier<ViewSettings> settings;
    private final Exit exit;
    private final ExecutorService thinking = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "bot and vision thinking");
        t.setDaemon(true);
        return t;
    });

    private TurnFlow flow;
    /** Who wears the crown in the list of players. */
    private Leader leader = new Leader();
    private Revenge revenge = new Revenge();
    private Map<PlayerColor, League.Perks> perks = Map.of();
    private final Map<PlayerColor, Integer> hintsLeft = new EnumMap<>(PlayerColor.class);
    private final Map<PlayerColor, Integer> adviceLeft = new EnumMap<>(PlayerColor.class);
    /** The choice the hawk has given its advice for. */
    private Prompt advised;
    private Map<PlayerColor, Bot> bots = Map.of();
    private final Map<PlayerColor, Integer> visionLeft = new EnumMap<>(PlayerColor.class);
    private boolean visionOn;
    private long visionTicket;
    private double botPace = 1;
    private boolean paused;
    private boolean timeKnown = true;
    private boolean draws;
    private boolean strikes;
    /** How many pieces each player has captured since the game was opened. */
    private final Map<PlayerColor, Integer> captures = new EnumMap<>(PlayerColor.class);
    private boolean answeredByPerson;
    private BiConsumer<Player, AnswerResult> onAnswer = (p, a) -> { };
    /** The people who stepped away: who plays for them, and the decision it started at. */
    private final Map<PlayerColor, Away> away = new EnumMap<>(PlayerColor.class);
    /** Everyone a bird has played for in this game, also after they came back. */
    /** After so many choices in a row that the clock made, the person counts as away. */
    private static final int LATE_IS_AWAY = 3;
    private final Map<PlayerColor, Integer> lateInARow = new EnumMap<>(PlayerColor.class);
    private final Set<PlayerColor> helped = java.util.EnumSet.noneOf(PlayerColor.class);
    private Map<PlayerColor, String> who = Map.of();

    private record Away(Bot bird, int since) { }

    /**
     * A game with players at other computers.
     *
     * @param remote the seats played elsewhere, with what to call who plays them
     * @param tell hears every decision this game plays, with its number
     * @param misfit hears the seat whose decision was not one the game allows
     */
    record Link(Map<PlayerColor, String> remote, BiConsumer<Integer, Controller.record.Decision> tell,
                java.util.function.IntConsumer misfit) { }

    private record Heard(int seat, Controller.record.Decision decision) { }

    /** At most this long for one choice when others wait at their own computers. */
    static final int ONLINE_SECONDS = 60;
    /** An explanation stays open this long at most, online. */
    private static final int ONLINE_READING = 15;

    private Link link;
    private final Map<PlayerColor, String> remote = new EnumMap<>(PlayerColor.class);
    /** Every seat that began as somebody else's computer. */
    private final Set<PlayerColor> friends = java.util.EnumSet.noneOf(PlayerColor.class);
    /** Decisions from other computers this game hasn't come to yet, by number. */
    private final Map<Integer, Heard> heard = new HashMap<>();
    /** The choice the turn clock runs for, and what is left of it. */
    private Prompt timed;
    private double secondsLeft;
    /** The choice somebody at another computer has to make, and how long it has been open here. */
    private Prompt awaited;
    private double waited;
    /** A quick choice at another computer passes without a word; after this many seconds the wait is explained. */
    private static final double QUIET_WAIT = 3;
    /** The player the screen shows as current. It changes with the turn-change beat, not when the model moves on. */
    private Player shown;
    /** Ticks the game clock on screen twice a second. */
    private final javafx.animation.Timeline clockTick = new javafx.animation.Timeline(
            new javafx.animation.KeyFrame(Duration.millis(500), e -> {
                countDown();
                showClock();
            }));
    private final List<Runnable> afterPause = new ArrayList<>();

    public GameDirector(GameScreen screen, SkyboundShell shell, SoundBank sound, Supplier<ViewSettings> settings,
                        Exit exit) {
        this.screen = screen;
        this.shell = shell;
        this.sound = sound;
        this.settings = settings;
        this.exit = exit;
        screen.onRoll(this::rollPressed);
        screen.onVision(this::toggleVision);
        screen.onAdvice(this::giveAdvice);
        screen.board().setOnPieceChosen(this::pieceChosen);
        screen.board().setOnPieceHovered(p -> { });
        screen.board().setOnPieceSelected(p -> {
            if (flow != null && flow.prompt() instanceof Prompt.PickMove) {
                screen.setHint(p == null ? "Choose a piece"
                        : settings.get().more().onePress() ? "Press Space to move" : "Click again to move");
            }
        });
    }

    private Tips tips;
    private java.util.function.Consumer<Model.Question> onAsked = q -> { };

    void setTips(Tips t) {
        tips = t;
    }

    /** {@code handler} is told the question a person at this computer has to answer, and null when it is closed. */
    void onAsked(java.util.function.Consumer<Model.Question> handler) {
        onAsked = handler;
    }

    /** At most one tip for a choice: the first that fits and wasn't shown yet. */
    private void showTip(Prompt prompt, boolean person) {
        screen.showTip(null);
        if (!person || tips == null || !settings.get().more().tips()) {
            return;
        }
        List<Tips.Tip> fit = new ArrayList<>();
        if (prompt instanceof Prompt.Roll r) {
            fit.add(Tips.Tip.ROLL);
            if (r.hint().contains("roll again")) {
                fit.add(Tips.Tip.SIX);
            } else if (!(tips.isNew(Tips.Tip.MOVE) && tips.isNew(Tips.Tip.PRESS))) {
                fit.add(Tips.Tip.VISION);
            }
        } else if (prompt instanceof Prompt.PickMove m) {
            fit.add(settings.get().more().onePress() ? Tips.Tip.PRESS : Tips.Tip.MOVE);
            if (m.moves().stream().anyMatch(this::captures)) {
                fit.add(Tips.Tip.CAPTURE);
                fit.add(Tips.Tip.HAWK);
            }
        } else if (prompt instanceof Prompt.Answer) {
            fit.add(Tips.Tip.QUESTION);
        } else if (prompt instanceof Prompt.PickOpponent) {
            fit.add(Tips.Tip.SEND_BACK);
        }
        fit.stream().filter(tips::isNew).findFirst().ifPresent(t -> {
            tips.shown(t);
            screen.showTip(t.text);
        });
    }

    /** Whether the move lands on a lone opponent's piece. */
    private boolean captures(Move move) {
        return prey(move) != null;
    }

    /** The lone opponent's piece the move lands on, or null. */
    private Piece prey(Move move) {
        Board b = flow.game().getBoard();
        Model.Square to = b.squareAt(move.piece().getColor(), move.to());
        if (move.leavesCastle() || to == null || to.getType().isSafe()) {
            return null;
        }
        List<Piece> there = flow.game().piecesOn(to).stream()
                .filter(p -> p.getColor() != move.piece().getColor()).toList();
        return there.size() == 1 ? there.get(0) : null;
    }

    /** {@code handler} is told how a person answered, never about a bird or a replay. */
    public void onAnswer(BiConsumer<Player, AnswerResult> handler) {
        onAnswer = handler;
    }

    // ---- stepping away -------------------------------------------------------------------------------------------

    /** The people at the table, away or not. */
    List<Player> people() {
        return flow == null ? List.of() : flow.game().getPlayers().stream()
                .filter(p -> !bots.containsKey(p.getColor()) && !friends.contains(p.getColor()) && !p.isFinished())
                .toList();
    }

    boolean isAway(PlayerColor c) {
        return away.containsKey(c);
    }

    Set<PlayerColor> helped() {
        return java.util.EnumSet.copyOf(helped);
    }

    /** Marks who already had help before the game was saved. */
    void setHelped(Set<PlayerColor> colors) {
        helped.addAll(colors);
    }

    /** From now on {@code bird} plays for this person, until {@link #comeBack}. */
    void stepAway(PlayerColor c, Bot bird) {
        if (flow == null || bots.containsKey(c) || away.containsKey(c)) {
            return;
        }
        away.put(c, new Away(bird, flow.recording().size()));
        helped.add(c);
        seatChanged(c);
    }

    /** The person plays again. Returns what happened meanwhile. */
    List<String> comeBack(PlayerColor c) {
        Away a = away.remove(c);
        if (a == null) {
            return List.of();
        }
        seatChanged(c);
        return AwayStory.of(new Recording(flow.recording().table(), flow.recording().decisions()), a.since(), c);
    }

    /**
     * Offers the open choice again to whoever has the seat now. A question that is already open stays with the one who
     * got it: a person still answers it, and a bird's answer still counts.
     */
    private void seatChanged(PlayerColor c) {
        Map<PlayerColor, String> titles = new HashMap<>(who);
        away.forEach((color, a) -> titles.put(color, a.bird().title() + " plays" + partnerOf(color)));
        screen.setWho(titles);
        Player now = flow.game().isOver() ? null : flow.game().getActingPlayer();
        Prompt open = flow.prompt();
        if (now != null && now.getColor() == c && open != null && !(open instanceof Prompt.Answer)) {
            visionOff();
            await(open);
        }
    }

    // ---- players at other computers -------------------------------------------------------------------------------

    /** Decision number {@code index} was made at another computer; it is played when this game comes to it. */
    void hear(int index, int seat, Controller.record.Decision d) {
        if (flow == null || link == null || flow.game().isOver() || index < flow.recording().size()) {
            return;
        }
        heard.put(index, new Heard(seat, d));
        playHeard();
    }

    private void playHeard() {
        if (flow == null || link == null || flow.prompt() == null || flow.prompt() instanceof Prompt.Over) {
            return;
        }
        Heard h = heard.remove(flow.recording().size());
        if (h == null) {
            return;
        }
        int seat = OnlinePlay.actingSeat(flow.game());
        if (h.seat() >= 0 && h.seat() != seat || !flow.play(h.decision())) {
            link.misfit().accept(h.seat());
        }
    }

    /** The player at another computer is gone: {@code bird} plays for them until {@link #friendBack}. */
    void friendGone(PlayerColor c, Bot bird) {
        if (flow == null || link == null || remote.remove(c) == null) {
            return;
        }
        heard.clear();
        away.put(c, new Away(bird, flow.recording().size()));
        helped.add(c);
        Prompt open = flow.prompt();
        seatChanged(c);
        if (open instanceof Prompt.Answer && flow.prompt() == open && flow.game().getActingPlayer().getColor() == c) {
            think(open, bird);
        }
    }

    void friendBack(PlayerColor c, String title) {
        if (flow == null || link == null || away.remove(c) == null) {
            return;
        }
        remote.put(c, title);
        seatChanged(c);
    }

    // ---- the turn clock -------------------------------------------------------------------------------------------

    private int turnSeconds() {
        if (flow != null && flow.recording().table().isRanked()) {
            return Lobby.at(flow.recording().table().lobby()).seconds();
        }
        return link != null ? ONLINE_SECONDS : settings.get().more().turnSeconds();
    }

    /** The time left for the choice that is open, or {@link SaveFile#FULL_TURN} when no turn clock runs. */
    double secondsLeft() {
        return timed != null && flow != null && flow.prompt() == timed && turnSeconds() > 0
                ? Math.max(0, secondsLeft) : SaveFile.FULL_TURN;
    }

    /** A saved game goes on with the time that was left for the open choice, never with more than a full turn. */
    void setSecondsLeft(double seconds) {
        if (seconds >= 0 && timed != null) {
            secondsLeft = Math.min(seconds, turnSeconds());
            showClock();
        }
    }

    /** Twice a second: when the time for a choice is over, the Owl makes this one, and the game goes on. */
    void countDown() {
        if (awaited != null && flow != null && flow.prompt() == awaited) {
            waited += 0.5;
            showWait();
            return;
        }
        if (timed == null || flow == null || flow.prompt() != timed || paused || turnSeconds() == 0) {
            return;
        }
        secondsLeft -= 0.5;
        if (secondsLeft <= 10 && secondsLeft == Math.rint(secondsLeft) && secondsLeft >= 0) {
            screen.setHint((int) secondsLeft + " seconds left");
        }
        if (timed instanceof Prompt.Answer) {
            screen.setAnswerTime((int) Math.ceil(Math.max(0, secondsLeft)));
        }
        if (secondsLeft <= 0) {
            Prompt late = timed;
            timed = null;
            PlayerColor c = flow.game().getActingPlayer().getColor();
            if (lateInARow.merge(c, 1, Integer::sum) >= LATE_IS_AWAY) {
                helped.add(c); // the Owl is playing this game, not the person
            }
            screen.setHint("Time is up, the Owl plays this one");
            if (late instanceof Prompt.Roll) {
                screen.setRollEnabled(false);
                flow.roll();
            } else {
                think(late, null);
            }
        }
    }

    /**
     * Says who the table waits for and about how long they still have. It only informs: their own computer decides
     * when the time is up, so at 0 the seconds go away and the wait goes on.
     */
    private void showWait() {
        if (waited < QUIET_WAIT) {
            return;
        }
        int left = (int) Math.ceil(turnSeconds() - waited);
        String seconds = left > 0 ? "  ·  " + left + " s" : "";
        screen.setHint(flow.game().getActingPlayer().getName() + " is thinking" + seconds);
        if (awaited instanceof Prompt.Answer) {
            screen.setThinkingTime(seconds);
        }
    }

    private final Map<PlayerColor, String> partners = new EnumMap<>(PlayerColor.class);

    private String partnerOf(PlayerColor c) {
        return partners.containsKey(c) ? "  ·  " + partners.get(c) : "";
    }

    private Bot birdOf(PlayerColor c) {
        Away a = away.get(c);
        return a != null ? a.bird() : bots.get(c);
    }

    /** Starts showing {@code game}, recorded in {@code recording}. {@code bots} plays the seats it has. */
    public void start(Game game, Recording recording, Map<PlayerColor, Bot> bots, double botPace) {
        start(game, recording, bots, botPace, Map.of(), Map.of());
    }

    /** The same with the players' ranks to show, and what each of them may use in this game. */
    public void start(Game game, Recording recording, Map<PlayerColor, Bot> bots, double botPace,
                      Map<PlayerColor, Rank> ranks, Map<PlayerColor, League.Perks> perks) {
        start(game, recording, bots, botPace, ranks, perks, Map.of());
    }

    /** How often everyone may still use each help. */
    Map<PlayerColor, SaveFile.Left> helpLeft() {
        Map<PlayerColor, SaveFile.Left> out = new EnumMap<>(PlayerColor.class);
        visionLeft.forEach((c, v) -> out.put(c, new SaveFile.Left(v, hintsLeft.getOrDefault(c, 0),
                adviceLeft.getOrDefault(c, 0))));
        return out;
    }

    /** The same for a saved game: nobody gets more help than was {@code left} when it was saved. */
    void start(Game game, Recording recording, Map<PlayerColor, Bot> bots, double botPace,
               Map<PlayerColor, Rank> ranks, Map<PlayerColor, League.Perks> perks,
               Map<PlayerColor, SaveFile.Left> left) {
        start(game, recording, bots, botPace, ranks, perks, left, null);
    }

    /** The same with players at other computers, or null. */
    void start(Game game, Recording recording, Map<PlayerColor, Bot> bots, double botPace,
               Map<PlayerColor, Rank> ranks, Map<PlayerColor, League.Perks> perks,
               Map<PlayerColor, SaveFile.Left> left, Link link) {
        stop();
        this.link = link;
        if (link != null) {
            remote.putAll(link.remote());
            friends.addAll(remote.keySet());
        }
        this.bots = Map.copyOf(bots);
        away.clear();
        helped.clear();
        lateInARow.clear();
        this.botPace = botPace;
        visionLeft.clear();
        for (Player p : game.getPlayers()) {
            League.Perks own = perks.getOrDefault(p.getColor(), League.Perks.NONE);
            int vision = VISION_USES + own.vision();
            SaveFile.Left most = left.getOrDefault(p.getColor(),
                    new SaveFile.Left(vision, own.hints(), own.advice()));
            visionLeft.put(p.getColor(), Math.min(vision, most.vision()));
            hintsLeft.put(p.getColor(), Math.min(own.hints(), most.hints()));
            adviceLeft.put(p.getColor(), Math.min(own.advice(), most.advice()));
        }
        this.perks = Map.copyOf(perks);
        advised = null;
        Map<PlayerColor, GameScreen.Badge> badges = new EnumMap<>(PlayerColor.class);
        ranks.forEach((c, r) -> badges.put(c, LeagueRow.badge(r)));
        screen.setBadges(badges);
        visionOn = false;
        answeredByPerson = false;
        Map<PlayerColor, String> who = new HashMap<>();
        for (Player p : game.getPlayers()) {
            Bot b = bots.get(p.getColor());
            Rank rank = ranks.get(p.getColor());
            who.put(p.getColor(), b != null ? b.title() : rank != null ? rank.title()
                    : remote.getOrDefault(p.getColor(), ""));
        }
        partners.clear();
        Mode mode = recording.table().mode();
        for (Player p : game.getPlayers()) {
            for (Player q : game.getPlayers()) {
                if (mode.partners(game, p, q)) {
                    partners.put(p.getColor(), "with " + q.getName());
                    String title = who.get(p.getColor());
                    who.put(p.getColor(), title.isEmpty() ? "with " + q.getName() : title + partnerOf(p.getColor()));
                }
            }
        }
        this.who = who;
        screen.showGame(game.getBoard(), game.getPlayers(), who, game.getNextDice());
        shown = game.isOver() ? null : game.getActingPlayer();
        leader = Leader.of(recording);
        revenge = Revenge.of(recording);
        screen.setLeader(leader.color());
        setDay(wayOfFirst(game));
        flow = new TurnFlow(game, recording, this);
        if (link != null) {
            TurnFlow own = flow;
            flow.watchDecisions(d -> {
                if (!(d instanceof Controller.record.Decision.TakeSurprise)) { // that one plays itself everywhere
                    link.tell().accept(own.recording().size(), d);
                }
            });
        }
        captures.clear();
        clockTick.setCycleCount(javafx.animation.Animation.INDEFINITE);
        clockTick.play();
        showClock();
        if (game.getPhase() != TurnPhase.ROLL && !game.isOver() && game.getLastRoll() != null) {
            screen.setTurn(shown, ""); // the dice have the look of whoever rolled them
            screen.showRoll(game.getLastRoll());
        }
        if (draws && settings.get().showsScenes() && recording.size() == 0 && recording.table().fallen().isEmpty()) {
            drawStarter(game, recording.table().seed());
        } else {
            flow.begin();
        }
    }

    /** Whether a new game opens with the short scene that shows who starts. A replay or a saved game never does. */
    void setDraws(boolean on) {
        draws = on;
    }

    /** Whether the game's time is shown. A replay has none: a recording keeps the decisions, not when they were made. */
    void setTimeKnown(boolean on) {
        timeKnown = on;
    }

    /** Whether the two birds show themselves at a capture. */
    void setStrikes(boolean on) {
        strikes = on;
    }

    /** The first captures of a game get the whole cut-in and the later ones a short one; then the hawk dives. */
    private void cutIn(PlayerColor by, PlayerColor taken, Runnable then) {
        int own = captures.merge(by, 1, Integer::sum);
        if (!strikes || !settings.get().showsScenes()) {
            then.run();
            return;
        }
        TurnFlow at = flow;
        boolean brief = captures.values().stream().mapToInt(Integer::intValue).sum() > FULL_CUT_INS;
        String line = StrikeLines.of(by, own, at.recording().table().seed());
        screen.playScene(done -> new StrikeCutIn(screen.art(), settings, sound, new StrikeCutIn.Side(by, nameOf(by)),
                new StrikeCutIn.Side(taken, nameOf(taken)), line, brief, done), () -> {
                    if (flow == at && !at.isStopped()) {
                        then.run();
                    }
                });
    }

    /** The game has chosen who starts; the scene only shows it. The first turn begins when it ends or is skipped. */
    private void drawStarter(Game game, long seed) {
        TurnFlow at = flow;
        List<SkyDraw.Seat> seats = game.getPlayers().stream()
                .map(p -> new SkyDraw.Seat(p.getColor(), p.getName())).toList();
        screen.playScene(done -> new SkyDraw(screen.art(), settings, sound, seats, game.getCurrentIndex(), seed, done),
                () -> {
                    if (flow == at && !at.isStopped()) {
                        at.begin();
                    }
                });
    }

    public TurnFlow flow() {
        return flow;
    }

    /** Stops the current game's flow; nothing of it plays on. */
    public void stop() {
        if (flow != null) {
            flow.stop();
            onAsked.accept(null);
        }
        screen.showTip(null);
        clockTick.stop();
        link = null;
        remote.clear();
        friends.clear();
        heard.clear();
        timed = null;
        visionOn = false;
        visionTicket++;
        screen.board().setVision(null);
        screen.board().clearOffers();
        screen.setVisionLine("");
        shell.setPace(1);
        shell.setDay(0);
        paused = false;
        screen.setHeld(false);
        afterPause.clear();
        screen.skipScene(); // its flow has stopped, so nothing plays on
    }

    /** Holds bots, timed steps and the game's clock while a sheet (pause, settings) is open. */
    public void setPaused(boolean on) {
        if (link != null) {
            return; // the others play on
        }
        paused = on;
        if (flow != null) {
            flow.game().holdClock(on);
        }
        screen.setHeld(on);
        if (!on) {
            List<Runnable> now = new ArrayList<>(afterPause);
            afterPause.clear();
            now.forEach(Runnable::run);
        }
    }

    private void later(double seconds, Runnable r) {
        TurnFlow at = flow;
        PauseTransition p = new PauseTransition(Duration.seconds(Math.max(0.001, seconds)));
        p.setOnFinished(e -> {
            if (flow != at || at.isStopped()) {
                return;
            }
            if (paused) {
                afterPause.add(r);
            } else {
                r.run();
            }
        });
        p.play();
    }

    private boolean isBot(Player p) {
        if (remote.containsKey(p.getColor())) {
            return true; // nobody at this computer
        }
        Bot b = birdOf(p.getColor());
        return b != null && (flow == null || b.active(flow.recording()));
    }

    // ---- Stage: beats --------------------------------------------------------------------------------------------

    @Override
    public void play(Beat beat, Runnable done) {
        TurnFlow at = flow;
        Runnable guarded = () -> {
            if (flow == at && !at.isStopped()) {
                done.run();
            }
        };
        BoardCanvas board = screen.board();
        Board b = flow.game().getBoard();
        board.setPrey(null);
        if (beat instanceof Beat.Roll r) {
            screen.setHint("Rolling…");
            screen.setLastEvent(""); // it was about the turn before
            screen.rollDice(r.roll(), () -> {
                if (flow == at && r.roll().isSix()) {
                    board.react(HawkActor.Reaction.FLAP);
                }
                guarded.run();
            });
        } else if (beat instanceof Beat.Walk w) {
            board.clearOffers();
            board.walk(w.piece(), w.path(), w.fromCastle(), () -> {
                screen.refreshPlayers(shown);
                guarded.run();
            });
        } else if (beat instanceof Beat.Capture c) {
            String line = nameOf(c.by().getColor()) + " captured " + nameOf(c.captured().getColor());
            screen.setHint("The hawk dives…");
            Runnable after = () -> {
                screen.stepBack(false);
                screen.setHint("");
                screen.setLastEvent(line);
                screen.react(c.by().getColor(), Mood.PROUD);
                screen.react(c.captured().getColor(), Mood.SAD);
                screen.refreshPlayers(shown);
                guarded.run();
            };
            PlayerColor taken = c.captured().getColor();
            switch (revenge.capture(c.by().getColor(), taken, c.way())) {
                case REVENGE -> board.hawkCam(c.captured(), c.by(), c.at(), "Revenge", nameOf(c.by().getColor())
                        + " strikes back at " + nameOf(taken), after);
                case BIG -> board.hawkCam(c.captured(), c.by(), c.at(), "So close to home", nameOf(c.by().getColor())
                        + " takes " + nameOf(taken) + "'s piece", after);
                default -> cutIn(c.by().getColor(), taken, () -> {
                    screen.stepBack(true);
                    board.hawkDive(c.captured(), c.by(), c.at(), after);
                });
            }
        } else if (beat instanceof Beat.Answer a) {
            onAsked.accept(null);
            board.react(a.result().correct() ? HawkActor.Reaction.NOD : HawkActor.Reaction.SHAKE);
            screen.react(a.player().getColor(), a.result().correct() ? Mood.PROUD : Mood.SAD);
            // a person gets the explanation and closes it; a bird's answer passes quickly
            Insight insight = answeredByPerson ? Insight.of(a.result().question()) : null;
            if (answeredByPerson) {
                onAnswer.accept(a.player(), a.result());
            }
            if (answeredByPerson && link != null) {
                later(ONLINE_READING, screen::readOn);
            }
            answeredByPerson = false;
            screen.showAnswer(a.result(), insight == null ? null
                    : new InsightBox.Text(insight.why(), insight.source()), guarded);
        } else if (beat instanceof Beat.NoQuestion n) {
            screen.announce("QUESTION SQUARE", "No question", "The question bank has no "
                    + n.level().getCsvName() + " question, so this square asks nothing.", null, null, 1.6, guarded);
        } else if (beat instanceof Beat.SurpriseDrawn s) {
            Cell cell = b.cellAt(s.piece().getColor(), s.piece().getSteps());
            board.pulse(cell, settingsGold(), () -> { });
            sound.play(SoundBank.Cue.CHIME);
            // the card tells it now; the summary line repeats it only once the card is gone
            screen.setHint("");
            screen.announce("SURPRISE  ·  " + s.player().getName().toUpperCase(), s.title(), s.text(),
                    s.player().getColor(), board.cellCenter(cell), 1.8, () -> {
                        screen.setLastEvent(s.player().getName() + ": " + s.title().toLowerCase());
                        guarded.run();
                    });
        } else if (beat instanceof Beat.BackToCastle c) {
            screen.react(c.piece().getColor(), Mood.SHOCK);
            board.returnToCastle(c.piece(), () -> {
                screen.refreshPlayers(shown);
                guarded.run();
            });
        } else if (beat instanceof Beat.PieceHome h) {
            screen.setLastEvent(h.player().getName() + " brought a piece home");
            screen.react(h.player().getColor(), Mood.PROUD);
            board.flyHome(h.piece(), () -> {
                sound.play(SoundBank.Cue.CHIME);
                sound.play(SoundBank.Cue.CALL, 0.6);
                board.react(HawkActor.Reaction.PROUD);
                board.pulse(b.getFinish(), settingsGold(), () -> { });
                screen.refreshPlayers(shown);
                screen.notice("Piece home  ·  " + h.homeCount() + " of "
                        + flow.recording().table().mode().piecesToWin(), 0.9, guarded);
            });
        } else if (beat instanceof Beat.Finished f) {
            screen.refreshPlayers(f.player());
            screen.announce("FINISHED", f.player().getName(), flow.recording().table().mode() == Mode.TEAMS
                            ? "has all four pieces home" : "takes " + Ui.ordinal(f.place()) + " place",
                    f.player().getColor(), null, 1.7, guarded);
        } else if (beat instanceof Beat.TurnChanged t) {
            visionOff();
            shown = t.player();
            board.setCurrent(t.player().getColor());
            screen.setLeader(leader.update(flow.game()));
            setDay(wayOfFirst(flow.game()));
            screen.clearDice();
            screen.setTurn(t.player(), "");
            sound.play(SoundBank.Cue.SOFT);
            later(settings.get().dur(0.28), guarded);
        } else if (beat instanceof Beat.Notice n) {
            screen.setLastEvent("");
            if (n.block() != null) {
                Cell cell = b.cellAt(n.block().getColor(), n.block().getSteps());
                javafx.scene.paint.Color color = screen.art().palette().player(n.block().getColor());
                board.pulse(cell, color, () -> board.pulse(cell, color, () -> { }));
            }
            screen.notice(n.text(), n.block() == null ? 1.15 : 1.6, () -> {
                screen.setLastEvent(n.passesTurn() ? "" : n.text()); // the next player would read it as theirs
                guarded.run();
            });
        } else {
            guarded.run();
        }
    }

    private void setDay(double way) {
        shell.setDay(way);
        screen.board().setDay(way);
    }

    /** How much of the way home the player who is furthest has done, 0 to 1. */
    private static double wayOfFirst(Game game) {
        return game.getPlayers().stream().mapToDouble(p -> Leader.wayHome(game.getBoard(), p)).max().orElse(0);
    }

    private String nameOf(PlayerColor color) {
        for (Player p : flow.game().getPlayers()) {
            if (p.getColor() == color) {
                return p.getName();
            }
        }
        return Ui.jewel(color);
    }

    private javafx.scene.paint.Color settingsGold() {
        return javafx.scene.paint.Color.web("#D9B875");
    }

    // ---- Stage: prompts ------------------------------------------------------------------------------------------

    @Override
    public void await(Prompt prompt) {
        BoardCanvas board = screen.board();
        board.syncToModel();
        Game game = flow.game();
        if (prompt instanceof Prompt.Over over) {
            screen.setRollEnabled(false);
            screen.setHudVisible(false);
            board.clearOffers();
            visionOff();
            exit.over(flow, over.result());
            return;
        }
        Player player = game.getActingPlayer();
        shown = player;
        java.util.Set<PlayerColor> skip = new java.util.HashSet<>();
        for (Player p : game.getPlayers()) {
            if (!p.isFinished() && p != player && game.losesNextTurn(p)) {
                skip.add(p.getColor());
            }
        }
        screen.setSkipping(skip);
        boolean bot = isBot(player);
        if (bot) {
            timed = null;
        } else if (timed != prompt) {
            timed = prompt;
            secondsLeft = turnSeconds();
        }
        Prompt elsewhere = remote.containsKey(player.getColor()) ? prompt : null;
        if (awaited != elsewhere) {
            awaited = elsewhere;
            waited = 0;
        }
        screen.setDiceRule(game.getNextDice());
        refreshVisionButton();
        board.setChoices(List.of());
        if (prompt instanceof Prompt.Roll r) {
            board.clearOffers();
            // the Roll button already says the usual thing
            screen.setTurn(player, r.hint().equals("Roll the dice") ? "" : r.hint());
            screen.setRollEnabled(!bot);
            if (bot) {
                later(settings.get().dur(0.55) / botPace, () -> {
                    if (flow.prompt() == prompt && isBot(player) && !remote.containsKey(player.getColor())) { // the person may be back by now
                        flow.roll();
                    }
                });
            }
        } else if (prompt instanceof Prompt.PickMove m) {
            screen.setRollEnabled(false);
            Map<Piece, BoardCanvas.Preview> offers = new LinkedHashMap<>();
            for (Move move : m.moves()) {
                List<Cell> path = move.leavesCastle()
                        ? List.of(game.getBoard().getStartSquare(move.piece().getColor()).getCell())
                        : game.getBoard().path(move.piece().getColor(), move.from(), move.to());
                offers.put(move.piece(), new BoardCanvas.Preview(path, game.getBoard().cellAt(
                        move.piece().getColor(), move.to())));
            }
            screen.setTurn(player, bot ? "Choosing a move…" : m.moves().size() == 1
                    ? "Choose the piece" : "Choose a piece");
            if (m.moves().stream().anyMatch(Move::leavesCastle) && game.getLastRoll() != null) {
                screen.showCastleMove(game.getLastRoll(), m.moves().stream().allMatch(Move::leavesCastle));
            }
            if (!bot) {
                board.offerMoves(offers);
            }
            // the hawk sees what can be taken; of several, the piece that has come furthest
            Piece prey = m.moves().stream().map(this::prey).filter(java.util.Objects::nonNull)
                    .max(java.util.Comparator.comparingInt(Piece::getSteps)).orElse(null);
            board.setPrey(prey);
        } else if (prompt instanceof Prompt.Answer a) {
            screen.setRollEnabled(false);
            board.clearOffers();
            screen.setTurn(player, "Answer the question");
            screen.askQuestion(player, a.question(), a.question().level().getCsvName(), bot, i -> {
                if (flow.prompt() == prompt) {
                    answeredByPerson = true;
                    lateInARow.remove(player.getColor());
                    flow.answer(i);
                }
            });
            if (!bot) {
                onAsked.accept(a.question());
                PlayerColor c = player.getColor();
                screen.offerHint(hintsLeft.getOrDefault(c, 0), () -> {
                    hintsLeft.merge(c, -1, Integer::sum);
                    return LuckyHint.wrongAnswer(a.question(), flow.recording().table().seed()
                            + flow.recording().size());
                });
            }
        } else if (prompt instanceof Prompt.PickOpponent o) {
            screen.setRollEnabled(false);
            screen.setTurn(player, "Choose a piece to send back");
            if (!bot) {
                board.offerPieces(new java.util.HashSet<>(o.pieces()));
            }
        }
        if (visionOn && !bot) {
            computeVision();
        }
        showTip(prompt, !bot);
        if (link != null) {
            later(settings.get().dur(0.3), this::playHeard);
        }
        if (bot && !(prompt instanceof Prompt.Roll) && !remote.containsKey(player.getColor())) {
            think(prompt, birdOf(player.getColor()));
        }
    }

    /**
     * A bot thinks off the screen's thread, on a copy of the recording, then plays its pick here. Without a
     * {@code own} bird the Owl makes this one choice, because the person's time is up.
     */
    private void think(Prompt prompt, Bot own) {
        TurnFlow at = flow;
        Bot bot = own != null ? own : Bot.of(Personality.OWL, at.recording().table().seed() + at.recording().size());
        Recording copy = new Recording(at.recording().table(), at.recording().decisions());
        long started = System.nanoTime();
        thinking.submit(() -> {
            Bot.Choice choice;
            try {
                choice = bot.choose(prompt, copy);
            } catch (RuntimeException e) {
                choice = new Bot.Choice(prompt, 0, "");
            }
            Bot.Choice pick = choice;
            double spent = (System.nanoTime() - started) / 1e9;
            Platform.runLater(() -> later(Math.max(0, settings.get().dur(0.7) / botPace - spent), () -> {
                if (flow != at || flow.prompt() != prompt) {
                    return;
                }
                Player p = at.game().getActingPlayer();
                if (own != null && !(prompt instanceof Prompt.Answer) && birdOf(p.getColor()) != bot) {
                    return; // the person came back while the bird was thinking
                }
                screen.speak(p, pick.line());
                if (prompt instanceof Prompt.PickMove m) {
                    flow.move(m.moves().get(pick.index()));
                } else if (prompt instanceof Prompt.Answer) {
                    flow.answer(pick.index());
                } else if (prompt instanceof Prompt.PickOpponent o) {
                    flow.pickOpponent(o.pieces().get(pick.index()));
                }
            }));
        });
    }

    // ---- input ---------------------------------------------------------------------------------------------------

    void rollPressed() {
        if (flow == null || flow.isStopped() || isBot(flow.game().getActingPlayer())) {
            return;
        }
        if (flow.prompt() instanceof Prompt.Roll) {
            lateInARow.remove(flow.game().getActingPlayer().getColor());
            screen.setRollEnabled(false);
            flow.roll();
        }
    }

    /** Space or Enter. */
    public void primaryKey() {
        if (flow == null || screen.readOn()) {
            return;
        }
        if (flow.prompt() instanceof Prompt.Roll) {
            rollPressed();
        } else {
            screen.board().confirmFocus();
        }
    }

    private void pieceChosen(Piece piece) {
        if (flow == null || isBot(flow.game().getActingPlayer())) {
            return;
        }
        lateInARow.remove(flow.game().getActingPlayer().getColor());
        Prompt p = flow.prompt();
        if (p instanceof Prompt.PickMove) {
            screen.board().setChoices(List.of());
            flow.movePiece(piece);
        } else if (p instanceof Prompt.PickOpponent) {
            flow.pickOpponent(piece);
        }
    }

    /** Ends the animations now (the S key or a click during an animation). */
    public void skip() {
        if (screen.readOn() || screen.skipShown()) {
            return;
        }
        screen.board().skip();
        screen.skipDice();
    }

    // ---- Hawk Vision ---------------------------------------------------------------------------------------------

    private void refreshVisionButton() {
        if (flow == null || flow.game().isOver()) {
            screen.setVision(0, false, false);
            screen.setAdvice(-1, false);
            return;
        }
        Player p = flow.game().getActingPlayer();
        boolean has = !isBot(p) && perks.getOrDefault(p.getColor(), League.Perks.NONE).advice() > 0;
        screen.setAdvice(has ? adviceLeft.getOrDefault(p.getColor(), 0) : -1,
                flow.prompt() instanceof Prompt.PickMove m && m.moves().size() > 1 && advised != m);
        boolean usable = !isBot(p) && (flow.prompt() instanceof Prompt.Roll || flow.prompt() instanceof Prompt.PickMove);
        screen.setVision(visionLeft.getOrDefault(p.getColor(), 0), visionOn, usable
                && visionLeft.getOrDefault(p.getColor(), 0) > 0);
    }

    /** Hawk's Advice: the strongest computer player looks at the choice, and its move is marked on the board. */
    private void giveAdvice() {
        TurnFlow at = flow;
        if (at == null || !(at.prompt() instanceof Prompt.PickMove prompt) || advised == prompt) {
            return;
        }
        PlayerColor me = at.game().getActingPlayer().getColor();
        if (isBot(at.game().getActingPlayer()) || adviceLeft.getOrDefault(me, 0) <= 0) {
            return;
        }
        adviceLeft.merge(me, -1, Integer::sum);
        advised = prompt;
        refreshVisionButton();
        screen.setHint("The hawk is looking…");
        Recording copy = new Recording(at.recording().table(), at.recording().decisions());
        Bot hawk = Bot.of(Personality.HAWK, copy.table().seed());
        thinking.submit(() -> {
            int pick;
            try {
                pick = hawk.choose(prompt, copy).index();
            } catch (RuntimeException e) {
                pick = -1;
            }
            int index = pick;
            Platform.runLater(() -> {
                if (index < 0 || flow != at || at.prompt() != prompt) {
                    if (flow == at) {
                        adviceLeft.merge(me, 1, Integer::sum); // too late or no answer: it is not used up
                        refreshVisionButton();
                    }
                    return;
                }
                Move move = prompt.moves().get(index);
                screen.board().setChoices(List.of(new BoardCanvas.Choice(move.piece(), at.game().getBoard().cellAt(
                        move.piece().getColor(), move.to()), "★", true)));
                screen.setHint("The hawk would move this piece");
                sound.play(SoundBank.Cue.CALL, 0.7);
            });
        });
    }

    /** V or the button: turns Hawk Vision on for this turn (one use), or off again. */
    public void toggleVision() {
        if (flow == null || flow.isStopped()) {
            return;
        }
        if (visionOn) {
            visionOff();
            refreshVisionButton();
            return;
        }
        Player p = flow.game().getActingPlayer();
        int left = visionLeft.getOrDefault(p.getColor(), 0);
        boolean usable = !isBot(p) && (flow.prompt() instanceof Prompt.Roll || flow.prompt() instanceof Prompt.PickMove);
        if (left <= 0 || !usable) {
            return;
        }
        visionLeft.put(p.getColor(), left - 1);
        visionOn = true;
        sound.play(SoundBank.Cue.WIND);
        shell.setPace(0.25);
        screen.setVisionLine("Reading the sky…");
        refreshVisionButton();
        computeVision();
    }

    private void visionOff() {
        if (!visionOn) {
            return;
        }
        visionOn = false;
        visionTicket++;
        screen.board().setVision(null);
        screen.setVisionLine("");
        shell.setPace(1);
    }

    private void computeVision() {
        TurnFlow at = flow;
        long ticket = ++visionTicket;
        Recording copy = new Recording(at.recording().table(), at.recording().decisions());
        Game live = at.game();
        Map<PlayerColor, String> names = new EnumMap<>(PlayerColor.class);
        for (Player p : live.getPlayers()) {
            names.put(p.getColor(), p.getName());
        }
        thinking.submit(() -> {
            HawkVision.Report report = HawkVision.look(copy, live);
            VisionView view = toView(report, names::get);
            Platform.runLater(() -> {
                if (flow == at && visionOn && ticket == visionTicket) {
                    screen.board().setVision(view);
                    screen.setVisionText(view.headline(), view.exact());
                }
            });
        });
    }

    /** From this chance on, a piece counts as in danger and its square is red. */
    static final double IN_DANGER = 0.1;

    /** Turns the analysis into what the board draws: exact values as fractions, estimates marked with ≈. */
    static VisionView toView(HawkVision.Report r, Function<PlayerColor, String> names) {
        List<VisionView.Reach> reach = new ArrayList<>();
        Map<Piece, String> targets = new LinkedHashMap<>();
        Map<Piece, String> threats = new LinkedHashMap<>();
        if (r.beforeRoll()) {
            for (Map.Entry<Piece, List<HawkVision.Reach>> e : r.reach().entrySet()) {
                for (HawkVision.Reach x : e.getValue()) {
                    reach.add(new VisionView.Reach(e.getKey(), x.cell(), x.chance().toString(),
                            x.captures() ? VisionView.Tone.CAPTURE : x.home() || r.safeCells().contains(x.cell())
                                    ? VisionView.Tone.SAFE : VisionView.Tone.PLAIN));
                }
            }
            for (Map.Entry<Piece, Fraction> e : r.victims().entrySet()) {
                targets.put(e.getKey(), e.getValue() + "  ·  " + e.getValue().percent());
            }
        } else {
            for (HawkVision.Option o : r.options()) {
                String label = o.captures() != null ? "takes" : o.home() ? "home" : o.safe() ? "safe"
                        : o.danger().isZero() ? "" : "risk ≈ " + o.danger().percent();
                reach.add(new VisionView.Reach(o.move().piece(), o.target(), label, tone(o)));
                if (o.captures() != null) {
                    targets.put(o.captures(), "takes");
                }
            }
        }
        for (Map.Entry<Piece, Fraction> e : r.danger().entrySet()) {
            if (!e.getValue().isZero()) {
                threats.put(e.getKey(), "≈ " + e.getValue().percent());
            }
        }
        Set<Piece> danger = new LinkedHashSet<>();
        for (Map.Entry<Piece, Fraction> e : r.danger().entrySet()) {
            if (e.getValue().value() >= IN_DANGER) {
                danger.add(e.getKey());
            }
        }
        String exact;
        if (r.beforeRoll()) {
            exact = "Capture: exactly " + r.captureChance() + "  (" + r.captureChance().percent() + ")";
        } else {
            long caps = r.options().stream().filter(o -> o.captures() != null).count();
            exact = r.options().size() + (r.options().size() == 1 ? " move" : " moves")
                    + (caps > 0 ? "  ·  " + caps + " capture" + (caps == 1 ? "" : "s") : "");
        }
        return new VisionView(reach, targets, threats, r.safeCells(), danger,
                r.beforeRoll() ? sentence(targets.keySet(), danger.size(), names) : sentence(r.options(), names), exact);
    }

    private static VisionView.Tone tone(HawkVision.Option o) {
        return o.captures() != null ? VisionView.Tone.CAPTURE
                : o.danger().value() >= IN_DANGER ? VisionView.Tone.DANGER : VisionView.Tone.SAFE;
    }

    /** Before the roll: what may happen now, in one sentence without a number to work out. */
    private static String sentence(Set<Piece> targets, int danger, Function<PlayerColor, String> names) {
        List<String> who = targets.stream().map(p -> names.apply(p.getColor())).distinct().toList();
        String risk = danger == 1 ? "one of your pieces is in danger" : "some of your pieces are in danger";
        if (who.isEmpty()) {
            return danger == 0 ? "All calm: nothing to capture and nothing in danger."
                    : risk.substring(0, 1).toUpperCase() + risk.substring(1) + ".";
        }
        String catching = "You can capture " + (who.size() == 1 ? who.get(0) : who.size() == 2 ? who.get(0) + " or "
                + who.get(1) : "almost anyone");
        return catching + (danger == 0 ? "." : ", but " + risk + ".");
    }

    /** After the roll: which move to look at. */
    private static String sentence(List<HawkVision.Option> options, Function<PlayerColor, String> names) {
        for (HawkVision.Option o : options) {
            if (o.captures() != null) {
                return "Gold captures " + names.apply(o.captures().getColor()) + ".";
            }
        }
        if (options.stream().anyMatch(HawkVision.Option::home)) {
            return "You can bring a piece home.";
        }
        long risky = options.stream().filter(o -> tone(o) == VisionView.Tone.DANGER).count();
        return risky == 0 ? "Every move is safe." : risky == options.size() ? "Every move is risky."
                : "Green is safe, red is risky.";
    }

    private void showClock() {
        if (flow == null) {
            return;
        }
        String name = gameName();
        if (!timeKnown) {
            screen.setClock(name);
            return;
        }
        long s = flow.game().getElapsed().getSeconds();
        boolean counting = timed != null && flow.prompt() == timed && turnSeconds() > 0;
        screen.setClock(name + "  ·  " + String.format("%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
                + (counting ? "  ·  " + (int) Math.ceil(Math.max(0, secondsLeft)) + " s" : ""));
        if (flow.game().isOver()) {
            clockTick.stop();
        }
    }

    /** The level and the way to play, for example "MEDIUM" or "HARD  ·  2V2". */
    private String gameName() {
        Controller.record.TableSetup table = flow.recording().table();
        String level = flow.game().getDifficulty().getCsvName();
        // a ranked game's level follows from its lobby
        return (table.isRanked() ? table.title() + "  ·  " + Lobby.at(table.lobby()).rank().title()
                : table.mode() == Mode.CLASSIC ? level : level + "  ·  " + table.title()).toUpperCase();
    }

    /** True when the current player is a person and the game waits for them. */
    public boolean humanTurn() {
        return flow != null && !flow.isStopped() && !flow.game().isOver()
                && !isBot(flow.game().getActingPlayer());
    }

    public Difficulty level() {
        return flow == null ? null : flow.game().getDifficulty();
    }

    public void shutdown() {
        stop();
        thinking.shutdownNow();
    }
}
