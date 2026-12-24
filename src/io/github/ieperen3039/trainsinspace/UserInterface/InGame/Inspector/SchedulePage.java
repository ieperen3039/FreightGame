package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Inspector;

import io.github.ieperen3039.ngn.InputHandling.MouseTools.MouseTool;
import io.github.ieperen3039.ngn.UserInterface.Components.SButton;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.Components.SFiller;
import io.github.ieperen3039.ngn.UserInterface.Components.STextComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SToggleButton;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Entities.GameEntity;
import io.github.ieperen3039.trainsinspace.Entities.Train;
import io.github.ieperen3039.trainsinspace.InputHandling.MouseTool.EntityActionTool;
import io.github.ieperen3039.trainsinspace.Network.NetworkPosition;
import io.github.ieperen3039.trainsinspace.Network.Schedule;
import io.github.ieperen3039.trainsinspace.Network.ScheduleElement;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.LiveList;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.UIPage;
import io.github.ieperen3039.trainsinspace.UserInterface.Main.MainMenu;

import java.util.ArrayList;
import java.util.List;

/** allows changing the stations that a train visits */
public class SchedulePage extends UIPage {
    private static final String ADD_HINT = "Click on a station to add it to the schedule. Right-click to cancel";

    private final Game game;
    private final Train train;
    private final Schedule schedule;
    private final LiveList<Schedule.Node> stops;
    private volatile Schedule.Node selectedNode = null;
    private volatile MouseTool addTool = null;

    public SchedulePage(Game game, Train train) {
        super(train + " schedule");
        this.game = game;
        this.train = train;
        this.schedule = train.getSchedule();
        this.stops = new LiveList<>(
                EntityPage.CONTENT_WIDTH, 10, EntityPage.ROW_HEIGHT, this::getRow
        );
    }

    @Override
    protected SComponent createContent() {
        return SContainer.column(
                stops,
                SFiller.vertical(),
                SContainer.row(
                        new SButton("Add station", EntityPage.BUTTON, this::activateAddTool),
                        new SButton("Remove stop", EntityPage.BUTTON, this::removeSelected)
                )
        );
    }

    private SComponent getRow(Schedule.Node node) {
        return new SToggleButton(node.element.toString(), EntityPage.BUTTON, node == selectedNode, isActive -> {
            selectedNode = isActive ? node : null;
            stops.rebuild();
        });
    }

    @Override
    public void update() {
        List<Schedule.Node> nodes = new ArrayList<>();
        schedule.nodes().forEach(nodes::add);
        stops.setElements(nodes);
    }

    /** removes the selected stop, or the last one if none is selected */
    private void removeSelected() {
        Schedule.Node node = selectedNode;
        selectedNode = null;
        game.doAfterGameTick(() -> {
            if (schedule.isEmpty()) return;
            schedule.removeNode(node == null ? schedule.getPreviousNode(schedule.getFirstNode()) : node);
        });
    }

    private void activateAddTool() {
        addTool = new EntityActionTool(
                entity -> EntityPage.getSubject(game, entity) instanceof NetworkPosition, this::addStop
        ) {
            @Override
            public void onDeactivate() {
                addTool = null;
                game.ui().showToolOptions(null);
            }
        };
        game.inputHandling().setMouseTool(addTool);
        game.ui().showToolOptions(new STextComponent(ADD_HINT, MainMenu.TEXT_PROPERTIES));
    }

    /** adds the entity after the selected stop, or at the end if none is selected */
    private void addStop(GameEntity entity) {
        NetworkPosition target = (NetworkPosition) EntityPage.getSubject(game, entity);
        Schedule.Node node = selectedNode;
        game.doAfterGameTick(() -> schedule.addAfter(node, new ScheduleElement(target)));
    }

    @Override
    public void onClose() {
        MouseTool tool = addTool;
        if (tool != null && game.inputHandling().getMouseTool() == tool) {
            game.inputHandling().setMouseTool(null);
        }
    }

    @Override
    public boolean isExpired() {
        return train.isDespawnedAt(game.timer().getTime());
    }
}
