package controller;

import model.game.GameModel;
import model.networks.*;
import model.physics.BendPoint;
import view.frames.NetworkPanel;
import utils.Logger;

import java.awt.Color;
import java.awt.Point;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

// Implement KeyListener or extend KeyAdapter
public class NetworkController extends MouseAdapter implements java.awt.event.KeyListener {
    private GameModel gameModel;
    private NetworkPanel view;
    private Port dragStartPort = null;
    
    // Constants for UI interactions
    private static final int BEND_POINT_COST = 1;
    private static final double BEND_POINT_RADIUS = 20.0;
    private static final double CURVE_CLICK_TOLERANCE = 8.0;
    private static final double LINE_CLICK_TOLERANCE = 10.0;
    private static final int DEBUG_COINS_TO_ADD = 5;
    
    // Phase 2: Bend point management (following reference implementation)
    private Wire selectedWireForCurveDrag = null;
    private BendPoint selectedCurve = null;

    public NetworkController(GameModel model, NetworkPanel view) {
        this.gameModel = model;
        this.view = view;
    }

    public void toggleExecutionAction() {
        if (!gameModel.isGameRunning()) {
            // Start execution
            gameModel.startExecution();
        } else if (gameModel.isGamePaused()) {
            // Resume execution
            gameModel.resumeExecution();
        } else {
            // Pause execution
            gameModel.pauseExecution();
        }
        view.updateStatsDisplay(); // Update button text & stats
    }

    public void reDesignAction() {
        gameModel.reDesign();
        view.updateStatsDisplay(); // Update button visibility & stats
    }

    public void restartLevel() {
        // Reset the game to its initial state (snapshot 0)
        gameModel.restartFromInitialSnapshot(); 
        view.updateStatsDisplay();
        view.repaint();
        // System.out.println("Level restarted - returning to design mode."); // Message can be updated if needed
    }

    public void addNetworkSystem(NetworkSystem system) {
        if (gameModel != null && gameModel.getNetworkModel() != null) {
            gameModel.getNetworkModel().addSystem(system);
            view.repaint();
        }
    }
    
    // Phase 2: Mouse handling methods following reference implementation
    
    private void handleLeftClick(Point clickPoint) {
        if (gameModel.isGameRunning()) return;
        
        Port clickedPort = findPortAtPoint(clickPoint);
        if (clickedPort != null) {
            if (dragStartPort == null) {
                dragStartPort = clickedPort;
                view.setFirstPortForWire(clickedPort);
                clickedPort.setSelectedForConnection(true);
                // Port selected for connection
            } else {
                createWireConnection(dragStartPort, clickedPort);
                resetWireSelection();
            }
            view.repaint();
        } else if (dragStartPort != null) {
            // Clicked empty space - cancel connection
            resetWireSelection();
            view.repaint();
        }
    }
    
    private void handleMiddleClick(Point clickPoint) {
        if (gameModel.isGameRunning()) return;
        
        Wire wireForCurve = findWireAtPoint(clickPoint);
        if (wireForCurve != null && wireForCurve.canAddCurve()) {
            if (gameModel.getCoins() >= BEND_POINT_COST) {
                // Store original total wire length
                double originalTotalLength = gameModel.getNetworkModel().getCurrentWireLength();
                
                // Add curve and update path
                if (wireForCurve.addCurve(clickPoint, BEND_POINT_RADIUS)) {
                    // Recalculate total wire length
                    gameModel.getNetworkModel().updateTotalWireLength();
                    double newTotalLength = gameModel.getNetworkModel().getCurrentWireLength();
                    
                    // Check wire length limit
                    if (newTotalLength <= gameModel.getNetworkModel().getWireLengthLimit()) {
                        // Valid - deduct cost
                        gameModel.getNetworkModel().setPlayerCoins(gameModel.getCoins() - BEND_POINT_COST);
                        
                        Logger.info("Bend point added for " + BEND_POINT_COST + " coin. Remaining: " + gameModel.getCoins());
                        // Wire length updated
                        gameModel.triggerStatsUpdate();
                        view.repaint();
                    } else {
                        // Revert if length limit exceeded
                        wireForCurve.removeCurve(wireForCurve.getCurveCount() - 1);
                        gameModel.getNetworkModel().setCurrentWireLength(originalTotalLength);
                        Logger.warn("Wire length limit exceeded, can't add bend point.");
                    }
                }
            } else {
                Logger.warn("Not enough coins to add bend point. Cost: " + BEND_POINT_COST + " coin");
            }
        }
    }
    
