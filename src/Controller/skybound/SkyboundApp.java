package Controller.skybound;

import Analysis.league.Careers;
import Analysis.league.Lobby;
import Analysis.league.League;
import Analysis.league.Rank;
import Analysis.HuntReport;
import Analysis.academy.Nest;
import Analysis.progress.CourseTopic;
import Analysis.progress.Logbook;
import Analysis.progress.Trophy;
import Analysis.store.Catalogue;
import Analysis.store.Earnings;
import Analysis.store.Item;
import Analysis.store.Loadout;
import Analysis.store.Receipt;
import Analysis.store.Tally;
import Analysis.store.Wallet;
import Analysis.flock.Bot;
import Analysis.flock.Personality;
import Analysis.fork.Fork;
import Controller.flow.TurnFlow;
import Controller.record.KnockoutRound;
import Controller.record.Mode;
import Controller.record.Recording;
import Controller.record.ResumeClock;
import Controller.record.SaveFile;
import Controller.record.ScriptedRandom;
import Controller.record.TableSetup;
import Model.Difficulty;
import Model.Game;
import Model.GameResult;
import Model.GameSetup;
import Model.HistoryFile;
import Model.HistoryRecord;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import View.skybound.app.FrameLoop;
import View.skybound.app.Opening;
import View.skybound.app.GameScreen;
import View.skybound.app.MenuScreen;
import View.skybound.app.PlayScreen;
import View.skybound.app.SetupScreen;
import View.skybound.app.SkyboundShell;
import View.skybound.app.SoundBank;
import View.skybound.app.StoreScreen;
import View.skybound.app.Ui;
import View.skybound.app.ViewSettings;
import View.skybound.art.ArtKit;
import View.skybound.art.Look;
import View.skybound.art.SkyboundArt;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Skybound application: builds the screens, moves between them, and starts, saves and ends games. The rules are
 * the model's; the turn order is the {@link TurnFlow}'s; this class only connects things.
 */
public final class SkyboundApp extends Application {

    private final SkyboundArt art = new SkyboundArt();
    private ViewSettings settings = ViewSettings.defaults();
    private SettingsStore store;
    /** Started for screenshots, clips or measurements: the player's saved settings stay as they are. */
    private boolean measuring;
    /** The flags of such runs. */
    private static final List<String> MEASURES = List.of("--shots", "--clips", "--perf", "--opening-shots",
            "--dice-shots", "--academy-shots", "--fork-shots", "--chronicle-shots", "--proof-shots", "--feature-shots",
            "--online-shots");
    private final FrameLoop loop = new FrameLoop();
    private SoundBank sound;
    private SkyboundShell shell;
    private MenuScreen menu;
    private PlayScreen play;
    private SetupScreen setup;
    private StoreScreen storeScreen;
    /** Whose wallet is shown, or null. */
    private String customer;
    private GameScreen gameScreen;
    private GameDirector director;
    private HuntReportView huntReport;
    private Opening opening;
    private View.skybound.app.WindowButtons windowButtons;
    /** The question the close button has asked. */
    private javafx.scene.Node closing;
    /** The replay on screen, or null. */
    private ReplayTheatre theatre;
    /** The last Sky Chronicle opened, or null. */
    private SkyChronicle chronicle;
    private Scene scene;
    private javafx.stage.Stage window;
    private Path dataDir;
    private NestStore nestStore;
    private CareerStore careerStore;
    /** Everyone's experience, by name. */
    private Careers careers;
    private MenuGame menuGame;
    private LogbookStore logbookStore;
    private Logbook logbook;
    private Nest nest;
    private Path saveFile;
    private List<String> playedBy = List.of();
    private Reception reception;
    private QuestionDesk questions;
    /** What stands on the screen while questions load, or after they couldn't be, or null. */
    private Region questionSheet;
    /** Whose people were signed in when the match began: only they are paid, ranked and given trophies. */
    private Set<PlayerColor> counted = Set.of();
    private WalletStore walletStore;
    private Wallet wallet;
    /** The game whose end has been dealt with. */
    private TurnFlow settled;
    /** The match the running game belongs to, and what a knockout's earlier rounds were worth. */
    private SaveFile.Extras extras;
    /** The seed of the last real game that was started: {@link #extras} belongs to it. */
    private long dealt;
    private Clock gameClock = Clock.systemDefaultZone();
    private Region pauseSheet;
    private OnlinePlay online;
    private Tips tips;
    private Reader reader;
    /** True while a replay or a demo scenario plays: its end isn't a real game, so nothing is saved. */
    private boolean scripted;

