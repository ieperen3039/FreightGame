package io.github.ieperen3039.trainsinspace.UserInterface.InGame.Build;

import io.github.ieperen3039.ngn.DataStructures.Generic.Color4f;
import io.github.ieperen3039.ngn.InputHandling.MouseTools.MouseTarget;
import io.github.ieperen3039.ngn.InputHandling.MouseTools.MouseTool;
import io.github.ieperen3039.ngn.Rendering.MatrixStack.SGL;
import io.github.ieperen3039.ngn.Rendering.Shaders.ClickShader;
import io.github.ieperen3039.ngn.Tools.Logger;
import io.github.ieperen3039.ngn.Tools.TickTime;
import io.github.ieperen3039.ngn.UserInterface.Components.SToggleButton;
import io.github.ieperen3039.trainsinspace.Core.Coloring;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Entities.GameEntity;
import io.github.ieperen3039.trainsinspace.InputHandling.InputMapping;
import io.github.ieperen3039.trainsinspace.InputHandling.MouseTool.MouseTargetEntity;
import io.github.ieperen3039.trainsinspace.InputHandling.MouseTool.MouseTargetMap;
import io.github.ieperen3039.trainsinspace.InputHandling.MouseTool.MouseToolVisuals;
import io.github.ieperen3039.trainsinspace.Network.NetworkNode;
import io.github.ieperen3039.trainsinspace.Network.RailNode;
import io.github.ieperen3039.trainsinspace.Settings.Settings;
import io.github.ieperen3039.trainsinspace.Tracks.*;
import org.joml.Intersectionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.primitives.Rayf;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * @author Geert van Ieperen created on 16-12-2018.
 */
public class TrackBuilder implements MouseTool {
    private static final float ENDNODE_SELECTION_MARGIN = 0.5f;
    private final Game game;
    protected final Runnable deactivation;
    /** replaced when the player starts over, such that pending actions on the old one have no effect */
    private Drawing drawing;

    /** the latest requested ghost update that has not been executed yet, or null */
    private final AtomicReference<Runnable> pendingHover = new AtomicReference<>();
    /** only changed by the game loop, read by the render thread */
    private AtomicReference<List<TrackPiece>> ghostTracks = new AtomicReference<>(Collections.emptyList());
    // TODO UI option to change signal distance
    private float signalDistance = 10f;
    private Coloring.Marking mark = new Coloring.Marking();
    private Vector3f cursorPosition;
    private float cursorBaseHeight;
    private volatile boolean isActive = false;

    /**
     * this mousetool lets the player place a track by clicking on the map
     *
     * @param game   the game instance
     * @param type   the type of track to place
     * @param source button that activated this
     */
    public TrackBuilder(Game game, TrackType type, SToggleButton source) {
        this.game = game;
        this.deactivation = () -> source.setActive(false);
        this.drawing = new Drawing(type);
    }

    /** changes the type of track to place, and starts a new track */
    public void setType(TrackType type) {
        drawing = new Drawing(type);
        WorldActions.defer(game, this::clearGhosts);
    }

    @Override
    public HandleResult onPress(int button, MouseTarget target, int xSc, int ySc) {
        if (button == InputMapping.DeactivateMouseTool.getButton()) {
            return HandleResult.DEACTIVATE;
        }

        if (button != InputMapping.UseMouseTool.getButton()) return HandleResult.CONTINUE;

        WorldActions.defer(game, this::clearGhosts);

        Drawing current = drawing;
        float distance = signalDistance;

        if (target instanceof MouseTargetMap) {
            Vector3fc point = new Vector3f(cursorPosition);
            WorldActions.defer(game, () -> clickMap(current, point, distance));

            return HandleResult.CAPTURE;
        } else if (target instanceof MouseTargetEntity entity) {
            Logger.DEBUG.print("Clicked on entity " + entity.target());
            if (entity.target() instanceof TrackPiece trackPiece) {
                Rayf rayf = game.camera().unproject(xSc, ySc, game.getViewPort());
                Vector3f origin = new Vector3f(rayf.oX, rayf.oY, rayf.oZ);
                Vector3f direction = new Vector3f(rayf.dX, rayf.dY, rayf.dZ);
                boolean snapToNode = game.keyControl().isControlPressed();

                WorldActions.defer(game,
                        () -> clickTrack(current, trackPiece, origin, direction, snapToNode, distance)
                );
            }

            return HandleResult.CAPTURE;
        }

        return HandleResult.CONTINUE;
    }

