package Controller.flow;

import Model.Game;

/** Lets tests in other packages describe a game's positions the same way. */
public final class FlowTestKitAccess {

    private FlowTestKitAccess() {
    }

    public static String positions(Game game) {
        return FlowTestKit.positions(game);
    }
}
