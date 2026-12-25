package Controller.skybound;

import Analysis.flock.Personality;
import Analysis.league.Lobby;
import Controller.online.Seats;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Who sits where in a ranked game: the people, and the lobby's computer players on the empty seats. */
record RankedTable(List<String> names, List<String> who) {

    /** @param people four names, null for a seat the lobby fills */
    static RankedTable of(List<String> people, Lobby lobby) {
        return of(people, lobby.opponents((int) people.stream().filter(n -> n == null).count()));
    }

    /** The same with these computer players, for a match without ranks. */
    static RankedTable of(List<String> people, List<Personality> computers) {
        List<Personality> birds = new ArrayList<>(computers);
        List<String> names = new ArrayList<>(people);
        List<String> who = new ArrayList<>(Collections.nCopies(4, Seats.PERSON));
        for (int i = 0; i < 4; i++) {
            if (people.get(i) == null) {
                Personality bird = birds.remove(0);
                String plain = bird.name().charAt(0) + bird.name().substring(1).toLowerCase();
                String name = plain;
                for (int n = 2; taken(names, name); n++) {
                    name = plain + " " + n;
                }
                names.set(i, name);
                who.set(i, bird.name());
            }
        }
        return new RankedTable(List.copyOf(names), List.copyOf(who));
    }

    private static boolean taken(List<String> names, String name) {
        return names.stream().anyMatch(name::equalsIgnoreCase);
    }

    /**
     * The seats of {@code people} in the order they came. In a duo two are partners in opposite corners, and four are
     * two duos; null when that number can't play as duos.
     */
    static List<String> seats(List<String> people, boolean duo) {
        if (duo && people.size() == 2) {
            return java.util.Arrays.asList(people.get(0), null, people.get(1), null);
        }
        if (people.isEmpty() || people.size() > 4 || duo && people.size() != 4) {
            return null;
        }
        List<String> out = new ArrayList<>(people);
        while (out.size() < 4) {
            out.add(null);
        }
        return out;
    }
}
