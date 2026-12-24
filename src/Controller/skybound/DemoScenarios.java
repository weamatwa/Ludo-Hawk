package Controller.skybound;

import Analysis.Revenge;
import Analysis.fork.Fork;
import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.GameEvent;
import Model.Move;
import Model.Piece;
import Model.PlayerColor;
import Model.Square;
import Model.Surprise;
import Model.TurnPhase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Finds, in seeded games, a starting point just before each signature moment: a capture, each of the six surprises,
 * a question, a victory. The seeds are fixed, so the same scenarios come out on every run and the demo is
 * repeatable. Each scenario starts right before the turn that leads to the moment; scripted seats play that turn,
 * then the seats are the presenter's.
 */
final class DemoScenarios {

    /**
     * One scenario.
     *
     * @param startAt the game is rebuilt up to this decision
     * @param until scripted seats play decisions up to here, then people play
     * @param vision turn Hawk Vision on at the start
     */
    record Scenario(String name, String note, Recording full, int startAt, int until, boolean vision) { }

    private DemoScenarios() {
    }

    static TableSetup table(long seed, Difficulty level) {
        return new TableSetup(seed, level, List.of(new TableSetup.Seat("Noa", PlayerColor.GREEN),
                new TableSetup.Seat("Omer", PlayerColor.YELLOW), new TableSetup.Seat("Lior", PlayerColor.BLUE),
                new TableSetup.Seat("Yael", PlayerColor.RED)), BuiltInQuestions.all());
    }

    /** A whole seeded game with simple seeded choices. */
    static Recording play(TableSetup table, long policySeed) {
        Recording rec = new Recording(table);
        Game g = table.newGame(Recording.FIXED_CLOCK);
        Random policy = new Random(policySeed);
        while (!g.isOver() && rec.size() < 4000) {
            Decision d;
            if (g.getPhase() == TurnPhase.ROLL) {
                d = new Decision.Roll();
            } else if (g.getPhase() == TurnPhase.MOVE) {
                d = Decision.MovePiece.of(g.getLegalMoves().get(policy.nextInt(g.getLegalMoves().size())));
            } else if (g.getPhase() == TurnPhase.ANSWER) {
                d = new Decision.Answer(policy.nextInt(4));
            } else {
                List<Piece> ps = g.getMovableOpponentPieces();
                d = g.getPendingSurprise() == Surprise.MOVE_OPPONENT_BACK && !ps.isEmpty()
                        ? Decision.PickOpponent.of(ps.get(policy.nextInt(ps.size()))) : new Decision.TakeSurprise();
            }
            d.applyTo(g);
            rec.add(d);
        }
        return rec;
    }

    /** Every scenario, in demo order. */
    static List<Scenario> all() {
        Map<String, Scenario> found = new LinkedHashMap<>();
        List<String> wanted = new ArrayList<>(List.of("capture", "question", "vision"));
        for (Surprise s : Surprise.values()) {
            wanted.add("surprise:" + s.name());
        }
        wanted.add("revenge");
        wanted.add("victory");
        for (long seed = 2026; seed < 2026 + 60 && found.size() < wanted.size(); seed++) {
            Difficulty level = seed % 2 == 0 ? Difficulty.MEDIUM : Difficulty.HARD;
            Recording rec = play(table(seed, level), seed * 31);
            scan(rec, found);
        }
        List<Scenario> out = new ArrayList<>();
        for (String w : wanted) {
            if (found.containsKey(w)) {
                out.add(found.get(w));
            }
        }
        return out;
    }

    /**
     * The decision for Fork in the Wind: the player could walk or capture, nothing else, and walked to an ordinary
     * square. Of those, the one whose piece had come the farthest, because going back would have cost its owner the
     * most. It is searched and not a fixed number, so it follows the game when a rule changes; in the seeded victory
     * game Noa rolls 12 and walks past Yael's piece. A test checks with the odds that capturing was clearly better.
     * A game without such a decision gives its first choice.
     */
    static int missedCapture(Recording rec) {
        int missed = -1;
        int farthest = -1;
        Game g = rec.replay(0);
        for (int i = 0; i < rec.size(); i++) {
            Decision d = rec.decisions().get(i);
            if (d instanceof Decision.MovePiece made && g.getLegalMoves().size() == 2) {
                int steps = leftAlone(g, made);
                if (steps > farthest && isWalkOrCapture(Fork.at(rec, i))) {
                    farthest = steps;
                    missed = i;
                }
            }
            d.applyTo(g);
        }
        return missed >= 0 ? missed : Fork.near(rec, 0);
    }

