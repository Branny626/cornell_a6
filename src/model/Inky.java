package model;

import java.awt.Color;

import graph.MazeGraph.IPair;
import graph.MazeGraph.MazeVertex;

public class Inky extends Ghost {

    public Inky (GameModel model) {
        super(model, Color.cyan, 6000);
    }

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
