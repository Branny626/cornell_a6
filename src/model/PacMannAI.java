package model;

import a5.DynamicMinPQ;
import graph.MazeGraph.MazeEdge;
import graph.MazeGraph.MazeVertex;
import graph.Pathfinding;

import java.util.*;

public class PacMannAI extends PacMann {

    //Constant value for positive infinity
    private static final double INF = Double.POSITIVE_INFINITY;

    // A list of all the ghost actors in the model
    private Ghost[] ghosts;

    //A list of all the edges we plan to visit
    private List<MazeEdge> plan = List.of();

    /**
     * Construct a PacMannAI character associated to the given `model`.
     */
    public PacMannAI(GameModel model) {
        super(model);
    }

    /**
     * Returns the next edge that this actor will traverse in the game graph. Navigation strategy is
     * delegated to the subclass.  Will only be called when this actor is standing on a vertex,
     * which must equal the returned edge's tail.
     */
    @Override
    public MazeEdge nextEdge() {
        if (ghosts == null) {
            ghosts = new Ghost[]{model.blinky(), model.pinky(), model.inky(), model.clyde()};
        }
        MazeVertex here = nearestVertex();

        // map of where all the ghosts are, including ghosts who are about to stop fleeing
        List<MazeVertex> ghostSpots = new ArrayList<>();
        for (Ghost g : ghosts) {
            boolean chasing = g.state() == Ghost.GhostState.CHASE;
            boolean almostDone = g.state() == Ghost.GhostState.FLEE && g.fleeTimeRemaining() < 2000;
            if (chasing || almostDone) {
                ghostSpots.add(g.nearestVertex());
            }
        }
        Map<MazeVertex, Double> danger = dijkstra(ghostSpots, new HashMap<>(), 0, new HashMap<>());

        // everywhere we can get to before the ghosts
        Map<MazeVertex, MazeEdge> via = new HashMap<>();
        Map<MazeVertex, Double> cost = dijkstra(List.of(here), danger, 1.0, via);

        // 1. hunt a fleeing ghost
        MazeVertex goal = huntTarget(here, cost);

        // 2. nearest dot (pellets only when a ghost is close), 3. otherwise nearest pellet
        MazeVertex pellet = null;
        boolean pressed = danger.getOrDefault(here, INF) < 10;
        for (MazeVertex v : cost.keySet()) {
            GameModel.Item item = model.itemAt(v);
            if (goal != null || v.equals(here) || item == GameModel.Item.NONE) {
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
        if (goal == null || (pressed && pellet != null)) {
            goal = (pellet != null) ? pellet : goal;
        }

        // 4. nothing safe, so run toward whichever neighbor the ghosts reach last
        if (goal == null) {
            MazeEdge best = null;
            for (MazeEdge e : here.outgoingEdges()) {
                if (best == null || danger.getOrDefault(e.head(), INF)
                        > danger.getOrDefault(best.head(), INF)) {
                    best = e;
                }
            }
            assert best != null;
            plan = List.of(best);
            return best;
        }

        // rebuild the path back from the goal
        List<MazeEdge> path = new ArrayList<>();
        for (MazeVertex v = goal; !v.equals(here); v = via.get(v).tail()) {
            path.addFirst(via.get(v));
        }
        plan = path;
        return path.getFirst();
    }

    /**
     * Finds the vertex where we can catch the fleeing ghost soonest, or null.
     * Fleeing ghosts run to a fixed corner at half speed, so we walk along their
     * route and stop at the first vertex we can reach before (or when) they do.
     */
    private MazeVertex huntTarget(MazeVertex here, Map<MazeVertex, Double> cost) {
        MazeVertex best = null;
        double bestTime = INF;

        for (Ghost g : ghosts) {
            // ghosts about to stop fleeing are counted as dangerous, so skip them
            if (g.state() != Ghost.GhostState.FLEE || g.fleeTimeRemaining() < 2000 || g.target() == null) {
                continue;
            }
            double budget = g.fleeTimeRemaining() * baseSpeed();

            MazeEdge edge = g.currentEdge();
            MazeVertex ghostAt = edge.head();
            MazeVertex cameFrom = edge.tail();
            double t = (1 - g.location().progress()) * edge.weight() * 2; // time until ghost hits ghostAt
            List<MazeEdge> route = Pathfinding.shortestNonBacktrackingPath(ghostAt, g.target(), edge);

            MazeVertex meet = null;
            double meetTime = INF;
            int i = 0;
            while (t * 1.25 < budget) {
                if (ghostAt.equals(here)) {
                    // ghost is coming through us, so go back up the edge it's coming down
                    if (cost.containsKey(cameFrom)) {
                        meet = cameFrom;
                        meetTime = t;
                        break;
                    }
                } else if (cost.containsKey(ghostAt) && cost.get(ghostAt) <= t) {
                    meet = ghostAt;
                    meetTime = t;
                    break;
                }

                if (route == null || i >= route.size()) {
                    // ghost is parked in its corner, so just walk over to it
                    if (cost.containsKey(ghostAt) && !ghostAt.equals(here)
                            && cost.get(ghostAt) * 1.25 < budget) {
                        meet = ghostAt;
                        meetTime = cost.get(ghostAt);
                    }
                    break;
                }
                MazeEdge next = route.get(i++);
                cameFrom = next.tail();
                ghostAt = next.head();
                t += next.weight() * 2;
            }

            if (meet != null && meetTime <= 25 && meetTime < bestTime) {
                best = meet;
                bestTime = meetTime;
            }
        }
        return best;
    }

    @Override
    public List<MazeEdge> guidancePath() {
        return plan.isEmpty() ? super.guidancePath() : plan;
    }

    /** Dijkstra that skips vertices where we wouldn't beat `danger` by at least `margin`. */
    private Map<MazeVertex, Double> dijkstra(List<MazeVertex> sources, Map<MazeVertex, Double> danger,
                                             double margin, Map<MazeVertex, MazeEdge> via) {
        Map<MazeVertex, Double> dist = new HashMap<>();
        DynamicMinPQ<MazeVertex> pq = new DynamicMinPQ<>();
        for (MazeVertex s : sources) {
            dist.put(s, 0.0);
            pq.put(s, 0.0);
        }
        while (!pq.isEmpty()) {
            MazeVertex v = pq.remove();
            for (MazeEdge e : v.outgoingEdges()) {
                MazeVertex w = e.head();
                double d = dist.get(v) + e.weight();
                if (d + margin >= danger.getOrDefault(w, INF)) {
                    continue;
                }
                if (d < dist.getOrDefault(w, INF)) {
                    dist.put(w, d);
                    via.put(w, e);
                    pq.put(w, d);
                }
            }
        }
        return dist;
    }
}