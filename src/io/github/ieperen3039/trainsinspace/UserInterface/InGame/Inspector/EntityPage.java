package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Inspector;

import io.github.ieperen3039.ngn.UserInterface.Components.SActiveTextComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.STextComponent;
import io.github.ieperen3039.ngn.UserInterface.Rendering.NGFont;
import io.github.ieperen3039.ngn.UserInterface.Rendering.SFrameLookAndFeel;
import io.github.ieperen3039.ngn.UserInterface.SComponentProperties;
import io.github.ieperen3039.trainsinspace.Core.Coloring;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Entities.GameEntity;
import io.github.ieperen3039.trainsinspace.Entities.StationImpl;
import io.github.ieperen3039.trainsinspace.Entities.Train;
import io.github.ieperen3039.trainsinspace.Network.SignalEntity;
import io.github.ieperen3039.trainsinspace.Tracks.TrackPiece;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.UIPage;
import io.github.ieperen3039.trainsinspace.UserInterface.TrainGameLookAndFeel;

import java.util.function.Supplier;

/**
 * The page in the inspector with the details of a single entity. The entity is highlighted in the world as long as this
 * page is open.
 */
public abstract class EntityPage extends UIPage {
    /** width available for the content of a page in the inspector */
    protected static final int CONTENT_WIDTH = 300;
    protected static final int ROW_HEIGHT = 30;
    /** the number of characters that fit on a single line in the inspector */
    public static final int MAX_CHARACTERS = 40;

    protected static final SComponentProperties BUTTON = new SComponentProperties(
            90, ROW_HEIGHT, true, false, NGFont.TextType.REGULAR, SFrameLookAndFeel.Alignment.CENTER_MIDDLE
    );
    protected static final SComponentProperties TEXT = new SComponentProperties(
            0, 24, true, false, NGFont.TextType.REGULAR, SFrameLookAndFeel.Alignment.LEFT_MIDDLE
    );
    protected static final SComponentProperties HEADER = new SComponentProperties(
            0, 30, true, false, NGFont.TextType.EMPHASIS, SFrameLookAndFeel.Alignment.LEFT_MIDDLE
    );

    protected final Game game;
    private final GameEntity entity;
    private Coloring.Marking selectionMark = new Coloring.Marking();

    protected EntityPage(Game game, GameEntity entity) {
        super(entity.toString());
        this.game = game;
        this.entity = entity;
    }

    /**
     * @return a new page about the given entity, or null if there is nothing to tell about it.
     */
    public static EntityPage of(Game game, GameEntity entity) {
        GameEntity subject = getSubject(game, entity);
        if (subject instanceof Train train) return new TrainPage(game, train);
        if (subject instanceof StationImpl station) return new StationPage(game, station);
        if (subject instanceof SignalEntity signal) return new SignalPage(game, signal);
        return null;
    }

    /**
     * @return the entity that the player means when pointing at the given entity: the tracks of a station are part of
     * that station.
     */
    public static GameEntity getSubject(Game game, GameEntity entity) {
        if (entity instanceof TrackPiece track) {
            for (GameEntity other : game.state().entities()) {
                if (other instanceof StationImpl station && station.getTracks().contains(track)) {
                    return station;
                }
            }
        }
        return entity;
    }

    /** @return a short text that tells the current state of the entity */
    public abstract String getSummary();

    /** @return a new page about the same entity */
    public EntityPage copy() {
        return of(game, entity);
    }

    @Override
    public void onShow() {
        selectionMark = new Coloring.Marking(TrainGameLookAndFeel.TEXT_EMPHASIS_COLOR, Coloring.Priority.SELECTED);
        entity.setMarking(selectionMark);
    }

    @Override
    public void onClose() {
        selectionMark.invalidate();
    }

    @Override
    public boolean isExpired() {
        return entity.isDespawnedAt(game.timer().getTime());
    }

    protected static SComponent header(String text) {
        return new STextComponent(text, HEADER);
    }

    protected static SComponent text(Supplier<String> text) {
        return new SActiveTextComponent(text, TEXT).setMaximumCharacters(MAX_CHARACTERS);
    }
}
