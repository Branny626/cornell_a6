package model;

import a5.DynamicMinPQ;
import graph.MazeGraph.MazeEdge;
import graph.MazeGraph.MazeVertex;
import graph.Pathfinding;

import java.util.*;

/**
 * PacMann controlled by AI. The AI functions with this priority order: chase fleeing ghosts, eat dots,
 * eat pellets, and if none of those are safe, run away from the ghosts.
 * Keeps its current route in `plan` so the GUI can draw it.
 */
public class PacMannAI extends PacMann {

    //Constant value for positive infinity
    private static final double INF = Double.POSITIVE_INFINITY;

    // A list of all the ghost actors in the model
    private Ghost[] ghosts;

    //A list of all the edges we plan to visit in order
    private List<MazeEdge> plan = List.of();

    /**
     * Construct a PacMannAI character associated to the given `model`.
     */
    public PacMannAI(GameModel model) {
        super(model);
    }

    /**
     * Returns the next edge that this actor will traverse in the game graph. The strategy is
     * to hunt fleeing ghosts as they are a limited source of points, then go to dots and then pellets.
     * If there are no safe paths to those items, then we run toward the safest position.
     * Will only be called when this actor is standing on a vertex, which must equal the returned edge's tail.
     */
    @Override
    public MazeEdge nextEdge() {
        // ghosts cannot be set up in the constructor, so they are assigned on the first run of this method
        if (ghosts == null) {
            ghosts = new Ghost[]{model.blinky(), model.pinky(), model.inky(), model.clyde()};
        }
        MazeVertex here = nearestVertex(); // the vertex we currently are at

        // map of where all the ghosts are, including ghosts who are about to stop fleeing
        List<MazeVertex> ghostSpots = new ArrayList<>();
        for (Ghost g : ghosts) {
            boolean chasing = g.state() == Ghost.GhostState.CHASE;
            boolean almostDone = g.state() == Ghost.GhostState.FLEE && g.fleeTimeRemaining() < 2000;
            if (chasing || almostDone) {
                ghostSpots.add(g.nearestVertex());
            }
        }

        // a map of the fastest a ghost can get to any vertex with lower values meaning the ghost is closer
        Map<MazeVertex, Double> danger = dijkstra(ghostSpots, new HashMap<>(), 0, new HashMap<>());

        // a map of every edge we can use to reach a vertex before the ghosts
        Map<MazeVertex, MazeEdge> safe = new HashMap<>();

        // a map of the cost to get to every vertex that is safe
        Map<MazeVertex, Double> cost = dijkstra(List.of(here), danger, 0.5, safe);

        // try to hunt a ghost first
        MazeVertex goal = huntTarget(here, cost);

        // otherwise look for the nearest dot or pellets when a ghost is close, or they are the only one left
        MazeVertex pellet = null;
        boolean ghostBehind = danger.getOrDefault(here, INF) < 10; //tracks whether there is a ghost nearby
        for (MazeVertex v : cost.keySet()) {
            GameModel.Item item = model.itemAt(v);
            if (goal != null)
                break;
            if (v.equals(here) || item == GameModel.Item.NONE) {
                continue;
            }
            if (item == GameModel.Item.PELLET) {
                if (pellet == null || cost.get(v) < cost.get(pellet)) {
                    pellet = v;
                }
            } else if (cost.get(v) < cost.getOrDefault(goal, INF)) {
                goal = v;
            }
        }
        // goes to a pellet if a ghost is nearby
        if (goal == null || (ghostBehind && pellet != null)) {
            goal = (pellet != null) ? pellet : goal;
        }

        // if there is nothing safe, run toward the neighbor that the ghosts reach last
        if (goal == null) {
            MazeEdge best = null;
            for (MazeEdge e : here.outgoingEdges()) {
                if (best == null || danger.getOrDefault(e.head(), INF) > danger.getOrDefault(best.head(), INF)) {
                    best = e;
                }
            }
            assert best != null;
            plan = List.of(best);
            return best;
        }

        // rebuild the path back from the goal
        List<MazeEdge> path = new ArrayList<>();
        for (MazeVertex v = goal; !v.equals(here); v = safe.get(v).tail()) {
            path.addFirst(safe.get(v));
        }
        plan = path;
        return path.getFirst();
    }