    /** How far the opponent's piece had come that the other move would have landed on, or -1 without one. */
    private static int leftAlone(Game g, Decision.MovePiece made) {
        int steps = -1;
        for (Move m : g.getLegalMoves()) {
            if (m.from() != made.from() || m.to() != made.to()) {
                Square to = g.getBoard().squareAt(made.color(), m.to());
                for (Piece p : g.piecesOn(to)) {
                    if (p.getColor() != made.color()) {
                        steps = Math.max(steps, p.getSteps());
                    }
                }
            }
        }
        return steps;
    }

    /** Whether the player made a plain walk (no safe, question or surprise square) and could have captured instead. */
    private static boolean isWalkOrCapture(Fork fork) {
        String walked = fork.options().get(0).text();
        return walked.startsWith("Go ") && !walked.contains("·") && fork.options().get(1).text().startsWith("Take ");
    }

    private static void scan(Recording rec, Map<String, Scenario> found) {
        Game g = rec.table().newGame(Recording.FIXED_CLOCK);
        List<GameEvent> events = new ArrayList<>();
        g.addListener(events::add);
        Revenge revenge = new Revenge();
        int turnStart = 0;
        int lastRoll = 0;
        boolean newTurn = true;
        for (int i = 0; i < rec.size(); i++) {
            Decision d = rec.decisions().get(i);
            if (newTurn && d instanceof Decision.Roll) {
                turnStart = i;
                newTurn = false;
            }
            if (d instanceof Decision.Roll) {
                lastRoll = i;
            }
            events.clear();
            Map<Piece, Double> way = Revenge.ways(g);
            d.applyTo(g);
            int start = turnStart;
            for (GameEvent e : events) {
                switch (e.type()) {
                    case PIECE_CAPTURED -> {
                        Revenge.Kind kind = revenge.capture(e.by().getColor(), e.piece().getColor(),
                                way.get(e.piece()));
                        if (d instanceof Decision.MovePiece && start > 20) {
                            if (kind == Revenge.Kind.ORDINARY) {
                                found.putIfAbsent("capture", new Scenario("The Hawk Dive",
                                        "A capture: the hawk takes the piece back to its castle.", rec, start, i + 1,
                                        false));
                            } else if (kind == Revenge.Kind.REVENGE) {
                                found.putIfAbsent("revenge", new Scenario("The Hawk Cam",
                                        "A revenge: fly behind the hawk to the piece.", rec, lastRoll, i + 1, false));
                            }
                            found.putIfAbsent("vision", new Scenario("Hawk Vision",
                                    "Exact capture chances for this roll, from every die face.", rec, start, start,
                                    true));
                        }
                    }
                    case QUESTION_ASKED -> {
                        if (start > 6) {
                            found.putIfAbsent("question", new Scenario("A question",
                                    "A question square: the Hebrew question, right to left. Answer it.", rec, start,
                                    i + 1, false));
                        }
                    }
                    case SURPRISE_DRAWN -> {
                        if (start > 6 && d instanceof Decision.MovePiece) {
                            found.putIfAbsent("surprise:" + e.surprise().name(), new Scenario("Surprise  ·  "
                                    + Controller.flow.SurpriseText.title(e.surprise()),
                                    Controller.flow.SurpriseText.text(e.surprise()), rec, start,
                                    e.surprise() == Surprise.MOVE_OPPONENT_BACK ? i + 2 : i + 1, false));
                        }
                    }
                    case GAME_OVER -> {
                        int from = start;
                        found.putIfAbsent("victory", new Scenario("Victory",
                                "The last piece comes home: the clouds part and the hawk arrives.", rec, from,
                                rec.size(), false));
                    }
                    default -> {
                    }
                }
            }
            if (events.stream().anyMatch(e -> e.type() == GameEvent.Type.TURN_CHANGED)) {
                newTurn = true;
            }
        }
    }
}
