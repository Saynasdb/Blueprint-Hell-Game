package model.game;

import model.networks.IndicatorState;
import model.networks.NetworkModel;
import model.networks.NetworkSystem;
import model.networks.SourceNetworkSystem;
import model.networks.NonSourceNetworkSystem;
import model.networks.VPNNetworkSystem;
import model.networks.SpyNetworkSystem;
import model.networks.SabotageNetworkSystem;
import model.networks.AntiTrojanNetworkSystem;
import model.networks.DistributeNetworkSystem;
import model.networks.MergeNetworkSystem;
import utils.Logger;
import utils.GlobalCoinManager;
import java.util.List;

/**
 * Manages the core game state and validation logic.
 * Extracted from GameModel to follow Single Responsibility Principle.
 */
public class GameStateManager {
    private boolean gameRunning = false;
    private boolean gamePaused = false;
    private boolean gameOverTriggered = false;
    private boolean justGotGameOver = false;
    private boolean gameWonTriggered = false;
    private boolean justGotGameWon = false;
    private boolean snapshotsReady = false;
    private boolean isExecutingSnapshots = false;
    private boolean isTimeScrubbing = false;
    
    // Game configuration
    private final double timeLimitSeconds;
    private final int maxTimeSteps;
    private int currentTimeStep = 0;
    
    // Game configuration constants
    private static final double DEFAULT_TIME_LIMIT_SECONDS = 10.0;
    private static final double PACKET_LOSS_THRESHOLD = 50.0;
    
    // Game over settings
    private final double packetLossThreshold = PACKET_LOSS_THRESHOLD;
    
    // Callbacks for UI updates
    private Runnable repaintCallback;
    private Runnable updateStatsCallback;
    
    public GameStateManager(double timeLimitSeconds) {
        this.timeLimitSeconds = timeLimitSeconds;
        this.maxTimeSteps = (int) Math.ceil(timeLimitSeconds * GameModel.TARGET_FPS);
    }
    
    public GameStateManager() {
        this(DEFAULT_TIME_LIMIT_SECONDS);
    }
    
    // Game state queries
    public boolean isGameRunning() { return gameRunning; }
    public boolean isGamePaused() { return gamePaused; }
    public boolean isGameExecuting() { return gameRunning && !gamePaused; }
    public boolean isGameOverTriggered() { return gameOverTriggered; }
    public boolean hasJustGotGameOver() { return justGotGameOver; }
    public boolean isGameWonTriggered() { return gameWonTriggered; }
    public boolean hasJustGotGameWon() { return justGotGameWon; }
    public boolean areSnapshotsReady() { return snapshotsReady; }
    public boolean isExecutingSnapshots() { return isExecutingSnapshots; }
    public boolean isTimeScrubbing() { return isTimeScrubbing; }
    
    // Game configuration getters
    public double getTimeLimitSeconds() { return timeLimitSeconds; }
    public int getMaxTimeSteps() { return maxTimeSteps; }
    public int getCurrentTimeStep() { return currentTimeStep; }
    public double getCurrentTimeSeconds() { return (double) currentTimeStep / GameModel.TARGET_FPS; }
    public double getRemainingTimeSeconds() { return timeLimitSeconds - getCurrentTimeSeconds(); }
    public double getPacketLossThreshold() { return packetLossThreshold; }
    
    // State transitions
    public void startExecution() {
        if (gameRunning) return;
        
        gameRunning = true;
        gamePaused = true;
        isExecutingSnapshots = true;
        snapshotsReady = false;
        currentTimeStep = 0;
        gameOverTriggered = false;
        justGotGameOver = false;
        gameWonTriggered = false;
        justGotGameWon = false;
        
        Logger.info("GameStateManager: Execution started");
        triggerCallbacks();
    }
    
    public void stopExecution() {
        if (!gameRunning) return;
        
        gameRunning = false;
        gamePaused = false;
        isTimeScrubbing = true;
        
        // Clear snapshot display state when stopping execution
        GlobalCoinManager.getInstance().clearSnapshotDisplayState();
        
        Logger.debug("GameStateManager: Execution stopped at step " + currentTimeStep);
        triggerCallbacks();
    }
    
    public void pauseExecution() {
        if (!snapshotsReady || !gameRunning) return;
        
        if (!gamePaused) {
            gamePaused = true;
            Logger.info("GameStateManager: Execution paused at step " + currentTimeStep);
            triggerCallbacks();
        }
    }
    
    public void resumeExecution() {
        if (!snapshotsReady || !gameRunning) return;
        
        if (gamePaused) {
            gamePaused = false;
            Logger.info("GameStateManager: Execution resumed at step " + currentTimeStep);
            triggerCallbacks();
        }
    }
    
