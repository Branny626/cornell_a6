package model;

import java.awt.Color;
import graph.MazeGraph.MazeVertex;

/**
 * A inky ghost in the game of PacMann. The cyan ghost who enters the game after 6 seconds.
 * Inky targets the coordinate that makes PacMann's nearestVertex() the midpoint between its target
 * and Blinky's nearestVertex() in the CHASE state, and targets the southwest corner otherwise.
 */
public class Inky extends Ghost {

    /**
     * Construct inky associated to the given `model` with the color cyan and an initial delay of 6000 ms
     */
    public Inky (GameModel model) {
        super(model, Color.cyan, 6000);
    }

    /**
     * This method has two behaviors depending on the ghosts state:
     * CHASE: returns the vertex so that PacMann's nearestVertex() is the midpoint between Blinky's
     * nearestVertex() and this vertex, using  closestTo() to approximate that vertex.
     * Not CHASE: returns the vertex that corresponds to (2, model.height()-3)
     */
    @Override
    protected MazeVertex target() {
        if (state == GhostState.CHASE) {
            MazeVertex pacMann = model.pacMann().nearestVertex();
            MazeVertex blinky = model.blinky().nearestVertex();
            return model.graph().closestTo(2 * pacMann.loc().i() - blinky.loc().i(),
                    2 * pacMann.loc().j() - blinky.loc().j());
        }  else if (state == GhostState.FLEE) {
            return model.graph().closestTo(2, model.height()-3);
        } else {
            return model.graph().closestTo(2, model.height()-3);
        }
    }
}
