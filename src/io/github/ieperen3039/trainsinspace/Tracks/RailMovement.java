package io.github.ieperen3039.trainsinspace.Tracks;

import io.github.ieperen3039.ngn.DataStructures.Generic.AveragingQueue;
import io.github.ieperen3039.ngn.DataStructures.Generic.BlockingTimedArrayQueue;
import io.github.ieperen3039.ngn.DataStructures.Generic.Pair;
import io.github.ieperen3039.ngn.DataStructures.Interpolation.FloatInterpolator;
import io.github.ieperen3039.ngn.DataStructures.Interpolation.LongInterpolator;
import io.github.ieperen3039.ngn.Tools.Logger;
import io.github.ieperen3039.ngn.Tools.Toolbox;
import io.github.ieperen3039.ngn.Tools.Vectors;
import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.Entities.Train;
import io.github.ieperen3039.trainsinspace.Network.*;
import io.github.ieperen3039.trainsinspace.Tools.NetworkPathFinder;
import org.joml.Math;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.Serializable;
import java.util.*;
import java.util.function.BooleanSupplier;

import static io.github.ieperen3039.trainsinspace.Network.Signal.Direction.AGAINST_DIRECTION;
import static io.github.ieperen3039.trainsinspace.Network.Signal.Direction.IN_DIRECTION;

/**
 * A
 * @author Geert van Ieperen created on 6-5-2020.
 */
public class RailMovement implements Schedule.UpdateListener {
    private static final float DELTA_TIME = 1f / 128f;
    private static final int METERS_TO_MILLIS = 1000;
    private static final float SPEED_RESOLUTION = 1 / (DELTA_TIME * METERS_TO_MILLIS);
    public static final int SCAN_BUFFER_MILLIS = 10;
    private static final double SIGNAL_PATHING_TIMEOUT = 1.0 / 8;
    /** when searching for the track before a given track, allows for rounding of the distances */
    private static final int TRACK_SEARCH_MARGIN_MILLIS = 5;
    private static final int STOP_TARGET_SNAP_DISTANCE_MILLIS = 10;

    private static final Conditional ALWAYS = () -> true;

    private final Train controller;

    private float speed; // real train speed in direction of facing in meters, ignoring SPEED_RESOLUTION
    private double updateTime;

    private final Deque<TrackPiece> reservedPath = new ArrayDeque<>();
    private final PriorityQueue<SpeedTarget> futureSpeedTargets = new PriorityQueue<>();
    private final List<SpeedTarget> activeSpeedTargets = new ArrayList<>();

    private long currentTotalMillis; // (millis = 1000 * the real distance) : data type is adequate for almost a lightyear distance
    private final Game game;
    private TrackPiece currentTrack; // track the train is on
    private boolean isPositiveDirection; // whether the train faces in positive direction on currentTrack
    private long trackEndDistanceMillis;

    private boolean doStop = true;
    private boolean doReverse = false;

    private RailNode scanEndNode; // track that is scanned latest
    private long scanTrackEndMillis; // total distance to the end of scanTrack
    private boolean scanIsInPathDirection; // TODO can we use NetworkPosition#getNodes()?
    private boolean scanIsAhead = false;
    private double signalPathTimeout = Double.NEGATIVE_INFINITY;
    private SpeedTarget endOfTrackBrakeTarget;

    private float maxSpeed = 0;

    /** maps time to total distance millimeters */
    private final LongInterpolator totalMillimeters;
    /** maps total distance millimeters to track-local distance */
    private final FloatInterpolator totalToLocalDistance;
    /** maps total distance millimeters to tracks, includes currentTrack */
    private final BlockingTimedArrayQueue<Pair<TrackPiece, Boolean>> tracks;

    private float r1 = 1;
    private float r2 = 1;
    private float maxForce = 1;
    private float invMass = 1;
    private float breakForce = 1;

    private long trainLengthMillis = 0;
    private float trainMaxSpeed = 0;

