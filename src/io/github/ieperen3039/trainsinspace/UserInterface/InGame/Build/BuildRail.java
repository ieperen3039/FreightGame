package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Build;

import io.github.ieperen3039.ngn.InputHandling.MouseTools.MouseTool;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.Components.SExclusiveButtonRow;
import io.github.ieperen3039.ngn.UserInterface.Components.SFiller;
import io.github.ieperen3039.ngn.UserInterface.Components.STextComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SToggleButton;
import io.github.ieperen3039.ngn.UserInterface.LayoutManagers.ListLayoutManager;
import io.github.ieperen3039.ngn.UserInterface.SComponentProperties;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Tracks.TrackType;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.GameUI;
import io.github.ieperen3039.trainsinspace.UserInterface.Main.MainMenu;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A column of buttons to select a build tool, of which at most one is active. The options of the active tool are shown
 * separately, and are remembered when switching tools.
 * @author Geert van Ieperen. Created on 5-11-2018.
 */
public class BuildRail extends SContainer.GhostContainer {
    private static final int MAX_STATION_SIZE = 11;
    private static final SComponentProperties TOOL_BUTTON = new SComponentProperties(110, 44, true, false);
    private static final SComponentProperties TYPE_BUTTON = new SComponentProperties(130, 30, false, false);

    private final Game game;
    private final GameUI ui;
    private final List<TrackType> trackTypes;

    private int trackTypeIndex = 0;
    private int nrOfPlatforms = 1;
    private int stationLength = 6;

    public BuildRail(Game game, GameUI ui) {
        super(new ListLayoutManager(false));
        this.game = game;
        this.ui = ui;
        this.trackTypes = game.objectTypes().trackTypes;

        addTool("Track", button -> new TrackBuilder(game, getTrackType(), button), this::getTrackOptions);
        addTool("Station",
                button -> new StationBuilder(game, button, getTrackType(), nrOfPlatforms, stationLength),
                this::getStationOptions
        );
        addTool("Signal", button -> new SignalBuilder(game, button),
                () -> hint("Click on a track to place a signal")
        );
        addTool("Train", button -> new InstantTrainBuilder(game, button),
                () -> hint("Click on a track to place a train that fills it")
        );
        addTool("Remove", button -> new EntityRemover(game, button),
                () -> hint("Click on anything to remove it")
        );
    }

    private void addTool(String name, Function<SToggleButton, MouseTool> factory, Supplier<SComponent> options) {
        SToggleButton button = new SToggleButton(name, TOOL_BUTTON);
        button.addStateChangeListener(isActive -> {
            if (isActive) {
                ui.closeOverlay();
                // this deactivates the button of the previous tool, which clears the tool options
                game.inputHandling().setMouseTool(factory.apply(button));
                ui.showToolOptions(options.get());

            } else {
                game.inputHandling().setMouseTool(null);
                ui.showToolOptions(null);
            }
        });
        add(button);
    }

    private TrackType getTrackType() {
        return trackTypes.get(trackTypeIndex);
    }

    private void setTrackType(int index) {
        if (index == trackTypeIndex) return;
        trackTypeIndex = index;

        MouseTool tool = game.inputHandling().getMouseTool();
        if (tool instanceof TrackBuilder builder) {
            builder.setType(getTrackType());
        } else if (tool instanceof StationBuilder builder) {
            builder.setType(getTrackType());
        }
    }

    private void setStationSize(int nrOfPlatforms, int length) {
        this.nrOfPlatforms = nrOfPlatforms;
        this.stationLength = length;

        if (game.inputHandling().getMouseTool() instanceof StationBuilder builder) {
            builder.setSize(nrOfPlatforms, length);
        }
    }

    private SComponent getTrackOptions() {
        return SContainer.row(
                getTrackTypeButtons(),
                new SFiller(20, 0).setGrowthPolicy(false, false),
                hint("Click to place, right-click to stop. Hold shift to raise"),
                SFiller.horizontal()
        );
    }

    private SComponent getStationOptions() {
        return SContainer.row(
                getTrackTypeButtons(),
                new SFiller(20, 0).setGrowthPolicy(false, false),
                new Stepper("Platforms", 1, MAX_STATION_SIZE, nrOfPlatforms, n -> setStationSize(n, stationLength)),
                new SFiller(20, 0).setGrowthPolicy(false, false),
                new Stepper("Length", 1, MAX_STATION_SIZE, stationLength, n -> setStationSize(nrOfPlatforms, n)),
                SFiller.horizontal()
        );
    }

    private SComponent getTrackTypeButtons() {
        String[] names = trackTypes.stream().map(String::valueOf).toArray(String[]::new);
        SExclusiveButtonRow buttons = new SExclusiveButtonRow(true, TYPE_BUTTON, names);
        buttons.setSelected(trackTypeIndex);
        buttons.addSelectionListener(this::setTrackType);
        buttons.setGrowthPolicy(false, false);
        return buttons;
    }

    private static SComponent hint(String text) {
        return new STextComponent(text, MainMenu.TEXT_PROPERTIES);
    }
}
