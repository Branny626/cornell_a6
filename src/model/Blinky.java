package model;

import java.awt.Color;
import graph.MazeGraph.MazeVertex;

public class Blinky extends Ghost {

    /**
     * Construct a ghost associated to the given `model` with the color red and an initial delay of 2000 ms
     */
    public Blinky (GameModel model) {
        super(model, Color.red, 2000);
    }

    /**
     * When state == CHASE, returns the closest vertex to pacMann
     * When state != CHASE, returns the vertex that corresponds to (2,2)
     */
    @Override
    protected MazeVertex target() {
        if (state == GhostState.CHASE) {
            return model.pacMann().nearestVertex();
        }  else if (state == GhostState.FLEE) {
            return model.graph().closestTo(2, 2);
        } else {
            return model.graph().closestTo(2, 2);
        }
    }
}
