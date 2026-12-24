package io.github.ieperen3039.trainsinspace.Network;

import io.github.ieperen3039.trainsinspace.Core.Game;
import io.github.ieperen3039.trainsinspace.GameMap.GameMap;
import io.github.ieperen3039.trainsinspace.GameState.GameState;
import io.github.ieperen3039.trainsinspace.Settings.Settings;
import io.github.ieperen3039.trainsinspace.Tracks.*;
import org.joml.Vector3f;
import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.Assert.*;

/**
 * editing tracks on closed loops
 */
public class LoopEditingTest {
    private Game game;
    private TrackType type;
    private final Set<RailNode> nodes = new LinkedHashSet<>();

    private static <T> T stub(Class<T> face, Map<String, Object> results) {
        return face.cast(Proxy.newProxyInstance(
                face.getClassLoader(), new Class<?>[]{face}, (proxy, method, args) -> results.get(method.getName())
        ));
    }

    @Before
    public void setUp() {
        game = stub(Game.class, Map.of(
                "settings", new Settings(),
                "map", stub(GameMap.class, Map.of("getHeightAt", 0f)),
                "state", stub(GameState.class, Map.of())
        ));
        type = new TrackTypeGhost(null) {
            @Override
            public float getMaxSupportLength() {
                return Float.MAX_VALUE;
            }

            @Override
            public String toString() {
                return "test";
            }
        };
        nodes.clear();
    }

    @Test
    public void closeLoopOfTwo() {
        ring(2, 5);
        checkNetwork();
    }

    @Test
    public void closeLoopOfFour() {
        ring(4, 5);
        checkNetwork();
    }

    @Test
    public void closeLoopInAnyOrder() {
        for (int order = 0; order < 4 * 3 * 2; order++) {
            nodes.clear();
            List<TrackPiece> open = new ArrayList<>(unconnectedRing(4, 5));
            int remaining = order;
            while (!open.isEmpty()) {
                int size = open.size();
                NetworkNode.addConnection(open.remove(remaining % size));
                remaining /= size;
                checkNetwork();
            }
        }
    }

    @Test
    public void closeLongLoop() throws Throwable {
        // a small stack, such that recursion per node does not fit
        Throwable[] failure = new Throwable[1];
        Thread thread = new Thread(null, () -> {
            ring(3000, 1000);
            checkNetwork();
        }, "small stack", 200_000);
        thread.setUncaughtExceptionHandler((t, e) -> failure[0] = e);
        thread.start();
        thread.join();
        if (failure[0] != null) throw failure[0];
    }

    @Test
    public void removeAndRestorePieces() {
        for (int size : new int[]{2, 3, 4}) {
            for (int i = 0; i < size; i++) {
                nodes.clear();
                TrackPiece piece = ring(size, 5).get(i);
                RailTools.removeTrackPiece(piece, 0);
                checkNetwork();
                NetworkNode.addConnection(piece);
                checkNetwork();
            }
        }
    }

    @Test
    public void removeSpur() {
        for (int size : new int[]{2, 3, 4}) {
            nodes.clear();
            ring(size, 5);
            TrackPiece spur = spur(first());
            checkNetwork();
            RailTools.removeTrackPiece(spur, 0);
            checkNetwork();
        }
    }

    @Test
    public void removeSpursInTurn() {
        List<RailNode> ringNodes = new ArrayList<>();
        ring(4, 5);
        ringNodes.addAll(nodes);
        TrackPiece one = spur(ringNodes.get(0));
        TrackPiece two = spur(ringNodes.get(2));
        checkNetwork();
        RailTools.removeTrackPiece(one, 0);
        checkNetwork();
        RailTools.removeTrackPiece(two, 0);
        checkNetwork();
    }

    @Test
    public void removePieceBetweenSwitches() {
        for (int size : new int[]{2, 4}) {
            nodes.clear();
            List<TrackPiece> ring = ring(size, 5);
            List<RailNode> ringNodes = new ArrayList<>(nodes);
            spur(ringNodes.get(0));
            spur(ringNodes.get(1));
            checkNetwork();
            RailTools.removeTrackPiece(ring.get(0), 0);
            checkNetwork();
        }
    }

    @Test
    public void splitLoop() {
        for (int size : new int[]{2, 4}) {
            for (int i = 0; i < size; i++) {
                nodes.clear();
                TrackPiece piece = ring(size, 5).get(i);
                nodes.add(RailTools.createSplit(game, piece, 0.5f, 0));
                checkNetwork();
            }
        }
    }

