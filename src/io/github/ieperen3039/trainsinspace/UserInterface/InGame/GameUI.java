package io.github.ieperen3039.trainsinspace.UserInterface.InGame;

import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.trainsinspace.Entities.GameEntity;

/**
 * The in-game user interface, as seen by the rest of the game. Callers tell what should be shown, the implementation
 * decides where that is placed. All elements are docked: showing something never moves other elements.
 */
public interface GameUI {
    /**
     * shows the details of the given entity in the inspector, replacing whatever it showed before. Entities that have
     * no details to show are ignored.
     */
    void inspect(GameEntity entity);

    /** shows a sub-page in the inspector, with a button to go back to the current page. */
    void pushInspector(UIPage page);

    /**
     * shows the options of the active tool.
     * @param options a component of limited height, or null to show the default hint.
     */
    void showToolOptions(SComponent options);

    /** shows a large page over the world, replacing the previous one. */
    void showOverlay(UIPage page);

    void closeOverlay();
}
