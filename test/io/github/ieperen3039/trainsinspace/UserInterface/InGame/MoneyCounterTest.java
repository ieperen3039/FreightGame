package io.github.ieperen3039.trainsinspace.UserInterface.InGame;

import org.junit.Assert;
import org.junit.Test;

public class MoneyCounterTest {
    private static final double FRAME = 1.0 / 60;

    @Test
    public void reachesTargetWithoutOvershoot() {
        for (double target : new double[]{0, 1010, 1_000_000, -500}) {
            double value = 1000;
            int frames = 0;
            while (value != target) {
                double next = MoneyCounter.approach(value, target, FRAME);
                Assert.assertTrue("moves away from target", Math.abs(target - next) < Math.abs(target - value));
                Assert.assertTrue("overshoots", Math.signum(target - next) * Math.signum(target - value) >= 0);
                value = next;
                Assert.assertTrue("takes too long", ++frames < 10 * 60);
            }
        }
    }

    @Test
    public void largerDifferenceIsFaster() {
        double small = MoneyCounter.approach(0, 1000, FRAME);
        double large = MoneyCounter.approach(0, 10_000, FRAME);
        Assert.assertTrue(large > small);
    }

    @Test
    public void staysAtTarget() {
        Assert.assertEquals(100, MoneyCounter.approach(100, 100, FRAME), 0);
    }
}