    @Test
    public void splitLoopOfTwoWithSpurs() {
        for (int i = 0; i < 2; i++) {
            nodes.clear();
            TrackPiece piece = ring(2, 5).get(i);
            List<RailNode> ringNodes = new ArrayList<>(nodes);
            spur(ringNodes.get(0));
            spur(ringNodes.get(1));
            nodes.add(RailTools.createSplit(game, piece, 0.5f, 0));
            checkNetwork();
        }
    }

    @Test(timeout = 10_000)
    public void buildSignalledTrackFromLoop() {
        ring(4, 5);
        RailNode start = first();
        Vector3f end = new Vector3f(start.getDirection()).mul(5).add(start.getPosition());
        assertFalse(RailTools.createNew(game, start, end, 20).isEmpty());
    }

    @Test(timeout = 10_000)
    public void buildSignalledTrackFromManySwitches() {
        // every section is doubled, giving 2^40 routes around
        List<TrackPiece> ring = ring(40, 50);
        for (TrackPiece piece : ring) {
            RailNode from = piece.getStartNode();
            NetworkNode.addConnection(
                    new CircleTrack(game, type, from, from.getDirection(), piece.getEndNode(), game.settings())
            );
        }
        checkNetwork();
        RailNode start = first();
        Vector3f end = new Vector3f(start.getDirection()).mul(4).add(start.getPosition());
        assertFalse(RailTools.createNew(game, start, end, 1000).isEmpty());
    }

    private RailNode first() {
        return nodes.iterator().next();
    }

    /** a circle of track pieces, without switches or ends */
    private List<TrackPiece> ring(int size, float radius) {
        List<TrackPiece> pieces = unconnectedRing(size, radius);
        pieces.forEach(NetworkNode::addConnection);
        return pieces;
    }

    private List<TrackPiece> unconnectedRing(int size, float radius) {
        List<RailNode> ringNodes = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            double angle = 2 * Math.PI * i / size;
            Vector3f position = new Vector3f((float) Math.cos(angle), (float) Math.sin(angle), 0).mul(radius);
            Vector3f direction = new Vector3f((float) -Math.sin(angle), (float) Math.cos(angle), 0);
            ringNodes.add(new RailNode(game, position, type, direction));
        }
        nodes.addAll(ringNodes);

        List<TrackPiece> pieces = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            RailNode from = ringNodes.get(i);
            RailNode to = ringNodes.get((i + 1) % size);
            pieces.add(new CircleTrack(game, type, from, from.getDirection(), to, game.settings()));
        }
        return pieces;
    }

    private TrackPiece spur(RailNode from) {
        Vector3f end = new Vector3f(from.getDirection()).mul(5).add(from.getPosition());
        TrackPiece piece = new StraightTrack(game, type, from, end, true);
        NetworkNode.addConnection(piece);
        nodes.add(piece.getEndNode());
        return piece;
    }

    /** compares the network references of all nodes with what follows from the connections */
    private void checkNetwork() {
        Set<NetworkNode.Direction> referring = new HashSet<>();

        for (RailNode railNode : nodes) {
            NetworkNode node = railNode.getNetworkNode();
            assertTrue(NetworkNode.check(node));
            if (!node.isNetworkCritical()) continue;

            for (NetworkNode.Direction first : node.getAllEntries()) {
                NetworkNode previous = node;
                NetworkNode.Direction entry = first;
                float distance = 0;
                while (true) {
                    distance += entry.trackPiece.getLength();
                    NetworkNode next = entry.adjacent;
                    NetworkNode.Direction back = next.getEntryOf(entry.trackPiece);
                    assertSame(previous, back.adjacent);
                    assertSame(node, back.network);
                    assertEquals(distance, back.distanceToNetworkNode, 0.01f);
                    assertEquals(node.getEntriesB().contains(first), back.networkIsInDirection);
                    referring.add(back);
                    if (next.isNetworkCritical()) break;

                    previous = next;
                    entry = next.getNext(entry.trackPiece).get(0);
                }
            }
        }

        // directions on a loop without critical nodes refer to nothing
        for (RailNode railNode : nodes) {
            for (NetworkNode.Direction entry : railNode.getNetworkNode().getAllEntries()) {
                if (!referring.contains(entry)) assertNull(entry.network);
            }
        }
    }
}
