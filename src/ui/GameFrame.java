package ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.event.*;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

import graph.MazeGraph;
import model.GameModel;
import util.Randomness;

/**
 * A window that allows playing an interactive game of PacMann.  Consists of a score/lives label,
 * buttons for pausing the current game and creating a new game, and a game board view that supports
 * keyboard input.
 */
public class GameFrame extends JFrame implements KeyListener {

    /* ****************************************************************
     * Fields for the application's model                             *
     ******************************************************************/

    /**
     * The possible states of the graphical application.
     * <p> RUNNING = The game is actively running
     * <p> PAUSED = A life has started, but the game is not actively running
     * <p> LIFESTART = Ready to begin a new life
     */
    public enum PlayState {RUNNING, PAUSED, LIFESTART}

    /**
     * The current state of this application. To ensure the change propagates correctly, the value
     * of this field should only be updated through the `updatePlayState.accept()` method.
     */
    private PlayState state;

    /**
     * Creates new random game models with the parameters passed to the `GameFrame` constructor.
     */
    private final Supplier<GameModel> modelBuilder;

    /**
     * The state and logic of the current game being played in this window.
     */
    private GameModel model;

    /* ****************************************************************
     * Fields for the application's view                              *
     ******************************************************************/

    /**
     * The component for displaying the current game state and responding to user input related to
     * game actions.
     */
    private GameBoard gameBoard;

    /* ****************************************************************
     * Field for the application's controller                         *
     ******************************************************************/

    /**
     * The amount of time (in milliseconds) that elapses between game frames.
     */
    public static final int FRAME_DURATION = 16; // milliseconds

    /**
     * Fires events at a regular interval to signal the drawing of the next frame
     */
    private final Timer timer;

    /**
     * Used to update the score label in response to a change in the score/life count in the model.
     */
    private PropertyChangeListener updateScoreLabel;

    /**
     * Used to update the text of the play/pause button in response to a change in the state.
     */
    private Consumer<PlayState> updatePlayState;

    /* ****************************************************************
     * Constructor                                                    *
     ******************************************************************/

