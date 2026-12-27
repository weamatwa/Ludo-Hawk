package Controller.flow;

import Controller.record.Decision;
import Controller.record.Mode;
import Controller.record.Recording;
import Model.Board;
import Model.Cell;
import Model.Game;
import Model.GameEvent;
import Model.GameListener;
import Model.Move;
import Model.OpponentMove;
import Model.Piece;
import Model.Player;
import Model.Surprise;
import Model.TurnOutcome;
import Model.TurnPhase;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Runs a game's turns for any screen (the controller of the Skybound view, MVC). It is the only place that calls the
 * model's actions; the screen only sends input and shows {@link Beat}s.
 * <p>
 * The cycle is always the same:
 * <ol>
 *     <li>{@link #settle()} reads the model's phase and asks the {@link Stage} for one {@link Prompt};</li>
 *     <li>input that matches the prompt becomes a {@link Decision}, recorded and carried out on the model;</li>
 *     <li>the events the model sent for it become beats, shown one after another;</li>
 *     <li>when the last beat is done, back to 1.</li>
 * </ol>
 * Input that doesn't match the prompt, or comes while beats are still showing, is ignored, so a double click or a key
 * held down can never act twice. Every outcome (dice, legal moves, captures, questions, surprises, the winner) is the
 * model's; this class only orders what the players see.
 * <p>
 * The loop is a trampoline: a stage that calls {@code done} at once, or a bot that answers a prompt at once, never
 * makes the stack grow, so a whole game can be played inside one call in the tests.
 */
public final class TurnFlow {

    private final Game game;
    private final Recording recording;
    private final Stage stage;
    private final List<Consumer<Prompt>> watchers = new CopyOnWriteArrayList<>();
    private final List<Consumer<Decision>> decisionWatchers = new CopyOnWriteArrayList<>();
    private final List<GameEvent> collected = new ArrayList<>();
    private final GameListener listener = collected::add;

    private final Deque<Beat> beats = new ArrayDeque<>();
    private Prompt prompt;
    private boolean needSettle;
    private boolean waitingForBeat;
    private boolean pumping;
    private boolean stopped;
    /** Counts beats handed to the stage, so a late or repeated {@code done} for an older beat is ignored. */
    private long beatToken;

    public TurnFlow(Game game, Recording recording, Stage stage) {
        this.game = game;
        this.recording = recording;
        this.stage = stage;
        game.addListener(listener);
    }

    public Game game() {
        return game;
    }

    public Recording recording() {
        return recording;
    }

    /** What the game waits for now, or null while beats are showing. */
    public Prompt prompt() {
        return prompt;
    }

    /** True while beats are showing: input is ignored. */
    public boolean isBusy() {
        return prompt == null;
    }

    /** {@code watcher} is told every new prompt, after the stage (bots and the HUD use it). */
    public void watchPrompts(Consumer<Prompt> watcher) {
        watchers.add(watcher);
    }

    /** {@code watcher} is told every decision, just before the model carries it out. */
    public void watchDecisions(Consumer<Decision> watcher) {
        decisionWatchers.add(watcher);
    }

    /** Shows the first prompt. Call once, after the stage is ready. */
    public void begin() {
        needSettle = true;
        pump();
    }

    /** Stops for good: no more beats or prompts, late callbacks are ignored, and the flow stops listening. */
    public void stop() {
        stopped = true;
        beats.clear();
        prompt = null;
        game.removeListener(listener);
    }

    public boolean isStopped() {
        return stopped;
    }

    // ---- input ---------------------------------------------------------------------------------------------------

    /** The current player rolls. Ignored unless the game waits for a roll. */
    public boolean roll() {
        if (!(prompt instanceof Prompt.Roll)) {
            return false;
        }
        act(new Decision.Roll(), List.of());
        return true;
    }

    /** The current player makes {@code move}. Ignored unless it is one of the moves the prompt offers. */
    public boolean move(Move move) {
        if (!(prompt instanceof Prompt.PickMove pick) || !pick.moves().contains(move)) {
            return false;
        }
        act(Decision.MovePiece.of(move), List.of());
        return true;
    }

    /** Moves {@code piece} if exactly one legal move uses it. */
    public boolean movePiece(Piece piece) {
        if (!(prompt instanceof Prompt.PickMove pick)) {
            return false;
        }
        Move only = null;
        for (Move m : pick.moves()) {
            if (m.piece() == piece) {
                if (only != null) {
                    return false;
                }
                only = m;
            }
        }
        return only != null && move(only);
    }

    /** The current player answers with {@code chosen} (0 to 3). */
    public boolean answer(int chosen) {
        if (!(prompt instanceof Prompt.Answer) || chosen < 0 || chosen > 3) {
            return false;
        }
        act(new Decision.Answer(chosen), List.of());
        return true;
    }

    /** The current player sends {@code piece} back, for the surprise that moves an opponent. */
    public boolean pickOpponent(Piece piece) {
        if (!(prompt instanceof Prompt.PickOpponent pick) || !pick.pieces().contains(piece)) {
            return false;
        }
        act(Decision.PickOpponent.of(piece), List.of());
        return true;
    }

    /**
     * Plays a decision made elsewhere (another computer) if it answers the open prompt; the same checks as for a
     * click.
     *
     * @return false, with nothing changed, when it doesn't fit
     */
    public boolean play(Decision d) {
        if (d instanceof Decision.Roll) {
            return roll();
        }
        if (d instanceof Decision.MovePiece m) {
            Move move = prompt instanceof Prompt.PickMove ? m.find(game) : null;
            return move != null && move(move);
        }
        if (d instanceof Decision.Answer a) {
            return answer(a.chosen());
        }
        if (d instanceof Decision.PickOpponent o && prompt instanceof Prompt.PickOpponent pick) {
            for (Piece p : pick.pieces()) {
                if (p.getColor() == o.color() && p.getNumber() == o.number()) {
                    return pickOpponent(p);
                }
            }
        }
        return false;
    }

    // ---- the cycle -----------------------------------------------------------------------------------------------

    private void act(Decision decision, List<Beat> before) {
        if (stopped) {
            return;
        }
        prompt = null;
        Player player = game.getActingPlayer();
        Map<Piece, Integer> stepsBefore = snapshot();
        TurnOutcome outcomeBefore = game.getOutcome();
        Surprise surprise = decision instanceof Decision.TakeSurprise || decision instanceof Decision.PickOpponent
                ? game.getPendingSurprise() : null;
        Piece surprisePiece = game.getSurprisePiece();
        decisionWatchers.forEach(w -> w.accept(decision));
        recording.add(decision);
        collected.clear();
        OpponentMove opponentMove = null;
        if (decision instanceof Decision.PickOpponent pick) {
            opponentMove = pick.apply(game);
        } else {
            decision.applyTo(game);
        }
        List<GameEvent> events = new ArrayList<>(collected);
        collected.clear();
        List<Beat> made = new ArrayList<>(before);
        made.addAll(BeatMaker.beats(game, events, stepsBefore));
        if (decision instanceof Decision.Roll) {
            addRollNotice(player, made);
        }
        if (surprise != null) {
            addSurpriseNotice(player, surprise, surprisePiece, stepsBefore, opponentMove, made);
        }
        beats.addAll(made);
        needSettle = true;
        pump();
    }

    /** After a roll with no move, says why the turn passes, right after the dice. */
    private void addRollNotice(Player player, List<Beat> made) {
        Piece block = game.getOutcome() == TurnOutcome.NO_MOVE ? game.getBlockInTheWay(player) : null;
        String text = switch (game.getOutcome()) {
            case NO_MOVE -> noMoveText(game, block);
            case THIRD_SIX -> "Third 6 in a row, turn passes";
            default -> null;
        };
        if (text != null) {
            int at = indexAfterFirst(made, Beat.Roll.class);
            made.add(at, new Beat.Notice(player, text, block));
        }
    }

    /** Why a roll gave no move, naming the player whose double block is in the way if one is. */
    public static String noMoveText(Game game, Piece block) {
        return block == null ? "No move, turn passes" : "Blocked by " + game.getPlayers().stream()
                .filter(p -> p.getColor() == block.getColor()).findFirst().orElseThrow().getName() + ", turn passes";
    }

    /** What a surprise did, when no walk shows it on its own. Its words, never its outcome, are made here. */
    private void addSurpriseNotice(Player player, Surprise surprise, Piece piece, Map<Piece, Integer> before,
                                   OpponentMove opponentMove, List<Beat> made) {
        String text = switch (surprise) {
            case LOSE_TURN -> game.losesNextTurn(player) ? player.getName() + " misses their next turn"
                    : "The extra roll for the 6 is lost";
            case BACK_THREE -> piece != null && before.getOrDefault(piece, 0) == piece.getSteps()
                    ? "The piece can't go back" : null;
            case MOVE_OPPONENT_BACK -> opponentMove == null ? "No opponent piece can go back"
                    : ownerName(opponentMove.move() == null ? null : opponentMove.move().piece()) + "'s piece goes back "
                    + squares(opponentMove.steps()) + " (step die " + opponentMove.rolled() + ")";
            case BACK_TO_CASTLE -> player.getName() + "'s piece returns to its castle";
            case GO_TO_FINISH -> player.getName() + "'s piece flies to the finish";
            case ULTRA_BOOST_ROLL -> player.getName() + " rolls again with the UltraBoost die";
            default -> null;
        };
        if (text != null) {
            made.add(0, new Beat.Notice(player, text));
        }
    }

    private String ownerName(Piece piece) {
        if (piece != null) {
            for (Player p : game.getPlayers()) {
                if (p.getColor() == piece.getColor()) {
                    return p.getName();
                }
            }
        }
        return "The opponent";
    }

    private static String squares(int n) {
        return n == 1 ? "1 square" : n + " squares";
    }

    private static int indexAfterFirst(List<Beat> made, Class<? extends Beat> type) {
        for (int i = 0; i < made.size(); i++) {
            if (type.isInstance(made.get(i))) {
                return i + 1;
            }
        }
        return 0;
    }

    private Map<Piece, Integer> snapshot() {
        Map<Piece, Integer> steps = new HashMap<>();
        for (Player p : game.getPlayers()) {
            for (Piece piece : p.getPieces()) {
                steps.put(piece, piece.isOnBoard() ? piece.getSteps() : piece.isHome() ? Integer.MAX_VALUE : -1);
            }
        }
        return steps;
    }

    private void pump() {
        if (pumping) {
            return;
        }
        pumping = true;
        try {
            while (!stopped && !waitingForBeat) {
                Beat beat = beats.poll();
                if (beat != null) {
                    waitingForBeat = true;
                    long token = ++beatToken;
                    stage.play(beat, () -> beatDone(token));
                    continue;
                }
                if (needSettle) {
                    needSettle = false;
                    settle();
                    continue;
                }
                break;
            }
        } finally {
            pumping = false;
        }
    }

    private void beatDone(long token) {
        if (token != beatToken || !waitingForBeat) {
            return; // an older beat, or done called twice
        }
        waitingForBeat = false;
        pump();
    }

    /** Asks for whatever the model waits for now. */
    private void settle() {
        if (stopped) {
            return;
        }
        Mode mode = recording.table().mode();
        if (!game.isOver() && mode.decided(game)) {
            game.stop();
        }
        if (game.isOver()) {
            offer(new Prompt.Over(mode.result(game)));
            return;
        }
        Player player = game.getActingPlayer();
        TurnPhase phase = game.getPhase();
        switch (phase) {
            case ROLL -> offer(new Prompt.Roll(player, game.getNextDice(), rollHint()));
            case MOVE -> offer(new Prompt.PickMove(player, mode.offered(game, game.getLegalMoves())));
            case ANSWER -> offer(new Prompt.Answer(player, game.getQuestionPiece(), game.getPendingQuestion()));
            case SURPRISE -> {
                List<Piece> pieces = game.getPendingSurprise() == Surprise.MOVE_OPPONENT_BACK
                        ? game.getMovableOpponentPieces() : List.of();
                if (!pieces.isEmpty()) {
                    offer(new Prompt.PickOpponent(player, mode.targets(game, pieces)));
                } else {
                    act(new Decision.TakeSurprise(), List.of());
                }
            }
        }
    }

    private String rollHint() {
        TurnOutcome outcome = game.getOutcome();
        if (outcome == TurnOutcome.ULTRA_BOOST_ROLL) {
            return "UltraBoost roll";
        }
        if (outcome == TurnOutcome.ROLL_AGAIN) {
            boolean earlierSix = game.getLastRoll() != null && !game.getLastRoll().isSix();
            return earlierSix ? "Roll again for the earlier 6" : "Rolled a 6, roll again";
        }
        return "Roll the dice";
    }

    private void offer(Prompt next) {
        prompt = next;
        stage.await(next);
        for (Consumer<Prompt> w : watchers) {
            if (prompt != next) {
                return; // a watcher already answered it
            }
            w.accept(next);
        }
    }

    /** Turns model events into beats. Separate so the mapping can be tested on its own. */
    static final class BeatMaker {

        private BeatMaker() {
        }

        static List<Beat> beats(Game game, List<GameEvent> events, Map<Piece, Integer> before) {
            Board board = game.getBoard();
            List<Beat> out = new ArrayList<>();
            Map<Piece, Cell> landed = new HashMap<>();
            for (GameEvent e : events) {
                switch (e.type()) {
                    case DICE_ROLLED -> out.add(new Beat.Roll(e.player(), e.roll(),
                            game.getDice().multiplierName()));
                    case PIECE_MOVED -> {
                        Move m = e.move();
                        Piece p = m.piece();
                        List<Cell> path;
                        if (e.cause() == GameEvent.MoveCause.STRAIGHT_TO_FINISH) {
                            path = List.of(board.cellAt(p.getColor(), Math.max(m.from(), 0)), board.getFinish());
                        } else {
                            path = board.path(p.getColor(), m.from(), m.to());
                        }
                        if (!path.isEmpty()) {
                            landed.put(p, path.get(path.size() - 1));
                        }
                        out.add(new Beat.Walk(e.player(), p, path, e.cause(), m.leavesCastle()));
                    }
                    case PIECE_CAPTURED -> {
                        Cell at = landed.get(e.by());
                        if (at == null) {
                            Integer s = before.get(e.piece());
                            at = s != null && s >= 0 ? board.cellAt(e.piece().getColor(), s) : board.getFinish();
                        }
                        Integer done = before.get(e.piece());
                        out.add(new Beat.Capture(e.player(), e.piece(), e.by(), at, done == null ? 0
                                : (double) Math.max(0, done) / board.stepsToFinish(e.piece().getColor())));
                    }
                    case QUESTION_ANSWERED -> out.add(new Beat.Answer(e.player(), e.piece(), e.answer()));
                    case NO_QUESTION -> out.add(new Beat.NoQuestion(e.player(), e.level()));
                    case SURPRISE_DRAWN -> out.add(new Beat.SurpriseDrawn(e.player(), e.piece(), e.surprise(),
                            SurpriseText.title(e.surprise()), SurpriseText.text(e.surprise())));
                    case BACK_IN_CASTLE -> {
                        Integer s = before.get(e.piece());
                        Cell from = s != null && s >= 0 && s != Integer.MAX_VALUE
                                ? board.cellAt(e.piece().getColor(), s) : board.getFinish();
                        out.add(new Beat.BackToCastle(e.player(), e.piece(), from));
                    }
                    case TURN_SKIPPED -> out.add(new Beat.Notice(e.player(), e.player().getName()
                            + " misses this turn"));
                    case PIECE_HOME -> out.add(new Beat.PieceHome(e.player(), e.piece(), e.player().countHome()));
                    case PLAYER_FINISHED -> out.add(new Beat.Finished(e.player(), e.place()));
                    case TURN_CHANGED -> out.add(new Beat.TurnChanged(e.player()));
                    case QUESTION_ASKED, GAME_OVER -> {
                        // shown by the prompt that follows
                    }
                }
            }
            return out;
        }
    }
}
