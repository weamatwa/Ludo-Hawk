package Analysis.league;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Analysis.HuntReport;
import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.PlayerColor;
import Model.Question;
import Model.Surprise;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Climbing the leagues: ranks, abilities, what a game is worth, and what is remembered. */
class LeagueTest {

    @Test
    @DisplayName("Bronze I to Unreal: nineteen ranks in order, each starting exactly at its experience")
    void ranks() {
        assertEquals("Bronze I", Rank.of(0).title());
        assertEquals("Unreal", Rank.of(Integer.MAX_VALUE).title());
        Set<String> titles = new HashSet<>();
        for (int i = 0; i <= Rank.TOP; i++) {
            Rank r = Rank.of(Rank.startOf(i));
            assertEquals(i, r.index());
            assertTrue(titles.add(r.title()));
            if (i > 0) {
                assertEquals(i - 1, Rank.of(Rank.startOf(i) - 1).index());
                assertTrue(i == 1 || Rank.startOf(i) - Rank.startOf(i - 1) > Rank.startOf(i - 1) - Rank.startOf(i - 2),
                        "every step takes longer");
            }
        }
        assertEquals("Gold II", Rank.at(7).title());
        assertEquals(19, titles.size());
    }

    @Test
    @DisplayName("the bar goes from 0 to 1 within a rank and is full at the top")
    void progress() {
        assertEquals(0, Rank.progress(Rank.startOf(4)), 1e-9);
        assertTrue(Rank.progress(Rank.startOf(5) - 1) > 0.98);
        assertEquals(1, Rank.progress(Rank.startOf(Rank.TOP)), 1e-9);
    }

    @Test
    @DisplayName("a higher league never has less help, every league from Silver on brings something new, and says so")
    void perks() {
        League[] all = League.values();
        for (int i = 1; i < all.length; i++) {
            League.Perks a = all[i - 1].perks();
            League.Perks b = all[i].perks();
            assertTrue(b.vision() >= a.vision() && b.hints() >= a.hints() && b.advice() >= a.advice());
            assertNotEquals(a, b);
            assertTrue(!all[i].news().isEmpty());
        }
        assertEquals(League.Perks.NONE, League.BRONZE.perks());
    }

    @Test
    @DisplayName("names keep their experience between runs; capitals and spaces do not matter, damaged lines are left out")
    void remembered() {
        Careers c = new Careers();
        c.earn("Noa  Levi", 400);
        c.earn("noa levi ", 5);
        c.earn("דנה", 90);
        c.earn("", 90);
        c.setFair(true);
        List<String> lines = new java.util.ArrayList<>(c.toLines());
        lines.add("oops");
        lines.add("-5 Cheater");
        lines.add("99999999999999 Cheater");
        Careers back = Careers.fromLines(lines);
        assertEquals(405, back.experience("NOA LEVI"));
        assertEquals(90, back.experience("דנה"));
        assertEquals(0, back.experience("Cheater"));
        assertTrue(back.isFair());
        assertEquals(c.toLines(), back.toLines());
    }

    @Test
    @DisplayName("in a fair game nobody has abilities, and the rank stays")
    void fair() {
        Careers c = new Careers();
        c.earn("Noa", Rank.startOf(Rank.TOP));
        assertEquals(League.UNREAL.perks(), c.perks("Noa"));
        c.setFair(true);
        assertEquals(League.Perks.NONE, c.perks("Noa"));
        assertEquals("Unreal", c.rank("Noa").title());
    }

    @Test
    @DisplayName("a Lucky Hint never takes the right answer, is the same every time, and can take each wrong one")
    void hint() {
        for (Question q : BuiltInQuestions.all()) {
            Set<Integer> taken = new HashSet<>();
            for (long seed = -40; seed < 40; seed++) {
                int i = LuckyHint.wrongAnswer(q, seed);
                assertTrue(i >= 0 && i < q.answers().size());
                assertNotEquals(q.correctAnswer(), i);
                assertEquals(i, LuckyHint.wrongAnswer(q, seed));
                taken.add(i);
            }
            assertEquals(q.answers().size() - 1, taken.size());
        }
    }

    private static Rank rank(int i) {
        return Rank.at(i);
    }

