package Analysis;

import Controller.record.Decision;
import Controller.record.Recording;
import Model.Board;
import Model.DiceRoll;
import Model.Game;
import Model.GameEvent;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The story of a finished game, read from its recording: how far each player had come after every roll (the race),
 * the moment the lead changed for good, the key moments, and the awards. Everything comes from the model's own events
 * while the game is replayed; nothing is guessed.
 */
public final class HuntReport {

    /** What a moment is. */
    public enum Kind { CAPTURE, STREAK, SURPRISE, FINISH, TURNING_POINT }

    /**
     * One remembered moment.
     *
     * @param roll the first point of the race that shows it
     * @param color who did it
     * @param about whose race it changed: the captured player, otherwise {@code color}
     * @param decision the decision of the recording it happened in
     */
    public record Moment(Kind kind, int roll, PlayerColor color, PlayerColor about, String text, int decision) { }

    /** An award, the player who won it and why. */
    public record Award(String title, String player, PlayerColor color, String reason) { }

    /** Per player totals. */
    public static final class Line {
        public final String name;
        public final PlayerColor color;
        public int captures;
        public int captured;
        public int asked;
        public int right;
        public int surprises;
        public int rolls;
        public double stepsRolled;
        public double stepsExpected;
        public double worstDeficit;
        public int place;
        /** Pieces home at the end. */
        public int home;
        public final List<Double> progress = new ArrayList<>();

        Line(String name, PlayerColor color) {
            this.name = name;
            this.color = color;
        }

        /** Dice luck: steps rolled minus the steps the dice give on average, per roll. */
        public double luck() {
            return rolls == 0 ? 0 : (stepsRolled - stepsExpected) / rolls;
        }
    }

    private final Map<PlayerColor, Line> lines = new LinkedHashMap<>();
    private final List<Moment> moments = new ArrayList<>();
    private final List<Award> awards = new ArrayList<>();
    private int turningPoint = -1;
    private int rolls;
    /** The decision being read. */
    private int reading;
    /** Which decision each roll was. */
    private final List<Integer> rollAt = new ArrayList<>();

    public Map<PlayerColor, Line> lines() {
        return lines;
    }

    public List<Moment> moments() {
        return moments;
    }

    public List<Award> awards() {
        return awards;
    }

    /** The roll after which the eventual winner led for good, or -1. */
    public int turningPoint() {
        return turningPoint;
    }

    public int rolls() {
        return rolls;
    }

    /** Reads the whole recording. */
    public static HuntReport of(Recording recording) {
        HuntReport r = new HuntReport();
        Game game = recording.table().newGame(Recording.FIXED_CLOCK);
        for (Player p : game.getPlayers()) {
            r.lines.put(p.getColor(), new Line(p.getName(), p.getColor()));
        }
        List<GameEvent> events = new ArrayList<>();
        game.addListener(events::add);
        int[] streak = new int[PlayerColor.values().length];
        for (Decision d : recording.decisions()) {
            events.clear();
            d.applyTo(game);
            for (GameEvent e : events) {
                r.read(game, e, streak);
            }
            if (d instanceof Decision.Roll) {
                r.rolls++;
                r.rollAt.add(r.reading);
                r.snapshot(game);
            }
            r.reading++;
        }
        for (Player p : game.getPlayers()) {
            Line line = r.lines.get(p.getColor());
            line.place = p.getPlace();
            line.home = (int) p.getPieces().stream().filter(Piece::isHome).count();
        }
        r.findTurningPoint(game);
        r.giveAwards(game);
        r.moments.sort(java.util.Comparator.comparingInt(Moment::roll));
        return r;
    }

    private void read(Game game, GameEvent e, int[] streak) {
        Line line = e.player() == null ? null : lines.get(e.player().getColor());
        switch (e.type()) {
            case DICE_ROLLED -> {
                DiceRoll roll = e.roll();
                line.rolls++;
                line.stepsRolled += roll.steps();
                line.stepsExpected += expected(game, roll);
            }
            case PIECE_CAPTURED -> {
                line.captures++;
                Line victim = lines.get(e.piece().getColor());
                victim.captured++;
                moment(Kind.CAPTURE, e.player().getColor(), victim.color, line.name + " captured " + victim.name);
            }
            case QUESTION_ANSWERED -> {
                line.asked++;
                int c = e.player().getColor().ordinal();
                if (e.answer().correct()) {
                    line.right++;
                    streak[c]++;
                    if (streak[c] == 3) {
                        moment(Kind.STREAK, line.color, line.color, line.name + " answered three in a row");
                    }
                } else {
                    streak[c] = 0;
                }
            }
            case SURPRISE_DRAWN -> {
                line.surprises++;
                moment(Kind.SURPRISE, line.color, line.color, line.name + ": "
                        + Controller.flow.SurpriseText.title(e.surprise()).toLowerCase());
            }
            case PLAYER_FINISHED -> moment(Kind.FINISH, line.color, line.color, line.name + " finished "
                    + ordinal(e.place()));
            default -> {
            }
        }
    }