    /**
     * Create a new window for playing interactive games of PacMann.  All games will have boards
     * with `height` rows and `width` columns.  If `withAI` is true, the player actor will be
     * controlled by AI; otherwise, it will be controlled by user input.  If `showPaths` is true,
     * then the "guidance paths" of actors will be displayed (for debugging purposes).  `seed`
     * determines the sequence of random values used in map creation and AI logic.
     */
    public GameFrame(int width, int height, boolean withAI, long seed) {
        super("PacMann");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        timer = new Timer(FRAME_DURATION, e -> model.updateActors(FRAME_DURATION));
        initializeComponentHierarchy();
        gameBoard.requestFocusInWindow(); // Give the game board keyboard focus

        // set up model
        final Randomness[] randomness = {new Randomness(seed)};
        // Here, we use this "array trick" to capture the `Randomness` object within the lambda.
        // We don't need the `Randomness` to be a field accessible elsewhere within this class.
        modelBuilder = () -> {
            randomness[0] = randomness[0].next();
            return GameModel.newGame(width, height, withAI, randomness[0]);
        };
        newGame();

        // Auto-pause when window is hidden/closed
        addHierarchyListener((HierarchyEvent e) -> {
            if (((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0)
                    && !isShowing() && state == PlayState.RUNNING) {
                timer.stop();
                updatePlayState.accept(PlayState.PAUSED);
            }
        });
        pack();
    }

    /* ****************************************************************
     * View / Controller set-up                                       *
     ******************************************************************/

    /**
     * Initializes and arranges the components in the application frame. The top of the frame
     * includes a label that displays the users total score and remaining number of lives. The
     * middle of the frame shows the Pac-Mann `GameBoard` panel. The bottom of the frame includes
     * two buttons, one to start a new game and the other to start/pause the current game.
     */
    private void initializeComponentHierarchy() {
        add(createScoreLabel(), BorderLayout.NORTH);

        gameBoard = new GameBoard();
        gameBoard.addKeyListener(this);
        add(gameBoard, BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel();
        buttonPanel.setOpaque(true);
        buttonPanel.setBackground(Color.BLACK);

        buttonPanel.add(createGraphToggle());
        buttonPanel.add(createNewGameButton());
        buttonPanel.add(createPlayPauseButton());
        buttonPanel.add(createPathToggle());

        add(buttonPanel, BorderLayout.SOUTH);
    }

    /**
     * Constructs and returns a JCheckBox that allows the user to toggle whether the vertices
     * and edges of the maze graph are visualized in the application.
     */
    private JCheckBox createGraphToggle() {
        JCheckBox showGraphToggle = new JCheckBox("Show Graph");
        showGraphToggle.setForeground(Color.WHITE);
        showGraphToggle.setRequestFocusEnabled(false);
        showGraphToggle.addActionListener( e -> gameBoard.toggleGraph());
        return showGraphToggle;
    }

    /**
     * Constructs and returns a JLabel that displays the current score and number of remaining lives
     * to the user. The text of this label can be updated using the `updateScoreLabel` listener.
     */
    private JLabel createScoreLabel() {
        JLabel scoreLabel = new JLabel("Score  |  Lives", SwingConstants.CENTER);
        scoreLabel.setOpaque(true);
        scoreLabel.setBorder(new EmptyBorder(10, 10, 10, 10));
        scoreLabel.setBackground(Color.BLACK);
        scoreLabel.setForeground(Color.WHITE);
        scoreLabel.setFont(scoreLabel.getFont().deriveFont(30.0f));
        updateScoreLabel = e -> scoreLabel.setText("Score: " + model.score() + "  |  Lives: " + model.numLives());
        return scoreLabel;
    }

    /**
     * Constructs and returns a "new game" button that stops the current game (if it is running) and
     * resets the `GameModel` to refer to a newly-constructed maze.
     */
    private JButton createNewGameButton() {
        JButton newGameButton = new JButton("New game");
        newGameButton.setFont(newGameButton.getFont().deriveFont(20.0f));
        newGameButton.setRequestFocusEnabled(false);
        newGameButton.addActionListener(e -> {
            timer.stop();
            newGame();
        });
        return newGameButton;
    }

    /**
     * Constructs and returns a "play/pause" button that allows the user to toggle between the running
     * and not running states of the game. The text of this button is updated to match the current
     * application state using the `updatePlayState` listener.
     */
    private JButton createPlayPauseButton() {
        JButton playPauseButton = new JButton("Start");
        playPauseButton.setFont(playPauseButton.getFont().deriveFont(20.0f));
        playPauseButton.setRequestFocusEnabled(false); // Allows board to process all key input
        playPauseButton.addActionListener(e -> processStartPause());
        updatePlayState = (newState) -> {
            state = newState;
            if (state == PlayState.RUNNING) {
                timer.start();
            } else {
                timer.stop();
            }
            playPauseButton.setText(switch (state) {
                case PlayState.LIFESTART -> "Start";
                case PlayState.RUNNING -> "Pause";
                case PlayState.PAUSED -> "Play";
            });
        };
        return playPauseButton;
    }

    /**
     * Processes a press of the start/pause button. Toggles between the RUNNING and PAUSED
     * PlayStates.
     */
    public void processStartPause() {
        updatePlayState.accept(state == PlayState.RUNNING ? PlayState.PAUSED : PlayState.RUNNING);
    }

    /**
     * Constructs and returns a JCheckBox that allows the user to toggle whether the vertices
     * and edges of the maze graph are visualized in the application.
     */
    private JCheckBox createPathToggle() {
        JCheckBox showPathToggle = new JCheckBox("Show Chase Paths");
        showPathToggle.setForeground(Color.WHITE);
        showPathToggle.setRequestFocusEnabled(false);
        showPathToggle.addActionListener( e -> gameBoard.togglePaths());
        return showPathToggle;
    }

    /* ****************************************************************
     * New Game Logic (Model)                                         *
     ******************************************************************/

    /**
     * Replace the current game with a new game corresponding to the next source of randomness and
     * update the UI widgets and listeners to reflect this change.
     */
    private void newGame() {
        updatePlayState.accept(PlayState.LIFESTART);

        if (model != null) {
            model.removeAllPropertyChangeListeners(); // clean up stale listeners in old model
        }

        model = modelBuilder.get(); // generate new random model
        gameBoard.setModel(model); // update board to use new game model

        model.addPropertyChangeListener("score", updateScoreLabel);
        model.addPropertyChangeListener("lives", updateScoreLabel);
        updateScoreLabel.propertyChange(null); // initialize score label

            // TODO 5.1A: Add a property change listener to detect a change to the "game_state" property.
            //  The method `e.getNewValue()` of its `PropertyEvent` parameter `e` returns an Object
            //  with dynamic type `GameModel.GameState`. If the player is not actively `PLAYING`
            //  the game, the timer should be stopped. If the game ended in a `VICTORY`, then call
            //  `showWinMessage()`. If the game ended in a `DEFEAT`, call `showLoseMessage()`.
            //  Otherwise, update the play state to begin the next life.
        PropertyChangeListener updateGameState = e -> {
            switch (e.getNewValue()) {
                case GameModel.GameState.VICTORY -> {
                    timer.stop();
                    showWinMessage();
                }
                case GameModel.GameState.DEFEAT -> {
                    timer.stop();
                    showLoseMessage();
                }
                case GameModel.GameState.PLAYING -> updatePlayState.accept(PlayState.RUNNING);
                case null, default -> {
                    timer.stop();
                    updatePlayState.accept(PlayState.LIFESTART);
                }
            }
        };

        model.addPropertyChangeListener("game_state", updateGameState);
    }

    /**
     * Show a modal dialog indicating that the current game has been won.
     */
    private void showWinMessage() {
        final JOptionPane optionPane = new JOptionPane(
                "Congratulations You Won!\n" +
                        "Final Score: " + model.score(),
                JOptionPane.PLAIN_MESSAGE,
                JOptionPane.DEFAULT_OPTION
        );
        final JDialog dialog = new JDialog(this,
                "Victory",
                true);
        dialog.setContentPane(optionPane);
        dialog.setDefaultCloseOperation(
                JDialog.DISPOSE_ON_CLOSE);
        dialog.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent we) {
                newGame();
            }
        });
        optionPane.addPropertyChangeListener(
                new PropertyChangeListener() {
                    public void propertyChange(PropertyChangeEvent e) {
                        String prop = e.getPropertyName();

                        if (dialog.isVisible()
                                && (e.getSource() == optionPane)
                                && (prop.equals(JOptionPane.VALUE_PROPERTY))) {
                            newGame();
                            dialog.setVisible(false);
                        }
                    }
                });

