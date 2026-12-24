package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Inspector;

import io.github.ieperen3039.ngn.UserInterface.Components.SButton;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.Components.SFiller;
import io.github.ieperen3039.ngn.UserInterface.Components.SToggleButton;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Network.Signal;
import io.github.ieperen3039.trainsinspace.Network.SignalEntity;

/** direction settings of a signal */
public class SignalPage extends EntityPage {
    private final Signal signal;

    public SignalPage(Game game, SignalEntity entity) {
        super(game, entity);
        this.signal = entity.getSignal();
    }

    @Override
    protected SComponent createContent() {
        return SContainer.column(
                new SToggleButton("Allow opposite traffic", BUTTON, signal.allowsOppositeTraffic(),
                        allow -> game.doAfterGameTick(() -> signal.allowOppositeTraffic(allow))
                ),
                new SButton("Reverse direction", BUTTON, () -> game.doAfterGameTick(signal::revert)),
                SFiller.vertical()
        );
    }

    @Override
    public String getSummary() {
        return signal.allowsOppositeTraffic() ? "Two-way traffic" : "One-way traffic";
    }
}