    @Override
    public void start(javafx.stage.Stage stage) {
        SkyboundMain.begin();
        this.window = stage;
        dataDir = HistoryFile.defaultPath().toAbsolutePath().getParent();
        saveFile = dataDir.resolve("skybound_save.txt");
        store = new SettingsStore(dataDir.resolve("skybound_settings.properties"));
        settings = store.load();
        List<String> flags = getParameters().getRaw();
        measuring = isMeasuring(flags);
        if (measuring) {
            try { // a measuring run never touches the player's own files
                dataDir = Files.createTempDirectory("skybound-shots");
                saveFile = dataDir.resolve("skybound_save.txt");
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            settings = ViewSettings.defaults(); // the same look on every run
        }
        applyArtSettings();
        View.skybound.app.Words.use(settings.more().language());
        sound = new SoundBank();
        sound.setEnabled(settings.sound());

        shell = new SkyboundShell(art, () -> settings);
        menu = new MenuScreen(art, () -> settings);
        play = new PlayScreen(() -> settings);
        setup = new SetupScreen(art, () -> settings);
        storeScreen = new StoreScreen(art, () -> settings);
        gameScreen = new GameScreen(art, sound, () -> settings);
        director = new GameDirector(gameScreen, shell, sound, () -> settings, new GameDirector.Exit() {
            @Override
            public void over(TurnFlow flow, GameResult result) {
                gameOver(flow, result);
            }

            @Override
            public void left(TurnFlow flow, boolean save) {
            }
        });
        tips = new Tips(dataDir.resolve("skybound_tips.txt"));
        director.setTips(tips);
        reader = new Reader(l -> tellNoVoice("Windows has no " + (l.equals("he") ? "Hebrew" : l.equals("ar") ? "Arabic"
                : "English") + " voice, so this isn't read aloud. Add one in Windows: Settings, Time & language, "
                + "Speech."));
        director.onAsked(q -> {
            if (q == null) {
                reader.hush();
            } else if (settings.more().readAloud()) {
                reader.read(q);
            }
        });
        nestStore = new NestStore(dataDir.resolve("skybound_nest.txt"));
        nest = new Nest(); // a signed-in player's own is loaded by seated()
        careerStore = new CareerStore(dataDir.resolve("skybound_leagues.txt"));
        careers = measuring ? new Careers() : careerStore.load();
        SessionBank bank = SessionBank.of(flags, this::ownFolder, SessionBank::online);
        questions = new QuestionDesk(bank.store(), new QuestionSheets(), QuestionDesk::inBackground,
                Platform::runLater);
        reception = new Reception(this, shell, art, () -> settings, dataDir, measuring, bank);
        setup.setRanks(this::rankText);
        logbookStore = new LogbookStore(dataDir.resolve("skybound_progress.txt"));
        logbook = measuring ? new Logbook() : logbookStore.load();
        walletStore = new WalletStore(dataDir.resolve(WalletStore.FILE));
        wallet();
        setup.setAbilities(!careers.isFair());
        setup.onAbilities(on -> {
            careers.setFair(!on);
            if (reception.isPlayer()) { // a guest's choice ends with the guest
                saveCareers();
            }
        });
        director.onAnswer((p, a) -> {
            if (!scripted) { // a demo is not the player's own game
                remember(a.question(), a.correct());
                note(p.getName(), a.question(), a.correct());
            }
        });
        opening = new Opening(art, sound, shell, menu, loop);
        huntReport = new HuntReportView(art, () -> settings, shell, dataDir.resolve("skybound_stats.csv"));

        huntReport.onFork(r -> ReplayTheatre.openFork(this, r, playedBy, Fork.suggested(r, HuntReport.of(r))));
        huntReport.onChronicle((r, back) -> SkyChronicle.open(this, r, playedBy, () -> {
            shell.show(gameScreen);
            back.run();
        }));

        shell.onDismiss(() -> director.setPaused(false));
        wireMenu();
        setup.onBack(() -> {
            if (setup.isWatching()) {
                showMenu();
            } else {
                showPlay();
            }
        });
        setup.onStart(this::startFromSetup);
        setup.setModes(modes());
        setup.setSignedIn(name -> keeps(name) || reception.isAdmin(name));
        setup.onSeatSignIn(name -> reception.openSeat(name, is -> {
            setup.renameSeat(name, is);
            setup.refreshSeats();
        }));
        online = new OnlinePlay(this);
        online.setWardrobe(name -> reception.isAdmin() && !keeps(name) ? reception.look() : loadout(name));
        wirePlay();
        wireStore();
        gameScreen.onLeave(this::askLeave);
        gameScreen.onExit(this::askExit);
        gameScreen.onSettings(this::showPause);
        gameScreen.onSpeed(this::faster);
        gameScreen.onView(this::changeView);
        gameScreen.onFullScreen(this::changeFullScreen);
        menuGame = new MenuGame(art, sound, () -> settings);

        loop.add(shell);
        loop.add(gameScreen);
        loop.add((now, dt) -> {
            if (shell.current() == storeScreen) {
                storeScreen.tick(now, dt);
            }
        });
        loop.add((now, dt) -> sound.music(settings.more().music() && shell.current() == gameScreen));
        loop.add((now, dt) -> {
            if (shell.current() == menu && menu.getScene() != null) {
                menuGame.tick(now, dt);
            }
        });
        loop.add((now, dt) -> {
            if (gameScreen.getParent() != null) {
                gameScreen.showFrameStats(String.format("%.0f fps  ·  avg %.1f ms  ·  p95 %.1f ms  ·  worst %.1f ms",
                        loop.fps(), loop.averageFrameMs(), loop.p95FrameMs(), loop.worstFrameMs()));
            }
        });

        scene = new Scene(shell, 1366, 768);
        scene.setFill(javafx.scene.paint.Color.web("#6394BE"));
        shell.applyStyles(scene);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::key);
        windowButtons = new View.skybound.app.WindowButtons(() -> stage.setIconified(true), this::changeFullScreen,
                this::askClose);
        shell.setWindowButtons(windowButtons);
        windowButtons.watch(scene, stage::isFullScreen);
        scene.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
            if (opening.isPlaying() && !windowButtons.isHover()) {
                opening.skip();
                e.consume();
            }
        });
        stage.setTitle("HAWK Skybound");
        stage.getIcons().addAll(art.icons());
        stage.setMinWidth(1024);
        stage.setMinHeight(640);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            settle();
            if (!scripted && !online.isOn() && director.flow() != null && !director.flow().game().isOver()
                    && gameScreen.getParent() != null) {
                saveQuietly(director.flow());
            } else if (online.isOn()) {
                quitRanked(); // an online game can't be finished later
            }
            online.leave();
            reader.close();
            director.shutdown();
            menuGame.shutdown();
        });
        stage.setFullScreenExitHint("");
        // Esc is the pause; F11 and the button leave the full screen
        stage.setFullScreenExitKeyCombination(javafx.scene.input.KeyCombination.NO_MATCH);
        if (!measuring) {
            stage.setFullScreen(settings.fullScreen());
        }
        List<String> args = getParameters().getRaw();
        boolean asks = !measuring && !reception.remembered();
        if (asks && args.contains("--demo")) {
            reception.guest();
            asks = false;
        } else if (!measuring && !asks) {
            seated();
        } else {
            showMenu();
        }
        // the hawk's feather layers are built once, at its first drawing; do it before the window appears
        warmHawk();
        prepareRiders();
        boolean first = asks;
        Runnable welcome = () -> {
            if (first) {
                reception.show(false);
            }
        };
        if (settings.playsOpening() && !measuring && !args.contains("--demo")) {
            opening.onEnd(welcome);
            opening.play(settings);
        } else {
            welcome.run();
        }
        stage.show();
        loop.start();
        int shots = args.indexOf("--shots");
        if (shots >= 0 && shots + 1 < args.size()) {
            new ShotScript(this, Path.of(args.get(shots + 1))).run();
        }
        int openingShots = args.indexOf("--opening-shots");
        if (openingShots >= 0 && openingShots + 1 < args.size()) {
            OpeningShots.run(this, Path.of(args.get(openingShots + 1)));
        }
        int academyShots = args.indexOf("--academy-shots");
        if (academyShots >= 0 && academyShots + 1 < args.size()) {
            new AcademyShots(this, Path.of(args.get(academyShots + 1))).run();
        }
        int forkShots = args.indexOf("--fork-shots");
        if (forkShots >= 0 && forkShots + 1 < args.size()) {
            new ForkShots(this, Path.of(args.get(forkShots + 1))).run();
        }
        int chronicleShots = args.indexOf("--chronicle-shots");
        if (chronicleShots >= 0 && chronicleShots + 1 < args.size()) {
            new ChronicleShots(this, Path.of(args.get(chronicleShots + 1))).run();
        }
        int proofShots = args.indexOf("--proof-shots");
        if (proofShots >= 0 && proofShots + 1 < args.size()) {
            new ProofShots(this, Path.of(args.get(proofShots + 1))).run();
        }
        int featureShots = args.indexOf("--feature-shots");
        if (featureShots >= 0 && featureShots + 1 < args.size()) {
            new FeatureShots(this, Path.of(args.get(featureShots + 1))).run();
        }
        int onlineShots = args.indexOf("--online-shots");
        if (onlineShots >= 0 && onlineShots + 1 < args.size()) {
            new OnlineShots(this, Path.of(args.get(onlineShots + 1))).run();
        }
        int diceShots = args.indexOf("--dice-shots");
        if (diceShots >= 0 && diceShots + 1 < args.size()) {
            ImpactShots.run(this, Path.of(args.get(diceShots + 1)));
        }
        if (args.contains("--clips")) {
            stage.setX(40);
            stage.setY(40);
            new ClipScript(this).run();
        }
        if (args.contains("--perf")) {
            PerfRun.run(this, args.contains("--perf-low"), args.contains("--perf-opening"));
        }
        int demo = args.indexOf("--demo");
        if (demo >= 0) {
            Platform.runLater(this::openDemoDirector);
        }
    }

    /** Whether a run with these flags is for screenshots, clips or measurements. */
    static boolean isMeasuring(List<String> flags) {
        return flags.stream().anyMatch(MEASURES::contains);
    }

    /** A folder without anything of the player's: a measuring run has one already, the demo gets one. */
    private Path ownFolder() {
        if (measuring) {
            return dataDir;
        }
        try {
            return Files.createTempDirectory("skybound-demo");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private void warmHawk() {
        art.paintHawkPose(new javafx.scene.canvas.Canvas(64, 64).getGraphicsContext2D(),
                new ArtKit.HawkPose(32, 32, 0.2, 0, 0, 0, 0, false, 0, 0.5, 1));
    }

    private void applyArtSettings() {
        art.setMode(settings.mode());
        art.setQuality(settings.quality());
        art.setColorBlind(settings.colorBlind());
    }

    // ---- access for the screenshot script and the demo director ----------------------------------------------------

    SkyboundShell shell() {
        return shell;
    }

    GameScreen gameScreen() {
        return gameScreen;
    }

    GameDirector director() {
        return director;
    }

    MenuScreen menu() {
        return menu;
    }

    PlayScreen playScreen() {
        return play;
    }

    SetupScreen setup() {
        return setup;
    }

    Scene scene() {
        return scene;
    }

    FrameLoop loop() {
        return loop;
    }

    ViewSettings settings() {
        return settings;
    }

    ArtKit art() {
        return art;
    }

    SoundBank sound() {
        return sound;
    }

    Opening opening() {
        return opening;
    }

    ReplayTheatre theatre() {
        return theatre;
    }

    /** {@code next} takes the screen (null: no replay does); the one before it ends its work. */
    void setTheatre(ReplayTheatre next) {
        if (theatre != null) {
            theatre.stop();
        }
        theatre = next;
    }

    SkyChronicle chronicle() {
        return chronicle;
    }

    void setChronicle(SkyChronicle next) {
        chronicle = next;
    }

    /** Whether finished games go to the history and the Hall of the Hawks: not the administrator's. */
    boolean recordsGames() {
        return reception.recordsGames();
    }

    HuntReportView huntReport() {
        return huntReport;
    }

    /** The next game speed. Nothing is painted anew, so it can be pressed in the middle of a flight. */
    void faster() {
        settings = settings.faster();
        if (!measuring) {
            store.save(settings);
        }
        gameScreen.showSpeed();
    }

    private void tellNoVoice(String text) {
        if (!online.note(text)) {
            gameScreen.showTip(text);
        }
    }

    /** Reads out a chat message, if the player wants that; {@code name} is null for the player's own. */
    void readChat(String name, String text) {
        if (settings.more().hearChat()) {
            reader.say(name, text);
        }
    }

    /** Shapes the birds in the colours of now, away from the screen's thread, so no scene has to wait for them. */
    private void prepareRiders() {
        Map<PlayerColor, javafx.scene.paint.Color> colors = new EnumMap<>(PlayerColor.class);
        for (PlayerColor c : PlayerColor.values()) {
            colors.put(c, art.palette().player(c));
        }
        Thread t = new Thread(() -> colors.forEach((c, own) ->
                View.skybound.art.rider.RiderFigure.prepare(View.skybound.art.rider.Rider.of(c), own)), "riders");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    void setSettings(ViewSettings s) {
        ViewSettings.More was = settings.more();
        settings = s;
        if (s.more().tips() && !was.tips()) {
            tips.again();
        }
        if (!s.more().readAloud()) {
            reader.hush();
        }
        if (was.hearChat() && !s.more().hearChat()) {
            reader.hushChat();
        }
        online.showVoice();
        if (!s.more().language().equals(was.language())) {
            View.skybound.app.Words.use(s.more().language());
            for (javafx.scene.Node n : List.of(shell, menu, play, setup, storeScreen, gameScreen,
                    reception.welcome())) {
                View.skybound.app.Words.refresh(n);
            }
        }
        if (!measuring) {
            store.save(s);
        }
        applyArtSettings();
        prepareRiders();
        sound.setEnabled(s.sound());
        shell.applyStyles(scene);
        gameScreen.board().repaintBase();
        menu.repaintLogo();
        storeScreen.refresh();
        reception.welcome().refresh();
        showWallet();
        gameScreen.restyle();
        gameScreen.showView();
        if (!measuring && window.isFullScreen() != s.fullScreen()) {
            window.setFullScreen(s.fullScreen());
        }
        showMenuGame();
        shell.requestLayout();
    }

    void changeView() {
        setSettings(settings.withSolid(!settings.solid()));
    }

    private void changeFullScreen() {
        setSettings(settings.withFullScreen(!settings.fullScreen()));
    }

    /** The board that plays by itself beside the menu; it rests while another screen is open. */
    private void showMenuGame() {
        // also when one plays on the flat board: this one is only to look at
        boolean on = shell.current() == menu && !settings.reducedMotion()
                && View.skybound.app.BoardCanvas.canBeSolid();
        if (on == menuGame.isPlaying()) {
            menuGame.restyle();
            return;
        }
        menu.setShow(on ? menuGame.board() : null);
        if (on) {
            menuGame.board().arrive(); // it waits while the opening hides it
            menuGame.start();
        } else {
            menuGame.stop();
        }
    }

    // ---- menu ----------------------------------------------------------------------------------------------------

    private void wireMenu() {
        menu.play().setOnAction(e -> {
            setup.preset(List.of(SetupScreen.Seat.PERSON, SetupScreen.Seat.PERSON, SetupScreen.Seat.EMPTY,
                    SetupScreen.Seat.EMPTY));
            showPlay();
        });
        menu.store().setOnAction(e -> openStore());
        menu.resume().setOnAction(e -> resume());
        menu.flock().setOnAction(e -> {
            setup.preset(List.of(SetupScreen.Seat.SPARROW, SetupScreen.Seat.FALCON, SetupScreen.Seat.OWL,
                    SetupScreen.Seat.HAWK));
            showSetup();
        });
        menu.nest().setOnAction(e -> questions.forPractice(this::openNest));
        menu.history().setOnAction(e -> HistorySheet.show(shell, HistoryFile.defaultPath(), huntReport));
        menu.progress().setOnAction(e -> openProgress(null));
        menu.howTo().setOnAction(e -> InfoSheets.howTo(shell));
        menu.settings().setOnAction(e -> SettingsSheet.show(shell, settings, this::setSettings));
        menu.credits().setOnAction(e -> InfoSheets.credits(shell));
        menu.admin().setOnAction(e -> reception.questions());
        menu.account().setOnAction(e -> reception.openAccount());
        menu.exit().setOnAction(e -> exit());
    }

    private void wirePlay() {
        play.setModes(modes());
        play.setServer(Controller.online.Server.isKnown());
        play.onBack(this::showMenu);
        play.onSignIn(reception::showSignIn);
        play.onHere(mode -> {
            setup.choose(mode);
            showSetup();
        });
        play.onFriends(online::friends);
        play.onMatch(online::match);
        play.onJoin(code -> {
            String wrong = OnlinePlay.codeProblem(code);
            play.showProblem(wrong);
            if (wrong.isEmpty()) {
                online.join(code);
            }
        });
    }

    void openStore() {
        online.leave();
        setTheatre(null);
        showWallet();
        storeScreen.showProblem("");
        shell.show(storeScreen);
        storeScreen.play();
        storeScreen.focusFirst();
    }

    private void wireStore() {
        storeScreen.setCards(Catalogue.ALL.stream().map(i -> new StoreScreen.Card(i.id(), i.title(),
                i.collection() == null ? "" : i.collection().title(), StoreScreen.Kind.valueOf(i.kind().name()), style(i.collection()),
                i.price())).toList());
        storeScreen.onBack(() -> {
            storeScreen.stop();
            showMenu();
        });
        storeScreen.onPlayer(name -> {
            customer = name;
            storeScreen.showProblem("");
            showWallet();
        });
        storeScreen.onBuy(this::buy);
        storeScreen.onSignUp(() -> {
            storeScreen.stop();
            reception.showSignUp();
        });
        storeScreen.onEquip(id -> {
            if (isAdminsStore()) {
                reception.wear(id);
            } else if (customer != null) {
                wallet().equip(customer, id);
                saveWallet();
            }
            showWallet();
        });
        storeScreen.onTakeOff(id -> {
            Item.Kind kind = Catalogue.find(id).map(Item::kind).orElse(null);
            if (isAdminsStore()) {
                reception.takeOff(kind);
            } else if (customer != null && kind != null) {
                wallet().takeOff(customer, kind);
                saveWallet();
            }
            showWallet();
        });
    }

    /** Sells {@code id} to the one whose store it is, after asking. */
    void buy(String id) {
        String name = customer;
        Item item = Catalogue.find(id).orElse(null);
        if (item == null || name == null || isAdminsStore() || wallet().coins(name) < item.price()) {
            return;
        }
        shell.confirm("Buy " + item.title() + "?", "It costs " + item.price() + " coins. Bought items can't be sold "
                + "back.", "Buy", "Cancel", () -> {
                    if (wallet().buy(name, id)) {
                        wallet.equip(name, id); // who buys something wants to see it
                        saveWallet();
                        sound.play(SoundBank.Cue.CHIME);
                    }
                    showWallet();
                }, () -> { });
    }

    /** Who played for those a knockout has sent home. */
    Map<PlayerColor, String> playedByFallen() {
        return extras.fallen();
    }

    /** Who plays this colour: PERSON, FRIEND or a bird's name. */
    String playedBy(PlayerColor c) {
        List<TableSetup.Seat> seats = director.flow().recording().table().seats();
        for (int i = 0; i < seats.size(); i++) {
            if (seats.get(i).color() == c) {
                return playedBy.get(i);
            }
        }
        return "";
    }

    /** Whose coins the store shows: the one signed in, or another who has signed in to a seat. Null for a guest. */
    private String customer() {
        if (!reception.isNobody()) {
            List<String> here = new ArrayList<>(reception.people());
            if (reception.isAdmin()) {
                here.add(0, reception.name());
            }
            if (customer == null || !here.contains(customer)) {
                customer = here.isEmpty() ? null : here.get(0);
            }
        } else if (customer == null && measuring) {
            customer = wallet().names().stream().findFirst().map(SkyboundApp::written).orElse(null);
        }
        return customer;
    }

    /** A name as people write it; the wallet keeps small letters. */
    private static String written(String key) {
        StringBuilder out = new StringBuilder();
        for (String word : key.split(" ")) {
            out.append(out.isEmpty() ? "" : " ").append(word.substring(0, 1).toUpperCase(java.util.Locale.ROOT)).append(word.substring(1));
        }
        return Careers.key(out.toString()).equals(key) ? out.toString() : key;
    }

    /** Shows the customer's coins and things in the menu and in the store. */
    private void showWallet() {
        String name = customer();
        Wallet w = wallet();
        if (reception.isNobody()) {
            menu.setCoins(name, w.coins(name));
        } else {
            menu.setAccount(reception.name(), reception.coins(), reception.isAdmin());
        }
        List<String> names = new ArrayList<>(reception.people());
        if (reception.isAdmin()) {
            names.add(0, reception.name());
        }
        if (isAdminsStore()) {
            storeScreen.setState(StoreScreen.State.admin(reception.name(), names, ids(reception.look())));
            return;
        }
        if (name == null) {
            storeScreen.setState(StoreScreen.State.guest());
            return;
        }
        if (names.isEmpty()) {
            names.add(name);
        }
        storeScreen.setState(new StoreScreen.State(name, names, w.coins(name), w.owned(name),
                ids(w.loadout(name))));
    }

    private static Set<String> ids(Loadout l) {
        return l.items().values().stream().map(Item::id).collect(java.util.stream.Collectors.toSet());
    }

    /** The administrator's own store is open, where everything is free. */
    private boolean isAdminsStore() {
        return reception.isAdmin() && (customer == null || reception.isAdmin(customer));
    }

    /** What to play, then with whom. */
    void showPlay() {
        online.leave();
        setTheatre(null);
        play.showProblem("");
        shell.show(play);
        play.focusFirst();
    }

    void showMenu() {
        online.leave();
        setTheatre(null);
        gameScreen.setBadges(Map.of());
        gameScreen.setLooks(Map.of()); // the menu's board shows the plain pieces
        gameScreen.setTheme("");
        director.stop();
        shell.setClearing(0);
        shell.closeAllSheets();
        boolean saved = Files.isRegularFile(saveFile);
        menu.resume().setVisible(saved);
        menu.resume().setManaged(saved);
        showWaiting();
        showWallet();
        shell.show(menu);
        showMenuGame();
        menu.focusFirst();
    }

    void showSetup() {
        online.leave();
        setTheatre(null);
        setup.setRanks(this::rankText);
        setup.refreshSeats();
        setup.setLobby(people -> lobbyText(lobbyOf(people)));
        setup.setAbilities(!careers.isFair());
        setup.showProblem("");
        shell.show(setup);
        setup.focusFirst();
    }

    // ---- starting games ------------------------------------------------------------------------------------------

    /** Takes note of an answer for the Nest. */
    private void remember(Question q, boolean correct) {
        nest.answered(q, correct);
        if (!measuring && reception.isPlayer()) {
            nestStore.save(nest);
        }
    }

    /** The number at Practice. The menu never waits for it: it comes when the questions have been read. */
    private void showWaiting() {
        menu.setWaiting(0);
        if (!nest.isEmpty()) {
            questions.refresh(bank -> menu.setWaiting(nest.waiting(bank).size()));
        }
    }

    NestSheet openNest(List<Question> bank) {
        return NestSheet.show(shell, sound, nest, bank, (q, correct) -> {
            remember(q, correct);
            menu.setWaiting(nest.waiting(bank).size());
        });
    }

    /** The progress of {@code name}, or of the first player when it is null. */
    void openProgress(String name) {
        String who = name != null ? name : logbook.names().stream()
                .filter(n -> Careers.key(n).equals(Careers.key(reception.name()))).findFirst().orElse(null);
        if (logbook.names().isEmpty()) { // nothing to show, so no topics are needed
            ProgressSheet.show(shell, settings, logbook, Set.of(), who, this::practise);
            return;
        }
        questions.ifPossible(bank -> ProgressSheet.show(shell, settings, logbook, CourseTopic.in(bank), who,
                this::practise));
    }

    /** Questions of one topic from the whole bank; the answers count for {@code name}. */
    private void practise(String name, CourseTopic topic) {
        questions.forPractice(bank -> practise(name, topic, bank));
    }

    private void practise(String name, CourseTopic topic, List<Question> bank) {
        List<Question> own = new ArrayList<>(bank.stream().filter(q -> CourseTopic.of(q) == topic).toList());
        if (own.isEmpty()) {
            shell.confirm(topic.title(), "There are no questions on this topic now.", "OK", "Close",
                    () -> { }, () -> { });
            return;
        }
        java.util.Collections.shuffle(own);
        NestSheet.show(shell, sound, nest, bank, (q, correct) -> {
            remember(q, correct);
            note(name, q, correct);
            menu.setWaiting(nest.waiting(bank).size());
        }).begin(own.subList(0, Math.min(10, own.size())));
    }

    /** Writes an answer into the logbook of {@code name}, if that player is signed in. */
    private void note(String name, Question q, boolean correct) {
        if (keeps(name)) {
            logbook.answered(name, q, correct);
            saveLogbook();
        }
    }

    private void saveLogbook() {
        if (!measuring) {
            logbookStore.save(logbook);
        }
    }

    Logbook logbook() {
        return logbook;
    }

    Nest nest() {
        return nest;
    }

    private void startFromSetup(SetupScreen.Choice choice) {
        GameSetup check = new GameSetup();
        check.setDifficulty(choice.level());
        for (SetupScreen.SeatChoice s : choice.seats()) {
            check.addPlayer(s.name(), s.color());
        }
        List<GameSetup.Problem> problems = check.validate();
        if (!problems.isEmpty()) {
            setup.showProblem(problems.get(0).message());
            return;
        }
        if (choice.isRanked()) {
            startRanked(choice, check);
            return;
        }
        Mode mode = Mode.valueOf(choice.mode());
        if (choice.seats().size() < mode.fewest()) {
            setup.showProblem(mode.title() + " needs " + (mode.fewest() == 4 ? "four players."
                    : "three players or more."));
            return;
        }
        List<TableSetup.Seat> seats = new ArrayList<>();
        List<String> who = new ArrayList<>();
        // the model's own setup cleans the names (trims and collapses spaces), as in the classic screens
        List<Player> cleaned = check.createGame().getPlayers();
        for (int i = 0; i < choice.seats().size(); i++) {
            seats.add(new TableSetup.Seat(cleaned.get(i).getName(), choice.seats().get(i).color()));
            who.add(choice.seats().get(i).who().name());
        }
        questions.forGame(choice.level(), bank -> {
            startGame(new Recording(new TableSetup(new SecureRandom().nextLong(), choice.level(), seats,
                    bank.questions(), mode)), who, 0);
            warn(bank);
        });
    }

    /** A ranked game on this computer: the lobby gives the computer players, the level and the clock. */
    private void startRanked(SetupScreen.Choice choice, GameSetup checked) {
        boolean duo = choice.mode().equals(SetupScreen.RANKED_DUO);
        List<Player> cleaned = checked.createGame().getPlayers();
        for (int i = 0; i < 4; i++) {
            String name = cleaned.get(i).getName();
            if (choice.seats().get(i).who() == SetupScreen.Seat.PERSON && !keeps(name) && !reception.isAdmin(name)) {
                setup.showProblem("Ranked needs everyone signed in");
                return;
            }
        }
        List<String> people = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            people.add(choice.seats().get(i).who() == SetupScreen.Seat.PERSON ? cleaned.get(i).getName() : null);
        }
        Lobby lobby = lobbyOf(people);
        RankedTable at = RankedTable.of(people, lobby);
        List<TableSetup.Seat> seats = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            seats.add(new TableSetup.Seat(at.names().get(i), choice.seats().get(i).color()));
        }
        questions.forGame(lobby.level(), bank -> {
            startGame(new Recording(TableSetup.ranked(new SecureRandom().nextLong(), lobby.level(), seats,
                    bank.questions(), duo, lobby.rank().index())), at.who(), 0);
            warn(bank);
        });
    }

    /** The lobby these players of this computer come into; a null is an empty seat. */
    private Lobby lobbyOf(List<String> people) {
        return Lobby.of(people.stream().filter(java.util.Objects::nonNull).map(this::rank).toList());
    }

    static String lobbyText(Lobby lobby) {
        String level = lobby.level().name();
        return lobby.title() + "  ·  " + level.charAt(0) + level.substring(1).toLowerCase() + "  ·  " + lobby.seconds()
                + " s a turn";
    }

    /** Whoever leaves a ranked game before its end has lost it. */
    void quitRanked() {
        TurnFlow flow = director.flow();
        if (!scripted && isRankedGame() && !flow.game().isOver()) {
            List<TableSetup.Seat> seats = flow.recording().table().seats();
            for (int i = 0; i < seats.size(); i++) {
                if (playedBy.get(i).equals("PERSON") && careers.isIn(seats.get(i).name(), flow.recording().table().seed())) {
                    careers.leave(seats.get(i).name());
                }
            }
            saveCareers();
        }
    }

    private boolean isRankedGame() {
        return director.flow() != null && director.flow().recording().table().isRanked();
    }

    /** The ways to win, for the screens that offer them. */
    static List<SetupScreen.ModeChoice> modes() {
        List<SetupScreen.ModeChoice> out = new ArrayList<>(java.util.Arrays.stream(Mode.values())
                .map(m -> new SetupScreen.ModeChoice(m.name(), m.title(), m.text(), m.fewest())).toList());
        out.add(new SetupScreen.ModeChoice(SetupScreen.RANKED, "Ranked", RANKED_TEXT, 4));
        return out;
    }

    static final String RANKED_TEXT = "Win to climb the leagues, lose and you fall. No extra help for anyone.";

    QuestionDesk questions() {
        return questions;
    }

    void warn(QuestionDesk.Bank bank) {
        if (bank.warning() != null) {
            shell.confirm(questions.isOnline() ? "Questions" : "Question file", bank.warning(), "OK", "Back to menu",
                    () -> { }, this::showMenu);
        }
    }

    /** The waiting and the failure of {@link QuestionDesk}, as sheets like every other. */
    private final class QuestionSheets implements QuestionDesk.Screen {

        @Override
        public void loading(Runnable stop) {
            Label text = Ui.label("Loading the questions…", "muted");
            put(shell.sheet("Questions", text, Ui.button("Cancel", "quiet", stop)), stop);
        }

        @Override
        public void done() {
            if (questionSheet != null) {
                shell.closeSheet(questionSheet);
                questionSheet = null;
            }
        }

        @Override
        public void failed(String problem, Runnable retry, Runnable stop) {
            shell.confirm("Questions", problem + "\nThe questions are kept online. Check the internet connection, then "
                    + "choose Retry.", "Retry", "Back to menu", retry, () -> {
                        stop.run();
                        showMenu();
                    });
            put((Region) shell.topSheet(), stop);
        }

        /** However the sheet goes away, nobody waits any more; {@code stop} does nothing once the answer was used. */
        private void put(Region sheet, Runnable stop) {
            questionSheet = sheet;
            sheet.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_CLICKED, e -> {
                if (e.getTarget() == sheet) {
                    stop.run();
                }
            });
            sheet.sceneProperty().addListener((o, was, is) -> {
                if (is == null) {
                    stop.run();
                }
            });
        }
    }

    /** An online game that lost its room goes on here, still as the same match. */
    void finishHere(Recording recording, List<String> who, long elapsedMillis, Set<PlayerColor> helped,
                    SaveFile.Extras more) {
        startGame(recording, who, elapsedMillis, Map.of(), helped, null, more);
    }

    /** Starts (or resumes) the recorded game. {@code who} says who plays each seat: PERSON or a bird's name. */
    void startGame(Recording recording, List<String> who, long elapsedMillis) {
        startGame(recording, who, elapsedMillis, Map.of(), Set.of());
    }

    private void startGame(Recording recording, List<String> who, long elapsedMillis,
                           Map<PlayerColor, SaveFile.Left> left, Set<PlayerColor> helped) {
        startGame(recording, who, elapsedMillis, left, helped, null);
    }

    /** The same with players at other computers ({@code link}), or null. Online nobody has extra help. */
    void startGame(Recording recording, List<String> who, long elapsedMillis,
                   Map<PlayerColor, SaveFile.Left> left, Set<PlayerColor> helped, GameDirector.Link link) {
        startGame(recording, who, elapsedMillis, left, helped, link,
                link != null ? online.extras() : SaveFile.Extras.of(recording.table()));
    }

    /** @param more the match it belongs to, with what happened in its earlier rounds */
    private void startGame(Recording recording, List<String> who, long elapsedMillis,
                           Map<PlayerColor, SaveFile.Left> left, Set<PlayerColor> helped, GameDirector.Link link,
                           SaveFile.Extras more) {
        extras = more;
        dealt = recording.table().seed();
        setTheatre(null);
        scripted = false;
        playedBy = List.copyOf(who);
        Set<PlayerColor> now = java.util.EnumSet.noneOf(PlayerColor.class);
        for (int i = 0; i < recording.table().seats().size(); i++) {
            if (who.get(i).equals("PERSON") && keeps(recording.table().seats().get(i).name())) {
                now.add(recording.table().seats().get(i).color());
            }
        }
        for (TableSetup.Seat s : recording.table().fallen()) {
            if ("PERSON".equals(more.fallen().get(s.color())) && keeps(s.name())) {
                now.add(s.color());
            }
        }
        counted = more.kept() != null ? more.kept() : now;
        ResumeClock clock = new ResumeClock(Clock.systemDefaultZone(), Duration.ofMillis(elapsedMillis));
        gameClock = clock;
        TableSetup t = recording.table();
        Game game = recording.replay(recording.size(), gameClock, new ScriptedRandom(t.seed()),
                new ScriptedRandom(TableSetup.surpriseSeed(t.seed())));
        clock.catchUp(); // the time played before the save counts too
        Recording live = new Recording(t, recording.decisions());
        Map<PlayerColor, Bot> bots = new EnumMap<>(PlayerColor.class);
        boolean allBots = true;
        for (int i = 0; i < t.seats().size(); i++) {
            String w = who.get(i);
            if (link != null && link.remote().containsKey(t.seats().get(i).color())) {
                allBots = false;
            } else if (!w.equals("PERSON")) {
                bots.put(t.seats().get(i).color(), Bot.of(Personality.valueOf(w), t.seed() + i));
            } else {
                allBots = false;
            }
        }
        shell.setClearing(0);
        shell.show(gameScreen);
        Map<PlayerColor, Rank> ranks = new EnumMap<>(PlayerColor.class);
        Map<PlayerColor, League.Perks> perks = new EnumMap<>(PlayerColor.class);
        for (int i = 0; i < t.seats().size(); i++) {
            if ((link == null || t.isRanked()) && who.get(i).equals("PERSON")) {
                TableSetup.Seat seat = t.seats().get(i);
                boolean admin = reception.isAdmin(seat.name());
                if (admin && reception.shownLeague() != null) {
                    ranks.put(seat.color(), new Rank(reception.shownLeague(), 0));
                } else if (keeps(seat.name())) {
                    ranks.put(seat.color(), careers.rank(seat.name()));
                }
                perks.put(seat.color(), t.isRanked() ? League.Perks.NONE
                        : admin && link == null && !careers.isFair() ? League.UNREAL.perks()
                        : keeps(seat.name()) ? careers.perks(seat.name()) : League.Perks.NONE);
                if (keeps(seat.name()) && t.isRanked() && recording.size() == 0 && elapsedMillis == 0) {
                    careers.begin(seat.name(), t.seed(), Lobby.at(t.lobby()).stake(t.mode() == Mode.TEAMS,
                            careers.rank(seat.name()).index()));
                    saveCareers();
                }
            }
        }
        gameScreen.setLooks(looks(t.seats(), who, link != null ? more.looks() : Map.of()));
        gameScreen.setTheme(theme());
        director.setDraws(elapsedMillis == 0 && playsScenes());
        director.setStrikes(playsScenes());
        director.start(game, live, bots, allBots ? 1.6 : 1.0, ranks, perks, left, link);
        director.setHelped(helped);
    }

    private void saveCareers() {
        if (!measuring) {
            careerStore.save(careers);
        }
    }

    Careers careers() {
        return careers;
    }

    /**
     * Gives every person what the finished game was worth: trophies in the course's own game, and points up or down in
     * a ranked one. Whoever a bird played for can only lose.
     */
    private void reward(Recording recording, GameResult result, Map<PlayerColor, LeagueRow.Gain> gains,
                        Map<PlayerColor, List<String>> won) {
        TableSetup table = recording.table();
        boolean duo = table.mode() == Mode.TEAMS;
        List<PlayerColor> order = result.standings().stream().map(Player::getColor).toList();
        HuntReport report = HuntReport.of(recording);
        List<TableSetup.Seat> seats = table.seats();
        for (int i = 0; i < seats.size() && i < playedBy.size(); i++) {
            TableSetup.Seat seat = seats.get(i);
            if (!playedBy.get(i).equals("PERSON") || !counts(seat)) {
                continue;
            }
            boolean helped = director.helped().contains(seat.color());
            List<String> trophies = List.of();
            if (!helped && !duo) {
                trophies = logbook.award(seat.name(), Trophy.ofGame(recording, report, playedBy,
                        seat.color()), CourseTopic.in(recording.table().questions())).stream().map(Trophy::title).toList();
                won.put(seat.color(), trophies);
            }
            if (table.isRanked()) {
                int before = careers.experience(seat.name());
                int change = Lobby.at(table.lobby()).change(duo, order.indexOf(seat.color()) + 1,
                        careers.rank(seat.name()).index(), report.lines().get(seat.color()).right);
                if (careers.finish(seat.name(), table.seed(), helped ? Math.min(0, change) : change)) {
                    gains.put(seat.color(), new LeagueRow.Gain(before, careers.experience(seat.name()) - before,
                            trophies));
                    won.remove(seat.color());
                    online.rankChanged(careers.rank(seat.name()).index());
                }
            }
        }
        saveCareers();
        saveLogbook();
    }

    /**
     * Plays {@code full} from decision {@code startAt}: scripted seats play its decisions up to {@code until}, then
     * the seats go to people (a demo) or the replay simply ends.
     */
    void startScripted(Recording full, int startAt, int until, List<String> who, boolean replay) {
        scripted = true;
        playedBy = List.copyOf(who);
        TableSetup t = full.table();
        Recording prefix = full.prefix(startAt);
        gameClock = Clock.systemDefaultZone();
        Game game = prefix.replay(startAt, gameClock, new ScriptedRandom(t.seed()),
                new ScriptedRandom(TableSetup.surpriseSeed(t.seed())));
        Map<PlayerColor, Bot> bots = new EnumMap<>(PlayerColor.class);
        for (TableSetup.Seat seat : t.seats()) {
            bots.put(seat.color(), new ReplayBot(full, until, ""));
        }
        shell.setClearing(0);
        shell.show(gameScreen);
        // a replay of the last game shows what everyone wore in it, also those at other computers
        gameScreen.setLooks(looks(t.seats(), who, t.seed() == dealt ? extras.looks() : Map.of()));
        gameScreen.setTheme(theme());
        director.setDraws(false);
        director.setStrikes(playsScenes());
        director.start(game, new Recording(t, prefix.decisions()), bots, replay ? 1.3 : 1.0);
    }

    /** Runs for screenshots and measurements have no short scenes, unless they ask: their steps are timed. */
    boolean playsScenes() {
        return !measuring || Boolean.getBoolean("shots.draw");
    }

    boolean isScripted() {
        return scripted;
    }

    /** The name in a saved game for the administrator, whose login isn't written there. */
    private static final String SAVED_ADMIN = "Player";

    private static SaveFile.Saved renamed(SaveFile.Saved s, String was, String is) {
        return new SaveFile.Saved(renamed(s.recording(), was, is), s.players(), s.elapsedMillis(), s.left(),
                s.helped(), s.extras());
    }

    private static Recording renamed(Recording r, String was, String is) {
        TableSetup t = r.table();
        java.util.function.UnaryOperator<List<TableSetup.Seat>> seats = all -> all.stream()
                .map(s -> Careers.key(s.name()).equals(Careers.key(was)) ? new TableSetup.Seat(is, s.color()) : s)
                .toList();
        boolean taken = java.util.stream.Stream.concat(t.seats().stream(), t.fallen().stream())
                .anyMatch(s -> Careers.key(s.name()).equals(Careers.key(is)));
        return taken ? r : new Recording(new TableSetup(t.seed(), t.difficulty(), seats.apply(t.seats()),
                t.questions(), t.mode(), seats.apply(t.fallen()), t.lobby()), r.decisions());
    }

    /** The recording as it is written to the disk. */
    private Recording forDisk(Recording r) {
        return reception.isAdmin() ? renamed(r, reception.name(), SAVED_ADMIN) : r;
    }

    /** Whether everyone whose rank this saved game is about is signed in. */
    private boolean isTheirs(SaveFile.Saved saved) {
        List<TableSetup.Seat> seats = saved.recording().table().seats();
        Set<PlayerColor> kept = saved.extras().kept();
        for (int i = 0; i < seats.size(); i++) {
            TableSetup.Seat s = seats.get(i);
            if (saved.players().get(i).equals("PERSON")
                    && !(kept == null || kept.contains(s.color()) ? keeps(s.name()) : reception.isAdmin())) {
                return false;
            }
        }
        return true;
    }

    /** Whether the game that runs is worth something to this seat. */
    private boolean counts(TableSetup.Seat s) {
        return counted.contains(s.color()) && keeps(s.name());
    }

    private void resume() {
        try {
            SaveFile.Saved saved = SaveFile.read(saveFile);
            if (reception.isAdmin()) {
                saved = renamed(saved, SAVED_ADMIN, reception.name());
            }
            if (saved.recording().table().isRanked() && !isTheirs(saved)) {
                shell.confirm("Ranked", "This Ranked game waits for its players. Sign in to continue it.", "Sign In",
                        "Close", this::showSignIn, () -> { });
                return;
            }
            startGame(saved.recording(), saved.players(), saved.elapsedMillis(), saved.left(), saved.helped(),
                    null, saved.extras());
        } catch (Exception e) {
            shell.confirm("Can't continue", "The saved game couldn't be read: " + e.getMessage(), "Delete it",
                    "Keep it", () -> {
                        try {
                            Files.deleteIfExists(saveFile);
                        } catch (Exception ignored) {
                            // nothing more to do
                        }
                        menu.resume().setVisible(false);
                        menu.resume().setManaged(false);
                    }, () -> { });
        }
    }

    // ---- leaving, pausing ----------------------------------------------------------------------------------------

    private void askLeave() {
        askStop("Go to the main menu?", "Save and go", "Go without saving", this::showMenu);
    }

    /** The close button of the full screen: asks only when a game would be cut off. */
    private void askClose() {
        if (gameScreen.getParent() == null) {
            exit();
        } else if (closing == null || closing.getScene() == null) { // not twice over each other
            javafx.scene.Node before = shell.topSheet();
            askExit();
            closing = shell.topSheet() == before ? null : shell.topSheet();
        }
    }

    View.skybound.app.WindowButtons windowButtons() {
        return windowButtons;
    }

    javafx.stage.Stage window() {
        return window;
    }

    private void askExit() {
        askStop("Exit HAWK Skybound?", "Save and exit", "Exit without saving", this::exit);
    }

    /** Asks about saving when a real game would be cut off, then runs {@code then}. */
    private void askStop(String title, String save, String noSave, Runnable then) {
        TurnFlow flow = director.flow();
        if (flow == null || flow.game().isOver() || scripted) {
            settle();
            then.run();
            return;
        }
        if (online.isOn()) {
            shell.confirm(title, online.leavingText() + (isRankedGame() ? "\nLeaving a ranked game counts as a loss." : ""),
                    "Leave the game", "Keep playing", () -> {
                        quitRanked();
                        then.run();
                    }, () -> { });
            return;
        }
        director.setPaused(true);
        shell.choose(title,
                isRankedGame() ? "Save this game to finish it later. Leaving without saving, or starting another ranked "
                        + "game instead, counts as a loss."
                        : "Save this game to continue it later, or stop without saving. A game goes to the history only "
                        + "when it ends.",
                save, () -> {
                    saveQuietly(flow);
                    then.run();
                },
                "Keep playing", () -> director.setPaused(false),
                noSave, () -> {
                    quitRanked();
                    then.run();
                });
    }

    /** Closes the whole program, the question window too. */
    private void exit() {
        online.leave();
        reader.close();
        director.shutdown();
        menuGame.shutdown();
        Platform.exit();
        System.exit(0);
    }

    private void saveQuietly(TurnFlow flow) {
        try {
            SaveFile.write(saveFile, forDisk(flow.recording()), playedBy, flow.game().getElapsed().toMillis(),
                    director.helpLeft(), director.helped(), new SaveFile.Extras(extras.match(), extras.looks(),
                    extras.tallies(), extras.fallen(), counted));
        } catch (Exception e) {
            System.err.println("The game couldn't be saved: " + e.getMessage());
        }
    }

    void showPause() {
        if (pauseSheet != null && shell.hasSheet()) {
            return;
        }
        director.setPaused(true);
        Button resumeB = Ui.button("Resume", "primary", () -> {
            shell.closeSheet(pauseSheet);
            director.setPaused(false);
        });
        Button settingsB = Ui.button("Settings", "quiet", () -> SettingsSheet.show(shell, settings,
                this::setSettings));
        Button help = Ui.button("How to Play", "quiet", () -> InfoSheets.howTo(shell));
        Button leave = Ui.button("Main Menu", "quiet", () -> {
            shell.closeSheet(pauseSheet);
            askLeave();
        });
        Button quit = Ui.button("Exit Game", "quiet", () -> {
            shell.closeSheet(pauseSheet);
            askExit();
        });
        Button awayB = Ui.button("Step Away", "quiet", () -> {
            shell.closeSheet(pauseSheet);
            showAway();
        });
        Ui.tip(awayB, "A bird plays for you until you come back");
        boolean people = !scripted && !director.people().isEmpty() && !isRankedGame(); // there one plays oneself
        VBox choices = column(10, resumeB);
        if (people) {
            choices.getChildren().add(awayB);
        }
        choices.getChildren().addAll(settingsB, help, leave, quit);
        choices.getChildren().forEach(n -> ((Button) n).setMaxWidth(Double.MAX_VALUE));
        pauseSheet = shell.sheet("Paused", choices);
        ((Region) pauseSheet.getChildrenUnmodifiable().get(0)).setMaxWidth(340 * settings.uiScale());
        resumeB.requestFocus();
    }

    /** Who is away, with a button for each person; the game goes on when the sheet closes. */
    void showAway() {
        Label text = Ui.label("The Owl plays for whoever steps away. A game it helped with brings that player no "
                + "trophies.", "muted");
        text.setWrapText(true);
        VBox rows = column(10, text);
        Region[] sheet = new Region[1];
        for (Player p : director.people()) {
            PlayerColor c = p.getColor();
            boolean gone = director.isAway(c);
            Button b = Ui.button(gone ? "I'm back" : "Step away", gone ? "primary" : "quiet", () -> {
                shell.closeSheet(sheet[0]);
                if (gone) {
                    showStory(p.getName(), director.comeBack(c));
                } else {
                    director.stepAway(c, Bot.of(Personality.OWL, director.flow().recording().table().seed()
                            + director.flow().recording().size()));
                    director.setPaused(false);
                }
            });
            rows.getChildren().add(row(Ui.emblem(art, c, 22), Ui.label(p.getName(), "h3"), Ui.spacer(), b));
        }
        sheet[0] = shell.sheet("Step Away", rows, Ui.button("Close", "quiet", () -> {
            shell.closeSheet(sheet[0]);
            director.setPaused(false);
        }));
    }

    private void showStory(String name, List<String> story) {
        VBox lines = column(8);
        for (String line : story) {
            Label l = Ui.label(line);
            l.setWrapText(true);
            lines.getChildren().add(l);
        }
        Region[] sheet = new Region[1];
        sheet[0] = shell.sheet("Welcome back, " + name, lines, Ui.button("Play on", "primary", () -> {
            shell.closeSheet(sheet[0]);
            director.setPaused(false);
        }));
    }

    // ---- the end -------------------------------------------------------------------------------------------------

    /** A game that is over but whose last move is still being shown ends properly before anyone leaves it. */
    void settle() {
        TurnFlow flow = director.flow();
        if (flow != null && flow.game().isOver() && settled != flow && !scripted) {
            gameOver(flow, flow.game().getResult());
        }
    }

    private void gameOver(TurnFlow flow, GameResult result) {
        if (settled == flow) {
            return;
        }
        settled = flow;
        if (scripted) {
            Victory.play(this, flow, result, playedBy, Map.of());
            return;
        }
        if (!online.isOn()) { // a saved game of one's own waits while playing online
            try {
                Files.deleteIfExists(saveFile);
            } catch (Exception ignored) {
                // an old save just stays
            }
        }
        TableSetup table = flow.recording().table();
        if (KnockoutRound.isNext(table)) {
            nextRound(flow, result);
            return;
        }
        Map<PlayerColor, LeagueRow.Gain> gains = new EnumMap<>(PlayerColor.class);
        Map<PlayerColor, List<String>> won = new EnumMap<>(PlayerColor.class);
        if (table.mode() == Mode.CLASSIC || table.isRanked()) {
            reward(flow.recording(), result, gains, won);
        }
        List<Victory.Paid> paid = payCoins(flow.recording(), result);
        if (table.mode() != Mode.CLASSIC) {
            // the history and the Hunt Report are about the course's game
            Victory.play(this, flow, result, playedBy, gains, won, paid);
            return;
        }
        HistoryFile history = new HistoryFile(HistoryFile.defaultPath());
        Thread save = new Thread(() -> {
            try {
                HistoryRecord r = history.save(result);
                System.out.println("Saved to the history as game " + r.gameId());
            } catch (Exception e) {
                Platform.runLater(() -> shell.confirm("History", "The game couldn't be saved to the history: "
                        + e.getMessage(), "OK", "Close", () -> { }, () -> { }));
            }
        }, "history save");
        if (!measuring && recordsGames()) {
            save.start();
        }
        Victory.play(this, flow, result, playedBy, gains, won, paid);
    }

    // ---- coins and looks -------------------------------------------------------------------------------------------

    /** The wallet as the file has it now: another window of the game may have changed it. */
    Wallet wallet() {
        if (measuring) {
            wallet = wallet == null ? new Wallet() : wallet;
        } else if (wallet == null || !walletStore.isBehind()) {
            Wallet now = walletStore.load();
            wallet = wallet == null || !walletStore.missed() ? now : wallet;
        }
        return wallet;
    }

    /** Keeps what was just done to the wallet, and says so when that isn't possible. */
    void saveWallet() {
        if (!measuring && !walletStore.save(wallet)) {
            shell.confirm("Coins", "The coins couldn't be saved. Is the disk full, or the folder read-only?", "OK",
                    "Close", () -> { }, () -> { });
        }
    }

    /** What everyone at the table wears: the people of this computer by name, the others as the room says. */
    private Map<PlayerColor, Look> looks(List<TableSetup.Seat> seats, List<String> who,
                                         Map<PlayerColor, Loadout> room) {
        Map<PlayerColor, Look> out = new EnumMap<>(PlayerColor.class);
        for (int i = 0; i < seats.size(); i++) {
            TableSetup.Seat s = seats.get(i);
            if (room.containsKey(s.color())) {
                out.put(s.color(), look(room.get(s.color())));
            } else if (who.get(i).equals("PERSON")) {
                out.put(s.color(), look(loadout(s.name())));
            }
        }
        return out;
    }

    // ---- who is playing --------------------------------------------------------------------------------------------

    /** Whether what this name does is kept: only for who is signed in. A measuring run keeps everybody's, in memory. */
    boolean keeps(String name) {
        return reception.keeps(name);
    }

    /** Whether this name may play Ranked: with an account, or as the administrator, for whom nothing counts. */
    boolean mayRank(String name) {
        return keeps(name) || reception.isAdmin();
    }

    Reception reception() {
        return reception;
    }

    boolean isAdminName(String name) {
        return reception.isAdmin(name);
    }

    void showSignIn() {
        reception.showSignIn();
    }

    /** The rank that counts in lobbies: a guest and the administrator begin at the bottom. */
    Rank rank(String name) {
        return keeps(name) ? careers.rank(name) : Rank.of(0);
    }

    String rankText(String name) {
        League shown = reception.isAdmin(name) ? reception.shownLeague() : null;
        return shown != null ? shown.title() : keeps(name) ? careers.rank(name).title() : "";
    }

    private Loadout loadout(String name) {
        return keeps(name) ? wallet().loadout(name) : reception.isAdmin(name) ? reception.look() : Loadout.NONE;
    }

    /** Whether this name has something here that whoever signs up with it takes over. */
    boolean isKnown(String name) {
        String key = Careers.key(name);
        return !key.isEmpty() && (careers.experience(name) > 0 || wallet().coins(name) > 0
                || logbook.names().stream().anyMatch(n -> Careers.key(n).equals(key)));
    }

    /** Somebody else is at the computer now: everything follows, and the menu shows it. */
    void seated() {
        customer = null;
        if (!measuring) {
            careers = careerStore.load();
        }
        nest = !measuring && reception.isPlayer() ? nestStore.load() : new Nest();
        setup.setMe(reception.name());
        play.setGuest(reception.isGuest());
        online.setName(reception.isPlayer() ? reception.name() : "");
        showMenu();
    }

    static Look look(Loadout l) {
        Item title = l.items().get(Item.Kind.TITLE);
        return new Look(style(l.of(Item.Kind.PAWNS)), style(l.of(Item.Kind.DICE)), style(l.of(Item.Kind.TRAIL)),
                word(l, Item.Kind.SYMBOL), word(l, Item.Kind.CAPTURE), word(l, Item.Kind.VICTORY),
                word(l, Item.Kind.FRAME), title == null ? "" : title.title());
    }

    /** The board of the person signed in at this computer; other players of an online game see their own. */
    private String theme() {
        return word(loadout(reception.name()), Item.Kind.BOARD);
    }

    private static String word(Loadout l, Item.Kind kind) {
        Item i = l.items().get(kind);
        return i == null ? "" : i.look();
    }

    static Look.Style style(Item.Collection set) {
        return set == null ? Look.Style.PLAIN : switch (set) {
            case SKYBORN -> Look.Style.SKYBORN;
            case ROYAL -> Look.Style.ROYAL;
            case FROZEN -> Look.Style.FROZEN;
            case CELESTIAL -> Look.Style.CELESTIAL;
            case EMBER -> Look.Style.EMBER;
            case EMERALD -> Look.Style.EMERALD;
        };
    }

    /** Pays the people of this computer for the whole match, also those a knockout has sent home. */
    private List<Victory.Paid> payCoins(Recording recording, GameResult result) {
        TableSetup table = recording.table();
        Map<PlayerColor, Tally> tallies = Earnings.plus(extras.tallies(),
                Earnings.tallies(recording, director.helped()));
        List<TableSetup.Seat> seats = new ArrayList<>(table.seats());
        List<String> who = new ArrayList<>(playedBy);
        for (TableSetup.Seat s : table.fallen()) {
            seats.add(s);
            who.add(extras.fallen().getOrDefault(s.color(), ""));
        }
        boolean half = Earnings.isHalf(table, who);
        Set<PlayerColor> winners = Earnings.winners(table, result);
        List<Victory.Paid> paid = new ArrayList<>();
        Wallet w = wallet();
        for (int i = 0; i < seats.size(); i++) {
            TableSetup.Seat s = seats.get(i);
            if (who.get(i).equals("PERSON") && counts(s)) {
                Receipt receipt = w.pay(s.name(), extras.match(), tallies.getOrDefault(s.color(), Tally.NONE),
                        winners.contains(s.color()), table.difficulty() == Difficulty.HARD, half);
                if (receipt != null) {
                    paid.add(new Victory.Paid(s.name(), receipt));
                }
            }
        }
        if (!paid.isEmpty()) {
            saveWallet();
        }
        return paid;
    }

    /** Knockout: the last one is out, and the others play the next round. */
    private void nextRound(TurnFlow flow, GameResult result) {
        TableSetup table = flow.recording().table();
        if (online.isOn() && online.ownSeat() >= 0
                && director.helped().contains(table.seats().get(online.ownSeat()).color())) {
            online.wasHelped();
        }
        Map<PlayerColor, String> gone = new EnumMap<>(PlayerColor.class);
        gone.putAll(extras.fallen());
        KnockoutRound round = KnockoutRound.after(table, result, playedBy);
        Player out = round.out();
        gone.put(out.getColor(), round.outPlayedBy());
        List<TableSetup.Seat> seats = round.seats();
        List<String> who = online.isOn() ? round.playedBy()
                : round.playedBy().stream().map(w -> w.equals("FRIEND") ? "OWL" : w).toList();
        TableSetup next = round.table(table, new SecureRandom().nextLong());
        SaveFile.Extras more = new SaveFile.Extras(extras.match(), Map.of(),
                Earnings.plus(extras.tallies(), Earnings.tallies(flow.recording(), director.helped())), gone,
                online.isOn() ? null : counted);
        if (online.isOn()) {
            Victory.round(this, out, seats, online.isHost() ? () -> online.start(next, who, more) : null);
            return;
        }
        try { // leaving between two rounds loses nothing
            SaveFile.write(saveFile, forDisk(new Recording(next)), who, 0, Map.of(), Set.of(), more);
        } catch (Exception e) {
            System.err.println("The next round couldn't be saved: " + e.getMessage());
        }
        Victory.round(this, out, seats, () -> startGame(new Recording(next), who, 0, Map.of(), Set.of(), null,
                more));
    }

    OnlinePlay online() {
        return online;
    }

    // ---- keyboard ------------------------------------------------------------------------------------------------

    private void key(KeyEvent e) {
        KeyCode k = e.getCode();
        if (opening.isPlaying()) {
            // any key ends the opening; Alt, Ctrl and the like alone don't, so switching windows doesn't
            if (!k.isModifierKey()) {
                opening.skip();
            }
            e.consume();
            return;
        }
        if (k == KeyCode.F11) {
            changeFullScreen();
            e.consume();
            return;
        }
        if (k == KeyCode.F3) {
            gameScreen.toggleFps();
            e.consume();
            return;
        }
        if (k == KeyCode.D && e.isControlDown() && e.isShiftDown()) {
            if (measuring || !reception.isNobody()) { // first say who is playing
                openDemoDirector();
            }
            e.consume();
            return;
        }
        if (online.isWriting()) {
            return; // Esc there only leaves the chat's line
        }
        if (shell.hasSheet()) {
            if (k == KeyCode.ESCAPE) {
                var top = shell.topSheet();
                boolean last = shell.isLastSheet();
                shell.closeSheet(top);
                if (top == questionSheet) {
                    questions.stop();
                }
                if (last || top == pauseSheet) {
                    director.setPaused(false);
                }
                e.consume();
            }
            return;
        }
        if (k == KeyCode.ESCAPE && shell.current() == storeScreen) {
            storeScreen.stop();
            showMenu();
            e.consume();
            return;
        }
        if (k == KeyCode.ESCAPE && shell.current() == reception.welcome()) {
            reception.welcome().back();
            e.consume();
            return;
        }
        if (k == KeyCode.ESCAPE && (shell.current() == play || shell.current() == setup)) {
            if (shell.current() == play) {
                play.back();
            } else {
                setup.back();
            }
            e.consume();
            return;
        }
        if (chronicle != null && shell.current() == chronicle.view()) {
            if (chronicle.key(k)) {
                e.consume();
            }
            return;
        }
        if (shell.current() != gameScreen || director.flow() == null) {
            return;
        }
        if (theatre != null && theatre.isAsking()) {
            // the fork's own buttons take the keys; Esc closes it
            if (k == KeyCode.ESCAPE) {
                theatre.leaveFork();
                e.consume();
            }
            return;
        }
        if (javafx.scene.control.TextInputControl.class.isInstance(scene.getFocusOwner())) {
            return;
        }
        switch (GameKey.of(k)) {
            case PAUSE -> {
                showPause();
                e.consume();
            }
            case CONFIRM -> {
                if (gameScreen.board().isAnimating() || gameScreen.hasScene()) {
                    director.skip();
                } else {
                    director.primaryKey();
                }
                e.consume();
            }
            case NEXT_PIECE -> {
                gameScreen.board().focusNext(e.isShiftDown() ? -1 : 1);
                e.consume();
            }
            case PREVIOUS_PIECE -> {
                gameScreen.board().focusNext(-1);
                e.consume();
            }
            case VISION -> {
                director.toggleVision();
                e.consume();
            }
            case CHAT -> {
                if (online.write()) {
                    e.consume();
                }
            }
            case HELP -> {
                gameScreen.help();
                e.consume();
            }
            case FLAT_BOARD -> {
                changeView();
                e.consume();
            }
            case FIRST_VIEW -> {
                gameScreen.board().resetView();
                e.consume();
            }
            case SPEED -> {
                faster();
                e.consume();
            }
            case SKIP -> {
                director.skip();
                e.consume();
            }
            case ANSWER -> {
                if (gameScreen.answerKey(GameKey.answer(k))) {
                    e.consume();
                }
            }
            case NONE -> {
            }
        }
    }

    void openDemoDirector() {
        DemoDirector.show(this);
    }

    /** A small two-column grid for sheets. */
    static GridPane grid() {
        GridPane g = new GridPane();
        g.setHgap(18);
        g.setVgap(10);
        return g;
    }

    static HBox row(javafx.scene.Node... nodes) {
        HBox h = new HBox(10, nodes);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    static VBox column(double gap, javafx.scene.Node... nodes) {
        VBox v = new VBox(gap, nodes);
        v.setPadding(new Insets(0));
        return v;
    }

    static ArtKit.Mode other(ArtKit.Mode m) {
        return m == ArtKit.Mode.DAY ? ArtKit.Mode.NIGHT : ArtKit.Mode.DAY;
    }
}
