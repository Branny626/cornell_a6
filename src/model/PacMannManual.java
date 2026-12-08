package model;


import graph.MazeGraph.MazeEdge;

/**
 * The yellow protagonist of the game who seeks to eat the dots in the board maze while evading
 * capture by the ghosts. Controls PacMann's navigation through user input. Takes in inputs from
 * 'wasd' and the arrow keys.
 */
public class PacMannManual extends PacMann{

    /**
     * Construct a PacMannManual character associated to the given `model`.
     */
    public PacMannManual(GameModel model) {
        super(model);
    }

    /**
     * Returns the next edge that this actor will traverse in the game graph. PacMann will move in
     * the direction corresponding with the player's input whenever possible and will continue in
     * its previous direction if this is not possible. If both are not possible, it will return null.
     * Will only be called when this actor is standing on a vertex, which must equal the returned edge's tail.
     */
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