    @Override
    public HandleResult onHover(MouseTarget target, int xDelta, int yDelta, float xSc, float ySc) {
        Settings settings = game.settings();

        if (target instanceof MouseTargetMap map) {
            if (game.keyControl().isShiftPressed()) {
                Rayf rayf = game.camera().unproject((int) xSc, (int) ySc, game.getViewPort());

                // find the elevation of the new point
                Vector3f endPoint = new Vector3f(rayf.dX, rayf.dY, rayf.dZ)
                        .mul(settings.Z_FAR - settings.Z_NEAR)
                        .add(rayf.oX, rayf.oY, rayf.oZ);
                Vector3f result = new Vector3f();

                Intersectionf.findClosestPointsLineSegments(
                        cursorPosition.x, cursorPosition.y, cursorBaseHeight,
                        cursorPosition.x, cursorPosition.y, cursorBaseHeight + 100,
                        rayf.oX, rayf.oY, rayf.oZ,
                        endPoint.x, endPoint.y, endPoint.z,
                        result, new Vector3f()
                );

//            Logger.WARN.print(cursorPosition, result);
                cursorPosition = result;

            } else {
                cursorPosition = new Vector3f(map.position()).add(0, 0, settings.TRACK_HEIGHT_ABOVE_GROUND);
                cursorBaseHeight = cursorPosition.z;
            }

            Drawing current = drawing;
            Vector3fc point = cursorPosition;
            deferHover(() -> showGhostTo(current, point));
            return HandleResult.STOP;

        } else if (target instanceof MouseTargetEntity entity) {
            if (entity.target() instanceof TrackPiece trackPiece) {
                Rayf rayf = game.camera().unproject((int) xSc, (int) ySc, game.getViewPort());
                Vector3f origin = new Vector3f(rayf.oX, rayf.oY, rayf.oZ);
                Vector3f direction = new Vector3f(rayf.dX, rayf.dY, rayf.dZ);
                boolean snapToNode = game.keyControl().isControlPressed();

                Drawing current = drawing;
                deferHover(() -> showGhostOnTrack(current, trackPiece, origin, direction, snapToNode));
            }
            return HandleResult.STOP;
        }

        return HandleResult.CONTINUE;
    }

    /** handles a click on the map. Must be executed by the game loop */
    private void clickMap(Drawing current, Vector3fc point, float distance) {
        if (current.forgetRemovedNode()) return;

        if (current.firstNode != null) {
            List<TrackPiece> tracks = RailTools.createNew(game, current.firstNode, point, distance);
            if (isValidTracks(current.type, tracks)) {
                assert !tracks.isEmpty();
                TrackPiece lastTrack = processTracksReturnLast(game, tracks);
                assert lastTrack != null;
                current.setFirstNode(lastTrack.getEndNode());
            }

        } else if (current.firstPosition != null) {
            List<TrackPiece> tracks = RailTools.createNew(
                    game, current.type, current.firstPosition, point, distance);
            if (isValidTracks(current.type, tracks)) {
                assert !tracks.isEmpty();
                // no validation, as this is a straight track piece
                TrackPiece lastTrack = processTracksReturnLast(game, tracks);
                assert lastTrack != null;
                current.setFirstNode(lastTrack.getEndNode());

                current.firstPosition = null;
            }

        } else {
            current.firstPosition = point;
        }
    }

