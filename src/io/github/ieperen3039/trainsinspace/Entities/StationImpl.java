package io.github.ieperen3039.trainsinspace.Entities;

import io.github.ieperen3039.ngn.DataStructures.Generic.Color4f;
import io.github.ieperen3039.ngn.DataStructures.Generic.Pair;
import io.github.ieperen3039.ngn.DataStructures.Generic.PairList;
import io.github.ieperen3039.ngn.Rendering.Material;
import io.github.ieperen3039.ngn.Rendering.MatrixStack.SGL;
import io.github.ieperen3039.ngn.Rendering.Shaders.MaterialShader;
import io.github.ieperen3039.ngn.Rendering.Shapes.GenericShapes;
import io.github.ieperen3039.ngn.Rendering.Shapes.Shape;
import io.github.ieperen3039.ngn.Tools.TickTime;
import io.github.ieperen3039.trainsinspace.Core.Coloring;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.DataStructures.Valuta;
import io.github.ieperen3039.trainsinspace.Freight.Cargo;
import io.github.ieperen3039.trainsinspace.Mods.CargoType;
import io.github.ieperen3039.trainsinspace.Network.NetworkNode;
import io.github.ieperen3039.trainsinspace.Network.RailNode;
import io.github.ieperen3039.trainsinspace.Network.SpecialNetworkNode;
import io.github.ieperen3039.trainsinspace.Tracks.StraightTrack;
import io.github.ieperen3039.trainsinspace.Tracks.TrackPiece;
import io.github.ieperen3039.trainsinspace.Tracks.TrackType;
import org.joml.*;
import org.joml.Math;
import org.joml.primitives.AABBf;
import org.joml.primitives.AABBfc;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * A basic implementation of a station. There is likely no need for another station
 *
 * @author Geert van Ieperen created on 27-1-2019.
 */
public class StationImpl extends Storage implements Station {
    public static final float PLATFORM_SIZE = 1.2f;
    public static final float HEIGHT = 0.1f;
    public static final float HEIGHT_BELOW_STATION = 2f;
    public static final float FLYING_CUBE_SIZE = 0.4f;
    protected final Game game;

    private static int nr = 1; // TODO restore value after serialisation
    protected String stationName = "Station " + (nr++);

    private final float orientation;
    private final int numberOfPlatforms;
    private final float length;
    private final float realWidth;

    private final RailNode[] forwardConnections;
    private final RailNode[] backwardConnections;
    private final TrackPiece[] tracks;
    private final List<Pair<NetworkNode, Boolean>> nodes;
    // these lists are read by the ui while the game is running
    private final List<Industry> industries = new CopyOnWriteArrayList<>();
    // make sure only one of each type is added to this collection
    private final Set<CargoType> industryAcceptedCargo = new HashSet<>();
    private final AABBf hitbox;
    private final Coloring coloring = new Coloring(Color4f.WHITE);
    private final PairList<Shape, Matrix4fc> collisionShape = new PairList<>(1);
    private final List<Train> trains = new CopyOnWriteArrayList<>();

