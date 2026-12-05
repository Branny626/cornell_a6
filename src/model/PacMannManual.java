package model;


import graph.MazeGraph.MazeEdge;

public class PacMannManual extends PacMann{

    /**
     * Construct a PacMannManual character associated to the given `model`.
     */
    public PacMannManual(GameModel model) {
        super(model);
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
