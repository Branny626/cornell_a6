package model;

import java.awt.Color;

import graph.MazeGraph;
import graph.MazeGraph.IPair;
import graph.MazeGraph.MazeVertex;

public class Pinky extends Ghost {

    public Pinky (GameModel model) {
        super(model, Color.pink, 4000);
    }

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