    private void handleRightClick(Point clickPoint) {
        if (gameModel.isGameRunning()) return;
        
        Wire wireToRemove = findWireAtPoint(clickPoint);
        if (wireToRemove != null) {
            gameModel.getNetworkModel().removeWire(wireToRemove);
            // Update total wire length after removal
            gameModel.getNetworkModel().updateTotalWireLength();
            gameModel.triggerStatsUpdate();
            Logger.info("Wire removed. Total length: " + 
                         String.format("%.1f", gameModel.getNetworkModel().getCurrentWireLength()));
            view.repaint();
        }
    }

    // ... (Keep ALL existing MouseAdapter methods: mouseClicked, mousePressed, etc.) ...
    @Override
    public void mouseClicked(MouseEvent e) {
        Point clickPoint = e.getPoint();
        
        // Handle different mouse buttons like reference implementation
        if (e.getButton() == MouseEvent.BUTTON1) {
            // Left-click: Port connection
            handleLeftClick(clickPoint);
        } else if (e.getButton() == MouseEvent.BUTTON2) {
            // Middle-click: Add bend point
            handleMiddleClick(clickPoint);
        } else if (e.getButton() == MouseEvent.BUTTON3) {
            // Right-click: Remove wire
            handleRightClick(clickPoint);
        }
        
        view.getParent().requestFocusInWindow();
    }
    
    /**
     * Reset wire selection state
     */
    private void resetWireSelection() {
        if (dragStartPort != null) {
            dragStartPort.setSelectedForConnection(false);
            dragStartPort = null;
        }
        view.setFirstPortForWire(null);
        view.setCurrentMouseForWire(null);
        view.setTemporaryWireColor(Color.gray);
        gameModel.setTemporaryWireLength(0.0);
        view.repaint();
    }
    