    private void moment(Kind kind, PlayerColor color, PlayerColor about, String text) {
        moments.add(new Moment(kind, rolls, color, about, text, reading));
    }

    /** The average number of steps the dice of this roll give. */
    private static double expected(Game game, DiceRoll roll) {
        if (!roll.hasMultiplier()) {
            return 3.5;
        }
        int faces = roll.multiplier() > 3 || game.getDice().multiplierFaces() == 6 ? 6 : 3;
        return 3.5 * ((faces + 1) / 2.0 - 1);
    }

    private void snapshot(Game game) {
        Board b = game.getBoard();
        double leader = 0;
        Map<PlayerColor, Double> now = new EnumMap<>(PlayerColor.class);
        for (Player p : game.getPlayers()) {
            double v = Leader.wayHome(b, p);
            now.put(p.getColor(), v);
            leader = Math.max(leader, v);
        }
        for (Map.Entry<PlayerColor, Double> e : now.entrySet()) {
            Line l = lines.get(e.getKey());
            l.progress.add(e.getValue());
            l.worstDeficit = Math.max(l.worstDeficit, leader - e.getValue());
        }
    }

    private void findTurningPoint(Game game) {
        if (game.getStandings().isEmpty()) {
            return;
        }
        PlayerColor winner = game.getStandings().get(0).getColor();
        List<Double> w = lines.get(winner).progress;
        for (int i = w.size() - 1; i >= 0; i--) {
            boolean leads = true;
            for (Line l : lines.values()) {
                double other = l.progress.get(i);
                // a tie at the finish goes to the winner, who got there first
                if (l.color != winner && (other > w.get(i) || other == w.get(i) && w.get(i) < 1)) {
                    leads = false;
                    break;
                }
            }
            if (!leads) {
                turningPoint = i + 1 < w.size() ? i + 1 : -1;
                if (turningPoint >= 0) {
                    // what changed the lead happened after the roll before
                    moments.add(new Moment(Kind.TURNING_POINT, turningPoint, winner, winner, lines.get(winner).name
                            + " took the lead for good", rollAt.get(turningPoint - 1)));
                }
                return;
            }
        }
        turningPoint = 0;
    }

    private void giveAwards(Game game) {
        Line talon = best(l -> (double) l.captures);
        if (talon != null && talon.captures > 0) {
            awards.add(new Award("Sharpest Talon", talon.name, talon.color, talon.captures
                    + (talon.captures == 1 ? " capture" : " captures")));
        }
        Line scholar = best(l -> l.asked == 0 ? -1 : (double) l.right / l.asked + l.asked * 1e-3);
        if (scholar != null && scholar.asked > 0) {
            awards.add(new Award("Scholar of the Nest", scholar.name, scholar.color, scholar.right + " of "
                    + scholar.asked + " answered right"));
        }
        Line comeback = null;
        for (Line l : lines.values()) {
            if (l.place >= 1 && l.place <= 2 && l.worstDeficit >= 0.12
                    && (comeback == null || l.worstDeficit > comeback.worstDeficit)) {
                comeback = l;
            }
        }
        if (comeback != null) {
            awards.add(new Award("Comeback Flight", comeback.name, comeback.color, "was " + Math.round(
                    comeback.worstDeficit * 100) + "% of the way behind, finished " + ordinal(comeback.place)));
        }
        Line lucky = best(Line::luck);
        if (lucky != null && lucky.rolls > 0) {
            awards.add(new Award("Lucky Feather", lucky.name, lucky.color, String.format("%+.1f steps a roll "
                    + "against the dice average", lucky.luck())));
        }
    }

    private Line best(java.util.function.ToDoubleFunction<Line> score) {
        Line best = null;
        for (Line l : lines.values()) {
            if (best == null || score.applyAsDouble(l) > score.applyAsDouble(best)) {
                best = l;
            }
        }
        return best;
    }

    static String ordinal(int n) {
        return switch (n) {
            case 1 -> "1st";
            case 2 -> "2nd";
            case 3 -> "3rd";
            default -> n + "th";
        };
    }
}