    public void enterReDesignMode() {
        gameRunning = false;
        gamePaused = false;
        isTimeScrubbing = false;
        currentTimeStep = 0;
        snapshotsReady = false;
        isExecutingSnapshots = false;
        gameOverTriggered = false;
        justGotGameOver = false;
        
        // Clear snapshot display state when exiting replay mode
        GlobalCoinManager.getInstance().clearSnapshotDisplayState();
        
        Logger.debug("GameStateManager: Switched to re-design mode");
        triggerCallbacks();
    }
    
    public void restartFromInitial() {
        gameRunning = false;
        gamePaused = false;
        isTimeScrubbing = false;
        currentTimeStep = 0;
        gameOverTriggered = false;
        justGotGameOver = false;
        // Keep snapshotsReady = true since we're restarting from existing snapshots
        
        Logger.debug("GameStateManager: Restarted from initial snapshot");
        triggerCallbacks();
    }
    
    public void onSnapshotsReady() {
        isExecutingSnapshots = false;
        snapshotsReady = true;
        currentTimeStep = 0;
        
        Logger.info("GameStateManager: All snapshots ready");
        triggerCallbacks();
        
        // Now check final game state and trigger results if game ended during execution
        triggerFinalGameResults();
    }
    
    private void triggerFinalGameResults() {
        // This method is called when snapshot execution finishes
        // to trigger game result dialogs based on the final state
        if (gameOverTriggered || gameWonTriggered) {
            Logger.info("GameStateManager: Game ended during execution - results ready to display");
        }
    }
    
    public void onSnapshotExecutionFailed() {
        isExecutingSnapshots = false;
        snapshotsReady = false;
        gameRunning = false;
        gamePaused = false;
        
        Logger.error("GameStateManager: Snapshot execution failed, resetting state");
        triggerCallbacks();
    }
    
    // Time step management
    public void advanceTimeStep() {
        if (currentTimeStep < maxTimeSteps) {
            currentTimeStep++;
        }
    }
    
    public void setCurrentTimeStep(int step) {
        this.currentTimeStep = Math.max(0, Math.min(maxTimeSteps, step));
    }
    
    public boolean canStepForward() {
        return gameRunning && gamePaused && snapshotsReady && !isTimeScrubbing;
    }
    
    public boolean canStepBackward() {
        return gameRunning && gamePaused && snapshotsReady && !isTimeScrubbing;
    }
    
    public boolean canGoToTimeStep(int targetStep) {
        return gameRunning && gamePaused && snapshotsReady && 
               targetStep >= 0 && targetStep <= maxTimeSteps;
    }
    
    public void enterTimeScrubbing() {
        isTimeScrubbing = true;
    }
    
    public void exitTimeScrubbing() {
        isTimeScrubbing = false;
    }
    
    // Game over handling
    public void triggerGameOver(double packetLossPercentage) {
        if (!gameOverTriggered && packetLossPercentage > packetLossThreshold) {
            gameOverTriggered = true;
            justGotGameOver = true;
            Logger.warn("GameStateManager: Game Over triggered at step " + currentTimeStep + 
                      " - Packet loss: " + String.format("%.1f%%", packetLossPercentage));
        }
    }
    
    public void acknowledgeGameOver() {
        justGotGameOver = false;
    }

    // Game won handling
    public void triggerGameWon(double packetLossPercentage) {
        if (!gameWonTriggered && !gameOverTriggered && packetLossPercentage < packetLossThreshold) {
            gameWonTriggered = true;
            justGotGameWon = true;
            Logger.info("GameStateManager: Game Won triggered at step " + currentTimeStep + 
                      " - Packet loss: " + String.format("%.1f%%", packetLossPercentage));
        }
    }

    public void acknowledgeGameWon() {
        justGotGameWon = false;
    }

    /**
     * Check if the game should end due to all packets being processed
     */
    public boolean shouldEndGameAllPacketsProcessed(NetworkModel networkModel) {
        return networkModel.areAllPacketsProcessed();
    }
    
    // Network validation
    public boolean isNetworkValidForStart(NetworkModel networkModel) {
        if (networkModel == null || networkModel.getSystems().isEmpty()) {
            return false;
        }

        // Check system indicators
        for (NetworkSystem system : networkModel.getSystems()) {
            if (system.getIndicatorState() == IndicatorState.OFF) {
                Logger.warn("GameStateManager: System " + system.getId() + " indicator is OFF");
                return false;
            }
        }
        
        // Check source systems have packets
        boolean hasSourceWithPackets = networkModel.getSystems().stream()
                .filter(s -> s instanceof SourceNetworkSystem)
                .anyMatch(s -> !((SourceNetworkSystem) s).getSenderStorage().isEmpty());

        if (!hasSourceWithPackets) {
            Logger.warn("GameStateManager: No source systems have packets");
            return false;
        }
        
        // Debug: Verify all system types are properly registered
        verifySystemRegistration(networkModel);
        
        // Phase 2: Check that no wires pass through network systems
        if (!validateWireRouting(networkModel)) {
            return false;
        }
        
        return true;
    }
    
