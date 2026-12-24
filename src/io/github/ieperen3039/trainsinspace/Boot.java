package io.github.ieperen3039.trainsinspace;

import io.github.ieperen3039.trainsinspace.Core.TrainGame;
import io.github.ieperen3039.ngn.Tools.Logger;
import org.lwjgl.system.Configuration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Boots the Root
 * @author Geert van Ieperen. Created on 13-9-2018.
 */
public class Boot {
    public static void main(String[] argArray) throws Exception {
        List<String> args = new ArrayList<>(Arrays.asList(argArray));

        if (args.contains("-debug")) {
            Logger.setLoggingLevel(Logger.DEBUG);

        } else if (args.contains("-quiet")) {
            Logger.setLoggingLevel(Logger.ERROR);

        } else {
            Logger.setLoggingLevel(Logger.INFO);
        }

        if (args.contains("-lwjgl-debug")) {
            Configuration.DEBUG.set(true);
        }

        // no error dialogs, and stop with exit code 1 when anything crashes. Must be set before any AWT class is loaded
        boolean isHeadless = args.contains("-headless");
        if (isHeadless) {
            System.setProperty("java.awt.headless", "true");
        }

        try {
            TrainGame game = new TrainGame();
            game.root();

            // some threads may still be running after a crash
            if (isHeadless && game.hasCrashed()) System.exit(1);

        } catch (Throwable ex) {
            if (!isHeadless) throw ex;
            ex.printStackTrace();
            System.exit(1);
        }
    }
}
