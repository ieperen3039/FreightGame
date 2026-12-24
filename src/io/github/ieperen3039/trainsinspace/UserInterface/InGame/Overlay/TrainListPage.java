package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Overlay;

import io.github.ieperen3039.ngn.UserInterface.Components.SActiveTextComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SButton;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.Components.SFiller;
import io.github.ieperen3039.ngn.UserInterface.Rendering.NGFont;
import io.github.ieperen3039.ngn.UserInterface.Rendering.SFrameLookAndFeel;
import io.github.ieperen3039.ngn.UserInterface.SComponentProperties;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Entities.Train;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.LiveList;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.UIPage;
import io.github.ieperen3039.trainsinspace.UserInterface.Main.MainMenu;

/**
 * An overview of all trains of the player
 * @author Geert van Ieperen created on 11-10-2020.
 */
public class TrainListPage extends UIPage {
    private static final int ROW_HEIGHT = 30;
    private static final int MAX_STATUS_CHARACTERS = 50;
    private static final SComponentProperties STATUS = new SComponentProperties(
            370, ROW_HEIGHT, true, false, NGFont.TextType.REGULAR, SFrameLookAndFeel.Alignment.LEFT_MIDDLE
    );
    private static final SComponentProperties SIZE = new SComponentProperties(
            90, ROW_HEIGHT, false, false, NGFont.TextType.REGULAR, SFrameLookAndFeel.Alignment.LEFT_MIDDLE
    );

    private final Game game;
    private final LiveList<Train> trains;

    public TrainListPage(Game game) {
        super("Trains");
        this.game = game;
        this.trains = new LiveList<>(650, 14, ROW_HEIGHT, this::getRow);
    }

    @Override
    protected SComponent createContent() {
        return SContainer.column(trains, SFiller.vertical());
    }

    private SComponent getRow(Train train) {
        return SContainer.row(
                new SButton(train.toString(), MainMenu.BUTTON_PROPERTIES_STATIC, () -> game.ui().inspect(train)),
                new SFiller(10, 0).setGrowthPolicy(false, false),
                new SActiveTextComponent(() -> train.getElements().size() + " units", SIZE),
                new SActiveTextComponent(train::getStatusString, STATUS).setMaximumCharacters(MAX_STATUS_CHARACTERS)
        );
    }

    @Override
    public void update() {
        trains.setElements(game.playerStatus().trains);
    }
}
