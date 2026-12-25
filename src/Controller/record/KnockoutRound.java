package Controller.record;

import Model.GameResult;
import Model.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * What a finished Knockout round leaves behind: the last one is out, and the others play on.
 *
 * @param out the player who came last
 * @param outPlayedBy who played for them: a person or a bird's name
 * @param seats the seats of the next round, in their old order
 * @param playedBy who plays each of these seats
 * @param fallen everyone who is out by now, first out first
 */
public record KnockoutRound(Player out, String outPlayedBy, List<TableSetup.Seat> seats, List<String> playedBy,
                            List<TableSetup.Seat> fallen) {

    public KnockoutRound {
        seats = List.copyOf(seats);
        playedBy = List.copyOf(playedBy);
        fallen = List.copyOf(fallen);
    }

    /** Whether another round follows: with two at the table, the first one home has won the game. */
    public static boolean isNext(TableSetup table) {
        return table.mode() == Mode.KNOCKOUT && table.seats().size() > 2;
    }

    /** {@code playedBy} says who played each seat of {@code table}. */
    public static KnockoutRound after(TableSetup table, GameResult result, List<String> playedBy) {
        List<Player> order = result.standings();
        Player out = order.get(order.size() - 1);
        String outBy = "";
        List<TableSetup.Seat> seats = new ArrayList<>();
        List<String> who = new ArrayList<>();
        List<TableSetup.Seat> fallen = new ArrayList<>(table.fallen());
        for (int i = 0; i < table.seats().size(); i++) {
            TableSetup.Seat seat = table.seats().get(i);
            if (seat.color() == out.getColor()) {
                fallen.add(seat);
                outBy = playedBy.get(i);
            } else {
                seats.add(seat);
                who.add(playedBy.get(i));
            }
        }
        return new KnockoutRound(out, outBy, seats, who, fallen);
    }

    /** The table of the next round: the same level and questions, its own dice. */
    public TableSetup table(TableSetup before, long seed) {
        return new TableSetup(seed, before.difficulty(), seats, before.questions(), Mode.KNOCKOUT, fallen);
    }
}
