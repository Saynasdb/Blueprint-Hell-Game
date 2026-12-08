package model.game;

import model.networks.NetworkModel;
import utils.Logger;

/**
 * Manages shop functionality and state.
 * Extracted from GameModel to follow Single Responsibility Principle.
 */
public class ShopManager {
    private boolean shopOpen = false;
    private boolean wasPlayingBeforeShop = false;
    
    // Dependencies
    private GameStateManager stateManager;
    private PowerUpManager powerUpManager;
    
    // Callbacks
    private Runnable updateStatsCallback;
    
    public ShopManager(GameStateManager stateManager, PowerUpManager powerUpManager) {
        this.stateManager = stateManager;
        this.powerUpManager = powerUpManager;
    }
    
    /**
     * Check if the shop is currently open
     */
    public boolean isShopOpen() {
        return shopOpen;
    }
    
    /**
     * Open the shop if conditions are met
     */
    public boolean openShop() {
        if (!canOpenShop()) {
            Logger.warn("ShopManager: Cannot open shop - conditions not met");
            logShopConditions();
            return false;
        }
        
        // Store current play state
        this.wasPlayingBeforeShop = stateManager.isGameExecuting();
        
        // Pause the game if it was running
        if (this.wasPlayingBeforeShop) {
            stateManager.pauseExecution();
            Logger.debug("ShopManager: Game paused for shop");
        }
        
        this.shopOpen = true;
        Logger.debug("ShopManager: Shop opened");
        
        triggerStatsUpdate();
        return true;
    }
    
    /**
     * Close the shop and restore previous game state
     */
    public void closeShop() {
        if (!this.shopOpen) {
            return;
        }
        
        this.shopOpen = false;
        
        // Resume game if it was playing before
        if (this.wasPlayingBeforeShop) {
            stateManager.resumeExecution();
            Logger.debug("ShopManager: Game resumed after shop");
        }
        
        Logger.debug("ShopManager: Shop closed");
        this.wasPlayingBeforeShop = false;
        
        triggerStatsUpdate();
    }
    
    /**
     * Check if the shop can be opened
     */
    public boolean canOpenShop() {
        return stateManager.isGameRunning() && 
               stateManager.areSnapshotsReady() && 
               !shopOpen && 
               !stateManager.isGameOverTriggered();
    }
    
    /**
     * Purchase a power-up through the shop
     */
    public boolean purchasePowerUp(String powerUpName, NetworkModel networkModel) {
        if (!shopOpen) {
            Logger.warn("ShopManager: Cannot purchase power-up - shop is not open");
            return false;
        }
        
        boolean success = powerUpManager.purchaseAndActivate(powerUpName, networkModel);
        
        if (success) {
            Logger.info("ShopManager: Successfully purchased " + powerUpName);
            triggerStatsUpdate();
        } else {
            Logger.warn("ShopManager: Failed to purchase " + powerUpName);
        }
        
        return success;
    }
    
    /**
     * Get available power-up options for the shop UI
     */
    public java.util.List<PowerUpManager.PowerUpOption> getAvailablePowerUps(NetworkModel networkModel) {
        if (!shopOpen) {
            return new java.util.ArrayList<>();
        }
        
        return powerUpManager.getPowerUpOptions(networkModel);
    }
    
    /**
     * Get shop status information
     */
    public ShopStatus getShopStatus() {
        return new ShopStatus(
            shopOpen,
            canOpenShop(),
            wasPlayingBeforeShop,
            getShopUnavailableReason()
        );
    }
    
    /**
     * Get reason why shop cannot be opened (for UI feedback)
     */
    public String getShopUnavailableReason() {
        if (shopOpen) {
            return "Shop is already open";
        }
        
        if (!stateManager.isGameRunning()) {
            return "Game is not running";
        }
        
        if (!stateManager.areSnapshotsReady()) {
            return "Game simulation is not ready";
        }
        
        if (stateManager.isGameOverTriggered()) {
            return "Game is over";
        }
        
        return "Shop is available";
    }
    
    /**
     * Log current shop conditions for debugging
     */
    private void logShopConditions() {
        Logger.debug("ShopManager conditions:");
        Logger.debug("  - Game running: " + stateManager.isGameRunning());
        Logger.debug("  - Snapshots ready: " + stateManager.areSnapshotsReady());
        Logger.debug("  - Shop open: " + shopOpen);
        Logger.debug("  - Game over: " + stateManager.isGameOverTriggered());
    }
    
    /**
     * Force close shop (for emergency situations)
     */
    public void forceCloseShop() {
        if (shopOpen) {
            Logger.warn("ShopManager: Force closing shop");
            this.shopOpen = false;
            this.wasPlayingBeforeShop = false;
            triggerStatsUpdate();
        }
    }
    
    /**
     * Reset shop state (for game restart)
     */
    public void resetShopState() {
        this.shopOpen = false;
        this.wasPlayingBeforeShop = false;
        Logger.debug("ShopManager: Shop state reset");
    }
    
    /**
     * Check if the shop was open when the game was paused/stopped
     */
    public boolean wasShopOpen() {
        return shopOpen;
    }
    
    /**
     * Get coins available for purchasing
     */
    public int getAvailableCoins(NetworkModel networkModel) {
        return networkModel != null ? networkModel.getPlayerCoins() : 0;
    }
    
    /**
     * Toggle shop open/closed state
     */
    public boolean toggleShop() {
        if (shopOpen) {
            closeShop();
            return false;
        } else {
            return openShop();
        }
    }
    
    // Callback management
    public void setUpdateStatsCallback(Runnable callback) {
        this.updateStatsCallback = callback;
    }
    
    private void triggerStatsUpdate() {
        if (updateStatsCallback != null) {
            updateStatsCallback.run();
        }
    }
    
    /**
     * Data class for shop status information
     */
    public static class ShopStatus {
        private final boolean isOpen;
        private final boolean canOpen;
        private final boolean wasPlayingBefore;
        private final String unavailableReason;
        
        public ShopStatus(boolean isOpen, boolean canOpen, boolean wasPlayingBefore, String unavailableReason) {
            this.isOpen = isOpen;
            this.canOpen = canOpen;
            this.wasPlayingBefore = wasPlayingBefore;
            this.unavailableReason = unavailableReason;
        }
        
        public boolean isOpen() { return isOpen; }
        public boolean canOpen() { return canOpen; }
        public boolean wasPlayingBefore() { return wasPlayingBefore; }
        public String getUnavailableReason() { return unavailableReason; }
        
        @Override
        public String toString() {
            return String.format("ShopStatus{open=%s, canOpen=%s, wasPlaying=%s, reason='%s'}", 
                    isOpen, canOpen, wasPlayingBefore, unavailableReason);
        }
    }
}
