package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Overlay;

import io.github.ieperen3039.ngn.UserInterface.Components.SActiveTextComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SButton;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponentArea;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.Components.SExclusiveButtonRow;
import io.github.ieperen3039.ngn.UserInterface.Components.SFiller;
import io.github.ieperen3039.ngn.UserInterface.Components.STextComponent;
import io.github.ieperen3039.ngn.UserInterface.Rendering.NGFont;
import io.github.ieperen3039.ngn.UserInterface.Rendering.SFrameLookAndFeel;
import io.github.ieperen3039.ngn.UserInterface.SComponentProperties;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Core.PlayerStatus;
import io.github.ieperen3039.trainsinspace.DataStructures.Valuta;
import io.github.ieperen3039.trainsinspace.Entities.Locomotive;
import io.github.ieperen3039.trainsinspace.Entities.StationImpl;
import io.github.ieperen3039.trainsinspace.Entities.Train;
import io.github.ieperen3039.trainsinspace.Entities.TrainElement;
import io.github.ieperen3039.trainsinspace.Entities.Wagon;
import io.github.ieperen3039.trainsinspace.Tracks.TrackPiece;
import io.github.ieperen3039.trainsinspace.Tracks.TrackType;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.LiveList;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.UIPage;
import io.github.ieperen3039.trainsinspace.UserInterface.Main.MainMenu;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Allows composing and buying a new train in a station. Only elements that can ride on the tracks of the station are
 * offered.
 * @author Geert van Ieperen created on 21-5-2020.
 */
public class TrainBuilderPage extends UIPage {
    private static final int LIST_WIDTH = 240;
    private static final int LIST_ROWS = 10;
    private static final int ROW_HEIGHT = 30;
    private static final int DETAILS_WIDTH = 400;
    private static final int GAP = 10;

    private static final SComponentProperties TEXT = new SComponentProperties(
            0, 24, true, false, NGFont.TextType.REGULAR, SFrameLookAndFeel.Alignment.LEFT_MIDDLE
    );
    private static final SComponentProperties COSTS = new SComponentProperties(
            200, 24, false, false, NGFont.TextType.EMPHASIS, SFrameLookAndFeel.Alignment.LEFT_MIDDLE
    );

    private static int id = 1;

    private final Game game;
    private final StationImpl station;
    private final Train construction;
    private final Valuta costs = Valuta.ofUnitValue(0);
    private final float maxLength;
    private volatile String message = "";

    public TrainBuilderPage(Game game, StationImpl station) {
        super("New train");
        this.game = game;
        this.station = station;
        this.maxLength = (float) station.getTracks().stream().mapToDouble(TrackPiece::getLength).max().orElse(0);
        this.construction = new Train(game, id++, game.timer().getTime(), station);
    }

    @Override
    protected SComponent createContent() {
        TrackType trackType = station.getTracks().get(0).getType();

        SComponent[] tabs = {
                getSelector(
                        game.objectTypes().locomotiveTypes.stream().filter(p -> p.isCompatibleWith(trackType)).toList(),
                        TrainBuilderPage::describe, Locomotive::new
                ),
                getSelector(
                        game.objectTypes().wagonTypes.stream().filter(p -> p.isCompatibleWith(trackType)).toList(),
                        TrainBuilderPage::describe, Wagon::new
                )
        };

        SComponentArea tabArea = new SComponentArea(LIST_WIDTH + GAP + DETAILS_WIDTH, LIST_ROWS * ROW_HEIGHT);
        tabArea.setGrowthPolicy(true, true);
        SExclusiveButtonRow tabButtons = new SExclusiveButtonRow(
                true, MainMenu.BUTTON_PROPERTIES_STRETCH, "Locomotives", "Wagons"
        );
        tabButtons.addSelectionListener(i -> tabArea.show(tabs[i]));
        tabButtons.setSelected(0);
        tabButtons.setGrowthPolicy(true, false);

        return SContainer.column(
                tabButtons,
                tabArea,
                text(this::getComposition),
                text(() -> message),
                SContainer.row(
                        new SActiveTextComponent(() -> "Costs: " + costs, COSTS),
                        SFiller.horizontal(),
                        new SButton("Remove last", MainMenu.BUTTON_PROPERTIES_STATIC, this::removeLast),
                        new SButton("Buy", MainMenu.BUTTON_PROPERTIES_STATIC, this::confirm)
                )
        );
    }

