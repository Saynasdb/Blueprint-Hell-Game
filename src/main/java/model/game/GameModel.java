package model.game;

import model.networks.NetworkModel;
import model.physics.CollisionDetector;
import model.physics.ImpactWave;
import utils.Logger;
import utils.GlobalCoinManager;

import java.util.List;

/**
 * GameModel that coordinates multiple managers.
 * Follows Single Responsibility Principle by delegating responsibilities to specialized managers.
 * This is the clean, refactored implementation that replaces the original monolithic GameModel.
 */
public class GameModel implements GameLoopManager.GameUpdateCallback {
    // Constants (moved to a shared location for better organization)
    public static final int TARGET_FPS = 60;
    public static final long TARGET_FRAME_TIME_NANOS = 1_000_000_000L / TARGET_FPS;
    public static final int GAME_UPDATE_DELAY = 1000 / TARGET_FPS; // For compatibility
    
    // Core components
    private NetworkModel networkModel;
    
    // Managers (each handling a specific responsibility)
    private final GameStateManager stateManager;
    private final SnapshotManager snapshotManager;
    private final GameLoopManager gameLoopManager;
    private final PowerUpManager powerUpManager;
    private final ShopManager shopManager;
    
    // UI state
    private double temporaryWireLength = 0.0;
    
    // Callbacks
    private Runnable repaintCallback;
    private Runnable updateStatsCallback;
    
    /**
     * Create a new GameModel with the specified time limit
     */
    public GameModel(double timeLimitSeconds) {
        // Initialize managers
        this.stateManager = new GameStateManager(timeLimitSeconds);
        this.snapshotManager = new SnapshotManager();
        this.gameLoopManager = new GameLoopManager();
        this.powerUpManager = new PowerUpManager();
        this.shopManager = new ShopManager(stateManager, powerUpManager);
        
        // Initialize network model
        this.networkModel = new NetworkModel();
        
        // Set up manager relationships
        setupManagerCallbacks();
        
        Logger.info("GameModel: Initialized with " + timeLimitSeconds + "s time limit");
    }
    
    /**
     * Create a new GameModel with default time limit
     */
    public GameModel() {
        this(10.0);
    }
    
    /**
     * Set up callbacks between managers
     */
    private void setupManagerCallbacks() {
        // State manager callbacks
        stateManager.setRepaintCallback(() -> triggerRepaint());
        stateManager.setUpdateStatsCallback(() -> triggerStatsUpdate());
        
        // Snapshot manager callbacks
        snapshotManager.setOnSnapshotsReady(() -> {
            stateManager.onSnapshotsReady();
            gameLoopManager.startGameLoop();
        });
        snapshotManager.setOnSnapshotExecutionFailed(() -> {
            stateManager.onSnapshotExecutionFailed();
        });
        
        // Game loop manager callbacks
        gameLoopManager.setGameUpdateCallback(this);
        gameLoopManager.setRepaintCallback(() -> triggerRepaint());
        gameLoopManager.setUpdateStatsCallback(() -> triggerStatsUpdate());
        
        // Power-up manager callbacks
        powerUpManager.setUpdateStatsCallback(() -> triggerStatsUpdate());
        
        // Shop manager callbacks
        shopManager.setUpdateStatsCallback(() -> triggerStatsUpdate());
    }
    
    // ===========================================
    // PUBLIC API METHODS (maintaining compatibility)
    // ===========================================
    
    /**
     * Start game execution
     */
    public boolean startExecution() {
        if (stateManager.isGameRunning()) {
            Logger.warn("GameModel: Game is already running");
            return false;
        }
        
        if (!stateManager.isNetworkValidForStart(networkModel)) {
            Logger.warn("GameModel: Network is invalid for start");
            return false;
        }
        
        networkModel.storeInitialWireState();
        // Start new level - reset level coins
        GlobalCoinManager.getInstance().startNewLevel();
        stateManager.startExecution();
        snapshotManager.executeAllSnapshots(networkModel, stateManager);
        
        return true;
    }
    
