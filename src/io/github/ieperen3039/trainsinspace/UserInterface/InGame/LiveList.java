package io.github.ieperen3039.trainsinspace.UserInterface.InGame;

import io.github.ieperen3039.ngn.UserInterface.Components.SComponent;
import io.github.ieperen3039.ngn.UserInterface.Components.SComponentArea;
import io.github.ieperen3039.ngn.UserInterface.Components.SContainer;
import io.github.ieperen3039.ngn.UserInterface.Components.SFiller;
import io.github.ieperen3039.ngn.UserInterface.Components.SScrollableList;
import io.github.ieperen3039.ngn.UserInterface.Components.STextComponent;
import io.github.ieperen3039.trainsinspace.UserInterface.Main.MainMenu;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;

/**
 * A list of constant size that follows the contents of a changing collection, with a scrollbar if not all elements fit.
 * The rows are created anew whenever an element is added to or removed from the collection.
 * @param <T> the type of elements. These must not be null, and implement equals
 */
public class LiveList<T> extends SComponentArea {
    private final int nrOfRows;
    private final Function<T, SComponent> rowFactory;
    private List<T> elements = null;

    /**
     * @param minWidth   minimum width of this list in pixels, which must fit the rows and a scrollbar
     * @param nrOfRows   the number of rows that are visible at once
     * @param rowHeight  the height of the components created by the factory
     * @param rowFactory creates the component representing an element
     */
    public LiveList(int minWidth, int nrOfRows, int rowHeight, Function<T, SComponent> rowFactory) {
        // 75 is the minimum height of a scrollbar
        super(minWidth, Math.max(nrOfRows * rowHeight, 75));
        this.nrOfRows = nrOfRows;
        this.rowFactory = rowFactory;
        setGrowthPolicy(true, false);
    }

    /** updates the rows, if the given elements are different from the current elements */
    public synchronized void setElements(Collection<? extends T> newElements) {
        List<T> copy = List.copyOf(newElements);
        if (copy.equals(elements)) return;
        elements = copy;
        rebuild();
    }

    /** creates all rows again */
    public synchronized void rebuild() {
        if (elements == null) return;
        List<SComponent> rows = elements.stream().map(rowFactory).toList();

        // replace the entire list, as another thread may be using the old one
        if (rows.size() > nrOfRows) {
            show(new SScrollableList(nrOfRows, rows));

        } else {
            SContainer column = SContainer.column(rows.toArray(new SComponent[0]));
            if (rows.isEmpty()) column.add(new STextComponent("None", MainMenu.TEXT_PROPERTIES));
            column.add(SFiller.vertical());
            show(column);
        }
    }
}
