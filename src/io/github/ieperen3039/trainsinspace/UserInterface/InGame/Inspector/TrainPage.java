package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Inspector;

import io.github.ieperen3039.ngn.UserInterface.Components.SButton;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.Components.SFiller;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Entities.Train;
import io.github.ieperen3039.trainsinspace.Mods.CargoType;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.LiveList;

import java.util.Map;

/** status and controls of a train */
public class TrainPage extends EntityPage {
    private final Train train;
    private final LiveList<CargoType> cargoList;
    private volatile Map<CargoType, Integer> cargo = Map.of();

    public TrainPage(Game game, Train train) {
        super(game, train);
        this.train = train;
        this.cargoList = new LiveList<>(
                CONTENT_WIDTH, 4, 24, type -> text(() -> type.name() + ": " + cargo.getOrDefault(type, 0))
        );
    }

    @Override
    protected SComponent createContent() {
        return SContainer.column(
                text(train::getStatusString),
                text(() -> String.format("Speed: %.1f", train.getSpeed())),
                SContainer.row(
                        new SButton("Start", BUTTON, () -> game.doAfterGameTick(train::start)),
                        new SButton("Stop", BUTTON, () -> game.doAfterGameTick(train::stop)),
                        new SButton("Reverse", BUTTON, () -> game.doAfterGameTick(train::reverse))
                ),
                header("Cargo"),
                cargoList,
                SFiller.vertical(),
                new SButton("Schedule", BUTTON,
                        () -> game.ui().pushInspector(new SchedulePage(game, train))
                )
        );
    }

    @Override
    public String getSummary() {
        return train.getStatusString();
    }

    @Override
    public void update() {
        cargo = train.getContents();
        cargoList.setElements(cargo.keySet());
    }
}
