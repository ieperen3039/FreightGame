package io.github.ieperen3039.trainsinspace.DataStructures;

import io.github.ieperen3039.ngn.DataStructures.Generic.Pair;
import io.github.ieperen3039.trainsinspace.Entities.Wagon;
import io.github.ieperen3039.trainsinspace.Freight.Cargo;
import io.github.ieperen3039.trainsinspace.Mods.CargoType;
import org.junit.Assert;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/** the ui reads cargo while the game loop changes it */
public class CargoConcurrencyTest {
    private static final long DURATION_MILLIS = 800;
    private static final int CHUNKS = 100;

    private final CargoType coal = new CargoType("coal", 1, 0);
    private final CargoType iron = new CargoType("iron", 1, 0);

    @Test
    public void readCollectionWhileChanging() throws InterruptedException {
        CargoCollection collection = new CargoCollection();

        hammer(
                () -> {
                    for (int i = 0; i < CHUNKS; i++) {
                        collection.add(new Cargo(coal, 2, 0, null));
                    }
                    collection.take(coal, CHUNKS + 1); // splits a chunk
                    collection.take(coal, CHUNKS - 1);
                },
                () -> {
                    collection.asMap();
                    collection.getAmountOf(coal);
                    Assert.assertTrue(collection.size() >= 0);
                    Assert.assertNotNull(collection.toString());
                    for (Cargo cargo : collection) {
                        Assert.assertNotNull(cargo);
                    }
                }
        );
    }

    @Test
    public void readWagonWhileChanging() throws InterruptedException {
        Wagon wagon = new Wagon(new Wagon.Properties(
                "wagon", 1, 1, 0, 1, null, List.of(), 0, 0, Map.of(coal, CHUNKS, iron, 2 * CHUNKS), 1
        ));

        hammer(
                () -> {
                    for (int i = 0; i < CHUNKS; i++) {
                        wagon.addContents(new Cargo(coal, 1, 0, null));
                    }
                    wagon.take(CHUNKS / 2);
                    wagon.takeAll();

                    for (int i = 0; i < CHUNKS; i++) {
                        wagon.addContents(new Cargo(iron, 2, 0, null));
                    }
                    wagon.takeAll();
                },
                () -> {
                    Pair<CargoType, Integer> contents = wagon.getContents();
                    // type and amount must belong together
                    if (contents.left() == coal) Assert.assertTrue(contents.right() <= CHUNKS);
                    if (contents.left() == iron) Assert.assertEquals(0, contents.right() % 2);
                    wagon.getCurrentCargoType();
                    for (Cargo cargo : wagon.getContentElements()) {
                        Assert.assertNotNull(cargo);
                    }
                }
        );
    }

    /** repeats both actions concurrently for a while, and fails if either of them throws */
    private static void hammer(Runnable write, Runnable read) throws InterruptedException {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        long end = System.currentTimeMillis() + DURATION_MILLIS;

        Thread[] threads = {repeat(write, end, failure), repeat(read, end, failure)};
        for (Thread thread : threads) thread.start();
        for (Thread thread : threads) thread.join();

        if (failure.get() != null) throw new AssertionError(failure.get());
    }

    private static Thread repeat(Runnable action, long end, AtomicReference<Throwable> failure) {
        return new Thread(() -> {
            try {
                while (failure.get() == null && System.currentTimeMillis() < end) {
                    action.run();
                }
            } catch (Throwable ex) {
                failure.compareAndSet(null, ex);
            }
        });
    }
}
