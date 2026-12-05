package model;

import a5.DynamicMinPQ;
import graph.MazeGraph.MazeEdge;
import graph.MazeGraph.MazeVertex;
import graph.Pathfinding;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pac-Mann AI. In order of importance: don't die, clear the board, score points. Eating a
 * fleeing ghost is worth 200-1600 points (a dot is 10), so hunting ghosts is where the score is.
 *
 * The whole thing is built around one question: "can I get to this vertex before a ghost can?"
 * Ghosts and Pac-Mann move at the same speed, so we can just compare path costs. Pac-Mann only
 * walks through vertices he'd reach first.
 *
 * At every vertex he tries these in order and takes the first that works:
 *   1. chase down a fleeing ghost
 *   2. eat the best safe dot/pellet (as long as it isn't a trap)
 *   3. panic: grab a pellet so all the ghosts turn and run
 *   4. run away
 */
public class PacMannAI extends PacMann {

    // Costs below are in edge-weight units, which is roughly one tile.
    private static final double MIN_EDGE_WEIGHT = 0.25;      // cheapest edge there is (A* heuristic)
    private static final double[] MARGINS = {1.0, 0.5, 0.0}; // how far ahead of ghosts we want to be
    private static final double FAR_ENOUGH = 6;      // ghost this far behind us: don't bother trap checking
    private static final double TRAP_RUN = 6;        // must be able to keep running this far past a target
    private static final double TURN_PENALTY = 1.5;  // discourages flip-flopping between targets
    private static final double PRESSED = 10;        // a ghost closer than this = we're being chased
    private static final double PELLET_GHOST_RADIUS = 10;
    private static final double HUNT_SAFETY = 1.25;  // want to catch a ghost well before it stops fleeing
    private static final double MAX_HUNT = 25;
    private static final double FLEE_SLOWDOWN = 2;   // fleeing ghosts move at half speed
    private static final double ENDING_FLEE_MS = 2000; // fleeing ghosts about to turn back count as threats
    private static final double SPAWN_THREAT = 6;    // so do waiting ghosts about to spawn
    private static final int ESCAPE_DEPTH = 4;

    /** How we got to a vertex: total cost, the edge we arrived on, and the first edge we took. */
    private record PathEnd(double cost, MazeEdge last, MazeEdge first) { }

    /** A dot or pellet we could go for. Lower score is better. */
    private record Target(double score, MazeVertex vertex, PathEnd end) { }

    private Ghost[] ghosts;                  // filled in on first use (ghosts don't exist yet in our constructor)
    private List<MazeEdge> plan = List.of(); // kept so the UI can draw where we're headed

    public PacMannAI(GameModel model) {
        super(model);
    }

    @Override
    public MazeEdge nextEdge() {
        MazeVertex here = nearestVertex();
        Map<MazeVertex, Double> ghostTime = threatMap(null);

        // We need the safe-reachable set at the strictest margin for both hunting and eating, so
        // compute it once.
        Map<MazeVertex, PathEnd> strict = search(here, ghostTime, MARGINS[0]);

        List<MazeEdge> hunt = huntPath(here, strict);
        if (hunt != null) {
            return follow(hunt);
        }

        // Look for a safe dot, getting less picky about our lead if we can't find one.
        for (double margin : MARGINS) {
            Map<MazeVertex, PathEnd> reachable = (margin == MARGINS[0]) ? strict
                    : search(here, ghostTime, margin);
            MazeVertex goal = bestTarget(here, reachable, ghostTime, margin);
            if (goal != null) {
                return follow(buildPath(reachable, here, goal));
            }
        }

        List<MazeEdge> panic = panicPellet(here, ghostTime);
        return panic != null ? follow(panic) : escape(here, ghostTime);
    }

    @Override
    public List<MazeEdge> guidancePath() {
        return plan.isEmpty() ? super.guidancePath() : plan;
    }

    private MazeEdge follow(List<MazeEdge> path) {
        plan = path;
        return path.getFirst();
    }

    private Ghost[] ghosts() {
        if (ghosts == null) {
            ghosts = new Ghost[]{model.blinky(), model.pinky(), model.inky(), model.clyde()};
        }
        return ghosts;
    }

    private static double timeOf(Map<MazeVertex, Double> ghostTime, MazeVertex v) {
        return ghostTime.getOrDefault(v, Double.POSITIVE_INFINITY);
    }

    /** Tile distance, accounting for the maze wrapping around through the tunnels. */
    private double tileDistance(MazeVertex a, MazeVertex b) {
        int dx = Math.abs(a.loc().i() - b.loc().i());
        int dy = Math.abs(a.loc().j() - b.loc().j());
        return Math.min(dx, model.width() - dx) + Math.min(dy, model.height() - dy);
    }

    // ---------------------------------------------------------------
    // Where could the ghosts be?
    // ---------------------------------------------------------------

    /**
     * For each vertex, how soon the quickest dangerous ghost could be there. This is worst case:
     * a chaser might take any route, because Pinky and Inky aim at where we're going and Clyde is
     * random. Dangerous means chasing, about to stop fleeing, or about to spawn. The ghost
     * `prey` (if any) is the one we're hunting, so it's left out.
     */
    private Map<MazeVertex, Double> threatMap(Ghost prey) {
        Map<MazeVertex, Double> dist = new HashMap<>();
        DynamicMinPQ<MazeVertex> pq = new DynamicMinPQ<>();

        for (Ghost g : ghosts()) {
            if (g == prey) {
                continue;
            }
            switch (g.state()) {
                case CHASE -> seedGhost(g, dist, pq);
                case FLEE -> {
                    if (g.fleeTimeRemaining() < ENDING_FLEE_MS) {
                        seedGhost(g, dist, pq);
                    }
                }
                case WAIT -> {
                    // new ghosts always leave along the ghost starting edge
                    double untilSpawn = g.waitTimeRemaining() * baseSpeed();
                    MazeEdge start = model.graph().ghostStartingEdge();
                    if (untilSpawn < SPAWN_THREAT) {
                        relax(start.head(), untilSpawn + start.weight(), dist, pq);
                    }
                }
            }
        }

        // plain Dijkstra out from wherever the ghosts are
        while (!pq.isEmpty()) {
            MazeVertex v = pq.remove();
            for (MazeEdge e : v.outgoingEdges()) {
                relax(e.head(), dist.get(v) + e.weight(), dist, pq);
            }
        }
        return dist;
    }

    /**
     * Start the ghost search from the vertices `g` can reach next. Mid-edge it has to finish the
     * edge first. At a vertex it can go anywhere but straight back, since ghosts never backtrack.
     * (That's why a ghost right behind us isn't a problem.)
     */
    private void seedGhost(Ghost g, Map<MazeVertex, Double> dist, DynamicMinPQ<MazeVertex> pq) {
        MazeEdge e = g.currentEdge();
        double progress = g.location().progress();
        if (progress < 1) {
            relax(e.head(), (1 - progress) * e.weight(), dist, pq);
            return;
        }
        dist.put(e.head(), 0.0);
        for (MazeEdge out : e.head().outgoingEdges()) {
            if (!out.head().equals(e.tail())) {
                relax(out.head(), out.weight(), dist, pq);
            }
        }
    }

    private static void relax(MazeVertex v, double cost, Map<MazeVertex, Double> dist,
                              DynamicMinPQ<MazeVertex> pq) {
        if (cost < timeOf(dist, v)) {
            dist.put(v, cost);
            pq.put(v, cost);
        }
    }

    // ---------------------------------------------------------------
    // Hunting
    // ---------------------------------------------------------------

    /**
     * Safe path to the fleeing ghost we can catch soonest, or null if there isn't one.
     *
     * Fleeing ghosts are predictable: they run to a fixed corner by the shortest route at half
     * speed, then sit there. So we walk along that route keeping track of when the ghost gets to
     * each vertex (t) and stop at the first one we can reach no later than it does. After that
     * we can't miss, as long as it happens before the ghost stops fleeing.
     *
     * `safeReach` is the safe-reachable set that already ignores fleeing ghosts. That's only
     * wrong for a ghost about to stop fleeing (it counts as a threat), which needs its own search.
     */
    private List<MazeEdge> huntPath(MazeVertex here, Map<MazeVertex, PathEnd> safeReach) {
        List<MazeEdge> best = null;
        double bestMeet = Double.POSITIVE_INFINITY;

        for (Ghost g : ghosts()) {
            double budget = g.fleeTimeRemaining() * baseSpeed(); // flee time left, in cost units
            if (g.state() != Ghost.GhostState.FLEE || budget <= 0) {
                continue;
            }
            Map<MazeVertex, PathEnd> reachable = (g.fleeTimeRemaining() < ENDING_FLEE_MS)
                    ? search(here, threatMap(g), MARGINS[0]) : safeReach;

            MazeEdge edge = g.currentEdge();
            double progress = g.location().progress();
            double t = (progress < 1) ? (1 - progress) * edge.weight() * FLEE_SLOWDOWN : 0;
            MazeVertex ghostAt = edge.head();
            MazeVertex corner = g.target(); // only asked while fleeing, when it's a fixed corner
            List<MazeEdge> route = (corner == null) ? null
                    : Pathfinding.shortestNonBacktrackingPath(ghostAt, corner, edge);
            List<MazeEdge> steps = (route == null) ? List.of() : route;

            MazeVertex meetAt = null;
            double meetTime = Double.POSITIVE_INFINITY;
            MazeEdge incoming = edge; // the edge the ghost is on, or just came down, to reach ghostAt
            int next = 0;
            while (t * HUNT_SAFETY < budget) {
                PathEnd ours = reachable.get(ghostAt);

                if (ghostAt.equals(here)) {
                    // The ghost is about to come through our own vertex. We can't wait around for
                    // it (Pac-Mann always has to move), so go back up the edge it's coming down
                    // and meet it head-on. Running on ahead of it would just keep us fleeing.
                    if (reachable.containsKey(incoming.tail())) {
                        meetAt = incoming.tail();
                        meetTime = t;
                        break;
                    }
                } else if (ours != null && ours.cost() <= t) { // we're there first: interception
                    meetAt = ghostAt;
                    meetTime = t;
                    break;
                }

                if (next >= steps.size()) { // it's parked in its corner, we just walk over
                    if (ours != null && !ghostAt.equals(here) && ours.cost() * HUNT_SAFETY < budget) {
                        meetAt = ghostAt;
                        meetTime = ours.cost();
                    }
                    break;
                }
                incoming = steps.get(next++);
                t += incoming.weight() * FLEE_SLOWDOWN;
                ghostAt = incoming.head();
            }

            if (meetAt != null && meetTime <= MAX_HUNT && meetTime < bestMeet) {
                bestMeet = meetTime;
                best = buildPath(reachable, here, meetAt);
            }
        }
        return best;
    }

    // ---------------------------------------------------------------
    // Eating, panicking, running
    // ---------------------------------------------------------------

    /**
     * Best dot or pellet among the vertices we can safely reach: cheapest first, with a small
     * penalty for turning around, and the first one that isn't a trap wins.
     */
    private MazeVertex bestTarget(MazeVertex here, Map<MazeVertex, PathEnd> reachable,
                                  Map<MazeVertex, Double> ghostTime, double margin) {
        boolean pressed = timeOf(ghostTime, here) < PRESSED;
        MazeVertex behind = (location.progress() == 1) ? currentEdge().tail() : null;

        List<Target> targets = new ArrayList<>();
        for (Map.Entry<MazeVertex, PathEnd> entry : reachable.entrySet()) {
            MazeVertex v = entry.getKey();
            GameModel.Item item = model.itemAt(v);
            if (v.equals(here) || item == GameModel.Item.NONE) {
                continue;
            }
            PathEnd end = entry.getValue();
            double score = end.cost();
            if (end.first().head().equals(behind)) {
                score += TURN_PENALTY;
            }
            if (item == GameModel.Item.PELLET) {
                score += pelletAdjustment(v, pressed);
            }
            targets.add(new Target(score, v, end));
        }

        targets.sort(Comparator.comparingDouble(Target::score));
        for (Target t : targets) {
            if (canKeepRunning(t.vertex(), t.end().last().tail(), t.end().cost(), ghostTime,
                    margin, TRAP_RUN)) {
                return t.vertex();
            }
        }
        return null;
    }

    /**
     * Makes a pellet look closer or farther. Pellets are best eaten with chasing ghosts close
     * enough to hunt afterwards, or when we're being pressed and need them to turn and run. If
     * nobody's around the pellet would be wasted, so we save it for later.
     */
    private double pelletAdjustment(MazeVertex pellet, boolean pressed) {
        int nearby = 0;
        for (Ghost g : ghosts()) {
            if (g.state() == Ghost.GhostState.CHASE
                    && tileDistance(g.nearestVertex(), pellet) <= PELLET_GHOST_RADIUS) {
                nearby++;
            }
        }
        double adjustment = -6 * nearby;
        if (pressed) {
            adjustment -= 10;
        } else if (nearby == 0) {
            adjustment += 12;
        }
        return adjustment;
    }

    /**
     * Trap check. Say we get to `v` at cost `t` coming from `cameFrom`: can we keep going for
     * `runLeft` more without turning back and without a ghost beating us to any vertex? This
     * catches dead ends that "does it have another exit?" would miss.
     */
    private boolean canKeepRunning(MazeVertex v, MazeVertex cameFrom, double t,
                                   Map<MazeVertex, Double> ghostTime, double margin,
                                   double runLeft) {
        if (runLeft <= 0 || timeOf(ghostTime, v) - t > FAR_ENOUGH) {
            return true;
        }
        for (MazeEdge e : v.outgoingEdges()) {
            double arrival = t + e.weight();
            if (!e.head().equals(cameFrom)
                    && arrival + margin < timeOf(ghostTime, e.head())
                    && canKeepRunning(e.head(), v, arrival, ghostTime, margin,
                    runLeft - e.weight())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Nothing safe to eat. Head for the nearest pellet we can still beat the ghosts to: eating it
     * turns every ghost around and makes it flee. Null if there's no such pellet.
     */
    private List<MazeEdge> panicPellet(MazeVertex here, Map<MazeVertex, Double> ghostTime) {
        Map<MazeVertex, PathEnd> reachable = search(here, ghostTime, 0.0);
        MazeVertex best = null;
        for (Map.Entry<MazeVertex, PathEnd> entry : reachable.entrySet()) {
            MazeVertex v = entry.getKey();
            if (!v.equals(here) && model.itemAt(v) == GameModel.Item.PELLET
                    && (best == null || entry.getValue().cost() < reachable.get(best).cost())) {
                best = v;
            }
        }
        return best == null ? null : buildPath(reachable, here, best);
    }

    /** Last resort: take the edge that keeps us furthest ahead of the ghosts a few steps on. */
    private MazeEdge escape(MazeVertex here, Map<MazeVertex, Double> ghostTime) {
        MazeEdge best = null;
        double bestGap = Double.NEGATIVE_INFINITY;
        for (MazeEdge e : here.outgoingEdges()) {
            double gap = worstGap(e.head(), here, e.weight(), ghostTime, ESCAPE_DEPTH);
            if (gap > bestGap) {
                bestGap = gap;
                best = e;
            }
        }
        plan = (best == null) ? List.of() : List.of(best);
        return best;
    }

    /**
     * Our smallest lead over the ghosts (their arrival time minus ours) along the best route of up
     * to `depth` more edges from `v`. We got to `v` from `from` at cost `t`. A dead end counts
     * against us since we'd have to turn around inside it.
     */
    private double worstGap(MazeVertex v, MazeVertex from, double t,
                            Map<MazeVertex, Double> ghostTime, int depth) {
        double gap = timeOf(ghostTime, v) - t;
        if (depth == 0) {
            return gap;
        }
        double bestOnward = Double.NEGATIVE_INFINITY;
        for (MazeEdge e : v.outgoingEdges()) {
            if (!e.head().equals(from)) {
                bestOnward = Math.max(bestOnward,
                        worstGap(e.head(), v, t + e.weight(), ghostTime, depth - 1));
            }
        }
        return (bestOnward == Double.NEGATIVE_INFINITY) ? gap - 3 : Math.min(gap, bestOnward);
    }

    // ---------------------------------------------------------------
    // Searching
    // ---------------------------------------------------------------

    /**
     * Dijkstra from `src` that only enters a vertex if we'd arrive at least `margin` ahead of
     * every dangerous ghost. Gives back every safely reachable vertex. Unlike ghosts, Pac-Mann
     * can turn around, so there's no backtracking rule here.
     */
    private Map<MazeVertex, PathEnd> search(MazeVertex src, Map<MazeVertex, Double> ghostTime,
                                            double margin) {
        Map<MazeVertex, PathEnd> best = new HashMap<>();
        Set<MazeVertex> done = new HashSet<>();
        DynamicMinPQ<MazeVertex> frontier = new DynamicMinPQ<>();

        best.put(src, new PathEnd(0, null, null));
        frontier.put(src, 0);

        while (!frontier.isEmpty()) {
            MazeVertex v = frontier.remove();
            done.add(v);
            PathEnd vEnd = best.get(v);

            for (MazeEdge e : v.outgoingEdges()) {
                MazeVertex w = e.head();
                double cost = vEnd.cost() + e.weight();
                if (done.contains(w) || cost + margin >= timeOf(ghostTime, w)) {
                    continue; // already settled, or a ghost could beat us there
                }
                if (!best.containsKey(w) || cost < best.get(w).cost()) {
                    MazeEdge first = (vEnd.first() == null) ? e : vEnd.first();
                    best.put(w, new PathEnd(cost, e, first));
                    frontier.put(w, cost);
                }
            }
        }
        return best;
    }

    /** Walk back from `dst` along each vertex's last edge to rebuild the path from `src`. */
    private static List<MazeEdge> buildPath(Map<MazeVertex, PathEnd> reachable, MazeVertex src,
                                            MazeVertex dst) {
        List<MazeEdge> path = new ArrayList<>();
        for (MazeVertex v = dst; !v.equals(src); v = reachable.get(v).last().tail()) {
            path.addFirst(reachable.get(v).last());
        }
        return path;
    }
}