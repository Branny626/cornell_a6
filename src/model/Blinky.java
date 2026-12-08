package model;

import java.awt.Color;
import graph.MazeGraph.MazeVertex;

/**
 * A blinky ghost in the game of PacMann. The red ghost who enters the game after 2 seconds.
 * Blinky chases after PacMann's nearestVertex() in the CHASE state, and targets the
 * northwest corner otherwise.
 */
public class Blinky extends Ghost {

    /**
     * Construct blinky associated to the given `model` with the color red and an initial delay of 2000 ms
     */
    public Blinky (GameModel model) {
        super(model, Color.red, 2000);
    }

    /**
     * This method has two behaviors depending on the ghosts state:
     * CHASE: returns the closest vertex to pacMann
     * Not CHASE: returns the vertex that corresponds to (2,2)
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
