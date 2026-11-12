import Model.TestKit;

/** Runs every test class. Exit code is the number of failed checks. */
public class RunTests {

    public static void main(String[] args) {
        Model.DiceAndTurnsTest.run();
        Model.CastleAndSixesTest.run();
        Model.MovementTest.run();
        Model.FinishHomeTest.run();
        Model.GameEndTest.run();
        View.BoardScreenTest.run();
        Controller.GameControllerTest.run();

        System.out.println();
        System.out.println(TestKit.passed() + " passed, " + TestKit.failed() + " failed");
        System.exit(TestKit.failed());
    }
}
