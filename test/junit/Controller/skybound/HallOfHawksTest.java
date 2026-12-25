package Controller.skybound;

import Analysis.HuntReport;
import Controller.flow.Beat;
import Controller.flow.Prompt;
import Controller.flow.Stage;
import Controller.flow.TurnFlow;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.GameResult;
import Model.PlayerColor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Hall of the Hawks adds up what every name did, and one bad row doesn't empty it. */
class HallOfHawksTest {

    private static final String HEAD = "time,level,name,colour,place,captures,right,asked\n";

    @TempDir
    Path dir;
    private Path file;
    private HallOfHawks hall;

    @BeforeEach
    void setUp() {
        file = dir.resolve("skybound_stats.csv");
        hall = new HallOfHawks(file);
    }

    @Test
    @DisplayName("without a file, or with an empty one, the hall is empty")
    void empty() throws IOException {
        assertEquals(List.of(), hall.best());
        Files.writeString(file, "");
        assertEquals(List.of(), hall.best());
    }

    @Test
    @DisplayName("the games of a name are added up; wins come first, then captures")
    void order() throws IOException {
        Files.writeString(file, HEAD
                + "t,EASY,Noa,GREEN,2,5,1,2\n"
                + "t,EASY,Omer,YELLOW,1,0,0,1\n"
                + "t,HARD,Noa,GREEN,1,2,3,3\n"
                + "t,HARD,Lior,BLUE,2,9,0,0\n");
        assertEquals(List.of(new HallOfHawks.Entry("Noa", 1, 2, 7, 4, 5),
                new HallOfHawks.Entry("Omer", 1, 1, 0, 0, 1),
                new HallOfHawks.Entry("Lior", 0, 1, 9, 0, 0)), hall.best());
    }

    @Test
    @DisplayName("a damaged row is left out and the others still count")
    void damaged() throws IOException {
        Files.writeString(file, HEAD + "t,EASY,Noa,GREEN,1,x,0,0\nt,EASY,Om\n", StandardCharsets.UTF_8);
        Files.write(file, new byte[]{(byte) 0xff, (byte) 0xfe, '\n'}, java.nio.file.StandardOpenOption.APPEND);
        Files.writeString(file, "t,EASY,נועה,GREEN,1,3,0,0\n", java.nio.file.StandardOpenOption.APPEND);
        assertEquals(List.of(new HallOfHawks.Entry("נועה", 1, 1, 3, 0, 0)), hall.best());
    }

    @Test
    @DisplayName("no more than ten names are shown")
    void ten() throws IOException {
        StringBuilder sb = new StringBuilder(HEAD);
        for (int i = 0; i < 15; i++) {
            sb.append("t,EASY,P").append(i).append(",GREEN,2,").append(i).append(",0,0\n");
        }
        Files.writeString(file, sb);
        assertEquals(HallOfHawks.SHOWN, hall.best().size());
        assertEquals("P14", hall.best().get(0).name());
    }

    @Test
    @DisplayName("two finished games written by the game are read back: every player twice, one win a game")
    void written() throws IOException {
        for (int seed = 1; seed <= 2; seed++) {
            TableSetup table = new TableSetup(seed, Difficulty.EASY, List.of(
                    new TableSetup.Seat("Noa, B", PlayerColor.GREEN), new TableSetup.Seat("Omer", PlayerColor.BLUE)),
                    BuiltInQuestions.all());
            Recording recording = new Recording(table);
            GameResult result = play(table, recording, seed);
            hall.add(HuntReport.of(recording), result);
        }
        List<HallOfHawks.Entry> best = hall.best();
        assertEquals(2, best.size());
        assertTrue(best.stream().allMatch(e -> e.games() == 2));
        assertEquals(2, best.stream().mapToInt(HallOfHawks.Entry::wins).sum());
        assertTrue(best.stream().anyMatch(e -> e.name().equals("Noa  B")), "a comma can't break the row");
        assertEquals(5, Files.readAllLines(file).size(), "one heading and four rows");
    }

    private static GameResult play(TableSetup table, Recording recording, long policy) {
        Random r = new Random(policy);
        Game game = table.newGame(Recording.FIXED_CLOCK);
        TurnFlow flow = new TurnFlow(game, recording, new Stage() {
            @Override
            public void play(Beat beat, Runnable done) {
                done.run();
            }

            @Override
            public void await(Prompt prompt) {
            }
        });
        GameResult[] result = new GameResult[1];
        flow.watchPrompts(p -> {
            if (p instanceof Prompt.Roll) {
                flow.roll();
            } else if (p instanceof Prompt.PickMove m) {
                flow.move(m.moves().get(r.nextInt(m.moves().size())));
            } else if (p instanceof Prompt.Answer) {
                flow.answer(r.nextInt(4));
            } else if (p instanceof Prompt.PickOpponent o) {
                flow.pickOpponent(o.pieces().get(r.nextInt(o.pieces().size())));
            } else if (p instanceof Prompt.Over over) {
                result[0] = over.result();
            }
        });
        flow.begin();
        return result[0];
    }
}
