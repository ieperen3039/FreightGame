package io.github.ieperen3039.trainsinspace.UserInterface.InGame;

import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;

/**
 * Something that can be shown in the inspector or the overlay. The region that shows this page provides the title bar.
 * The content must fit in that region, also when names and numbers get long.
 */
public abstract class UIPage {
    private final String title;
    private SComponent content;

    protected UIPage(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }

    /** creates the content of this page. Called at most once */
    protected abstract SComponent createContent();

    final synchronized SComponent getContent() {
        if (content == null) content = createContent();
        return content;
    }

    /** called when this page is added to the ui */
    public void onShow() {
    }

    /** called when this page is removed from the ui, but not when it is temporarily covered by a sub-page */
    public void onClose() {
    }

    /** called on the render thread before each time this page is drawn */
    public void update() {
    }

    /** @return true if the subject of this page is gone, and the page should be closed. */
    public boolean isExpired() {
        return false;
    }
}