    private AveragingQueue accelerationAverage = new AveragingQueue((int) (0.1f / DELTA_TIME));

    /**
     * Creates a rail movement system starting at the given startpiece, owned by the given controller. If {@code
     * isPositiveDirection}, the movement is initially towards the endNode of the startpiece
     */
    public RailMovement(
            Game game, Train controller, double spawnTime, TrackPiece startPiece, boolean isPositiveDirection
    ) {
        this.game = game;
        this.currentTrack = startPiece;
        this.controller = controller;

        this.currentTotalMillis = 0;
        this.totalMillimeters = new LongInterpolator(0, 0L, spawnTime);
        long trackStartDistanceMillis = (long) (-1 * startPiece.getLength() * METERS_TO_MILLIS * 1);
        this.trackEndDistanceMillis = (long) (trackStartDistanceMillis + startPiece.getLength() * METERS_TO_MILLIS);

        if (isPositiveDirection) {
            this.totalToLocalDistance = new FloatInterpolator(
                    0,
                    0f, trackStartDistanceMillis,
                    startPiece.getLength(), trackEndDistanceMillis
            );
            this.scanEndNode = startPiece.getEndNode();

        } else {
            this.totalToLocalDistance = new FloatInterpolator(
                    0,
                    startPiece.getLength(), trackStartDistanceMillis,
                    0f, trackEndDistanceMillis
            );
            this.scanEndNode = startPiece.getStartNode();
        }

        this.tracks = new BlockingTimedArrayQueue<>(0);
        tracks.add(new Pair<>(startPiece, isPositiveDirection), trackStartDistanceMillis);

        this.updateTime = spawnTime;
        this.isPositiveDirection = isPositiveDirection;
        this.speed = 0;

        // the path is only reserved when the train starts moving
        this.scanTrackEndMillis = trackEndDistanceMillis;
        this.scanIsInPathDirection = !scanEndNode.isInDirectionOf(startPiece);
    }

    /**
     * sets the parameters describing the speed change of this train
     * @param TE            tractive effort: force applied by the train
     * @param mass          mass of the object
     * @param R1            linear resistance factor
     * @param R2            quadratic resistance factor
     * @param breakForce    force added to the TE when breaking
     * @param trainLength   length of the train in meters
     * @param trainMaxSpeed speed limit of the train in m/s
     */
    public synchronized void setProperties(
            float TE, float mass, float R1, float R2, float breakForce, float trainLength, float trainMaxSpeed
    ) {
        this.maxForce = TE;
        this.invMass = 1f / mass;
        this.r1 = R1;
        this.r2 = R2;
        this.breakForce = breakForce;
        this.trainLengthMillis = (long) (trainLength * METERS_TO_MILLIS);
        this.trainMaxSpeed = trainMaxSpeed;
    }

    public void update() {
        double gametime = game.timer().getTime();
        update(gametime);
    }

    public void reverse() {
        doReverse = true;
    }

    public void stop() {
        doStop = true;
    }

    public void start() {
        doStop = false;
        doReverse = false;
    }