    /**
     * Stop game execution
     */
    public void stopExecution() {
        stateManager.stopExecution();
        gameLoopManager.stopGameLoop();
    }
    
    /**
     * Pause game execution
     */
    public void pauseExecution() {
        stateManager.pauseExecution();
    }
    
    /**
     * Resume game execution
     */
    public void resumeExecution() {
        stateManager.resumeExecution();
        gameLoopManager.resetFrameTiming();
    }
    
    /**
     * Switch to re-design mode
     */
    public void reDesign() {
        gameLoopManager.stopGameLoop();
        stateManager.enterReDesignMode();
        snapshotManager.clearSnapshots();
        powerUpManager.clearAllActiveEffects();
        shopManager.resetShopState();
        
        if (networkModel != null) {
            networkModel.resetSimulation();
        }
    }
    
    /**
     * Restart from initial snapshot
     */
    public void restartFromInitialSnapshot() {
        gameLoopManager.stopGameLoop();
        stateManager.restartFromInitial();
        powerUpManager.clearAllActiveEffects();
        shopManager.resetShopState();
        
        if (snapshotManager.hasSnapshot(0)) {
            snapshotManager.loadSnapshot(0, networkModel);
            // CRITICAL: Reset simulation AFTER loading snapshot to clear any delivered/lost packets
            // from the snapshot and ensure clean restart
            if (networkModel != null) {
                networkModel.resetSimulation();
            }
        } else {
            Logger.error("GameModel: Cannot restart - no initial snapshot found");
            reDesign();
        }
    }
    
    /**
     * Step forward in time
     */
    public void timeStepForward() {
        if (stateManager.canStepForward()) {
            int newStep = Math.min(stateManager.getMaxTimeSteps(), stateManager.getCurrentTimeStep() + 1);
            goToTimeStep(newStep);
        }
    }
    
    /**
     * Step backward in time
     */
    public void timeStepBackward() {
        if (stateManager.canStepBackward()) {
            int newStep = Math.max(0, stateManager.getCurrentTimeStep() - 1);
            goToTimeStep(newStep);
        }
    }
    
    /**
     * Go to specific time step
     */
    public void goToTimeStep(int targetStep) {
        if (stateManager.canGoToTimeStep(targetStep)) {
            boolean wasExecuting = stateManager.isGameExecuting();
            if (wasExecuting) {
                pauseExecution();
            }
            
            stateManager.enterTimeScrubbing();
            
            if (snapshotManager.loadSnapshot(targetStep, networkModel)) {
                stateManager.setCurrentTimeStep(targetStep);
                Logger.debug("GameModel: Loaded snapshot for time step: " + targetStep);
            }
            
            triggerCallbacks();
        }
    }
    
    // ===========================================
    // SHOP AND POWER-UP METHODS
    // ===========================================
    
    /**
     * Open the shop
     */
    public void openShop() {
        shopManager.openShop();
    }
    
    /**
     * Close the shop
     */
    public void closeShop() {
        shopManager.closeShop();
    }
    
    /**
     * Purchase a power-up
     */
    public void purchasePowerUp(String powerUpName, int cost) {
        shopManager.purchasePowerUp(powerUpName, networkModel);
    }
    
    /**
     * Check if shop is open
     */
    public boolean isShopOpen() {
        return shopManager.isShopOpen();
    }
    
    /**
     * Get available coins
     */
    public int getCoins() {
        return networkModel != null ? networkModel.getPlayerCoins() : 0;
    }
    
    // ===========================================
    // GAME STATE QUERIES
    // ===========================================
    