    @Test
    @DisplayName("a lobby has the rank of its highest player; the table gets harder with it, never easier")
    void lobby() {
        assertEquals("Gold II lobby", Lobby.of(List.of(rank(2), rank(7))).title());
        assertEquals(Lobby.of(List.of(rank(2), rank(7))), Lobby.of(List.of(rank(7), rank(2))));
        assertEquals("Bronze I lobby", Lobby.of(List.of()).title());
        assertEquals(Lobby.at(Rank.TOP), Lobby.at(999));
        assertEquals(Lobby.at(0), Lobby.at(-4));
        for (int i = 0; i <= Rank.TOP; i++) {
            Lobby l = Lobby.at(i);
            for (int n = 0; n <= 3; n++) {
                assertEquals(n, l.opponents(n).size());
            }
            if (i > 0) {
                Lobby below = Lobby.at(i - 1);
                assertTrue(l.seconds() <= below.seconds());
                assertTrue(l.level().compareTo(below.level()) >= 0);
            }
        }
    }

    @Test
    @DisplayName("winning brings points and losing takes them, for every rank, lobby and number of right answers")
    void change() {
        for (int own = 0; own <= Rank.TOP; own++) {
            for (int in = own; in <= Rank.TOP; in++) {
                Lobby l = Lobby.at(in);
                for (int right = 0; right < 12; right++) {
                    for (int place = 1; place <= 4; place++) {
                        for (boolean duo : new boolean[]{false, true}) {
                            int c = l.change(duo, place, own, right);
                            assertTrue(place <= 2 ? c > 0 : c <= 0, place + " " + c);
                            assertTrue(c >= -l.stake(duo, own), "finishing never costs more than leaving");
                            assertTrue(c <= l.change(duo, place, own, right + 1), "a right answer never costs");
                            assertTrue(place == 4 || c >= l.change(duo, place + 1, own, right));
                            assertTrue(in == own || c >= Lobby.at(in - 1).change(duo, place, own, right),
                                    "a stronger lobby is never worth less");
                        }
                    }
                }
                assertEquals(l.change(true, 1, own, 3), l.change(true, 2, own, 3), "partners win together");
                assertEquals(l.change(true, 3, own, 3), l.change(true, 4, own, 3), "and lose together");
                assertTrue(l.stake(false, own) > 0 && l.stake(true, own) > 0);
            }
        }
    }

    @Test
    @DisplayName("a ranked game counts once: finished, left, or given up for another one; resuming it is free")
    void stakes() {
        Careers c = new Careers();
        c.earn("Noa", 100);
        c.begin("Noa", 1, 20);
        assertTrue(c.isIn(" noa ", 1));
        c.begin("Noa", 1, 20); // the saved game goes on
        assertEquals(100, c.experience("Noa"));
        assertTrue(c.finish("Noa", 1, 50));
        assertFalse(c.finish("Noa", 1, 50), "the same save played again");
        assertEquals(150, c.experience("Noa"));

        c.begin("Noa", 2, 20);
        c.leave("Noa");
        c.leave("Noa");
        assertEquals(130, c.experience("Noa"));
        c.begin("Noa", 3, 30);
        c.begin("Noa", 4, 10);
        assertEquals(100, c.experience("Noa"));
        assertFalse(c.finish("Noa", 3, 500));
        assertTrue(c.finish("Noa", 4, -500));
        assertEquals(0, c.experience("Noa"), "nobody falls below 0");
    }

    @Test
    @DisplayName("an open ranked game is remembered between runs, and damaged lines are left out")
    void openGames() {
        Careers c = new Careers();
        c.earn("נועה לוי", 100);
        c.begin("נועה לוי", -77, 25);
        List<String> lines = new java.util.ArrayList<>(c.toLines());
        lines.add("open");
        lines.add("open x 5 Cheater");
        lines.add("open 5 -900 Cheater");
        lines.add("open 5 9");
        Careers back = Careers.fromLines(lines);
        assertEquals(c.toLines(), back.toLines());
        assertTrue(back.isIn("נועה לוי", -77));
        back.leave("נועה לוי");
        assertEquals(75, back.experience("נועה לוי"));
    }
}
