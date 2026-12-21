package io.github.ieperen3039.trainsinspace.UserInterface.Main;

import io.github.ieperen3039.ngn.UserInterface.FrameManagers.FrameManager;
import io.github.ieperen3039.trainsinspace.Content.Scenario.Scenario;
import io.github.ieperen3039.trainsinspace.GameMap.MapGeneratorMod;

import java.io.File;

public interface MenuFunctions {
    /**
     * starts a game with the loaded mods
     */
    void startGame();

    /**
     * stop a game, unload all mods
     */
    void stopGame();

    /**
     * save the current state of the game to a file
     * @param file
     */
    void saveGame(File file);

    /**
     * loads a game state off a file and calls {@link #startGame()}
     * @param file
     */
    void loadGame(File file);

    FrameManager gui();

    void loadScenario(Scenario emptyScenario);

    void generateMap(MapGeneratorMod generatorMod);

    /**
     * quit the entire process, terminate the application
     */
    void exitGame();

    void setRenderCollisionBoxes(boolean setActive);
}
