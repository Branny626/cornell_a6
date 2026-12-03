package graph;

import a5.DynamicMinPQ;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Pathfinding {

    /**
     * Represents a path ending at `lastEdge.end()` along with its length (distance).
     */
    record PathEnd<E extends WeightedEdge<?>>(double distance, E lastEdge) { }

    /**
     * Returns a list of `E` edges comprising the shortest non-backtracking simple path from vertex
     * `src` to vertex `dst`. A non-backtracking path never contains two consecutive edges between
     * the same two vertices (e.g., v -> w -> v). As a part of this requirement, the first edge in
     * the returned path cannot back-track `previousEdge` (when `previousEdge` is not null). If
     * there is not a non-backtracking path from `src` to `dst`, then null is returned. Requires
     * that if `previousEdge != null` then `previousEdge.head().equals(src)`.
     */
    public static <V extends Vertex<E>, E extends WeightedEdge<V>> List<E> shortestNonBacktrackingPath(
            V src, V dst, E previousEdge) {

        Map<V, PathEnd<E>> paths = pathInfo(src, previousEdge);
        return paths.containsKey(dst) ? pathTo(paths, src, dst) : null;
    }

    /**
     * Returns a map that associates each vertex reachable from `src` along a non-backtracking path
     * with a `PathEnd` object. The `PathEnd` object summarizes relevant information about the
     * shortest non-backtracking simple path from `src` to that vertex. A non-backtracking path
     * never contains two consecutive edges between the same two vertices (e.g., v -> w -> v). As a
     * part of this requirement, the first edge in the returned path cannot backtrack `previousEdge`
     * (when `previousEdge` is not null). Requires that if `previousEdge != null` then
     * `previousEdge.head().equals(src)`.
     */
    static <V extends Vertex<E>, E extends WeightedEdge<V>> Map<V, PathEnd<E>> pathInfo(V src,
            E previousEdge) {

        assert previousEdge == null || previousEdge.head().equals(src);

        // Associate vertex labels with info about the shortest-known path from `src` to that
        // vertex.  Populated as vertices are discovered (not as they are settled).
        Map<V, PathEnd<E>> pathInfo = new HashMap<>();

        // Queue of discovered vertices that have not been visited yet
        DynamicMinPQ<V> frontier = new DynamicMinPQ<>();

        pathInfo.put(src, new PathEnd<>(0, previousEdge)); // src's last edge is previousEdge
        frontier.put(src, 0); // src has distance 0 from itself

        while(!frontier.isEmpty()) {
            V v = frontier.remove(); // v is frontier element that is closest to s

            for (E edge : v.outgoingEdges()) { // iterate over v's neighbors
                V neighbor = edge.head();
                double dist = pathInfo.get(v).distance() + edge.weight(); // neighbor's shortest-path distance via v
                if (pathInfo.get(v).lastEdge() != null && pathInfo.get(v).lastEdge().tail() == edge.head())
                    continue;
                if (!pathInfo.containsKey(neighbor)) { // neighbor is first discovered
                    pathInfo.put(neighbor, new PathEnd<>(dist, edge)); // add to pathInfo map
                    frontier.put(neighbor, dist); // add to frontier priority queue
                } else if (pathInfo.get(neighbor).distance() > dist) { // we found a shorter path to neighbor
                    pathInfo.put(neighbor, new PathEnd<>(dist, edge)); // update discovered map
                    frontier.put(neighbor, dist); // update priority to reflect this new distance
                }
            }
        }

        return pathInfo;
    }

    /**
     * Return the list of edges in the shortest non-backtracking path from `src` to `dst`, as
     * summarized by the given `pathInfo` map. Requires `pathInfo` conforms to the specification as
     * documented by the `pathInfo` method; it must contain the last edge on the shortest
     * non-backtracking simple paths from `src` to all reachable vertices.
     */
    static <V, E extends WeightedEdge<V>> List<E> pathTo(Map<V, PathEnd<E>> pathInfo, V src, V dst) {
        List<E> path = new ArrayList<>();
        V current = dst;

        while (!current.equals(src)) {
            E lastEdge = pathInfo.get(current).lastEdge();
            path.addFirst(lastEdge);
            current = lastEdge.tail();
        }

        return path;
    }
}