    public synchronized void update(double gameTime) {
        float speed = this.speed;

        while (updateTime < gameTime) {
            float accelerationFraction;
            long previousTotalMillis = currentTotalMillis; // before snapping to a stop

            if (speed == 0) { // case: the train is stopped
                if (isStopping()) {
                    if (doReverse) {
                        executeReversal();
                        doReverse = false;
                        previousTotalMillis = currentTotalMillis;
                    }

                    if (doStop) {
                        accelerationFraction = 0;

                    } else {
                        accelerationFraction = 1;
                    }

                } else {
                    futureSpeedTargets.removeIf(SpeedTarget::isInvalid);

                    if (futureSpeedTargets.isEmpty()) {
                        accelerationFraction = 1;

                    } else {
                        // shortcut for checking whether we should stay stopped
                        SpeedTarget nextSpeedTarget = futureSpeedTargets.peek();
                        if (shouldSnapStopped(nextSpeedTarget)) {
                            currentTotalMillis = nextSpeedTarget.startMillis; // snap
                            accelerationFraction = 0;

                        } else {
                            accelerationFraction = 1;
                        }
                    }
                }

            } else if (isStopping()) { // case: the train should stop
                accelerationFraction = -1;

            } else { // search for the next speed target
                // first remove all non-applicable speed targets
                futureSpeedTargets.removeIf(SpeedTarget::isInvalid);
                activeSpeedTargets.removeIf(t -> t.isInvalid() || t.endMillis < currentTotalMillis - trainLengthMillis);

                // move speed targets that have passed to active
                float trainEndMillis = currentTotalMillis - trainLengthMillis;
                futureSpeedTargets.removeIf(t -> {
                    if (t.startMillis >= currentTotalMillis) return false; // still ahead
                    if (t.speed > 0 && t.endMillis > trainEndMillis) activeSpeedTargets.add(t);
                    return true; // passed: drop from future
                });

                SpeedTarget nextSpeedTarget = futureSpeedTargets.peek(); // null if none ahead
                boolean shouldStop = false;
                if (nextSpeedTarget != null && shouldSnapStopped(nextSpeedTarget)) {
                    currentTotalMillis = nextSpeedTarget.startMillis; // snap
                    shouldStop = true;
                }

                if (shouldStop) {
                    accelerationFraction = 0;
                    if (speed > 1) Logger.ASSERT.print(speed, nextSpeedTarget);
                    speed = 0;

                } else {
                    // calculate maximum speed
                    float maxSpeed = trainMaxSpeed;
                    for (SpeedTarget active : activeSpeedTargets) {
                        if (active.speed < maxSpeed) {
                            maxSpeed = active.speed;
                        }
                    }
                    this.maxSpeed = maxSpeed;

                    if (speed > maxSpeed) {
                        speed = maxSpeed;
                        accelerationFraction = 0;

                    } else {
                        accelerationFraction = 1;
                    }

                    // calculate whether the next speed target requires breaking
                    if (nextSpeedTarget != null) {
                        if (doRequireBreaking(speed, nextSpeedTarget.speed, nextSpeedTarget.startMillis)) {
                            accelerationFraction = -1;
                        }
                    }
                }
            }

            // update speed
            float resistance = (speed * r1) + (speed * speed * r2);
            if (accelerationFraction < 0) {
                speed += (breakForce + maxForce + resistance) * invMass * DELTA_TIME * accelerationFraction;

            } else if (accelerationFraction > 0 || maxForce < resistance) { // maxForce < resistance => train can't pull
                speed += (maxForce - resistance) * invMass * DELTA_TIME * accelerationFraction;
            }

            if (speed < 0) speed = 0;

            accelerationAverage.add(accelerationFraction);

            // track our tail was on the previous tick (+1 to include equal)
            TrackPiece prePiece = getTrackAtDistance(previousTotalMillis - trainLengthMillis + 1).left();

            // update position
            // s = vt + at^2 // movement in meters
            int movementMillis = (int) Math.ceil(speed * DELTA_TIME * METERS_TO_MILLIS);
            currentTotalMillis += movementMillis;
            totalMillimeters.add(currentTotalMillis, updateTime);


            // track our tail is now. when leaving a track, free it
            TrackPiece postPiece = getTrackAtDistance(currentTotalMillis - trainLengthMillis + 1).left();
            if (prePiece != postPiece) {
                prePiece.setOccupied(false);
            }

            if (!doStop && updateTime > signalPathTimeout) {
                if (!scanIsAhead) { // <- this line took longer than it should
                    // look ahead the projected best-effort stop distance
                    long scanTargetMillis =
                            currentTotalMillis + getBreakDistanceMillis(speed, 0) + movementMillis + SCAN_BUFFER_MILLIS;

                    while (scanTargetMillis > scanTrackEndMillis) {
                        if (!scanEndNode.hasSignal()) {
                            boolean isFree = initPath();
                            if (!isFree) {
                                waitAtScanEnd(scanTargetMillis);
                                break;
                            }
                            if (!scanEndNode.hasSignal()) {
                                if (speed == 0) executeReversal();
                                signalPathTimeout = updateTime + SIGNAL_PATHING_TIMEOUT;
                                break;
                            }
                        }
                        assert scanEndNode.hasSignal();

                        // reserve the next part of the plan
                        Signal signal = scanEndNode.getSignal();
                        Deque<TrackPiece> path = signal.reservePath(
                                scanIsInPathDirection ? IN_DIRECTION : AGAINST_DIRECTION,
                                controller::getTarget
                        );

                        if (path.isEmpty()) {
                            waitAtScanEnd(scanTargetMillis);
                            break;

                        } else {

                            for (TrackPiece track : path) {
                                appendToPath(track);
                            }

                            scanIsInPathDirection = !scanEndNode.isInDirectionOf(path.getLast());
                        }
                    }
                }
            }

            // case: train leaves current track
            while (currentTotalMillis > trackEndDistanceMillis) {
                TrackPiece trackPiece = reservedPath.poll();

                if (trackPiece == null) { // no new tracks are planned
                    Logger.ASSERT.print("Hit end of track", speed);
                    currentTotalMillis = trackEndDistanceMillis;
                    speed = 0; // full stop
                    break;
                }

                RailNode node = isPositiveDirection ? currentTrack.getEndNode() : currentTrack.getStartNode();
                boolean positiveDirection = node.equals(trackPiece.getStartNode());

                commitTrack(trackPiece, positiveDirection);
            }

            // loop end update
            updateTime += DELTA_TIME;
            this.speed = speed;
        }

        discardUpTo(gameTime - 10, 10_000);
    }

