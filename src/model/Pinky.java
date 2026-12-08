package model;

import java.awt.Color;
import graph.MazeGraph;
import graph.MazeGraph.MazeVertex;

/**
 * A Pinky ghost in the game of PacMann. The pink ghost who enters the game after 4 seconds.
 * Pinky targets the coordinate that is 3 units in front of PacMann in the CHASE state,
 * and targets the northeast corner otherwise.
 */
public class Pinky extends Ghost {

    /**
     * Construct Pinky associated to the given `model` with the color pink and an initial delay of 4000 ms
     */
    public Pinky (GameModel model) {
        super(model, Color.pink, 4000);
    }

    /**
     * This method has two behaviors depending on the ghosts state:
     * CHASE: returns the vertex that is approximately 3 units away from PacMann
     * in the current direction that PacMann is facing.
     * Not CHASE: returns the vertex that corresponds to (model.height()-3, 2)
     */
    @Override
    protected MazeVertex target() {
        if (state == GhostState.CHASE) {
            MazeVertex v = model.pacMann().nearestVertex();
            MazeGraph.Direction d = model.pacMann().currentEdge().direction();
            switch (d) {
                case UP -> {
                    return model.graph().closestTo(v.loc().i(), v.loc().j() - 3);
                }
                case RIGHT -> {
                    return model.graph().closestTo(v.loc().i() + 3, v.loc().j());
                }
                case DOWN -> {
                    return model.graph().closestTo(v.loc().i(), v.loc().j()+ 3);
                }
                case LEFT -> {
                    return model.graph().closestTo(v.loc().i() - 3, v.loc().j());
                }
            }
            return null;
        }  else if (state == GhostState.FLEE) {
            return model.graph().closestTo(model.width() - 3, 2);
        } else {
            return model.graph().closestTo(model.width() - 3, 2);
        }
    }
}