    public boolean isGameRunning() { return stateManager.isGameRunning(); }
    public boolean isGamePaused() { return stateManager.isGamePaused(); }
    public boolean isGameExecuting() { return stateManager.isGameExecuting(); }
    public boolean isGameOverTriggered() { return stateManager.isGameOverTriggered(); }
    public boolean hasJustGotGameOver() { return stateManager.hasJustGotGameOver(); }
    public boolean areSnapshotsReady() { return stateManager.areSnapshotsReady(); }
    public boolean isExecutingSnapshots() { return stateManager.isExecutingSnapshots(); }
    
    public int getCurrentTimeStep() { return stateManager.getCurrentTimeStep(); }
    public int getMaxTimeSteps() { return stateManager.getMaxTimeSteps(); }
    public double getTimeLimitSeconds() { return stateManager.getTimeLimitSeconds(); }
    public double getCurrentTimeSeconds() { return stateManager.getCurrentTimeSeconds(); }
    public double getRemainingTimeSeconds() { return stateManager.getRemainingTimeSeconds(); }
    
    public void acknowledgeGameOver() { stateManager.acknowledgeGameOver(); }
    
    public boolean isGameWonTriggered() { return stateManager.isGameWonTriggered(); }
    public boolean hasJustGotGameWon() { return stateManager.hasJustGotGameWon(); }
    public void acknowledgeGameWon() { stateManager.acknowledgeGameWon(); }
    
    // ===========================================
    // POWER-UP STATE QUERIES
    // ===========================================
    
    public List<ImpactWave> getActiveImpactWaves() {
        return powerUpManager.getActiveImpactWaves();
    }
    
    public boolean isAccelerationDisabled() {
        return powerUpManager.isAccelerationDisabled();
    }
    
    public boolean isCenterRealignmentActive() {
        return powerUpManager.isCenterRealignmentActive();
    }
    
    // ===========================================
    // NETWORK MODEL ACCESS
    // ===========================================
    
    public NetworkModel getNetworkModel() { return networkModel; }
    public void setNetworkModel(NetworkModel networkModel) { this.networkModel = networkModel; }
    
    public double getPacketLossPercentage() {
        if (networkModel == null) return 0.0;
        return networkModel.getPacketLossPercentage();
    }
    
    // ===========================================
    // UI SUPPORT METHODS
    // ===========================================
    
    public double getTemporaryWireLength() { return temporaryWireLength; }
    public void setTemporaryWireLength(double length) { 
        this.temporaryWireLength = length;
        triggerStatsUpdate();
    }
    
    public void setRepaintCallback(Runnable callback) { this.repaintCallback = callback; }
    public void setUpdateStatsCallback(Runnable callback) { this.updateStatsCallback = callback; }
    
    public void triggerStatsUpdate() {
        if (updateStatsCallback != null) {
            updateStatsCallback.run();
        }
    }
    
    private void triggerRepaint() {
        if (repaintCallback != null) {
            repaintCallback.run();
        }
    }
    
    private void triggerCallbacks() {
        triggerRepaint();
        triggerStatsUpdate();
    }
    
    // ===========================================
    // GAME LOOP CALLBACK IMPLEMENTATION
    // ===========================================
    
    @Override
    public void updateGameFrame(double deltaTimeSeconds) {
        if (stateManager.hasTimeRemaining()) {
            // Advance to next frame
            stateManager.advanceTimeStep();
            snapshotManager.loadSnapshot(stateManager.getCurrentTimeStep(), networkModel);
            
            // Update power-up effects
            powerUpManager.updateActiveEffects(networkModel);
            powerUpManager.updateImpactWaves();
            
            // Note: Game over/won conditions are already determined during snapshot execution
            // This playback phase just displays the pre-computed results
        } else {
            // End of playback - pause execution
            pauseExecution();
        }
    }
    
    @Override
    public boolean shouldContinueLoop() {
        return stateManager.isGameRunning() && stateManager.areSnapshotsReady();
    }
    
    @Override
    public boolean isGameLoopPaused() {
        return stateManager.isGamePaused() || shopManager.isShopOpen();
    }
    
