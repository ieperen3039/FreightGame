package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Build;

import io.github.ieperen3039.ngn.UserInterface.Components.SActiveTextComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SButton;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.Components.STextComponent;
import io.github.ieperen3039.ngn.UserInterface.LayoutManagers.ListLayoutManager;
import io.github.ieperen3039.ngn.UserInterface.Rendering.NGFont;
import io.github.ieperen3039.ngn.UserInterface.Rendering.SFrameLookAndFeel;
import io.github.ieperen3039.ngn.UserInterface.SComponentProperties;
import io.github.ieperen3039.trainsinspace.UserInterface.Main.MainMenu;

import java.util.function.IntConsumer;

/** a labeled number with buttons to change it by one */
class Stepper extends SContainer.GhostContainer {
    private static final SComponentProperties LABEL = new SComponentProperties(
            90, 30, false, false, NGFont.TextType.REGULAR, SFrameLookAndFeel.Alignment.LEFT_MIDDLE
    );
    private static final SComponentProperties VALUE = new SComponentProperties(
            30, 30, false, false, NGFont.TextType.EMPHASIS, SFrameLookAndFeel.Alignment.CENTER_MIDDLE
    );

    private final int minimum;
    private final int maximum;
    private final IntConsumer listener;
    private volatile int value;

    Stepper(String label, int minimum, int maximum, int initial, IntConsumer listener) {
        super(new ListLayoutManager(true));
        this.minimum = minimum;
        this.maximum = maximum;
        this.value = initial;
        this.listener = listener;

        add(new STextComponent(label, LABEL));
        add(new SButton("-", MainMenu.SQUARE_BUTTON_PROPS, () -> change(-1)));
        add(new SActiveTextComponent(() -> String.valueOf(value), VALUE));
        add(new SButton("+", MainMenu.SQUARE_BUTTON_PROPS, () -> change(1)));
        setGrowthPolicy(false, false);
    }

    private void change(int difference) {
        int newValue = Math.max(minimum, Math.min(maximum, value + difference));
        if (newValue == value) return;
        value = newValue;
        listener.accept(newValue);
    }
}