    /**
     * Phase 2: Validate that no wires pass through network systems
     * This is an execution condition - wires can be created but game cannot start
     * until they are properly routed around systems using curves/bend points
     */
    private boolean validateWireRouting(NetworkModel networkModel) {
        List<NetworkSystem> allSystems = networkModel.getSystems();
        List<model.networks.Wire> allWires = networkModel.getWires();
        
        Logger.info("GameStateManager: Validating wire routing for " + allWires.size() + 
                   " wires against " + allSystems.size() + " systems");
        
        // Debug: Log all systems being checked
        for (int i = 0; i < allSystems.size(); i++) {
            NetworkSystem system = allSystems.get(i);
            Logger.debug("GameStateManager: System " + (i+1) + ": " + system.getClass().getSimpleName() + 
                        " at (" + system.getPosition().x + ", " + system.getPosition().y + ")");
        }
        
        for (int wireIndex = 0; wireIndex < allWires.size(); wireIndex++) {
            model.networks.Wire wire = allWires.get(wireIndex);
            Logger.debug("GameStateManager: Checking wire " + (wireIndex+1) + " against all systems...");
            
            for (int systemIndex = 0; systemIndex < allSystems.size(); systemIndex++) {
                NetworkSystem system = allSystems.get(systemIndex);
                
                if (wire.intersectsWithSystem(system)) {
                    Logger.warn("GameStateManager: Wire " + (wireIndex+1) + " intersects with " + 
                              system.getClass().getSimpleName() + " at position (" + 
                              system.getPosition().x + ", " + system.getPosition().y + ")");
                    Logger.warn("GameStateManager: Cannot start execution - use bend points to route wires around systems");
                    Logger.info("GameStateManager: Tip - Press 'B' key to add bend points and curve wires around obstacles");
                    return false;
                }
            }
        }
        
        Logger.info("GameStateManager: All " + allWires.size() + " wires pass routing validation");
        return true;
    }
    
    /**
     * Debug method to verify all systems are properly registered in the network model
     */
    private void verifySystemRegistration(NetworkModel networkModel) {
        List<NetworkSystem> allSystems = networkModel.getSystems();
        
        // Count different system types
        int sourceCount = 0;
        int nonSourceCount = 0;
        int vpnCount = 0;
        int spyCount = 0;
        int sabotageCount = 0;
        int antiTrojanCount = 0;
        int distributeCount = 0;
        int mergeCount = 0;
        int otherCount = 0;
        
        for (NetworkSystem system : allSystems) {
            if (system instanceof SourceNetworkSystem) {
                sourceCount++;
            } else if (system instanceof VPNNetworkSystem) {
                vpnCount++;
            } else if (system instanceof SpyNetworkSystem) {
                spyCount++;
            } else if (system instanceof SabotageNetworkSystem) {
                sabotageCount++;
            } else if (system instanceof AntiTrojanNetworkSystem) {
                antiTrojanCount++;
            } else if (system instanceof DistributeNetworkSystem) {
                distributeCount++;
            } else if (system instanceof MergeNetworkSystem) {
                mergeCount++;
            } else if (system instanceof NonSourceNetworkSystem) {
                nonSourceCount++;
            } else {
                otherCount++;
                Logger.warn("GameStateManager: Unknown system type detected: " + system.getClass().getSimpleName());
            }
        }
        
        Logger.info("GameStateManager: System registration verified - Total: " + allSystems.size());
        Logger.info("  - SourceNetworkSystem: " + sourceCount);
        Logger.info("  - NonSourceNetworkSystem: " + nonSourceCount);
        Logger.info("  - VPNNetworkSystem: " + vpnCount);
        Logger.info("  - SpyNetworkSystem: " + spyCount);
        Logger.info("  - SabotageNetworkSystem: " + sabotageCount);
        Logger.info("  - AntiTrojanNetworkSystem: " + antiTrojanCount);
        Logger.info("  - DistributeNetworkSystem: " + distributeCount);
        Logger.info("  - MergeNetworkSystem: " + mergeCount);
        if (otherCount > 0) {
            Logger.warn("  - Unknown/Other systems: " + otherCount);
        }
    }
    
    // Callback management
    public void setRepaintCallback(Runnable callback) {
        this.repaintCallback = callback;
    }
    
    public void setUpdateStatsCallback(Runnable callback) {
        this.updateStatsCallback = callback;
    }
    
    public void triggerCallbacks() {
        if (repaintCallback != null) repaintCallback.run();
        if (updateStatsCallback != null) updateStatsCallback.run();
    }
    
    // Utility methods for time validation
    public boolean hasTimeRemaining() {
        return currentTimeStep < maxTimeSteps;
    }
    
    public boolean isAtMaxTime() {
        return currentTimeStep >= maxTimeSteps;
    }
    
    public double getProgressPercentage() {
        return maxTimeSteps > 0 ? (double) currentTimeStep / maxTimeSteps * 100.0 : 0.0;
    }
}
