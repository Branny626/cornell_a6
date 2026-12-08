package model;

import java.awt.Color;
import java.util.Random;
import java.lang.Math;
import graph.MazeGraph.MazeVertex;

/**
 * A clyde ghost in the game of PacMann. The orange ghost who enters the game after 8 seconds.
 * In the CHASE state, Clyde chases after PacMann's nearestVertex() when it is 10 units away and
 * selects a random target when it is closer than 10 units. Otherwise, Claude targets the
 * southeast corner of the board.
 */
public class Clyde extends Ghost {
    // A Random object that determines where Clyde's target is
    Random rand;

    /**
     * Construct clyde associated to the given `model` with the color orange and an initial delay of 8000 ms
     * Initializes this object's 'rand' variable to be defined as the given 'rand'
     */
    public Clyde (GameModel model, Random rand) {
        super(model, Color.orange, 8000);
        this.rand = rand;
    }

    /**
     * This method has two behaviors depending on the ghosts state:
     * CHASE: if the distance is from Clyde to PacMann is greater than
     * 10, Clyde has the same behavior as blinky. If the distance is less than 10,
     * Clyde chooses to target a random coordinate on the maze grid.
     * Not CHASE: returns the vertex that corresponds to (model.widht()-3, model.height()-3)
     */
    @Override
    protected MazeVertex target() {
        if (state == GhostState.CHASE) {
            MazeVertex pacMann = model.pacMann().nearestVertex();
            double xDistance = Math.pow(nearestVertex().loc().i() - pacMann.loc().i(), 2);
            double yDistance = Math.pow(nearestVertex().loc().j() - pacMann.loc().j(), 2);
            double distance = Math.sqrt(xDistance+yDistance);

            if (distance >= 10.0) {
                return model.pacMann().nearestVertex();
            } else {
                int randX = rand.nextInt(model.width());
                int randY = rand.nextInt(model.height());
                return model.graph().closestTo(randX, randY);
            }
        }  else if (state == GhostState.FLEE) {
            return model.graph().closestTo(model.width()-3, model.height()-3);
        } else {
            return model.graph().closestTo(model.width()-3, model.height()-3);
        }
    }
}