    /**
     * Create wire connection between two ports
     */
    private void createWireConnection(Port sourcePort, Port destPort) {
        NetworkModel currentNetworkModel = gameModel.getNetworkModel();
        
        // Validate connection before creating wire
        if (!isValidConnection(sourcePort, destPort)) {
            Logger.warn("Invalid connection attempt: " + getConnectionErrorMessage(sourcePort, destPort));
            return;
        }
        
        Point startPos = sourcePort.getAbsolutePosition();
        Point endPos = destPort.getAbsolutePosition();
        double wireLength = NetworkModel.calculateWireLength(startPos, endPos);
        
        if (currentNetworkModel.canAddWire(wireLength)) {
            Port actualSource = (sourcePort.getIoType() == IOType.OUTPUT) ? sourcePort : destPort;
            Port actualDest = (sourcePort.getIoType() == IOType.INPUT) ? sourcePort : destPort;
            
                         // Phase 2: Create Wire using simplified unified class
             Wire newWire = new Wire(actualSource, actualDest, Color.CYAN);
            
            // Check if wire intersects with any systems (Phase 2 requirement)
            boolean intersectsSystem = false;
            for (NetworkSystem system : currentNetworkModel.getSystems()) {
                if (newWire.intersectsWithSystem(system)) {
                    intersectsSystem = true;
                    break;
                }
            }
            
            if (intersectsSystem) {
                Logger.info("Wire created but intersects with a network system.");
                Logger.info("You can start execution only after adding bend points to route around obstacles.");
            }
            
            // Always create wire - player can fix routing later with bend points
            currentNetworkModel.addWire(newWire);
            // Ensure total wire length is accurate
            currentNetworkModel.updateTotalWireLength();
            Logger.info("Wire created successfully! Total length: " + 
                         String.format("%.1f", currentNetworkModel.getCurrentWireLength()));
            utils.SoundManager.playSound(utils.SoundManager.SoundEffect.WIRE_CONNECTED);
            gameModel.triggerStatsUpdate();
        } else {
            Logger.warn("Wire length limit exceeded. Current: " + wireLength + ", Limit: " + currentNetworkModel.getWireLengthLimit());
        }
    }
    @Override
    public void mousePressed(MouseEvent e) {
        if (gameModel.isGameRunning()) {
            return;
        }
        
        // Phase 2: Check for bend point dragging (following reference implementation)
        for (Wire wire : gameModel.getNetworkModel().getWires()) {
            for (BendPoint curve : wire.getCurves()) {
                java.awt.geom.Point2D.Double curvePos = curve.getPosition();
                if (curvePos.distance(e.getPoint()) <= CURVE_CLICK_TOLERANCE) {
                    selectedWireForCurveDrag = wire;
                    selectedCurve = curve;
                    return;
                }
            }
        }
        view.getParent().requestFocusInWindow();
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        // Phase 2: Handle bend point dragging with real-time wire length updates
        if (selectedCurve != null && selectedWireForCurveDrag != null) {
            // Store original position and total wire length
            java.awt.geom.Point2D.Double originalPos = selectedCurve.getPosition();
            double originalTotalLength = gameModel.getNetworkModel().getCurrentWireLength();

            // Update bend point position
            selectedCurve.setPosition(new java.awt.geom.Point2D.Double(e.getX(), e.getY()));
            selectedWireForCurveDrag.updatePathPoints();
            selectedWireForCurveDrag.updateLength();

            // Recalculate total wire length
            gameModel.getNetworkModel().updateTotalWireLength();
            double newTotalLength = gameModel.getNetworkModel().getCurrentWireLength();

            // Check wire length limit
            if (newTotalLength > gameModel.getNetworkModel().getWireLengthLimit()) {
                // Revert if length limit exceeded
                selectedCurve.setPosition(originalPos);
                selectedWireForCurveDrag.updatePathPoints();
                selectedWireForCurveDrag.updateLength();
                gameModel.getNetworkModel().setCurrentWireLength(originalTotalLength);
                Logger.warn("Wire length limit exceeded, curve movement reverted.");
            } else {
                // Valid move - trigger stats update to refresh HUD
                gameModel.triggerStatsUpdate();
            }

            view.repaint();
        }
        view.getParent().requestFocusInWindow();
    }
    