    /** stop at the end of the planned path, and retry planning after a timeout */
    private void waitAtScanEnd(long scanTargetMillis) {
        signalPathTimeout = updateTime + SIGNAL_PATHING_TIMEOUT;

        if (endOfTrackBrakeTarget == null || endOfTrackBrakeTarget.isInvalid()) {
            endOfTrackBrakeTarget = new SpeedTarget(
                    scanTrackEndMillis, scanTrackEndMillis,
                    0f, () -> scanTrackEndMillis < scanTargetMillis
            );
            futureSpeedTargets.add(endOfTrackBrakeTarget);
        }
    }

    /** returns true iff we should stop, and we are within snapping distance of this target */
    private boolean shouldSnapStopped(SpeedTarget nextSpeedTarget) {
        return nextSpeedTarget.speed == 0 && currentTotalMillis > nextSpeedTarget.startMillis - STOP_TARGET_SNAP_DISTANCE_MILLIS;
    }

    private boolean doRequireBreaking(float currentSpeed, float targetSpeed, long targetMillis) {
        if (currentSpeed < targetSpeed) return false;

        // calculate distance required vs distance available
        int distanceToTarget = (int) (targetMillis - currentTotalMillis);
        int distanceToTargetNextTick = distanceToTarget - (int) (currentSpeed * DELTA_TIME * METERS_TO_MILLIS);
        int breakDistance = getBreakDistanceMillis(currentSpeed, targetSpeed);

        // only break when necessary
        return (distanceToTargetNextTick < breakDistance);
    }

