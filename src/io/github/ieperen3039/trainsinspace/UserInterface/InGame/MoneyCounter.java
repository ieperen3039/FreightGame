package io.github.ieperen3039.trainsinspace.UserInterface.InGame;

import io.github.ieperen3039.ngn.UserInterface.Components.SActiveTextComponent;
import io.github.ieperen3039.ngn.UserInterface.Rendering.SFrameLookAndFeel;
import io.github.ieperen3039.ngn.UserInterface.SComponentProperties;
import org.joml.Vector2ic;

import java.util.Locale;
import java.util.function.DoubleSupplier;

/** Shows an amount of money that gradually catches up with the real value, faster when the difference is larger. */
class MoneyCounter extends SActiveTextComponent {
    /** time in seconds in which the difference reduces to about a third */
    private static final double CATCH_UP_TIME = 0.5;
    /** minimum speed in dollars per second, such that the real value is reached eventually */
    private static final double MINIMUM_SPEED = 20;

    private final DoubleSupplier source;
    private final double[] shownValue;
    private long lastDrawTime = System.nanoTime();

    MoneyCounter(DoubleSupplier source, SComponentProperties properties) {
        this(source, new double[]{source.getAsDouble()}, properties);
    }

    private MoneyCounter(DoubleSupplier source, double[] shownValue, SComponentProperties properties) {
        super(() -> String.format(Locale.US, "$%,.0f", shownValue[0]), properties);
        this.source = source;
        this.shownValue = shownValue;
    }

    @Override
    public void draw(SFrameLookAndFeel design, Vector2ic screenPosition) {
        long now = System.nanoTime();
        shownValue[0] = approach(shownValue[0], source.getAsDouble(), (now - lastDrawTime) * 1e-9);
        lastDrawTime = now;
        super.draw(design, screenPosition);
    }

    /** @return the value to show after the given number of seconds, which never overshoots the target */
    static double approach(double current, double target, double seconds) {
        double difference = target - current;
        double step = Math.abs(difference) * (1 - Math.exp(-seconds / CATCH_UP_TIME));
        step = Math.max(step, MINIMUM_SPEED * seconds);
        if (step >= Math.abs(difference)) return target;
        return current + Math.copySign(step, difference);
    }
}
