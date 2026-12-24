package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Build;

import io.github.ieperen3039.ngn.Tools.Logger;
import io.github.ieperen3039.trainsinspace.Core.Game;

/** runs the actions of the build tools on the game loop, which owns the world */
final class WorldActions {
    private WorldActions() {
    }

    static void defer(Game game, Runnable action) {
        game.doAfterGameTick(() -> {
            try {
                action.run();

            } catch (AssertionError | StackOverflowError ex) {
                // the game loop only survives exceptions
                Logger.ERROR.print(ex);
            }
        });
    }
}