        dialog.pack();
        dialog.setVisible(true);
    }

    /**
     * Show a modal dialog indicating that the current game has been lost.
     */
    private void showLoseMessage() {
        final JOptionPane optionPane = new JOptionPane(
                "You Lost!\n" +
                        "Final Score: " + model.score(),
                        JOptionPane.PLAIN_MESSAGE,
                        JOptionPane.DEFAULT_OPTION
                );
        final JDialog dialog = new JDialog(this,
                "Defeat",
                true);
        dialog.setContentPane(optionPane);
        dialog.setDefaultCloseOperation(
                JDialog.DISPOSE_ON_CLOSE);
        dialog.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent we) {
                newGame();
            }
        });
        optionPane.addPropertyChangeListener(
                new PropertyChangeListener() {
                    public void propertyChange(PropertyChangeEvent e) {
                        String prop = e.getPropertyName();

                        if (dialog.isVisible()
                                && (e.getSource() == optionPane)
                                && (prop.equals(JOptionPane.VALUE_PROPERTY))) {
                            newGame();
                            dialog.setVisible(false);
                        }
                    }
                });

        dialog.pack();
        dialog.setVisible(true);
    }

    /* ****************************************************************
     * KeyListener Interface                                          *
     ******************************************************************/

    @Override
    public void keyTyped(KeyEvent e) {
        // do nothing
    }

    /**
     * Responds to the key pressed by the user by carrying out an action.
     * When the left arrow or letter 'a' key is pressed, this is interpreted as a
     * LEFT directional command, and the model should be updated to reflect this. Similarly,
     * pressing the right arrow or letter 'd' is interpreted as a RIGHT directional command.
     * The up arrow and letter 'w' are interpreted as UP directional commands. The down arrow
     * and letter 's' are interpreted as DOWN directional commands. Pressing the space key
     * should have the same effect as pressing the start/pause button in the GUI. Also, when
     * directional commands are entered when the game is PAUSED or between lives (in state
     * LIFESTART), the game should begin RUNNING and the timer should start.
     */
    @Override
    public void keyPressed(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_LEFT || e.getKeyCode() == KeyEvent.VK_A) {
            model.updatePlayerCommand(MazeGraph.Direction.LEFT);
            if (state != PlayState.RUNNING) {
                processStartPause();
            }
        } else if (e.getKeyCode() == KeyEvent.VK_DOWN || e.getKeyCode() == KeyEvent.VK_S) {
            model.updatePlayerCommand(MazeGraph.Direction.DOWN);
            if (state != PlayState.RUNNING) {
                processStartPause();
            }
        }  else if (e.getKeyCode() == KeyEvent.VK_UP || e.getKeyCode() == KeyEvent.VK_W) {
            model.updatePlayerCommand(MazeGraph.Direction.UP);
            if (state != PlayState.RUNNING) {
                processStartPause();
            }
        }  else if (e.getKeyCode() == KeyEvent.VK_RIGHT || e.getKeyCode() == KeyEvent.VK_D) {
            model.updatePlayerCommand(MazeGraph.Direction.RIGHT);
            if (state != PlayState.RUNNING) {
                processStartPause();
            }
        }
        else if (e.getKeyCode() == KeyEvent.VK_SPACE) {
            processStartPause();
        }

    }

    @Override
    public void keyReleased(KeyEvent e) {
        // do nothing
    }
}
