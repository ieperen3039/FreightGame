package io.github.ieperen3039.trainsinspace.Network;

import io.github.ieperen3039.ngn.Tools.Vectors;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Tracks.TrackPiece;
import io.github.ieperen3039.trainsinspace.Tracks.TrackSupport;
import io.github.ieperen3039.trainsinspace.Tracks.TrackType;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.io.Serializable;
import java.util.List;

/**
 * A node that connects two track pieces together
 * @author Geert van Ieperen created on 16-12-2018.
 */
public class RailNode implements Serializable {
    /*
     * Representation Invariants
     * for all NetworkNodes n in aNodes {
     *      v := this.position to n.position
     *      (v dot this.direction) < 0
     * }
     * for all NetworkNodes n in bNodes {
     *      v := this.position to n.position
     *      (v dot this.direction) >= 0
     * }
     */
    private final Signal eolSignal;

    /** position of this node */
    private final Vector3fc position;
    /** direction of this node, normalized */
    private final Vector3fc direction;

    /** type of tracks that this node connects */
    private transient TrackType type;
    private final String typeName;
    private final NetworkNode networkNode;

    /** optional signal on this node */
    private SignalEntity signal = null;
    private TrackSupport supportPillar;

    public RailNode(Game game, Vector3fc nodePoint, TrackType type, Vector3fc direction) {
        this(game, nodePoint, type, direction, new NetworkNode());
    }

    public RailNode(
            Game game, Vector3fc nodePoint, TrackType type, Vector3fc direction, NetworkNode networkNode
    ) {
        this.position = new Vector3f(nodePoint);
        this.direction = new Vector3f(direction.x(), direction.y(), 0).normalize();
        this.type = type;
        this.typeName = type.toString();
        this.networkNode = networkNode;
        this.eolSignal = new Signal(this, true, false);
        this.supportPillar = new RailNodeSupport(game, type, position, direction);

//        supportPillar.setDespawnTrigger(t -> isUnconnected());
        game.state().addEntity(supportPillar);
    }

    public RailNode(RailNode source, TrackType newType) {
        this.position = source.position;
        this.direction = source.direction;
        this.type = newType;
        this.typeName = type.toString();
        this.networkNode = source.networkNode;
        this.signal = null;
        this.eolSignal = null;
        this.supportPillar = source.supportPillar;
    }

    public TrackType getType() {
        return type;
    }

    public Vector3fc getPosition() {
        return position;
    }

    /**
     * @return normalized direction. NetworkNode A-side is in this direction
     */
    public Vector3fc getDirection() {
        return direction;
    }

    /**
     * @return normalized direction d of this node, such that {@code point.sub(getPosition()).dot(d) > 0}
     */
    public Vector3fc getDirectionTo(Vector3fc point) {
        Vector3f thisToOther = new Vector3f(point).sub(position);
        boolean isSameDirection = thisToOther.dot(direction) > 0;
        return isSameDirection ? direction : direction.negate(thisToOther);
    }

    /**
     * @return if {@link #getNetworkNode()}{@link NetworkNode#isEnd() .isEnd()}, returns the direction vector in the
     * empty direction. If not an end, or if unconnected, return null
     */
    public Vector3fc getOpenDirection() {
        if (!networkNode.hasEntriesA()) {
            if (networkNode.hasEntriesB()) {
                return direction;
            } else {
                // disconnected on both sides
                return null;
            }
        } else {
            if (networkNode.hasEntriesB()) {
                return null;
            } else {
                return new Vector3f(direction).negate();
            }
        }
    }

    @Override
    public String toString() {
        return Vectors.toString(position);
    }

    public NetworkNode getNetworkNode() {
        return networkNode;
    }

    public boolean hasSignal() {
        return networkNode.isEnd() || signal != null;
    }

    public Signal getSignal() {
        return networkNode.isEnd() ? eolSignal : signal.getSignal();
    }

    /** places a signal on this node, or returns the signal that is already placed here */
    public Signal addSignal(Game game, boolean inNodeDirection) {
        if (signal != null) return signal.getSignal();

        this.signal = new SignalEntity(game, this, inNodeDirection, true);
        game.state().addEntity(signal);
        return signal.getSignal();
    }

    public void removeSignal(Game game) {
        if (signal == null) return;
        signal.despawn(game.timer().getTime());
        signal = null;
    }

    public List<NetworkNode.Direction> getEntriesFromDirection(Vector3fc nodeDirection) {
        boolean isInDirection = getDirection().dot(nodeDirection) > 0;
        return isInDirection ? networkNode.getEntriesA() : networkNode.getEntriesB();
    }

    public boolean isUnconnected() {
        if (networkNode == null) return true;
        return networkNode.getEntriesA().isEmpty() && networkNode.getEntriesB().isEmpty();
    }

    /**
     * returns whether this node is in the direction of the given track. Note that if you are on {@code track} and
     * approach this node in the direction of this node, {@code isInDirectionOf(track)} will return false.
     * @return true iff this node points in the direction of {@code track}.
     */
    public boolean isInDirectionOf(TrackPiece track) {
        assert track.getStartNode().equals(this) || track.getEndNode().equals(this);

        for (NetworkNode.Direction entry : networkNode.getEntriesA()) {
            if (entry.trackPiece.equals(track)) {
                return true;
            }
        }

        // assuming track is part of bDirection
        return false;
    }

    public void restore(Game game) {
        if (type == null) {
            type = game.objectTypes().getTrackByName(typeName);
        }
    }

    private class RailNodeSupport extends TrackSupport {
        public RailNodeSupport(Game game, TrackType type, Vector3fc position, Vector3fc direction) {
            super(game, type, position, direction);
        }

        @Override
        public boolean isDespawnedAt(double gameTime) {
            return RailNode.this.isUnconnected();
        }
    }
}
