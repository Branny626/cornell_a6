package model;

import java.awt.Color;
import graph.MazeGraph.IPair;
import graph.MazeGraph.MazeVertex;

public class Blinky extends Ghost {

    public Blinky (GameModel model) {
        super(model, Color.red, 2000);
    }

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