    // ===========================================
    // DIAGNOSTIC AND UTILITY METHODS
    // ===========================================
    
    /**
     * Validate timing configuration
     */
    public void validateTimingConfiguration() {
        gameLoopManager.validateTimingConfiguration();
    }
    
    /**
     * Get comprehensive system status
     */
    public SystemStatus getSystemStatus() {
        return new SystemStatus(
            stateManager.isGameRunning(),
            stateManager.isGamePaused(),
            stateManager.areSnapshotsReady(),
            stateManager.isExecutingSnapshots(),
            stateManager.isGameOverTriggered(),
            shopManager.isShopOpen(),
            gameLoopManager.isGameLoopRunning(),
            snapshotManager.getSnapshotCount(),
            powerUpManager.getActiveEffectInfo().size(),
            getPacketLossPercentage()
        );
    }
    
    // ===========================================
    // CLEANUP AND SHUTDOWN
    // ===========================================
    
    /**
     * Shutdown all managers and cleanup resources
     */
    public void shutdown() {
        Logger.info("GameModel: Shutting down...");
        
        shopManager.forceCloseShop();
        gameLoopManager.shutdown();
        snapshotManager.shutdown();
        powerUpManager.clearAllActiveEffects();
        
        // Cleanup collision detection resources if needed
        try {
            CollisionDetector.cleanupSpatialGrid();
        } catch (Exception e) {
            Logger.error("GameModel: Error cleaning up collision detector", e);
        }
        
        Logger.info("GameModel: Shutdown complete");
    }
    
    /**
     * System status data class
     */
    public static class SystemStatus {
        private final boolean gameRunning;
        private final boolean gamePaused;
        private final boolean snapshotsReady;
        private final boolean executingSnapshots;
        private final boolean gameOver;
        private final boolean shopOpen;
        private final boolean gameLoopRunning;
        private final int snapshotCount;
        private final int activeEffects;
        private final double packetLossPercentage;
        
        public SystemStatus(boolean gameRunning, boolean gamePaused, boolean snapshotsReady,
                          boolean executingSnapshots, boolean gameOver, boolean shopOpen,
                          boolean gameLoopRunning, int snapshotCount, int activeEffects,
                          double packetLossPercentage) {
            this.gameRunning = gameRunning;
            this.gamePaused = gamePaused;
            this.snapshotsReady = snapshotsReady;
            this.executingSnapshots = executingSnapshots;
            this.gameOver = gameOver;
            this.shopOpen = shopOpen;
            this.gameLoopRunning = gameLoopRunning;
            this.snapshotCount = snapshotCount;
            this.activeEffects = activeEffects;
            this.packetLossPercentage = packetLossPercentage;
        }
        
        // Getters
        public boolean isGameRunning() { return gameRunning; }
        public boolean isGamePaused() { return gamePaused; }
        public boolean areSnapshotsReady() { return snapshotsReady; }
        public boolean isExecutingSnapshots() { return executingSnapshots; }
        public boolean isGameOver() { return gameOver; }
        public boolean isShopOpen() { return shopOpen; }
        public boolean isGameLoopRunning() { return gameLoopRunning; }
        public int getSnapshotCount() { return snapshotCount; }
        public int getActiveEffects() { return activeEffects; }
        public double getPacketLossPercentage() { return packetLossPercentage; }
        
        @Override
        public String toString() {
            return String.format("SystemStatus{running=%s, paused=%s, snapshotsReady=%s, " +
                               "executingSnapshots=%s, gameOver=%s, shopOpen=%s, gameLoop=%s, " +
                               "snapshots=%d, effects=%d, loss=%.1f%%}",
                    gameRunning, gamePaused, snapshotsReady, executingSnapshots, gameOver,
                    shopOpen, gameLoopRunning, snapshotCount, activeEffects, packetLossPercentage);
        }
    }
}
