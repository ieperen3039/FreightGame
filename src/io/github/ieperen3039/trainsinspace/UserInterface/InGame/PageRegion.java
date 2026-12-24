package io.github.ieperen3039.trainsinspace.UserInterface.InGame;

import io.github.ieperen3039.ngn.UserInterface.Components.SButton;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponentArea;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.Components.STextComponent;
import io.github.ieperen3039.ngn.UserInterface.Rendering.NGFont;
import io.github.ieperen3039.ngn.UserInterface.Rendering.SFrameLookAndFeel;
import io.github.ieperen3039.ngn.UserInterface.SComponentProperties;
import io.github.ieperen3039.trainsinspace.UserInterface.Main.MainMenu;
import org.joml.Vector2ic;

import java.util.ArrayDeque;
import java.util.ConcurrentModificationException;
import java.util.Deque;

/**
 * A fixed area of the screen that shows a stack of pages, of which only the top is visible. The area is see-through
 * when there is no page. Pages may be changed from any thread.
 */
class PageRegion extends SComponentArea {
    private static final int MAX_TITLE_CHARACTERS = 24;
    private static final SComponentProperties TITLE_PROPERTIES = new SComponentProperties(
            0, 30, true, false, NGFont.TextType.TITLE, SFrameLookAndFeel.Alignment.LEFT_MIDDLE
    );

    private final Deque<UIPage> pages = new ArrayDeque<>();

    PageRegion(int width, int height, boolean growHorizontal) {
        super(width, height);
        setGrowthPolicy(growHorizontal, true);
    }

    /** closes all pages, and shows the given page */
    synchronized void setPage(UIPage page) {
        while (!pages.isEmpty()) {
            pages.pop().onClose();
        }
        pushPage(page);
    }

    /** shows the given page on top of the current page */
    synchronized void pushPage(UIPage page) {
        pages.push(page);
        page.onShow();
        showTopPage();
    }

    /** closes the top page, and shows the page below it */
    synchronized void popPage() {
        if (pages.isEmpty()) return;
        pages.pop().onClose();
        showTopPage();
    }

    synchronized void closeAll() {
        while (!pages.isEmpty()) {
            pages.pop().onClose();
        }
        hide();
    }

    synchronized boolean isEmpty() {
        return pages.isEmpty();
    }

    protected synchronized UIPage getTopPage() {
        return pages.peek();
    }

    private void showTopPage() {
        UIPage page = pages.peek();
        if (page == null) {
            hide();
            return;
        }

        show(new DockPanel(SContainer.column(
                getTitleBar(page).setGrowthPolicy(true, false),
                page.getContent()
        )));
    }

    private SContainer getTitleBar(UIPage page) {
        SContainer titleBar = SContainer.row();
        if (pages.size() > 1) {
            titleBar.add(new SButton("<", MainMenu.SQUARE_BUTTON_PROPS, this::popPage));
        }
        titleBar.add(new STextComponent(page.getTitle(), TITLE_PROPERTIES).setMaximumCharacters(MAX_TITLE_CHARACTERS));
        addTitleButtons(titleBar, page);
        titleBar.add(new SButton("X", MainMenu.SQUARE_BUTTON_PROPS, this::closeAll));
        return titleBar;
    }

    /** allows adding buttons to the title bar, left of the close button */
    protected void addTitleButtons(SContainer titleBar, UIPage page) {
    }

    @Override
    public void draw(SFrameLookAndFeel design, Vector2ic screenPosition) {
        UIPage page;
        synchronized (this) {
            page = pages.peek();
            while (page != null && page.isExpired()) {
                popPage();
                page = pages.peek();
            }
        }

        if (page != null) {
            try {
                page.update();
            } catch (ConcurrentModificationException ex) {
                // the game thread was changing what we are reading. Keep the current values, and try again next frame
            }
        }

        super.draw(design, screenPosition);
    }
}
