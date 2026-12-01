package model;

import java.util.List;
import graph.MazeGraph;
import graph.MazeGraph.Direction;
import graph.MazeGraph.MazeEdge;
import graph.MazeGraph.IPair;
import graph.MazeGraph.MazeVertex;

public class PacMannManual extends PacMann{

    /**
     * Construct a PacMannManual character associated to the given `model`.
     */
    public PacMannManual(GameModel model) {
        super(model);
        reset();
    }

    @Override
    public MazeEdge nextEdge() {
        if (nearestVertex().edgeInDirection(model.playerCommand()) != null) {
            return nearestVertex().edgeInDirection(model.playerCommand());
        } else if (nearestVertex().edgeInDirection(currentEdge().direction()) != null) {
            return nearestVertex().edgeInDirection(currentEdge().direction());
        } else {
            return null;
        }
    }
}
