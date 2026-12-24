package io.github.ieperen3039.trainsinspace.Network;

import io.github.ieperen3039.ngn.Tools.Logger;

import io.github.ieperen3039.ngn.Tools.Toolbox;
import io.github.ieperen3039.trainsinspace.Tracks.TrackPiece;
import org.joml.Vector3f;

import java.io.Serializable;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

public class NetworkNode implements Serializable {
    private final List<Direction> aDirection = new ArrayList<>(1);
    private final List<Direction> bDirection = new ArrayList<>(1);

    public NetworkNode() {
    }

    /**
     * @return the Direction of the given node in the direction lists of this node, or null if the given node is not
     * connected to this node.
     */
    public Direction getEntryOf(NetworkNode railNode) {
        for (Direction dir : aDirection) {
            if (dir.adjacent.equals(railNode)) {
                return dir;
            }
        }
        for (Direction dir : bDirection) {
            if (dir.adjacent.equals(railNode)) {
                return dir;
            }
        }
        return null;
    }

    /**
     * @return the Direction of the given track in the direction lists of this track, or null if the given track is not
     * connected to this node.
     */
    public Direction getEntryOf(TrackPiece currentTrack) {
        for (Direction dir : aDirection) {
            if (dir.trackPiece.equals(currentTrack)) {
                return dir;
            }
        }
        for (Direction dir : bDirection) {
            if (dir.trackPiece.equals(currentTrack)) {
                return dir;
            }
        }
        return null;
    }

    /**
     * @return the Direction of the given network node in the direction lists of this node, or null if the given network
     * node is not connected to this node.
     */
    public Direction getEntryOfNetwork(NetworkNode networkNode) {
        assert networkNode.isNetworkCritical();

        for (Direction dir : aDirection) {
            if (networkNode.equals(dir.network)) {
                return dir;
            }
        }
        for (Direction dir : bDirection) {
            if (networkNode.equals(dir.network)) {
                return dir;
            }
        }
        return null;
    }

    /**
     * @return an immutable view of all connections
     */
    public Collection<Direction> getAllEntries() {
        return Toolbox.combinedList(aDirection, bDirection);
    }

    /**
     * returns the nodes that follows from passing this node from the direction of the given previous node.
     * @param previous the node you just left
     * @return the logical next nodes on the track
     */
    public List<Direction> getNext(NetworkNode previous) {
        return getNext(previous, d -> d.adjacent);
    }

    /**
     * returns the nodes that follows from passing this node from the direction of the given leaving track.
     * @param track one track connected to this node
     * @return the logical next nodes on the track
     */
    public List<Direction> getNext(TrackPiece track) {
        return getNext(track, d -> d.trackPiece);
    }

    /**
     * given a connected network node, returns the direction list opposite to that node. Similar as
     * getNext(NetworkNode), but with network node instead
     * @param networkNode
     * @return the list of directions, or null if networkNode is not a connected network node
     */
    public List<Direction> getNextFromNetwork(NetworkNode networkNode) {
        return getNext(networkNode, d -> d.network);
    }

    public <T> List<Direction> getNext(T networkNode, Function<Direction, T> mapping) {
        if (getIndexOf(aDirection, networkNode, mapping) >= 0) {
            return bDirection;

        } else if (getIndexOf(bDirection, networkNode, mapping) >= 0) {
            return aDirection;
        }

        return null;
    }

    /** @return true iff this node has no connections on one (or both) side. */
    public boolean isEnd() {
        return aDirection.isEmpty() || bDirection.isEmpty();
    }

    /** @return true iff this node connects multiple tracks on at least one side. */
    public boolean isSwitch() {
        return aDirection.size() > 1 || bDirection.size() > 1;
    }

    /** @return true iff this node has exactly one connection on both sides. isStraight <=> !isEnd && !isSwitch */
    public boolean isStraight() {
        return aDirection.size() == 1 && bDirection.size() == 1;
    }

    /** @return true iff this node forms a connection in the network */
    public boolean isNetworkCritical() {
        return isSwitch() || isEnd();
    }

