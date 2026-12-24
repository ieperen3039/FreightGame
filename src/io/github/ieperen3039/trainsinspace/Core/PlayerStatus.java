package io.github.ieperen3039.trainsinspace.Core;

import io.github.ieperen3039.trainsinspace.DataStructures.Valuta;
import io.github.ieperen3039.trainsinspace.Entities.Station;
import io.github.ieperen3039.trainsinspace.Entities.Train;

import java.io.Serializable;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * @author Geert van Ieperen created on 30-8-2020.
 */
public class PlayerStatus implements GameAspect, Serializable {
    public final Valuta money = Valuta.ofUnitValue(1000);
    // these lists are read by the ui while the game is running
    public final List<Train> trains = new CopyOnWriteArrayList<>();
    public final List<Station> stations = new CopyOnWriteArrayList<>();
    private transient Game game;

    @Override
    public void init(Game game) throws Exception {
        this.game = game;
    }

    public void update() {
        double gameTime = game.timer().getTime();
        trains.removeIf(t -> t.isDespawnedAt(gameTime));
    }

    @Override
    public void cleanup() {

    }
}