    private synchronized void executeReversal() {
        isPositiveDirection = !isPositiveDirection;

        // distance from start of track to currentTotalMillis
        long passedDistance = (long) (currentTrack.getLength() * METERS_TO_MILLIS - (trackEndDistanceMillis - currentTotalMillis));
        trackEndDistanceMillis = currentTotalMillis + passedDistance;
        double startDistanceMillis = currentTotalMillis - passedDistance;

        float localDistance = totalToLocalDistance.getInterpolated(currentTotalMillis);
        totalToLocalDistance.add(localDistance, currentTotalMillis); // overrides later elements
        totalToLocalDistance.add(isPositiveDirection ? currentTrack.getLength() : 0f, trackEndDistanceMillis);

        tracks.add(new Pair<>(currentTrack, isPositiveDirection), currentTotalMillis);

        currentTotalMillis += trainLengthMillis;
        activeSpeedTargets.clear();
        clearPath();

        double searchFromMillis = startDistanceMillis;
        while (currentTotalMillis > trackEndDistanceMillis) {
            Pair<TrackPiece, Boolean> previous = tracks.getPrevious(searchFromMillis - TRACK_SEARCH_MARGIN_MILLIS);
            if (previous == null || previous.left() == currentTrack || !previous.left().isConnectedTo(currentTrack)) {
                // the train is longer than the track that it has travelled since it was placed
                currentTotalMillis = trackEndDistanceMillis;
                break;
            }

            TrackPiece track = previous.left();
            long lengthMillis = (long) (track.getLength() * METERS_TO_MILLIS);

            commitTrack(track, !previous.right());

            long trackStart = trackEndDistanceMillis - (long) (track.getLength() * METERS_TO_MILLIS);
            futureSpeedTargets.add(new SpeedTarget(trackStart, trackEndDistanceMillis, track.getMaximumSpeed()));

            searchFromMillis -= lengthMillis; // move to the start of the track we just mirrored
        }

        initPath();
    }

    /**
     * extends the reservedPath to the next signal, or to the target if there is no signal before it. If any track on the
     * way is occupied, then nothing is reserved.
     * @return false iff the way is occupied
     */
    private boolean initPath() {
        TrackPiece lastTrack = reservedPath.peekLast();
        if (lastTrack == null) {
            lastTrack = currentTrack;
            scanEndNode = isPositiveDirection ? currentTrack.getEndNode() : currentTrack.getStartNode();
            scanTrackEndMillis = trackEndDistanceMillis;
            // we may already be at the target, for instance when spawning
            checkForTarget(lastTrack);
        }

        NetworkPosition target = controller.getTarget(0);
        NetworkPathFinder.Path path = null; // lazy init
        Set<TrackPiece> extension = new LinkedHashSet<>();
        RailNode node = scanEndNode;

        while (!node.hasSignal()) {
            NetworkNode networkNode = node.getNetworkNode();
            List<NetworkNode.Direction> next = networkNode.getNext(lastTrack);
            // null if the track has been removed or split while we were on it
            if (next == null || next.isEmpty()) break;

            TrackPiece nextTrack = null;

            if (next.size() == 1 && !networkNode.isNetworkCritical()) { // straight w/o signal
                nextTrack = next.get(0).trackPiece;

            } else if (target == null) {
                int randIndex = Toolbox.random.nextInt(next.size());
                nextTrack = next.get(randIndex).trackPiece;

            } else {
                // we have to accept all network-critical nodes in path
                // hence even if it is straight, we have to do path finding.
                if (path == null) {
                    path = new NetworkPathFinder(lastTrack, networkNode, target).call();
                    if (path == null) break;
                }

                if (path.isEmpty()) {
                    // This node belongs to the target. If we are leaving the target here, then we wait for the next target
                    if (target.containsNode(lastTrack, networkNode)) break;
                    // otherwise, we have yet to enter it
                    nextTrack = next.get(0).trackPiece;

                } else {
                    NetworkNode targetNode = path.remove();

                    for (NetworkNode.Direction entry : next) {
                        if (targetNode.equals(entry.network)) {
                            nextTrack = entry.trackPiece;
                            break;
                        }
                    }
                }
            }

            // nothing found, or a loop without signals
            if (nextTrack == null || nextTrack == currentTrack) break;
            if (reservedPath.contains(nextTrack) || extension.contains(nextTrack)) break;

            if (nextTrack.isOccupied()) return false;

            extension.add(nextTrack);
            node = nextTrack.getNot(node);
            lastTrack = nextTrack;
        }

        for (TrackPiece track : extension) {
            track.setOccupied(true);
            appendToPath(track);
        }

        scanIsInPathDirection = !scanEndNode.isInDirectionOf(lastTrack);
        return true;
    }

