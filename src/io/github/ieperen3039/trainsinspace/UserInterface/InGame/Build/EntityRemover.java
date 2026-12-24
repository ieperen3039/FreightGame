package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Build;

import io.github.ieperen3039.ngn.UserInterface.Components.SToggleButton;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Entities.GameEntity;
import io.github.ieperen3039.trainsinspace.InputHandling.MouseTool.EntityActionTool;
import io.github.ieperen3039.trainsinspace.Network.SignalEntity;
import io.github.ieperen3039.trainsinspace.Tracks.RailTools;
import io.github.ieperen3039.trainsinspace.Tracks.TrackPiece;

/**
 * @author Geert van Ieperen created on 29-4-2020.
 */
public class EntityRemover extends EntityActionTool {
    protected final Runnable deactivation;

    public EntityRemover(Game game, SToggleButton source) {
        super(e -> true, e -> WorldActions.defer(game, () -> removeEntity(e, game)));
        this.deactivation = () -> source.setActive(false);
    }

    private static void removeEntity(GameEntity entity, Game game) {
        double gameTime = game.timer().getTime();
        // an earlier click may have removed or split it
        if (entity.isDespawnedAt(gameTime)) return;

        if (entity instanceof TrackPiece trackPiece) {
            // the tracks of a station are part of that station
            if (trackPiece.isStatic()) return;
            RailTools.removeTrackPiece(trackPiece, gameTime);

        } else if (entity instanceof SignalEntity sigEty) {
            sigEty.getSignal().getNode().removeSignal(game);

        } else {
            entity.despawn(gameTime);
        }
    }

    @Override
    public void onDeactivate() {
        deactivation.run();
    }
}
