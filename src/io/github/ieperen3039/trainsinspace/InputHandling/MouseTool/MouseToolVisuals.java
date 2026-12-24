package io.github.ieperen3039.trainsinspace.InputHandling.MouseTool;

import io.github.ieperen3039.trainsinspace.Core.Coloring;
import io.github.ieperen3039.trainsinspace.Entities.GameEntity;

import java.util.function.BooleanSupplier;

public abstract class MouseToolVisuals extends GameEntity {
    private final BooleanSupplier isToolActive;

    /** @param isToolActive the visuals are removed from the world when this returns false */
    public MouseToolVisuals(BooleanSupplier isToolActive) {
        this.isToolActive = isToolActive;
    }

    @Override
    public void setMarking(Coloring.Marking mark) {
    }

    @Override
    public void update() {
    }

    @Override
    public boolean isDespawnedAt(double gameTime) {
        return !isToolActive.getAsBoolean();
    }
}
