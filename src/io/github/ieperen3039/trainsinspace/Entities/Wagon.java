package io.github.ieperen3039.trainsinspace.Entities;

import io.github.ieperen3039.ngn.AssetHandling.Asset;
import io.github.ieperen3039.ngn.DataStructures.Generic.Color4f;
import io.github.ieperen3039.ngn.DataStructures.Generic.Pair;
import io.github.ieperen3039.ngn.Rendering.Material;
import io.github.ieperen3039.ngn.Rendering.MatrixStack.SGL;
import io.github.ieperen3039.ngn.Rendering.MeshLoading.Mesh;
import io.github.ieperen3039.ngn.Rendering.Shaders.MaterialShader;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.DataStructures.CargoCollection;
import io.github.ieperen3039.trainsinspace.Freight.Cargo;
import io.github.ieperen3039.trainsinspace.Mods.CargoType;
import org.joml.Quaternionfc;
import org.joml.Vector3fc;

import java.util.*;

/**
 * The contents are guarded by this wagon, as the ui reads them while the game is running.
 * @author Geert van Ieperen created on 20-5-2020.
 */
public class Wagon implements TrainElement {
    private transient Properties properties;
    private final String typeName;
    private Collection<Cargo> contents;
    private transient CargoType currentType = CargoType.NO_CARGO;

    public Wagon(Properties properties) {
        this.properties = properties;
        this.typeName = properties.name;
        this.contents = new ArrayList<>();
    }

    @Override
    public void draw(SGL gl, Vector3fc position, Quaternionfc rotation, int entityId, Color4f color) {
        MaterialShader.ifPresent(gl, mat -> mat.setMaterial(Material.METAL, color));

        gl.pushMatrix();
        {
            gl.translate(position);
            gl.rotate(rotation);

            Mesh mesh = getProperties().mesh.get();
            gl.render(mesh, entityId);
        }
        gl.popMatrix();
    }

    @Override
    public Properties getProperties() {
        return properties;
    }

    @Override
    public Map<CargoType, Integer> getCargoTypes() {
        return properties.capacity;
    }

    @Override
    public synchronized CargoType getCurrentCargoType() {
        if (contents.isEmpty()) return CargoType.NO_CARGO;
        return currentType;
    }

    private int getCargoAmount() {
        int totalContents = 0;
        for (Cargo cargo : contents) {
            totalContents += cargo.quantity();
        }
        return totalContents;
    }

    @Override
    public synchronized Pair<CargoType, Integer> getContents() {
        return new Pair<>(currentType, getCargoAmount());
    }

    @Override
    public synchronized Collection<Cargo> getContentElements() {
        return List.copyOf(contents);
    }

    @Override
    public synchronized Collection<Cargo> take(int amount) {
        return CargoCollection.remove(currentType, amount, contents);
    }

    @Override
    public synchronized Collection<Cargo> takeAll() {
        Collection<Cargo> returnValue = new ArrayList<>(contents);
        contents.clear();
        return returnValue;
    }

    @Override
    public synchronized void addContents(Cargo cargo) throws IllegalArgumentException {
        if (!properties.capacity.containsKey(cargo.getType())) {
            throw new IllegalArgumentException("Tried adding cargo of wrong type");
        }

        if (!contents.isEmpty() && !cargo.getType().equals(currentType)) {
            throw new IllegalArgumentException("Tried mixing cargo types");
        }

        int maximum = properties.capacity.get(cargo.getType());
        if (getCargoAmount() + cargo.quantity() > maximum) {
            throw new IllegalArgumentException("Tried adding more than capacity allows");
        }

        currentType = cargo.getType();
        contents.add(cargo);
    }

    @Override
    public int getStorableAmount(CargoType type) {
        return TrainElement.super.getStorableAmount(type);
    }

    @Override
    public double getLoadTime(Cargo cargo) {
        int maximum = properties.capacity.get(cargo.getType());
        return ((double) cargo.quantity() / maximum) * properties.loadingTime;
    }

    public void restore(Game game) {
        properties = game.objectTypes().getWagonByName(typeName);

        for (Cargo cargo : contents) {
            cargo.restore(game);
            currentType = cargo.getType();
        }
    }

    public void draw(
            SGL gl, Vector3fc position, Quaternionfc rotation, GameEntity trainEntity, Color4f color
    ) {
        MaterialShader.ifPresent(gl, mat -> {
            mat.setMaterial(Material.METAL, color);
        });

        gl.pushMatrix();
        {
            gl.translate(position);
            gl.rotate(rotation);

            Mesh mesh = getProperties().mesh.get();
            gl.render(mesh, trainEntity.entityId);
        }
        gl.popMatrix();
    }

    public static class Properties extends TrainElement.Properties {
        public final Map<CargoType, Integer> capacity;
        public final double loadingTime;

        public Properties(
                String name, float length, float mass, float linearResistance,
                float maxSpeed, Asset<Mesh> mesh, List<String> trackTypes, int buildCost, float maintenance,
                Map<CargoType, Integer> capacity, double loadingTime
        ) {
            super(name, length, mass, linearResistance, 0, maxSpeed, mesh, trackTypes, buildCost, maintenance);
            this.capacity = Collections.unmodifiableMap(capacity);
            this.loadingTime = loadingTime;
        }
    }
}