    /**
     * recalculates the network references of all tracks that run through, start or end in this node. Must be called on
     * the affected nodes after all connections have been changed.
     */
    private void updateNetwork() {
        if (isNetworkCritical()) {
            for (Direction first : getAllEntries()) {
                // both ways, as the other end refers to the network node on the far side
                Direction last = referToThis(first);
                last.adjacent.referToThis(last.adjacent.getEntryOf(last.trackPiece));
            }
            return;
        }

        // search a network node along the track
        Direction first = aDirection.get(0);
        Direction entry = first;
        while (entry.adjacent != this) {
            if (entry.adjacent.isNetworkCritical()) {
                entry.adjacent.updateNetwork();
                return;
            }
            entry = continuationOf(entry);
        }

        // this is a loop without network nodes
        Logger.DEBUG.print("Loop detected");
        entry = first;
        do {
            entry.clearNetwork();
            entry.adjacent.getEntryOf(entry.trackPiece).clearNetwork();
            entry = continuationOf(entry);
        } while (entry != first);
    }

    /**
     * refers all nodes on the track, starting with the given direction of this node up to the next network node, back to
     * this network node.
     * @return the last direction of the track, which leads to the next network node
     */
    private Direction referToThis(Direction first) {
        boolean isInDirection = bDirection.contains(first);
        double distance = 0;
        Direction entry = first;

        while (true) {
            distance += entry.trackPiece.getLength();
            Direction back = entry.adjacent.getEntryOf(entry.trackPiece);
            back.network = this;
            back.distanceToNetworkNode = (float) distance;
            back.networkIsInDirection = isInDirection;

            if (entry.adjacent.isNetworkCritical()) return entry;
            entry = continuationOf(entry);
        }
    }

    /** @return the direction that follows the given direction, which must lead to a straight node */
    private static Direction continuationOf(Direction entry) {
        return entry.adjacent.getNext(entry.trackPiece).get(0);
    }

    public List<Direction> getEntriesA() {
        return Collections.unmodifiableList(aDirection);
    }

    public List<Direction> getEntriesB() {
        return Collections.unmodifiableList(bDirection);
    }

    public boolean hasEntriesA() { return !aDirection.isEmpty(); }

    public boolean hasEntriesB() { return !bDirection.isEmpty(); }

    private static int getIndexOf(List<Direction> list, NetworkNode target) {
        return getIndexOf(list, target, d -> d.adjacent);
    }

    /**
     * removes a connection between this node and the given target node
     * @param target a node this is connected to
     * @return the track connecting the two nodes iff the target was indeed connected to this node, and has now been
     * removed. If there is no such connection, this returns null
     */
    public TrackPiece removeNode(NetworkNode target) {
        Direction removed;

        List<Direction> thisToTarget = aDirection;
        int i = getIndexOf(thisToTarget, target);
        if (i != -1) {
            removed = thisToTarget.remove(i);

        } else {
            thisToTarget = bDirection;
            i = getIndexOf(thisToTarget, target);
            if (i != -1) {
                removed = thisToTarget.remove(i);

            } else {
                return null;
            }
        }

        return removed.trackPiece;
    }

    @Override
    public String toString() {
        return "NetworkNode (" + aDirection.size() + ":" + bDirection.size() + ')';
    }

