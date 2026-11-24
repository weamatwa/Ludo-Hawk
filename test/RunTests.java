import Model.TestKit;

/**
 * Runs every test class. Exit code is the number of failed checks.
 * A test that crashes counts as a failure, and the run always exits, even if a Swing timer is still going.
 */
public class RunTests {

    public static void main(String[] args) {
        int crashed = 0;
        try {
            Model.DiceAndTurnsTest.run();
            Model.CastleAndSixesTest.run();
            Model.MovementTest.run();
            Model.FinishHomeTest.run();
            Model.BoardRouteTest.run();
            Model.GameEndTest.run();
            Model.PieceCountsTest.run();
            Model.HistoryFileTest.run();
            View.BoardScreenTest.run();
            View.ResultsScreenTest.run();
            View.HistoryScreenTest.run();
            View.PlayerCountersTest.run();
            Controller.GameControllerTest.run();
            Controller.HistoryControllerTest.run();
            Controller.AppHistoryFlowTest.run();
            Controller.HistoryScreenFlowTest.run();
        } catch (RuntimeException | Error e) {
            crashed = 1;
            System.out.println();
            System.out.println("CRASH  " + e);
            e.printStackTrace(System.out);
        }

        System.out.println();
        System.out.println(TestKit.passed() + " passed, " + (TestKit.failed() + crashed) + " failed");
        System.exit(TestKit.failed() + crashed);
    }
}
