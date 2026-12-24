package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Build;

import io.github.ieperen3039.ngn.UserInterface.Components.SToggleButton;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Entities.Locomotive;
import io.github.ieperen3039.trainsinspace.Entities.Train;
import io.github.ieperen3039.trainsinspace.Entities.Wagon;
import io.github.ieperen3039.trainsinspace.InputHandling.MouseTool.EntityActionTool;
import io.github.ieperen3039.trainsinspace.Tracks.TrackPiece;

import java.util.List;

/**
 * @author Geert van Ieperen created on 21-6-2020.
 */
public class InstantTrainBuilder extends EntityActionTool {
    private final Runnable deactivation;

    public InstantTrainBuilder(Game game, SToggleButton source) {
        super(entity -> entity instanceof TrackPiece,
                e -> WorldActions.defer(game, () -> addTrain(game, (TrackPiece) e))
        );
        this.deactivation = () -> source.setActive(false);
    }

    static void addTrain(Game game, TrackPiece trackPiece) {
        double gameTime = game.timer().getTime();
        // the track may have been removed or split since the click
        if (trackPiece.isDespawnedAt(gameTime)) return;

        trackPiece.setOccupied(true);

        float trackLength = trackPiece.getLength();
        Train construction = new Train(game, 0, gameTime, trackPiece);
        game.state().addEntity(construction);

        List<Locomotive.Properties> locomotiveTypes = game.objectTypes().locomotiveTypes;
        List<Wagon.Properties> wagonTypes = game.objectTypes().wagonTypes;

        construction.addElement(new Locomotive(locomotiveTypes.get(0)));
        Wagon wagon = new Wagon(wagonTypes.get(0));

        while (construction.getLength() + wagon.getProperties().length <= trackLength) {
            construction.addElement(wagon);
            wagon = new Wagon(wagonTypes.get(0));
        }

        game.ui().inspect(construction);
    }

    public void onDeactivate() {
        deactivation.run();
    }
}
