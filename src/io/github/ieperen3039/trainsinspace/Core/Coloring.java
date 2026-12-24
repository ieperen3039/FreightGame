package io.github.ieperen3039.trainsinspace.Core;

import io.github.ieperen3039.ngn.DataStructures.Generic.Color4f;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * @author Geert van Ieperen created on 3-9-2020.
 */
public class Coloring implements Serializable {
    private final List<Marking> markings = new ArrayList<>(4);

    public enum Priority {
        MAXIMUM, MOUSE_HOVER, SELECTED, OCCUPIED_TRACK, MINIMUM
    }

    public Coloring(Color4f baseColor) {
        markings.add(new Marking(baseColor, Priority.MINIMUM));
    }

    public synchronized void addMark(Marking mark) {
        markings.add(mark);
        markings.sort(Comparator.comparing(m -> m.priority));
    }

    public Marking addMark(Color4f color, Priority priority) {
        Marking newMark = new Marking(color, priority);
        addMark(newMark);
        return newMark;
    }

    public synchronized void removeMark(Priority priority) {
        if (priority == Priority.MINIMUM) {
            throw new IllegalArgumentException("Priority to remove can not be " + Priority.MINIMUM);
        }

        markings.removeIf(c -> c.priority == priority);
    }

    public synchronized Color4f getColor() {
        markings.removeIf(c -> !c.isValid());
        return markings.get(0).color;
    }

    /** @return true if any marking overrides the base color */
    public synchronized boolean isMarked() {
        markings.removeIf(c -> !c.isValid());
        return markings.get(0).priority != Priority.MINIMUM;
    }

    /** markings that originate from the ui have no meaning after loading a saved game */
    @Serial
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        markings.removeIf(m -> m.priority == Priority.MOUSE_HOVER || m.priority == Priority.SELECTED);
    }

    public static class Marking implements Serializable {
        public final Color4f color;
        public final Priority priority;
        private boolean isValid = true;

        public Marking(Color4f color, Priority priority) {
            this.color = color;
            this.priority = priority;
        }

        public Marking() {
            this.priority = Priority.MINIMUM;
            color = Color4f.WHITE;
            isValid = false;
        }

        public boolean isValid() {
            return isValid;
        }

        public void invalidate() {
            isValid = false;
        }
    }
}
