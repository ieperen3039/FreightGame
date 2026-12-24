package io.github.ieperen3039.trainsinspace.UserInterface.InGame;

import io.github.ieperen3039.ngn.UserInterface.Components.ComponentBorder;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.LayoutManagers.SingleElementLayout;
import io.github.ieperen3039.ngn.UserInterface.Rendering.SFrameLookAndFeel;
import org.joml.Vector2ic;

/**
 * A plate that holds a docked part of the ui. Contrary to a regular panel, clicks between the elements do not fall
 * through to the world.
 */
public class DockPanel extends SContainer {
    public static final int MARGIN = 10;

    public DockPanel(SComponent content) {
        super(new SingleElementLayout(), new ComponentBorder(MARGIN));
        add(content);
    }

    @Override
    public void draw(SFrameLookAndFeel design, Vector2ic screenPosition) {
        design.draw(
                SFrameLookAndFeel.UIComponentType.PANEL, SFrameLookAndFeel.UIState.ENABLED, screenPosition, getSize()
        );
        drawChildren(design, screenPosition);
    }

    @Override
    public SComponent getComponentAt(int xRel, int yRel) {
        SComponent found = super.getComponentAt(xRel, yRel);
        return found == null ? this : found;
    }
}