    /**
     * Finds the vertex where we can catch the fleeing ghost fastest, or null if we cannot reach in time.
     * Since ghosts travel at half speed, we walk along their route and stop at the first vertex
     * we can reach at the same time the ghost reaches it.
     */
    private MazeVertex huntTarget(MazeVertex here, Map<MazeVertex, Double> cost) {
        MazeVertex best = null;
        double bestTime = INF;

        for (Ghost g : ghosts) {
            // ghosts about to stop fleeing are counted as dangerous, so skip them
            if (g.state() != Ghost.GhostState.FLEE || g.fleeTimeRemaining() < 1500) {
                continue;
            }
            double timeToGetGhost = g.fleeTimeRemaining() * baseSpeed();

            MazeEdge edge = g.currentEdge();
            MazeVertex ghostAt = edge.head();
            MazeVertex ghostFrom = edge.tail();
            double t = (1 - g.location().progress()) * edge.weight() * 2; // time until ghost reaches the vertex it's going to
            List<MazeEdge> ghostRoute = Pathfinding.shortestNonBacktrackingPath(ghostAt, g.target(), edge);

            MazeVertex meet = null;
            double meetTime = INF;
            int i = 0;
            while (t * 1.25 < timeToGetGhost) {
                if (ghostAt.equals(here)) {
                    // go back up the edge the ghost is going down to cut it off
                    if (cost.containsKey(ghostFrom)) {
                        meet = ghostFrom;
                        meetTime = t;
                        break;
                    }
                } else if (cost.containsKey(ghostAt) && cost.get(ghostAt) <= t) {
                    // meet at the vertex the ghost is at
                    meet = ghostAt;
                    meetTime = t;
                    break;
                }

                if (ghostRoute == null || i >= ghostRoute.size()) {
                    // ghost is at their own target
                    if (cost.containsKey(ghostAt) && !ghostAt.equals(here)
                            && cost.get(ghostAt) * 1.25 < timeToGetGhost) {
                        meet = ghostAt;
                        meetTime = cost.get(ghostAt);
                    }
                    break;
                }
                MazeEdge next = ghostRoute.get(i++);
                ghostFrom = next.tail();
                ghostAt = next.head();
                t += next.weight() * 2;
            }

            // updates to return the vertex that cuts off the closest ghost
            if (meet != null && meetTime <= 25 && meetTime < bestTime) {
                best = meet;
                bestTime = meetTime;
            }
        }
        return best;
    }

    /**
     * Returns 'plan' and defaults to the single-edge pacmann is traversing
     * */
    @Override
    public List<MazeEdge> guidancePath() {
        return plan.isEmpty() ? super.guidancePath() : plan;
    }

    /**
     * Dijkstra that skips vertices that we cannot reach safely by at least a margin.
     * */
    private Map<MazeVertex, Double> dijkstra(List<MazeVertex> sources, Map<MazeVertex, Double> danger,
                                             double margin, Map<MazeVertex, MazeEdge> safe) {
        Map<MazeVertex, Double> dist = new HashMap<>();
        DynamicMinPQ<MazeVertex> pq = new DynamicMinPQ<>();
        for (MazeVertex s : sources) {
            dist.put(s, 0.0);
            pq.put(s, 0.0);
        }
        while(!pq.isEmpty()) {
            MazeVertex v = pq.remove(); // v is frontier element that is closest to s

            for (MazeEdge edge : v.outgoingEdges()) { // iterate over v's neighbors
                MazeVertex neighbor = edge.head();
                double d = dist.get(v) + edge.weight(); // neighbor's shortest-path distance through v
                if (d + margin >= danger.getOrDefault(neighbor, INF)) { // a ghost gets to this vertex first
                    continue;
                }
                if (d < dist.getOrDefault(neighbor, INF)) {
                    dist.put(neighbor, d);
                    safe.put(neighbor, edge);
                    pq.put(neighbor, d);
                }
            }
        }
        return dist;
    }
}