    /** creates a list of all given types, next to the details of the selected type */
    private <T extends TrainElement.Properties> SComponent getSelector(
            List<T> types, Function<T, List<String>> description, Function<T, TrainElement> constructor
    ) {
        SComponentArea details = new SComponentArea(DETAILS_WIDTH, LIST_ROWS * ROW_HEIGHT);
        details.setGrowthPolicy(true, true);

        LiveList<T> list = new LiveList<>(LIST_WIDTH, LIST_ROWS, ROW_HEIGHT, type -> new SButton(
                type.toString(), MainMenu.BUTTON_PROPERTIES_STRETCH,
                () -> details.show(getDetails(type, description, constructor))
        ));
        list.setElements(types);
        list.setGrowthPolicy(false, true);

        if (!types.isEmpty()) {
            details.show(getDetails(types.get(0), description, constructor));
        }

        return SContainer.row(list, new SFiller(GAP, 0).setGrowthPolicy(false, false), details);
    }

    private <T extends TrainElement.Properties> SComponent getDetails(
            T type, Function<T, List<String>> description, Function<T, TrainElement> constructor
    ) {
        SContainer column = SContainer.column();
        for (String line : description.apply(type)) {
            column.add(new STextComponent(line, TEXT));
        }
        column.add(SFiller.vertical());
        column.add(new SButton("Add " + type, MainMenu.BUTTON_PROPERTIES_STRETCH, () -> add(constructor.apply(type))));
        return column;
    }

    private static List<String> describe(Locomotive.Properties loco) {
        return List.of(
                "Build cost: " + Valuta.ofUnitValue(loco.buildCost),
                "Maintenance: " + loco.maintenancePerSecond,
                "Max speed: " + loco.maxSpeed,
                "Tractive effort: " + loco.tractiveEffort,
                "Mass: " + loco.mass,
                "Resistance: " + loco.linearResistance + " / " + loco.quadraticResistance
        );
    }

    private static List<String> describe(Wagon.Properties wagon) {
        return List.of(
                "Build cost: " + Valuta.ofUnitValue(wagon.buildCost),
                "Maintenance: " + wagon.maintenancePerSecond,
                "Max speed: " + wagon.maxSpeed,
                "Mass: " + wagon.mass,
                "Resistance: " + wagon.linearResistance
        );
    }

    private static SComponent text(Supplier<String> text) {
        return new SActiveTextComponent(text, TEXT).setMaximumCharacters(80);
    }

    private String getComposition() {
        if (construction.getElements().isEmpty()) return "Train: empty";
        return construction.getElements().stream()
                .map(e -> e.getProperties().toString())
                .collect(Collectors.joining(" | ", "Train: ", ""));
    }

    private void add(TrainElement element) {
        if (construction.getLength() + element.getProperties().length > maxLength) {
            message = "The train would be too long for this station";
            return;
        }

        costs.addUnits(element.getProperties().buildCost);
        construction.addElement(element);
        message = "";
    }

    private void removeLast() {
        if (construction.getElements().isEmpty()) return;
        TrainElement element = construction.removeLastElement();
        costs.removeUnits(element.getProperties().buildCost);
        message = "";
    }

    private void confirm() {
        if (construction.getElements().stream().noneMatch(e -> e instanceof Locomotive)) {
            message = "Add a locomotive first";
            return;
        }

        game.doAfterGameTick(() -> {
            PlayerStatus player = game.playerStatus();
            player.money.subtract(costs);
            player.trains.add(construction);
            game.state().addEntity(construction);
            station.addTrain(construction);
        });

        game.ui().closeOverlay();
        game.ui().inspect(construction);
    }

    @Override
    public boolean isExpired() {
        return station.isDespawnedAt(game.timer().getTime());
    }
}