    /** handles a click on a track. Must be executed by the game loop */
    private void clickTrack(
            Drawing current, TrackPiece trackPiece, Vector3fc origin, Vector3fc direction, boolean snapToNode,
            float distance
    ) {
        double gameTime = game.timer().getTime();
        // an earlier click may have removed or split the track
        if (trackPiece.isDespawnedAt(gameTime) || current.forgetRemovedNode()) return;
        // tracks of different types can not be connected
        if (current.firstNode != null && current.firstNode.getType() != trackPiece.getType()) return;

        boolean doContinueBuilding = true;
        float fraction = getFraction(trackPiece, origin, direction);
        RailNode targetNode = getIfParallel(origin, direction, trackPiece, fraction, game);

        if (targetNode == null) {
            doContinueBuilding = false;
            targetNode = getIfExisting(trackPiece, fraction, snapToNode);
        }

        if (targetNode == null) {
            targetNode = RailTools.createSplit(game, trackPiece, fraction, gameTime);
        }

        if (current.firstNode == null) {
            if (current.firstPosition != null) {
                List<TrackPiece> tracks = RailTools.createNew(game, targetNode, current.firstPosition, distance);

                if (isValidTracks(current.type, tracks)) {
                    processTracksReturnLast(game, tracks);
                    // we created this track from node to position - the inverse of what the player did
                    current.setFirstNode(tracks.get(0).getStartNode());
                    current.firstPosition = null;
                }

            } else {
                current.setFirstNode(targetNode);
            }

        } else if (current.firstNode != targetNode) {
            List<TrackPiece> connection =
                    RailTools.createConnection(game, current.firstNode, targetNode, distance, true);

            if (isValidTracks(current.type, connection)) {
                processTracksReturnLast(game, connection);
            }

            current.setFirstNode(doContinueBuilding ? targetNode : null);
        }
    }

    /**
     * executes the given ghost update on the game loop. If updates arrive faster than the game loop handles them, only
     * the latest is executed.
     */
    private void deferHover(Runnable ghostUpdate) {
        if (pendingHover.getAndSet(ghostUpdate) == null) {
            WorldActions.defer(game, () -> pendingHover.getAndSet(null).run());
        }
    }

    /** shows ghost tracks towards a point on the map. Must be executed by the game loop */
    private void showGhostTo(Drawing current, Vector3fc point) {
        // remake ghost tracks
        mark.invalidate();

        if (current.firstNode != null) {
            RailNode ghostNode = new RailNode(current.firstNode, current.ghostType);
            List<TrackPiece> tracks = RailTools.createNew(game, ghostNode, point, Float.POSITIVE_INFINITY);
            checkCollisions(tracks);
            swapGhostTracks(tracks);

        } else if (current.firstPosition != null) {
            Vector3f toNode = new Vector3f(point).sub(current.firstPosition);
            RailNode ghostNode = new RailNode(game, current.firstPosition, current.ghostType, toNode, null);
            StraightTrack track = new StraightTrack(game, current.ghostType, ghostNode, point, true);
            List<TrackPiece> tracks = Collections.singletonList(track);

            checkCollisions(tracks);
            swapGhostTracks(tracks);
        }
    }