    /**
     * create a fixed station
     *
     * @param game              the game instance
     * @param numberOfPlatforms the number of platforms of this station
     * @param length            the length of each platform in meters
     * @param type              the type of track on the station
     * @param position          the position of the middle of the station
     * @param orientation       the horizontal angle of placement in radians from (1, 0, 0) counterclockwise
     * @param spawnTime         time where this entity spawns
     */
    public StationImpl(
            Game game, int numberOfPlatforms, int length, TrackType type, Vector3fc position, float orientation,
            double spawnTime
    ) {
        super(position, spawnTime);
        assert numberOfPlatforms > 0 : "created station with " + numberOfPlatforms + " platforms";
        this.game = game;
        this.numberOfPlatforms = numberOfPlatforms;
        this.length = length;
        this.realWidth = numberOfPlatforms * PLATFORM_SIZE;
        this.orientation = orientation;
        this.nodes = new ArrayList<>(numberOfPlatforms * 2);

        float trackHeight = HEIGHT + 0.1f;

        Vector3fc forward = new Vector3f(Math.cos(orientation), Math.sin(orientation), 0).normalize(length / 2f);
        Vector3fc toRight = new Vector3f(Math.sin(orientation), -Math.cos(orientation), 0).normalize(realWidth / 2f);
        Vector3fc AToB = new Vector3f(forward).normalize();
        Vector3fc BToA = new Vector3f(AToB).negate();

        forwardConnections = new RailNode[numberOfPlatforms];
        backwardConnections = new RailNode[numberOfPlatforms];
        tracks = new TrackPiece[numberOfPlatforms];

        // create nodes
        if (numberOfPlatforms > 1) {
            Vector3fc rightSkip = new Vector3f(toRight).normalize(PLATFORM_SIZE);

            Vector3f rightMiddle = new Vector3f(position)
                    .sub(toRight)
                    .add(rightSkip.x() / 2, rightSkip.y() / 2, trackHeight);

            Vector3f aPos = new Vector3f(rightMiddle).sub(forward);
            Vector3f bPos = rightMiddle.add(forward);

            for (int i = 0; i < numberOfPlatforms; i++) {
                createNodes(type, AToB, BToA, aPos, bPos, i);

                bPos.add(rightSkip);
                aPos.add(rightSkip);
            }

        } else { // simplified version of above
            Vector3f bPos = new Vector3f(position).add(forward).add(0, 0, trackHeight);
            Vector3f aPos = new Vector3f(position).sub(forward).add(0, 0, trackHeight);

            createNodes(type, AToB, BToA, aPos, bPos, 0);
        }

        // create tracks
        for (int i = 0; i < numberOfPlatforms; i++) {
            RailNode A = forwardConnections[i];
            RailNode B = backwardConnections[i];

            TrackPiece trackConnection = new StraightTrack(game, type, A, B, false);
            NetworkNode.addConnection(trackConnection);
            game.state().addEntity(trackConnection);
            tracks[i] = trackConnection;
        }

        hitbox = new AABBf();
        Vector3f point = new Vector3f();
        hitbox.union(point.set(position).add(forward).add(toRight));
        hitbox.union(point.set(position).add(forward).sub(toRight));
        hitbox.union(point.set(position).sub(forward).add(toRight));
        hitbox.union(point.set(position).sub(forward).sub(toRight));
        hitbox.minZ = position.z() - HEIGHT_BELOW_STATION;
        hitbox.maxZ = position.z() + HEIGHT;

        Matrix4f transformation = new Matrix4f();
        transformation.translate(getPosition());
        transformation.rotateZ(orientation);

        transformation.scale(length / 2f, realWidth / 2, HEIGHT); // half below ground
        collisionShape.add(GenericShapes.CUBE, transformation);

        recalculateNearbyIndustries();
    }

    private void createNodes(TrackType type, Vector3fc AToB, Vector3fc BToA, Vector3f aPos, Vector3f bPos, int index) {
        assert AToB.lengthSquared() > 0 : AToB;
        assert BToA.lengthSquared() > 0 : BToA;

        // both nodes have direction to inside the station
        SpecialNetworkNode ANode = new SpecialNetworkNode(this);
        forwardConnections[index] = new RailNode(game, aPos, type, AToB, ANode);
        nodes.add(new Pair<>(ANode, false));

        SpecialNetworkNode BNode = new SpecialNetworkNode(this);
        backwardConnections[index] = new RailNode(game, bPos, type, BToA, BNode);
        nodes.add(new Pair<>(BNode, false));
    }

    @Override
    public void update() {
    }

