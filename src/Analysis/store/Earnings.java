package Analysis.store;

import Analysis.flock.Personality;
import Controller.online.Seats;
import Controller.record.Decision;
import Controller.record.Mode;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.Game;
import Model.GameEvent;
import Model.GameResult;
import Model.Player;
import Model.PlayerColor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What the players of a finished game did for coins, read from its recording. */
public final class Earnings {

    private Earnings() {
    }

    /**
     * What every seat of the table did, from the model's own events while the game is replayed. Capturing a partner
     * doesn't count.
     *
     * @param helped the players a computer player played for at any time
     */
    public static Map<PlayerColor, Tally> tallies(Recording rec, Set<PlayerColor> helped) {
        Mode mode = rec.table().mode();
        Game game = rec.table().newGame(Recording.FIXED_CLOCK);
        Map<PlayerColor, Integer> captures = new EnumMap<>(PlayerColor.class);
        Map<PlayerColor, List<String>> answered = new EnumMap<>(PlayerColor.class);
        game.addListener(e -> {
            if (e.type() == GameEvent.Type.PIECE_CAPTURED) {
                if (!mode.partners(game, e.player(), ownerOf(game, e.piece().getColor()))) {
                    captures.merge(e.player().getColor(), 1, Integer::sum);
                }
            } else if (e.type() == GameEvent.Type.QUESTION_ANSWERED && e.answer().correct()) {
                answered.computeIfAbsent(e.player().getColor(), c -> new ArrayList<>())
                        .add(Tally.key(e.answer().question().text()));
            }
        });
        for (Decision d : rec.decisions()) {
            d.applyTo(game);
        }
        Map<PlayerColor, Tally> out = new EnumMap<>(PlayerColor.class);
        for (TableSetup.Seat seat : rec.table().seats()) {
            PlayerColor c = seat.color();
            out.put(c, new Tally(captures.getOrDefault(c, 0), answered.getOrDefault(c, List.of()),
                    helped.contains(c)));
        }
        return out;
    }

    private static Player ownerOf(Game game, PlayerColor color) {
        return game.getPlayers().stream().filter(p -> p.getColor() == color).findFirst().orElseThrow();
    }

    /** The rounds of a knockout so far and one more. Players who are out keep what they had. */
    public static Map<PlayerColor, Tally> plus(Map<PlayerColor, Tally> before, Map<PlayerColor, Tally> now) {
        Map<PlayerColor, Tally> out = new EnumMap<>(PlayerColor.class);
        out.putAll(before);
        now.forEach((c, t) -> out.merge(c, t, Tally::plus));
        return out;
    }

    /** Who won: the first of the result, or in 2v2 the first two, who are partners. */
    public static Set<PlayerColor> winners(TableSetup table, GameResult result) {
        return winners(table, result.standings());
    }

    /** @param standings the players, best first */
    public static Set<PlayerColor> winners(TableSetup table, List<Player> standings) {
        Set<PlayerColor> out = EnumSet.noneOf(PlayerColor.class);
        standings.stream().limit(table.mode() == Mode.TEAMS ? 2 : 1).forEach(p -> out.add(p.getColor()));
        return Collections.unmodifiableSet(out);
    }

    /**
     * Whether the game pays half coins because it is easy to farm: not ranked, nobody at another computer, and no
     * computer player stronger than a Sparrow.
     * <p>
     * A knockout pays for the whole match, so at its end give the list of the <b>first</b> round here, with everyone
     * who has gone out since: {@code playedBy} doesn't have to match the seats of {@code table}. With the last round's
     * list, a match against a Hawk that went out early would pay half.
     *
     * @param playedBy who played each seat: {@link Seats#PERSON}, {@link Seats#FRIEND} or the name of a
     *                 {@link Personality}
     */
    public static boolean isHalf(TableSetup table, List<String> playedBy) {
        if (table.mode() == Mode.TEAMS && !table.isRanked() && !playedBy.contains(Seats.FRIEND)) {
            for (int i = 0; i < playedBy.size(); i++) { // partners sit opposite: a strong partner is no opponent
                if (playedBy.get(i).equals(Seats.PERSON) && (isStrong(playedBy.get((i + 1) % playedBy.size()))
                        || isStrong(playedBy.get((i + 3) % playedBy.size())))) {
                    return false;
                }
            }
            return true;
        }
        return !table.isRanked() && playedBy.stream().noneMatch(w -> w.equals(Seats.FRIEND) || isStrong(w));
    }

    private static boolean isStrong(String who) {
        for (Personality p : Personality.values()) {
            if (p != Personality.SPARROW && p.name().equals(who)) {
                return true;
            }
        }
        return false;
    }
}
