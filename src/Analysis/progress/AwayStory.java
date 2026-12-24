package Analysis.progress;

import Analysis.HuntReport;
import Analysis.Leader;
import Controller.record.Decision;
import Controller.record.Recording;
import Model.Game;
import Model.Player;
import Model.PlayerColor;

import java.util.ArrayList;
import java.util.List;

/** What happened to a player while a bird played for them, read from the recording. */
public final class AwayStory {

    /** At most this many moments are told, the last ones. */
    static final int MOMENTS = 5;

    private AwayStory() {
    }

    /** The story from decision {@code from} until now, one sentence each. */
    public static List<String> of(Recording recording, int from, PlayerColor color) {
        Game game = recording.table().newGame(Recording.FIXED_CLOCK);
        Player me = game.getPlayers().stream().filter(p -> p.getColor() == color).findFirst().orElseThrow();
        long before = 0;
        int rolls = 0;
        List<Decision> all = recording.decisions();
        for (int i = 0; i < all.size(); i++) {
            if (i == from) {
                before = way(game, me);
            }
            if (i >= from && all.get(i) instanceof Decision.Roll && game.getActingPlayer() == me) {
                rolls++;
            }
            all.get(i).applyTo(game);
        }
        if (from >= all.size() || rolls == 0) {
            return List.of("Nothing yet: " + me.getName() + "'s turn didn't come.");
        }
        long now = way(game, me);
        List<String> out = new ArrayList<>();
        out.add("The bird rolled " + (rolls == 1 ? "once" : rolls + " times") + " for " + me.getName() + ".");
        out.add(now == before ? "Still " + now + "% of the way home."
                : "The way home: " + before + "% before, " + now + "% now.");
        List<String> moments = HuntReport.of(recording).moments().stream()
                .filter(m -> m.decision() >= from && (m.color() == color || m.about() == color)
                        && m.kind() != HuntReport.Kind.TURNING_POINT)
                .map(m -> m.text() + ".").toList();
        out.addAll(moments.subList(Math.max(0, moments.size() - MOMENTS), moments.size()));
        return out;
    }

    private static long way(Game game, Player p) {
        return Math.round(100 * Leader.wayHome(game.getBoard(), p));
    }
}
