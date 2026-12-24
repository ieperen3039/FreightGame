package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Inspector;

import io.github.ieperen3039.ngn.UserInterface.Components.SButton;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.Components.SFiller;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Entities.Industry;
import io.github.ieperen3039.trainsinspace.Entities.StationImpl;
import io.github.ieperen3039.trainsinspace.Entities.Train;
import io.github.ieperen3039.trainsinspace.Mods.CargoType;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.LiveList;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.Overlay.TrainBuilderPage;
import io.github.ieperen3039.trainsinspace.UserInterface.Main.MainMenu;

import java.util.Map;

/** cargo, industries and trains of a station */
public class StationPage extends EntityPage {
    private final StationImpl station;
    private final LiveList<CargoType> cargoList;
    private final LiveList<Industry> industryList;
    private final LiveList<Train> trainList;
    private volatile Map<CargoType, Integer> cargo = Map.of();

    public StationPage(Game game, StationImpl station) {
        super(game, station);
        this.station = station;
        this.cargoList = new LiveList<>(
                CONTENT_WIDTH, 4, 24, type -> text(() -> type.name() + ": " + cargo.getOrDefault(type, 0))
        );
        this.industryList = new LiveList<>(CONTENT_WIDTH, 4, 24, industry -> text(industry::toString));
        this.trainList = new LiveList<>(CONTENT_WIDTH, 4, ROW_HEIGHT, this::getTrainRow);
    }

    @Override
    protected SComponent createContent() {
        return SContainer.column(
                header("Cargo"),
                cargoList,
                header("Industries"),
                industryList,
                header("Trains"),
                trainList,
                SFiller.vertical(),
                new SButton("Build train", BUTTON, () -> game.ui().showOverlay(new TrainBuilderPage(game, station)))
        );
    }

    private SComponent getTrainRow(Train train) {
        return SContainer.row(
                new SButton(train.toString(), BUTTON, () -> game.ui().inspect(train)),
                new SButton(">", MainMenu.SQUARE_BUTTON_PROPS, () -> game.doAfterGameTick(train::start))
        );
    }

    @Override
    public String getSummary() {
        return station.getNumberOfPlatforms() + " platforms, " + station.getTrains().size() + " trains";
    }

    @Override
    public void update() {
        double now = game.timer().getTime();
        cargo = station.getAvailableCargo();
        cargoList.setElements(cargo.keySet());
        industryList.setElements(station.getIndustries());
        trainList.setElements(station.getTrains().stream().filter(t -> !t.isDespawnedAt(now)).distinct().toList());
    }
}
