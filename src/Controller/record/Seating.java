package Controller.record;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Who sits at a new table, in the order of their turns; the first one starts. {@code who} says who plays each seat, in the
 * same order.
 */
public record Seating(List<TableSetup.Seat> seats, List<String> who) {

    public Seating {
        if (seats.size() != who.size()) {
            throw new IllegalArgumentException(seats.size() + " seats for " + who.size());
        }
        seats = List.copyOf(seats);
        who = List.copyOf(who);
    }

    /**
     * The same table when the player in place {@code starter} (from 0) won the opening draw. Everyone keeps their colour,
     * their corner and their neighbours; only the turns begin somewhere else. The table is recorded this way, so a
     * replay, a saved game and the other computers of a room have the same starter.
     */
    public Seating startingWith(int starter) {
        return new Seating(turned(seats, starter), turned(who, starter));
    }

    private static <T> List<T> turned(List<T> all, int first) {
        if (first < 0 || first >= all.size()) {
            throw new IllegalArgumentException("starter " + first + " of " + all.size());
        }
        List<T> out = new ArrayList<>(all);
        Collections.rotate(out, -first);
        return out;
    }
}