    /** returns the index of the element containing the given node, or -1 if no such element exists */
    public static <T> int getIndexOf(List<Direction> aDirection, T target, Function<Direction, T> mapping) {
        assert target != null && mapping != null;

        for (int i = 0; i < aDirection.size(); i++) {
            Direction d = aDirection.get(i);
            T element = mapping.apply(d);
            if (target.equals(element)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * connects the two end nodes together
     */
    public static void addConnection(TrackPiece track) {
        RailNode oneRailNode = track.getStartNode();
        RailNode twoRailNode = track.getEndNode();
        NetworkNode oneNode = oneRailNode.getNetworkNode();
        NetworkNode twoNode = twoRailNode.getNetworkNode();

        assert check(oneNode);
        assert check(twoNode);

        List<Direction> oneToTwo;
        List<Direction> twoToOne;

        Vector3f trackStartDirection = track.getDirectionFromFraction(0);
        if (trackStartDirection.dot(oneRailNode.getDirection()) > 0) {
            oneToTwo = oneNode.aDirection;
        } else {
            oneToTwo = oneNode.bDirection;
        }

        Vector3f trackEndDirection = track.getDirectionFromFraction(1);
        if (trackEndDirection.dot(twoRailNode.getDirection()) < 0) { // other direction
            twoToOne = twoNode.aDirection;
        } else {
            twoToOne = twoNode.bDirection;
        }

        // entangle the occupied setting of the tracks involved
        for (Direction direction : oneToTwo) {
            TrackPiece.entangleTrackOccupation(track, direction.trackPiece);
        }

        for (Direction direction : twoToOne) {
            TrackPiece.entangleTrackOccupation(track, direction.trackPiece);
        }

        oneToTwo.add(new Direction(twoNode, track, null, 0, false));
        twoToOne.add(new Direction(oneNode, track, null, 0, false));

        // these must occur after adding
        oneNode.updateNetwork();
        twoNode.updateNetwork();

        assert check(oneNode);
        assert check(twoNode);
    }

    /**
     * removes the connection between the nodes, and returns the track piece to be removed
     * @param aNode
     * @param bNode
     * @return an unmodified track piece. This should be disposed, but could potentially be re-inserted with {@link
     * #addConnection(TrackPiece)}
     */
    public static TrackPiece removeConnection(NetworkNode aNode, NetworkNode bNode) {
        assert aNode.getEntryOf(bNode) != null && bNode.getEntryOf(aNode) != null;

        TrackPiece piece = aNode.getEntryOf(bNode).trackPiece;
        removeConnection(piece);
        return piece;
    }

    /**
     * removes the connection made by the given track. This differs from {@link #removeConnection(NetworkNode,
     * NetworkNode)} when the nodes are connected by multiple tracks.
     * @param track a connected track
     */
    public static void removeConnection(TrackPiece track) {
        NetworkNode aNode = track.getStartNode().getNetworkNode();
        NetworkNode bNode = track.getEndNode().getNetworkNode();

        boolean aRemoved = aNode.removeTrack(track);
        boolean bRemoved = bNode.removeTrack(track);
        assert aRemoved && bRemoved : "Invalid track between " + aNode + " and " + bNode;

        aNode.updateNetwork();
        bNode.updateNetwork();

        assert check(aNode);
        assert check(bNode);
    }

    private boolean removeTrack(TrackPiece track) {
        Predicate<Direction> isTrack = d -> d.trackPiece.equals(track);
        return aDirection.removeIf(isTrack) || bDirection.removeIf(isTrack);
    }

    // checks some assumptions about the given node, and eitehr throws or returns true
    public static boolean check(NetworkNode aNode) {
        if (!aNode.isNetworkCritical() && aNode.isSwitch()) {
            throw new IllegalStateException("Switch node is not critical: " + aNode);
        }

        Collection<Direction> entries = aNode.getAllEntries();
        // all network nodes are network critical
        if (!entries.stream()
                .map(e -> e.network)
                .filter(Objects::nonNull)
                .allMatch(NetworkNode::isNetworkCritical)) {
            throw new IllegalStateException("Network node is not critical: " + entries);
        }
        // if this is a network node, all distances are reflective
        if (aNode.isNetworkCritical() && !entries.stream()
                .filter(e -> e.network != null)
                .allMatch(a -> a.network.getAllEntries().stream()
                        .filter(b -> b.network == aNode)
                        .anyMatch(b -> Math.abs(a.distanceToNetworkNode - b.distanceToNetworkNode) < 0.001)
                )) {
            throw new IllegalStateException("Distance between network nodes are not reflective: " + entries);
        }
        // if this is a network node, we find ourself on the side predicted by networkIsInDirection
        if (aNode.isNetworkCritical() && !entries.stream()
                .filter(e -> e.network != null)
                .allMatch(a -> (a.networkIsInDirection ? a.network.bDirection : a.network.aDirection)
                        .stream().anyMatch(d -> d.network == aNode)
                )) {
            throw new IllegalStateException("Incorrect network node direction: " + entries);
        }

        return true;
    }

    /**
     * Replaces the connection between oneNode and twoNode with a connection via newNode. inserts the given newNode
     * between the two given connected nodes, using the two given tracks. newNode should be not connected to anything.
     * The direction of the tracks does not matter.
     * @param oneNode  a node connected to twoNode
     * @param twoNode  a node connected to oneNode
     * @param newNode  a new, unconnected node
     * @param oneTrack the new track between oneNode and newNode
     * @param twoTrack the new track between newNode and twoNode
     */
    public static void insertNode(
            NetworkNode oneNode, NetworkNode twoNode, NetworkNode newNode, TrackPiece oneTrack, TrackPiece twoTrack
    ) {
        insertNode(oneNode.getEntryOf(twoNode).trackPiece, oneNode, twoNode, newNode, oneTrack, twoTrack);
    }

    /**
     * Replaces the given track with a connection via newNode. Same as {@link #insertNode(NetworkNode, NetworkNode,
     * NetworkNode, TrackPiece, TrackPiece)}, but also correct when the nodes are connected by multiple tracks.
     * @param oldTrack the track to replace
     * @param newNode  a new, unconnected node
     * @param oneTrack the new track between the start of oldTrack and newNode
     * @param twoTrack the new track between newNode and the end of oldTrack
     */
    public static void insertNode(TrackPiece oldTrack, NetworkNode newNode, TrackPiece oneTrack, TrackPiece twoTrack) {
        NetworkNode oneNode = oldTrack.getStartNode().getNetworkNode();
        NetworkNode twoNode = oldTrack.getEndNode().getNetworkNode();
        insertNode(oldTrack, oneNode, twoNode, newNode, oneTrack, twoTrack);
    }

    private static void insertNode(
            TrackPiece oldTrack, NetworkNode oneNode, NetworkNode twoNode, NetworkNode newNode,
            TrackPiece oneTrack, TrackPiece twoTrack
    ) {
        assert newNode.aDirection.isEmpty() && newNode.bDirection.isEmpty() : "newNode should be empty | " + newNode;

        assert check(oneNode);
        assert check(twoNode);

        replaceEntry(oneNode, oldTrack, newNode, oneTrack);
        replaceEntry(twoNode, oldTrack, newNode, twoTrack);
        newNode.updateNetwork();

        assert check(oneNode);
        assert check(twoNode);
        assert check(newNode);
    }

    /** replaces oldTrack of oneNode with a connection to newNode, without updating the network references */
    private static void replaceEntry(NetworkNode oneNode, TrackPiece oldTrack, NetworkNode newNode, TrackPiece track) {
        List<Direction> oneList = oneNode.aDirection;
        int oldIndex = getIndexOf(oneList, oldTrack, d -> d.trackPiece);
        if (oldIndex == -1) {
            oneList = oneNode.bDirection;
            oldIndex = getIndexOf(oneList, oldTrack, d -> d.trackPiece);

            assert oldIndex != -1 : "nodes are not connected";
        }

        oneList.set(oldIndex, new Direction(newNode, track, null, 0, false));
        Direction newEntry = new Direction(oneNode, track, null, 0, false);

        RailNode node = track.getStartNode();
        boolean trackStartsWithNew = node.getNetworkNode().equals(newNode);
        List<Direction> list;

        if (trackStartsWithNew) {
            Vector3f targetDirection = track.getDirectionFromFraction(0f);
            if (node.getDirection().dot(targetDirection) > 0) {
                list = newNode.aDirection;
            } else {
                list = newNode.bDirection;
            }

        } else {
            node = track.getEndNode();
            Vector3f targetDirection = track.getDirectionFromFraction(1f);
            if (node.getDirection().dot(targetDirection) < 0) {
                list = newNode.aDirection;
            } else {
                list = newNode.bDirection;
            }
        }

        list.add(newEntry);
    }

    public Set<NetworkNode> getAllNodes(NetworkNode startNode) {
        Set<NetworkNode> seen = new HashSet<>();
        Deque<NetworkNode> open = new ArrayDeque<>();
        open.add(startNode);
        seen.add(startNode);

        while (!open.isEmpty()) {
            NetworkNode current = open.remove();

            for (Direction entry : current.getAllEntries()) {
                NetworkNode other = entry.adjacent;

                if (other != null && !seen.contains(other)) {
                    open.add(other);
                    seen.add(other);

                }
            }
        }
        return seen;
    }

    /**
     * translates the top-level pathing network to a string.
     * @param startNode A starting node on the network, which will be id 0.
     * @return a comma separated list of pairs "a-b" with numbers a and b representing arbitrary ID values of nodes.
     * pairs may occur the other way around. dead ends are marked by 'x'
     */
    public static String getNetworkAsString(NetworkNode startNode) {
        List<Edge> edges = getNetworkEdges(startNode);

        if (edges.isEmpty()) return "";

        // +1 for 1-indexing
        StringBuilder output = new StringBuilder("matrix(c(");
        edges.forEach(e -> output.append(e.thisID + 1).append(", ")
                .append(e.otherID + 1).append(", ")
                .append(e.distance).append(", ")
        );

        output.setLength(output.length() - 2);
        output.append("), nc = 3, byrow = TRUE").append(")");
        return output.toString();
    }

    private static List<Edge> getNetworkEdges(NetworkNode startNode) {
        List<Edge> edges = new ArrayList<>();
        Map<NetworkNode, Integer> seen = new HashMap<>();
        Deque<NetworkNode> open = new ArrayDeque<>();
        open.add(startNode);
        seen.put(startNode, 0);

        while (!open.isEmpty()) {
            NetworkNode current = open.remove();
            Integer currentID = seen.get(current);

            for (Direction entry : current.getAllEntries()) {
                NetworkNode other = entry.network;

                if (other != null) {
                    if (!seen.containsKey(other)) {
                        int id = seen.size();
                        seen.put(other, id);
                        open.add(other);
                    }

                    Integer otherID = seen.get(other);
                    edges.add(new Edge(current, currentID, other, otherID, entry.distanceToNetworkNode));
                }
                // else this is an endpoint
            }
        }
        return edges;
    }

    public boolean isInDirectionOf(TrackPiece currentTarget) {
        int indexOf = getIndexOf(aDirection, currentTarget, direction -> direction.trackPiece);
        return indexOf < 0;
    }

    private record Edge(
            NetworkNode thisNode, int thisID, NetworkNode otherNode, int otherID, float distance
    ) { }

    public static class Direction implements Serializable {
        public final NetworkNode adjacent;
        public final TrackPiece trackPiece;
        public NetworkNode network;

        /** true iff this Direction connects to the b-side of network */
        public boolean networkIsInDirection;
        /** distance between networkNode and the owner of this Direction via this track piece */
        public float distanceToNetworkNode;

        private Direction(
                NetworkNode adjacent, TrackPiece trackPiece, NetworkNode network, float distanceToNetworkNode,
                boolean networkIsInDirection
        ) {
            assert !Float.isNaN(distanceToNetworkNode);
            this.adjacent = adjacent;
            this.trackPiece = trackPiece;
            this.network = network;
            this.distanceToNetworkNode = distanceToNetworkNode;
            this.networkIsInDirection = networkIsInDirection;
        }

        private void clearNetwork() {
            network = null;
            distanceToNetworkNode = 0;
            networkIsInDirection = false;
        }

        @Override
        public String toString() {
            return network == null ?
                    "{" + trackPiece.getClass().getSimpleName() + ", " + adjacent + ", - }" :
                    "{" + trackPiece.getClass().getSimpleName() + ", " + adjacent + ", " + distanceToNetworkNode + "}";
        }
    }
}