    /** shows ghost tracks towards an existing track. Must be executed by the game loop */
    private void showGhostOnTrack(
            Drawing current, TrackPiece trackPiece, Vector3fc origin, Vector3fc direction, boolean snapToNode
    ) {
        if (trackPiece.isDespawnedAt(game.timer().getTime())) return;

        float fraction = getFraction(trackPiece, origin, direction);

        mark.invalidate();

        if (current.firstNode == null && current.firstPosition == null) {
            mark = new Coloring.Marking(Color4f.BLUE, Coloring.Priority.MOUSE_HOVER);

            if (fraction == 0 || fraction == 1) {
                RailNode node = (fraction == 0) ? trackPiece.getStartNode() : trackPiece.getEndNode();

                // TODO mark node itself
                for (NetworkNode.Direction entry : node.getNetworkNode().getAllEntries()) {
                    entry.trackPiece.setMarking(mark);
                }

            } else {
                trackPiece.setMarking(mark);
            }

        } else {
            RailNode ghostNodeTarget = getIfParallel(origin, direction, trackPiece, fraction, game);

            if (ghostNodeTarget == null) {
                ghostNodeTarget = getIfExisting(trackPiece, fraction, snapToNode);
                if (ghostNodeTarget == current.firstNode) return;
            }

            if (ghostNodeTarget == null) {
                Vector3f pos = trackPiece.getPositionFromFraction(fraction);
                Vector3f dir = trackPiece.getDirectionFromFraction(fraction);
                ghostNodeTarget = new RailNode(game, pos, current.ghostType, dir);

            } else {
                // make it a ghost type
                ghostNodeTarget = new RailNode(ghostNodeTarget, current.ghostType);
            }

            List<TrackPiece> tracks;
            if (current.firstPosition != null) {
                tracks = RailTools.createNew(game, ghostNodeTarget, current.firstPosition, Float.POSITIVE_INFINITY);

            } else { // (firstNode != null)
                RailNode ghostNodeFirst = new RailNode(current.firstNode, current.ghostType);
                tracks = RailTools.createConnection(
                        game, ghostNodeFirst, ghostNodeTarget, Float.POSITIVE_INFINITY, true);
            }

            checkCollisions(tracks);
            swapGhostTracks(tracks);
        }
    }

    private boolean isValidTracks(TrackType type, List<TrackPiece> tracks) {
        if (tracks.isEmpty()) return false;

//        if (checkCollisions(tracks)) return false;

        for (TrackPiece track : tracks) {
            if (track instanceof CircleTrack) {
                float radius = ((CircleTrack) track).getRadius();
                if (type.getMaximumSpeed(radius) == 0) {
                    return false;
                }
            }
        }
        return true;
    }

    protected boolean checkCollisions(List<TrackPiece> tracks) {
        mark.invalidate();
        mark = new Coloring.Marking(Color4f.RED, Coloring.Priority.MAXIMUM);
        boolean hasCollisions = false;

        for (TrackPiece track : tracks) {
            Collection<GameEntity> collisions = game.state().getCollisions(track);
            collisions.removeIf(other -> other instanceof TrackPiece && isAdjacent(track, (TrackPiece) other));

            if (!collisions.isEmpty()) {
                track.setMarking(mark);
                hasCollisions = true;

                for (GameEntity other : collisions) {
                    other.setMarking(mark);
                }
            }
        }

        return hasCollisions;
    }

    private static boolean isAdjacent(TrackPiece a, TrackPiece b) {
        Vector3fc aStart = a.getStartNode().getPosition();
        Vector3fc aEnd = a.getEndNode().getPosition();
        Vector3fc bStart = b.getStartNode().getPosition();
        Vector3fc bEnd = b.getEndNode().getPosition();
        return aStart.equals(bStart) || aStart.equals(bEnd) || aEnd.equals(bStart) || aEnd.equals(bEnd);
    }

    /**
     * adds connections between all track nodes, and adds all tracks to the game state. Adds a signal to all nodes
     * strictly between the tracks, and returns the last node.
     */
    private static TrackPiece processTracksReturnLast(Game game, List<TrackPiece> tracks) {
        if (tracks.isEmpty()) return null;

        int lastIndex = tracks.size() - 1;
        for (int i = 0; i < lastIndex; i++) {
            TrackPiece track = tracks.get(i);
            NetworkNode.addConnection(track);
            game.state().addEntity(track);
        }

        TrackPiece lastTrack = tracks.get(lastIndex);
        NetworkNode.addConnection(lastTrack);
        game.state().addEntity(lastTrack);

        return lastTrack;
    }

