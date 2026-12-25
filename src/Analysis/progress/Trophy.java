package Analysis.progress;

import Analysis.HuntReport;
import Controller.record.Recording;
import Model.Difficulty;
import Model.PlayerColor;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** What a player can earn once and keep. All of them are read from the finished recording or the answers so far. */
public enum Trophy {
    FIRST_FLIGHT("First Flight", "Finish a game"),
    SKY_CROWN("Sky Crown", "Win a game"),
    HIGH_WINDS("High Winds", "Win on Hard"),
    HAWK_TAMER("Hawk Tamer", "Come in ahead of The Hawk"),
    THREE_TALONS("Three Talons", "Capture 3 pieces in one game"),
    UNTOUCHED("Untouched", "Win without losing a piece"),
    LATE_WIND("Late Wind", "Win after being 25% of the way behind"),
    CLEAR_MIND("Clear Mind", "3 or more questions in a game, all right"),
    SCHOLAR("Scholar", "50 right answers in all"),
    ALL_TOPICS("Every Current", "A right answer in every course topic");

    static final double FAR_BEHIND = 0.25;
    static final int SCHOLAR_ANSWERS = 50;

    private final String title;
    private final String how;

    Trophy(String title, String how) {
        this.title = title;
        this.how = how;
    }

    public String title() {
        return title;
    }

    public String how() {
        return how;
    }

    /**
     * The trophies {@code color} earned in a finished game.
     *
     * @param playedBy who played each seat, in the order of the table: PERSON or a bird's name
     */
    public static Set<Trophy> ofGame(Recording recording, HuntReport report, List<String> playedBy,
                                     PlayerColor color) {
        Set<Trophy> out = EnumSet.of(FIRST_FLIGHT);
        HuntReport.Line me = report.lines().get(color);
        boolean won = me.place == 1;
        if (won) {
            out.add(SKY_CROWN);
        }
        if (won && recording.table().difficulty() == Difficulty.HARD) {
            out.add(HIGH_WINDS);
        }
        if (me.captures >= 3) {
            out.add(THREE_TALONS);
        }
        if (won && me.captured == 0) {
            out.add(UNTOUCHED);
        }
        if (won && me.worstDeficit >= FAR_BEHIND) {
            out.add(LATE_WIND);
        }
        if (me.asked >= 3 && me.right == me.asked) {
            out.add(CLEAR_MIND);
        }
        var seats = recording.table().seats();
        for (int i = 0; i < seats.size() && i < playedBy.size(); i++) {
            if (playedBy.get(i).equals("HAWK") && ahead(me, report.lines().get(seats.get(i).color()))) {
                out.add(HAWK_TAMER);
            }
        }
        return out;
    }

    /** The last player of a game may have no place at all. */
    private static boolean ahead(HuntReport.Line me, HuntReport.Line other) {
        return me != other && me.place > 0 && (other.place <= 0 || me.place < other.place);
    }
}
