package io.github.ieperen3039.trainsinspace.UserInterface.InGame;

import io.github.ieperen3039.ngn.AssetHandling.Asset;
import io.github.ieperen3039.ngn.Tools.Logger;
import io.github.ieperen3039.ngn.UserInterface.Components.*;
import io.github.ieperen3039.ngn.UserInterface.LayoutManagers.SingleElementLayout;
import io.github.ieperen3039.ngn.UserInterface.Rendering.NGFont;
import io.github.ieperen3039.ngn.UserInterface.Rendering.SFrameLookAndFeel;
import io.github.ieperen3039.ngn.UserInterface.SComponentProperties;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Core.TrainGame;
import io.github.ieperen3039.trainsinspace.Entities.GameEntity;
import io.github.ieperen3039.trainsinspace.Network.NetworkNode;
import io.github.ieperen3039.trainsinspace.Network.RailNode;
import io.github.ieperen3039.trainsinspace.Tracks.TrackPiece;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.Build.BuildRail;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.Inspector.EntityPage;
import io.github.ieperen3039.trainsinspace.UserInterface.InGame.Overlay.TrainListPage;
import io.github.ieperen3039.trainsinspace.UserInterface.Main.MenuFunctions;
import org.joml.Vector2ic;
import org.lwjgl.glfw.GLFW;

import java.util.stream.Stream;

import static io.github.ieperen3039.trainsinspace.UserInterface.Main.MainMenu.*;

/**
 * The in-game ui, consisting of a number of fixed regions around the world view.
 * <pre>
 * +---------------------------------+
 * | top bar                         |
 * +------+----------------+---------+
 * | rail | overlay (over  | inspec- |
 * |      | the world)     | tor     |
 * |      +----------------+         |
 * |      | tool options   |         |
 * +------+----------------+---------+
 * </pre>
 * The size of each region is constant, such that the ui never jumps around. Pages must be designed to fit these sizes,
 * and together the regions fit in a window of 1280 x 720.
 * @author Geert van Ieperen created on 2-9-2020.
 */
public class TrainGameUI extends SContainer.GhostContainer implements GameUI {
    private static final int TOOL_OPTIONS_HEIGHT = 60;
    private static final int INSPECTOR_WIDTH = 320;
    private static final int INSPECTOR_HEIGHT = 500;
    private static final int OVERLAY_WIDTH = 700;
    private static final int OVERLAY_HEIGHT = 540;

    private static final SComponentProperties MONEY_TEXT_PROPERTIES = new SComponentProperties(
            200, 30, false, false, NGFont.TextType.TITLE, SFrameLookAndFeel.Alignment.LEFT_MIDDLE
    );
    private static final SComponentProperties RAIL_BUTTON_PROPERTIES = new SComponentProperties(110, 44, true, false);
    private static final String DEFAULT_HINT = "Click on a train, station or signal to inspect it";

    private final Game game;
    private final InspectorRegion inspector = new InspectorRegion(INSPECTOR_WIDTH, INSPECTOR_HEIGHT);
    private final PageRegion overlay = new PageRegion(OVERLAY_WIDTH, OVERLAY_HEIGHT, true);
    private final SComponentArea toolOptions = new SComponentArea(OVERLAY_WIDTH, TOOL_OPTIONS_HEIGHT);

    private boolean escapeWasPressed = false;

    public TrainGameUI(Game game, MenuFunctions dispatch) {
        super(new SingleElementLayout());
        this.game = game;

        toolOptions.setGrowthPolicy(true, false);
        showToolOptions(null);

        add(SContainer.column(
                getTopBar(game, dispatch),
                SContainer.row(
                        getRail(game),
                        SContainer.column(overlay, toolOptions),
                        SContainer.column(inspector.getPinArea(), inspector)
                )
        ));
    }

    private SContainer getTopBar(Game game, MenuFunctions dispatch) {
        return new DockPanel(SContainer.row(
                new MoneyCounter(() -> game.playerStatus().money.getDollars(), MONEY_TEXT_PROPERTIES),
                SFiller.horizontal(),
                new SButton("Menu", BUTTON_PROPERTIES_STATIC,
                        () -> game.gui().addFrameCenter(getOptionsMenu(game, dispatch), game.window())
                )
        ));
    }