    private void clearGhosts() {
        mark.invalidate();
        swapGhostTracks(Collections.emptyList());
    }

    public void swapGhostTracks(List<TrackPiece> newGhostTracks) {
        double gameTime = game.timer().getTime();
        for (TrackPiece ghostTrack : ghostTracks.get()) {
            ghostTrack.despawn(gameTime);
        }
        ghostTracks.set(newGhostTracks);
    }

    @Override
    public void onActivate() {
        isActive = true;
        game.state().addEntity(new MouseToolVisuals(() -> isActive) {
            @Override
            public void draw(SGL gl, TickTime renderTime) {
                if (gl.getShader() instanceof ClickShader) return;

                for (TrackPiece ghostTrack : ghostTracks.get()) {
                    ghostTrack.draw(gl, renderTime);
                }
            }
        });
    }

    @Override
    public void onDeactivate() {
        isActive = false;
        WorldActions.defer(game, this::clearGhosts);
        deactivation.run();
    }

    @Override
    public String toString() {
        return "Track Builder (" + drawing.type + ")";
    }

    protected static float getFraction(TrackPiece trackPiece, Vector3fc origin, Vector3fc direction) {
        float fraction = trackPiece.getFractionOfClosest(origin, direction);
        if (fraction < 0) {
            fraction = 0;
        } else if (fraction > 1) {
            fraction = 1;
        }
        return fraction;
    }

    protected static RailNode getIfParallel(
            Vector3fc origin, Vector3fc direction, TrackPiece trackPiece, float fraction, Game game
    ) {
        Vector3f trackPoint = trackPiece.getPositionFromFraction(fraction);
        float t = (trackPoint.z - origin.z()) / direction.z();
        Vector3f rayPoint = new Vector3f(direction).mul(t).add(origin);
        float xyDistance = rayPoint.distance(trackPoint);

        if (xyDistance < game.settings().CLICK_BOX_WIDTH / 4) return null;

        Vector3f vecOut = new Vector3f(rayPoint).sub(trackPoint).normalize(game.settings().CLICK_BOX_WIDTH / 2);
        Vector3f nodePoint = vecOut.add(trackPoint);
        Vector3f trackDirection = trackPiece.getDirectionFromFraction(fraction);

        return new RailNode(game, nodePoint, trackPiece.getType(), trackDirection);
    }

    protected static RailNode getIfExisting(TrackPiece trackPiece, float fraction, boolean snapToNode) {
        if (snapToNode || trackPiece.isStatic()) {
            if (fraction < 0.5f) {
                return trackPiece.getStartNode();
            } else {
                return trackPiece.getEndNode();
            }
        } else if (fraction * trackPiece.getLength() < ENDNODE_SELECTION_MARGIN) {
            return trackPiece.getStartNode();

        } else if ((1 - fraction) * trackPiece.getLength() < ENDNODE_SELECTION_MARGIN) {
            return trackPiece.getEndNode();

        } else {
            return null;
        }
    }

    /** the track that the player is drawing. The mutable fields are only used by the game loop */
    private static class Drawing {
        private final TrackType type;
        private final TrackTypeGhost ghostType;
        private RailNode firstNode = null;
        private boolean isFirstNodeConnected = false;
        private Vector3fc firstPosition = null;

        private Drawing(TrackType type) {
            this.type = type;
            this.ghostType = new TrackTypeGhost(type);
        }

        private void setFirstNode(RailNode node) {
            firstNode = node;
            // a node parallel to an existing track is not yet connected to anything
            isFirstNodeConnected = node != null && !node.isUnconnected();
        }

        /** @return true iff the first node has been removed from the world, in which case it is forgotten */
        private boolean forgetRemovedNode() {
            if (!isFirstNodeConnected || !firstNode.isUnconnected()) return false;

            setFirstNode(null);
            return true;
        }
    }
}