    /** Adds the given track piece to the path that this movement is going to traverse. */
    private void appendToPath(TrackPiece nextTrack) {
        assert nextTrack != null;
        reservedPath.add(nextTrack);

        long newScanTrackEndMillis = scanTrackEndMillis + (long) (nextTrack.getLength() * METERS_TO_MILLIS);
        futureSpeedTargets.add(new SpeedTarget(scanTrackEndMillis, newScanTrackEndMillis, nextTrack.getMaximumSpeed()));

        scanEndNode = nextTrack.getNot(scanEndNode);
        scanTrackEndMillis = newScanTrackEndMillis;

        checkForTarget(nextTrack);
    }

    /** makes the train stop at the scanEndNode, if that is where the train should go to */
    private void checkForTarget(TrackPiece scanTrack) {
        NetworkPosition target = controller.getTarget(scanIsAhead ? 1 : 0);
        if (target != null && target.containsNode(scanTrack, scanEndNode.getNetworkNode())) {
            scanIsAhead = true;

            SpeedTarget speedTarget = new SpeedTarget(
                    scanTrackEndMillis, scanTrackEndMillis, 0,
                    () -> controller.shouldWaitFor(target)
            );
            futureSpeedTargets.add(speedTarget);
        }
    }

    /** Sets the given track piece as being traversed. assuming to be in the given direction */
    private void commitTrack(TrackPiece next, boolean positiveDirection) {
        this.isPositiveDirection = positiveDirection;
        this.currentTrack = next;

        float trackLength = next.getLength();
        long trackStartDistanceMillis = trackEndDistanceMillis;
        // add as long: a float loses precision after a few kilometers
        trackEndDistanceMillis = trackStartDistanceMillis + (long) (trackLength * METERS_TO_MILLIS);
        tracks.add(new Pair<>(next, positiveDirection), trackStartDistanceMillis);

        RailNode newNode;
        if (positiveDirection) {
            totalToLocalDistance.add(0f, trackStartDistanceMillis);
            totalToLocalDistance.add(trackLength, trackEndDistanceMillis);
            newNode = next.getStartNode();

        } else {
            totalToLocalDistance.add(trackLength, trackStartDistanceMillis);
            totalToLocalDistance.add(0f, trackEndDistanceMillis);
            newNode = next.getEndNode();
        }

        controller.onArrival(next, newNode);
    }

    @Override
    public synchronized void onScheduleUpdate(NetworkPosition element) {
        scanIsAhead = false;

        if (speed == 0) {
            TrackPiece lastTrack = reservedPath.isEmpty() ? currentTrack : reservedPath.peekLast();
            TrackPiece track = lastTrack;
            RailNode node = scanEndNode;

            // if the train is halfway an empty track (e.g. upon spawning),
            // search from the next switch like the pathfinder requires
            while (!node.getNetworkNode().isNetworkCritical()) {
                List<NetworkNode.Direction> next = node.getNetworkNode().getNext(track);

                // the track has been removed or split while we were on it, or this is a loop without switches
                if (next == null || next.isEmpty() || next.get(0).trackPiece == lastTrack) {
                    Logger.ERROR.print("No path found to next schedule element");
                    return;
                }

                track = next.get(0).trackPiece;
                node = track.getNot(node);
            }

            NetworkNode searchNode = node.getNetworkNode();
            boolean isInNodeDirection = !node.isInDirectionOf(track);

            // compute both directions to find the direction to start
            NetworkPathFinder inDirection = new NetworkPathFinder(searchNode, isInNodeDirection, element);
            NetworkPathFinder.Path pathInDirection = inDirection.call();

            NetworkPathFinder againstDirection = new NetworkPathFinder(searchNode, !isInNodeDirection, element);
            NetworkPathFinder.Path pathAgainstDirection = againstDirection.call();

            boolean inSameDirection;
            if (pathInDirection == null && pathAgainstDirection == null) {
                Logger.ERROR.print("No path found to next schedule element");
                return;
            }
            else if (pathInDirection == null) {
                inSameDirection = false;

            } else if (pathAgainstDirection == null) {
                inSameDirection = true;

            } else {
                inSameDirection = pathInDirection.getPathLength() <= pathAgainstDirection.getPathLength();
            }

            if (!inSameDirection) executeReversal();
        }
    }