    private SContainer getRail(Game game) {
        return new DockPanel(SContainer.column(
                new BuildRail(game, this),
                SFiller.vertical(),
                new SButton("Overview", RAIL_BUTTON_PROPERTIES, () -> showOverlay(new TrainListPage(game)))
        )).setGrowthPolicy(false, true);
    }

    @Override
    public void inspect(GameEntity entity) {
        EntityPage page = EntityPage.of(game, entity);
        if (page != null) inspector.setPage(page);
    }

    @Override
    public void pushInspector(UIPage page) {
        inspector.pushPage(page);
    }

    @Override
    public final void showToolOptions(SComponent options) {
        SComponent content = options == null ? new STextComponent(DEFAULT_HINT, TEXT_PROPERTIES) : options;
        toolOptions.show(new DockPanel(content));
    }

    @Override
    public void showOverlay(UIPage page) {
        overlay.setPage(page);
    }

    @Override
    public void closeOverlay() {
        overlay.closeAll();
    }

    @Override
    public void draw(SFrameLookAndFeel design, Vector2ic screenPosition) {
        // drawing happens on the main thread, the only thread that is allowed to query keys
        boolean escapeIsPressed = game.window().isKeyPressed(GLFW.GLFW_KEY_ESCAPE);
        if (escapeIsPressed && !escapeWasPressed) {
            if (overlay.isEmpty()) {
                inspector.closeAll();
            } else {
                overlay.closeAll();
            }
        }
        escapeWasPressed = escapeIsPressed;

        super.draw(design, screenPosition);
    }

    private SFrame getOptionsMenu(Game game, MenuFunctions dispatch) {
        SContainer options = SContainer.column(
                new SButton("Save Game", BUTTON_PROPERTIES_STRETCH, () -> dispatch.saveGame(TrainGame.SAVE_FILE)),
                new SButton("Exit", BUTTON_PROPERTIES_STRETCH, dispatch::stopGame)
        );
        if (Logger.getLoggingLevel() == Logger.DEBUG) {
            options.add(new SFiller(0, 20).setGrowthPolicy(false, false));
            options.add(getDebugOptions(game, dispatch));
        }
        return new SFrame("Options", options);
    }

    /** tools for development, only available when running with -debug */
    private static SContainer getDebugOptions(Game game, MenuFunctions dispatch) {
        return SContainer.column(
                new SToggleButton(
                        "Show CollisionBox", BUTTON_PROPERTIES_STRETCH, dispatch::setRenderCollisionBoxes
                ),

                new SButton("Dump Network", // find any networknode, and print getNetworkAsString
                        BUTTON_PROPERTIES_STRETCH,
                        () -> game.state().entities().stream()
                                .filter(e -> e instanceof TrackPiece)
                                .map(e -> (TrackPiece) e)
                                .filter(e -> !e.isDespawnedAt(game.timer().getTime()))
                                .map(TrackPiece::getStartNode)
                                .map(RailNode::getNetworkNode)
                                .filter(NetworkNode::isNetworkCritical)
                                .findAny()
                                .ifPresentOrElse(
                                        n -> Logger.INFO.print(NetworkNode.getNetworkAsString(n)),
                                        () -> Logger.INFO.print("No network present")
                                )
                ),

                new SButton("Check Network", // checks the NetworkNodes of all track pieces,
                        BUTTON_PROPERTIES_STRETCH,
                        () -> game.state().entities().stream()
                                .filter(e -> e instanceof TrackPiece)
                                .map(e -> (TrackPiece) e)
                                .filter(e -> !e.isDespawnedAt(game.timer().getTime()))
                                .peek(t -> {
                                    if (!t.isValid()) {
                                        throw new IllegalStateException(String.valueOf(t));
                                    }
                                })
                                .flatMap(t -> Stream.of(t.getStartNode(), t.getEndNode()))
                                .distinct()
                                .map(RailNode::getNetworkNode)
                                .forEach(NetworkNode::check)
                ),

                new SButton(
                        "Reload Assets", BUTTON_PROPERTIES_STRETCH, () -> game.executeOnRenderThread(Asset::dropAll)
                ),
                new SButton(
                        "Dump Assets", BUTTON_PROPERTIES_STRETCH, () -> Asset.forEachActive(Logger.DEBUG::print)
                )
        );
    }
}