    @Override
    public void draw(SGL gl, TickTime renderTime) {
        gl.pushMatrix();
        {
            gl.translate(getPosition());
            gl.rotateXYZ(0, 0, orientation);

            MaterialShader.ifPresent(gl, m -> m.setMaterial(Material.ROUGH, Color4f.YELLOW));
            gl.pushMatrix();
            {
                gl.translate(0, 0, 2);
                gl.scale(FLYING_CUBE_SIZE, FLYING_CUBE_SIZE, FLYING_CUBE_SIZE);
                gl.render(GenericShapes.CUBE, entityId);
            }
            gl.popMatrix();

            Color4f color = coloring.getColor();
            // most of the station below the platform is hidden in the ground
            Color4f platformColor = coloring.isMarked() ? color : Color4f.GREY;
            MaterialShader.ifPresent(gl, m -> m.setMaterial(Material.ROUGH, platformColor));
            gl.scale(length / 2, realWidth / 2, HEIGHT / 2);
            gl.render(GenericShapes.CUBE, entityId);

            gl.translate(0, 0, -1f);
            gl.scale(1, 1, HEIGHT_BELOW_STATION / HEIGHT);
            gl.translate(0, 0, -1f);
            MaterialShader.ifPresent(gl, m -> m.setMaterial(Material.ROUGH, color));
            gl.render(GenericShapes.CUBE, entityId);
        }
        gl.popMatrix();
    }

    @Override
    public UpdateFrequency getUpdateFrequency() {
        return UpdateFrequency.NEVER;
    }

    @Override
    public String toString() {
        return stationName;
    }

    public void setMarking(Coloring.Marking mark) {
        coloring.addMark(mark);
    }

    public float getLength() {
        return length;
    }

    public int getNumberOfPlatforms() {
        return numberOfPlatforms;
    }

    @Override
    public List<Pair<NetworkNode, Boolean>> getNodes() {
        return nodes;
    }

    @Override
    public List<TrackPiece> getTracks() {
        return List.of(tracks);
    }

    public List<RailNode> getNodesOfDirection(Vector3fc direction) {
        Vector3f stationDirection = new Vector3f(Math.cos(orientation), Math.sin(orientation), 0);
        if (stationDirection.dot(direction) > 0) {
            return List.of(forwardConnections);

        } else {
            return List.of(backwardConnections);
        }
    }

    @Override
    public Map<CargoType, Integer> getAvailableCargo() {
        Map<CargoType, Integer> available = getContents().asMap();
        for (Industry industry : industries) {
            industry.getContents().addToMap(available);
        }
        return available;
    }

    @Override
    public boolean load(Train train, CargoType cargoType, int amount, boolean oldFirst) {
        assert amount > 0;
        int remainder = loadThis(train, cargoType, amount);

        if (remainder == 0) return true;

        for (Industry industry : industries) {
            remainder = industry.loadThis(train, cargoType, remainder);
            if (remainder == 0) return true;
        }

        return false;
    }

    public void recalculateNearbyIndustries() {
        industries.clear();
        industries.addAll(Industry.getNearbyIndustries(game, getPosition(), game.settings().STATION_RANGE));
        industryAcceptedCargo.clear();

        for (Industry industry : industries) {
            Collection<CargoType> acceptedCargo = industry.getAcceptedCargo();
            industryAcceptedCargo.addAll(acceptedCargo);
        }
    }

    @Override
    public Collection<CargoType> getAcceptedCargo() {
        return industryAcceptedCargo;
    }

    @Override
    public Valuta sell(Cargo cargo) {
        double now = game.timer().getTime();
        Valuta sellValue = cargo.value(now, this);
        // TODO effect of cargo on industries
        return sellValue;
    }

    @Override
    public void addTrain(Train train) {
        this.trains.add(train);
    }

    /** @return the trains that were bought or stored at this station */
    public List<Train> getTrains() {
        return Collections.unmodifiableList(trains);
    }

    /** @return all industries in range of this station */
    public List<Industry> getIndustries() {
        return Collections.unmodifiableList(industries);
    }

    @Override
    public AABBfc getHitbox() {
        return hitbox;
    }

    @Override
    public PairList<Shape, Matrix4fc> getConvexCollisionShapes() {
        return collisionShape;
    }

    @Override
    public void forEachCorner(Consumer<Vector3fc> action) {
        Station.forEachCorner(getPosition(), length, orientation, realWidth, action);
    }
}
