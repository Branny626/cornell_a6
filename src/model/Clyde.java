package model;

import java.awt.Color;
import java.util.Random;
import java.lang.Math;
import graph.MazeGraph.MazeVertex;

public class Clyde extends Ghost {
    Random rand;
    public Clyde (GameModel model, Random rand) {
        super(model, Color.orange, 8000);
        this.rand = rand;
    }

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