    @Override
    public void mouseMoved(MouseEvent e) {
        // Show wire preview when a port is selected
        if (dragStartPort != null) {
            view.setCurrentMouseForWire(e.getPoint());
            Point currentMousePoint = e.getPoint();
            Port hoveredPort = findPortAtPoint(currentMousePoint);
            
            // Update wire preview color based on validity
            if (hoveredPort != null && isValidConnection(dragStartPort, hoveredPort)) {
                view.setTemporaryWireColor(Color.GREEN);
            } else if (hoveredPort != null) {
                view.setTemporaryWireColor(Color.RED);
            } else {
                view.setTemporaryWireColor(Color.GRAY);
            }
            
            view.repaint();
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (gameModel.isGameRunning()) return;

        // Phase 2: Reset bend point drag state
        selectedWireForCurveDrag = null;
        selectedCurve = null;

        // No additional logic needed - wire creation is now handled in mouseClicked
        view.getParent().requestFocusInWindow();
    }
    // --- KeyListener Methods ---

    @Override
    public void keyTyped(KeyEvent e) {
        // Not used, but required by interface
    }

    @Override
    public void keyPressed(KeyEvent e) {
        if (gameModel.isGameExecuting()) {
            // Don't allow manual time control during execution
            return;
        }
        
        int keyCode = e.getKeyCode();
        if (keyCode == KeyEvent.VK_LEFT) {
            gameModel.timeStepBackward();
            view.updateStatsDisplay(); // Update HUD after step
        } else if (keyCode == KeyEvent.VK_RIGHT) {
            gameModel.timeStepForward();
            view.updateStatsDisplay(); // Update HUD after step
        // Phase 2: Removed 'B' key - using middle-click for bend points like reference
        } else if (keyCode == KeyEvent.VK_C && e.isControlDown()) {
            // Debug: Add 5 coins with Ctrl+C
            gameModel.getNetworkModel().setPlayerCoins(gameModel.getCoins() + DEBUG_COINS_TO_ADD);
            Logger.info("Debug: Added " + DEBUG_COINS_TO_ADD + " coins. Total: " + gameModel.getCoins());
            gameModel.triggerStatsUpdate();
        } else if (keyCode == KeyEvent.VK_D && e.isControlDown()) {
            // Debug: Destroy the first wire for testing
            if (!gameModel.getNetworkModel().getWires().isEmpty()) {
                model.networks.Wire firstWire = gameModel.getNetworkModel().getWires().get(0);
                System.out.println("DEBUG: Manually destroying wire - before: durability=" + firstWire.getDurabilityRemaining() + ", isDestroyed=" + firstWire.isDestroyed());
                firstWire.setDurabilityRemaining(0);
                System.out.println("DEBUG: Manually destroying wire - after: durability=" + firstWire.getDurabilityRemaining() + ", isDestroyed=" + firstWire.isDestroyed());
                view.repaint();
                Logger.info("Debug: Destroyed first wire for testing");
            }
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        // Not used, but required by interface
    }

    // --- Helper Methods (Keep existing) ---
    private Port findPortAtPoint(Point p) {
        if (gameModel == null || gameModel.getNetworkModel() == null) return null;
        for (NetworkSystem system : gameModel.getNetworkModel().getSystems()) {
            Port port = system.getPortAt(p);
            if (port != null) {
                return port;
            }
        }
        return null;
    }
    private Wire findWireAtPoint(Point p) {
        if (gameModel == null || gameModel.getNetworkModel() == null) return null;
        
        for (Wire wire : gameModel.getNetworkModel().getWires()) {
            Port source = wire.getSource();
            Port dest = wire.getDestination();
            if (source != null && dest != null && 
                source.getAbsolutePosition() != null && dest.getAbsolutePosition() != null) {
                // Simple distance check like reference implementation
                if (isPointNearLine(p, source.getAbsolutePosition(), dest.getAbsolutePosition())) {
                    return wire;
                }
            }
        }
        return null;
    }
    
    private boolean isPointNearLine(Point p, Point p1, Point p2) {
        double distance = Math.abs((p2.y - p1.y) * p.x - (p2.x - p1.x) * p.y + p2.x * p1.y - p2.y * p1.x) /
                Math.sqrt((p2.y - p1.y) * (p2.y - p1.y) + (p2.x - p1.x) * (p2.x - p1.x));
        return distance < LINE_CLICK_TOLERANCE; // tolerance
    }


    private boolean isValidConnection(Port port1, Port port2) {
        // ... (Keep existing validation logic) ...
        if (port1 == null || port2 == null) return false;
        if (port1.getNetworkSystem() == port2.getNetworkSystem()) return false;
        if (port1.isConnected() || port2.isConnected()) return false;
        boolean validIo = (port1.getIoType() == IOType.OUTPUT && port2.getIoType() == IOType.INPUT) ||
                (port1.getIoType() == IOType.INPUT && port2.getIoType() == IOType.OUTPUT);
        if (!validIo) return false;
        return port1.getShape() == port2.getShape(); // Must match shapes
    }
    
    /**
     * Get detailed error message for invalid connection attempts
     */
    private String getConnectionErrorMessage(Port port1, Port port2) {
        if (port1 == null || port2 == null) {
            return "One or both ports are null";
        }
        if (port1.getNetworkSystem() == port2.getNetworkSystem()) {
            return "Cannot connect ports on the same system (port cannot connect to itself)";
        }
        if (port1.isConnected() || port2.isConnected()) {
            return "One or both ports are already connected";
        }
        boolean validIo = (port1.getIoType() == IOType.OUTPUT && port2.getIoType() == IOType.INPUT) ||
                (port1.getIoType() == IOType.INPUT && port2.getIoType() == IOType.OUTPUT);
        if (!validIo) {
            return "Invalid port types - must connect INPUT to OUTPUT (got " + 
                   port1.getIoType() + " to " + port2.getIoType() + ")";
        }
        if (port1.getShape() != port2.getShape()) {
            return "Port shapes must match (got " + port1.getShape() + " to " + port2.getShape() + ")";
        }
        return "Unknown connection error";
    }
}