package io.github.ieperen3039.trainsinspace.UserInterface.InGame;

import io.github.ieperen3039.ngn.UserInterface.Components.SActiveTextComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SButton;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponentArea;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.Rendering.NGFont;
import io.github.ieperen3039.ngn.UserInterface.Rendering.SFrameLookAndFeel;
import io.github.ieperen3039.ngn.UserInterface.SComponentProperties;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.Inspector.EntityPage;
import io.github.ieperen3039.trainsinspace.UserInterface.Main.MainMenu;
import org.joml.Vector2ic;

/**
 * The region for inspecting entities. The inspected entity can be pinned, which keeps its status visible in a card while
 * inspecting other entities.
 */
class InspectorRegion extends PageRegion {
    private static final int CARD_HEIGHT = 80;
    private static final SComponentProperties PIN_BUTTON = new SComponentProperties(
            50, 30, false, false, NGFont.TextType.REGULAR, SFrameLookAndFeel.Alignment.CENTER_MIDDLE
    );
    private static final SComponentProperties STATUS = new SComponentProperties(
            0, 30, true, false, NGFont.TextType.REGULAR, SFrameLookAndFeel.Alignment.LEFT_MIDDLE
    );

    private final SComponentArea pinArea;
    private volatile EntityPage pinnedPage = null;

    InspectorRegion(int width, int height) {
        super(width, height, false);
        pinArea = new SComponentArea(width, CARD_HEIGHT);
    }

    /** the area with the pinned card, which is see-through when nothing is pinned */
    SComponentArea getPinArea() {
        return pinArea;
    }

    private void pin(EntityPage page) {
        pinnedPage = page;
        pinArea.show(new DockPanel(SContainer.column(
                SContainer.row(
                        new SButton(page.getTitle(), MainMenu.BUTTON_PROPERTIES_STRETCH, () -> setPage(page.copy())),
                        new SButton("X", MainMenu.SQUARE_BUTTON_PROPS, this::unpin)
                ),
                new SActiveTextComponent(page::getSummary, STATUS).setMaximumCharacters(EntityPage.MAX_CHARACTERS)
        )));
    }

    private void unpin() {
        pinnedPage = null;
        pinArea.hide();
    }

    @Override
    protected void addTitleButtons(SContainer titleBar, UIPage page) {
        if (page instanceof EntityPage entityPage) {
            titleBar.add(new SButton("Pin", PIN_BUTTON, () -> pin(entityPage)));
        }
    }

    @Override
    public void draw(SFrameLookAndFeel design, Vector2ic screenPosition) {
        EntityPage pinned = pinnedPage;
        if (pinned != null && pinned.isExpired()) unpin();

        super.draw(design, screenPosition);
    }
}