    public synchronized void setPosition(double time, TrackPiece startPiece, boolean inPositiveDirection) {
        // distance from start of track to currentTotalMillis
        trackEndDistanceMillis = currentTotalMillis;

        float localDistance = totalToLocalDistance.getInterpolated(currentTotalMillis);
        totalToLocalDistance.add(localDistance, currentTotalMillis); // overrides later elements

        activeSpeedTargets.clear();
        clearPath();
        commitTrack(startPiece, inPositiveDirection);
        startPiece.setOccupied(true);

        currentTotalMillis += trainLengthMillis;
        updateTime = time;
        initPath();
    }

    public synchronized void clearPath() {
        for (TrackPiece piece : reservedPath) {
            piece.setOccupied(false);
        }
        reservedPath.clear();
        futureSpeedTargets.clear();
        endOfTrackBrakeTarget = null;
        scanIsAhead = false;
    }

    /** frees all tracks that are reserved by or below the train. To be called when the train is removed */
    public synchronized void freeTracks() {
        clearPath();
        currentTrack.setOccupied(false);

        long tailMillis = currentTotalMillis - trainLengthMillis;
        long trackStartMillis = trackEndDistanceMillis - (long) (currentTrack.getLength() * METERS_TO_MILLIS);
        TrackPiece track = currentTrack;

        while (trackStartMillis > tailMillis) {
            Pair<TrackPiece, Boolean> previous = tracks.getPrevious(trackStartMillis - TRACK_SEARCH_MARGIN_MILLIS);
            if (previous == null || previous.left() == track || !previous.left().isConnectedTo(track)) return;

            track = previous.left();
            track.setOccupied(false);
            trackStartMillis -= (long) (track.getLength() * METERS_TO_MILLIS);
        }
    }

    private int getBreakDistanceMillis(float currentSpeed, float targetSpeed) {
        if (targetSpeed > currentSpeed) return 0;
        // dv = -1 * (breakForce + maxForce + (v * r1) + (v * v * r2)) * 1/mass;

        // linear solution: ignore resistances
        // a = dv = -1 * (breakForce + maxForce) * 1/mass;
        // https://www.johannes-strommer.com/english/formulas/velocity-acceleration-time-distance/
        // s = (v*v - u*u) / 2a
        float a = -(breakForce + maxForce) * invMass;
        float stopDistance = (targetSpeed * targetSpeed - currentSpeed * currentSpeed) / (2 * a);
        return (int) (stopDistance * METERS_TO_MILLIS);
    }

    /**
     * @return actual speed in meters per second
     */
    public float getSpeed() {
        return speed;
    }

    public float getMaxSpeed() {
        return maxSpeed;
    }

    /** doStop || doReverse */
    public boolean isStopping() {
        return doStop || doReverse;
    }

    public AveragingQueue getAccelerationAverage() {
        return accelerationAverage;
    }

    public Pair<TrackPiece, Boolean> getTracksAt(double timeStamp) {
        return getTrackAtDistance(totalMillimeters.getInterpolated(timeStamp));
    }

    /** @return the track on the given total distance, or the first known track if we have not been there */
    private Pair<TrackPiece, Boolean> getTrackAtDistance(double totalMillis) {
        Pair<TrackPiece, Boolean> track = tracks.getPrevious(totalMillis);
        return track == null ? tracks.getNext(Double.NEGATIVE_INFINITY) : track;
    }

    private float getFractionOnTrack(TrackPiece track, double totalMillis) {
        float fraction = totalToLocalDistance.getInterpolated(totalMillis) / track.getLength();
        // a part of the train may stick out of the track that it was placed on
        return Math.max(0, Math.min(1, fraction));
    }

