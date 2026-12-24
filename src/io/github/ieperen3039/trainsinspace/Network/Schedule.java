package io.github.ieperen3039.trainsinspace.Network;

import java.io.Serializable;
import java.util.AbstractCollection;
import java.util.Iterator;

/**
 * @author Geert van Ieperen created on 22-5-2020.
 */
public class Schedule extends AbstractCollection<ScheduleElement> implements Serializable {
    private Node firstNode;
    private int size;

    /**
     * creates an empty schedule
     */
    public Schedule() {
        firstNode = null;
        size = 0;
    }

    public Schedule(Schedule other) {
        this();
        addAll(other);
    }

    /**
     * appends the given target to the end of the schedule. This change is reflected in all ScheduleNodes and Iterators
     * of this collection.
     * @param target the position to add to the schedule
     * @return true
     */
    public boolean add(NetworkPosition target) {
        return add(new ScheduleElement(target));
    }

    public boolean add(ScheduleElement newElement) {
        if (firstNode == null) {
            firstNode = new Node(newElement);
            size = 1;

        } else {
            addBetween(firstNode.prev, newElement, firstNode);
        }

        return true;
    }

    @Override
    public boolean remove(Object o) {
        if (o instanceof NetworkPosition) {
            for (Node node : nodes()) {
                if (node.element.equals(o)) {
                    removeNode(node);
                    return true;
                }
            }

        } else if (o instanceof Node) { // this is allowed:
            removeNode((Node) o);
        }

        return false;
    }

    public void addAfter(Node node, ScheduleElement element) {
        if (node == null) {
            add(element);

        } else {
            addBetween(node, element, node.next);
        }
    }

    private void addBetween(Node before, ScheduleElement element, Node next) {
        Node newNode = new Node(before, element, next);
        before.next = newNode;
        next.prev = newNode;
        size++;
    }

    public Node getFirstNode() {
        return firstNode;
    }

    public Node getNextNode(Node node) {
        return node.next;
    }

    public Node getPreviousNode(Node node) {
        return node.prev;
    }

    public Iterable<Node> nodes() {
        return () -> new Iterator<>() {
            int i = 0;
            Node node = firstNode;

            @Override
            public boolean hasNext() {
                // the ui may have read firstNode just before the first node was added
                return node != null && i < size;
            }

            @Override
            public Node next() {
                Node result = node;
                node = node.next;
                i++;
                return result;
            }
        };
    }

    @Override
    public Iterator<ScheduleElement> iterator() {
        return new Iterator<>() {
            int i = 0;
            Node node = firstNode;

            @Override
            public boolean hasNext() {
                return i < size;
            }

            @Override
            public ScheduleElement next() {
                ScheduleElement result = node.element;
                node = node.next;
                i++;
                return result;
            }
        };
    }

    @Override
    public int size() {
        return size;
    }

    /**
     * removes the given node. This change is reflected in all ScheduleNodes and Iterators of this collection.
     * @param node the node to remove.
     */
    public void removeNode(Node node) {
        size--; // must be first, as the ui may start iterating while we are here

        if (node.next == node) {
            firstNode = null;

        } else {
            node.next.prev = node.prev;
            node.prev.next = node.next;
            if (node == firstNode) firstNode = node.next;
        }
    }

    public static class Node implements Serializable {
        public final ScheduleElement element;
        private Node next;
        private Node prev;

        private Node(Node prev, ScheduleElement element, Node next) {
            this.element = element;
            this.next = next;
            this.prev = prev;
        }

        private Node(ScheduleElement element) {
            this.element = element;
            this.next = this;
            this.prev = this;
        }

        @Override
        public String toString() {
            return "Node{" + element + '}';
        }
    }

    /**
     * @author Geert van Ieperen created on 14-6-2020.
     */
    public interface UpdateListener {
        void onScheduleUpdate(NetworkPosition element);
    }
}