    /**
     * @return the interpolated position on the given time
     */
    public Vector3f getPosition(double time) {
        return getPosition(time, 0);
    }

    /**
     * Computes the position on the given time, and adds the given displacement to that position. The result is a
     * position exactly {@code displacement} further. This does not update the movement: time should not be later than
     * the last update.
     * @return the interpolated position on the given time
     */
    public Vector3f getPosition(double time, float displacement) {
        double totalMillis = totalMillimeters.getInterpolated(time) + displacement * METERS_TO_MILLIS;
        TrackPiece track = getTrackAtDistance(totalMillis).left();
        return track.getPositionFromFraction(getFractionOnTrack(track, totalMillis));
    }

    /**
     * @return the interpolated direction of movement (derivative of position) on the given time
     */
    public Vector3f getDirection(double time) {
        return getDirection(time, 0);
    }

    /**
     * @return the interpolated direction of movement (derivative of position) on the given time
     */
    public Vector3f getDirection(double time, float displacement) {
        double distanceMillis = totalMillimeters.getInterpolated(time) + displacement * METERS_TO_MILLIS;
        Pair<TrackPiece, Boolean> activeTrack = getTrackAtDistance(distanceMillis);
        TrackPiece track = activeTrack.left();
        Vector3f directionOfTrack = track.getDirectionFromFraction(getFractionOnTrack(track, distanceMillis));

        Boolean isPositive = activeTrack.right();
        if (!isPositive) directionOfTrack.negate();
        directionOfTrack.normalize();

        return directionOfTrack;
    }

    public Quaternionf getRotation(double time) {
        return getRotation(time, 0);
    }

    public Quaternionf getRotation(double time, float displacement) {
        Vector3f direction = getDirection(time, displacement);
        return Vectors.xTo(direction);
    }

    public void discardUpTo(double time, float maxOffset) {
        long interpolated = totalMillimeters.getInterpolated(time);
        long minimumMillis = (currentTotalMillis - (long) (maxOffset * METERS_TO_MILLIS));
        long distance = java.lang.Math.min(interpolated, minimumMillis);
        double totalMillimetersMinimum = totalToLocalDistance.timeOfPrevious(distance - trainLengthMillis);
        distance = (long) totalMillimetersMinimum;

        totalMillimeters.removeUntil(time);
        totalToLocalDistance.removeUntil(distance);
        tracks.removeUntil(distance);
    }

    public boolean hasPath() {
        return !(reservedPath.isEmpty() && scanTrackEndMillis >= trackEndDistanceMillis);
    }

    private class SpeedTarget implements Comparable<SpeedTarget>, Serializable {
        public final long startMillis;
        public final long endMillis;
        public final float speed;
        private final Conditional condition;

        public SpeedTarget(long startMillis, long endMillis, float speed) {
            this(startMillis, endMillis, speed, ALWAYS);
        }

        public SpeedTarget(
                long startMillis, long endMillis, float speed, Conditional condition
        ) {
            this.startMillis = startMillis;
            this.endMillis = endMillis;
            this.speed = speed;
            this.condition = condition;
        }

        public boolean isInvalid() {
            return !condition.getAsBoolean();
        }

        /** computes which speed target must be reacted on first */
        @Override
        public int compareTo(SpeedTarget other) {
            int breakDistanceThisToOther = getBreakDistanceMillis(this.speed, other.speed);
            int breakDistanceOtherToThis = getBreakDistanceMillis(other.speed, this.speed);
            return Long.compare(
                    this.startMillis + breakDistanceThisToOther,
                    other.startMillis + breakDistanceOtherToThis
            );
        }

        @Override
        public String toString() {
            return "SpeedTarget{" +
                    "startMillis=" + startMillis +
                    ", speed=" + speed +
                    '}';
        }
    }

    interface Conditional extends BooleanSupplier, Serializable {}
}
