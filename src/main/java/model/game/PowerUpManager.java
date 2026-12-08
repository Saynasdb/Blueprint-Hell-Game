package model.game;

import model.networks.NetworkModel;
import model.physics.ImpactWave;
import model.game.powerups.*;
import utils.Logger;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages power-ups using the Strategy Pattern.
 * Provides extensible power-up system that follows Open/Closed Principle.
 * Extracted from GameModel to follow Single Responsibility Principle.
 */
public class PowerUpManager implements PowerUpContext {
    private final Map<String, PowerUp> availablePowerUps = new LinkedHashMap<>();
    private final Map<PowerUp, Long> activeEffects = new ConcurrentHashMap<>();
    
    // Power-up effect states
    private boolean impactWavesEnabled = true;
    private boolean collisionDetectionEnabled = true;
    private boolean accelerationDisabled = false;
    private boolean centerRealignmentActive = false;
    private boolean systemMovementModeActive = false;
    
    // Active impact waves (managed by this class)
    private final List<ImpactWave> activeImpactWaves = new ArrayList<>();
    
    // Callbacks for UI updates
    private Runnable updateStatsCallback;
    
    public PowerUpManager() {
        initializeDefaultPowerUps();
    }
    
    /**
     * Initialize the default power-ups available in the game
     */
    private void initializeDefaultPowerUps() {
        registerPowerUp(new OAtarPowerUp());
        registerPowerUp(new OAiryamanPowerUp());
        registerPowerUp(new OAnahitaPowerUp());
        registerPowerUp(new ScrollOfAergiaPowerUp());
        registerPowerUp(new ScrollOfEliphasPowerUp());
        registerPowerUp(new ScrollOfSisyphusPowerUp());
        
        Logger.info("PowerUpManager: Initialized " + availablePowerUps.size() + " power-ups");
    }
    
    /**
     * Register a new power-up (allows for extensibility)
     */
    public void registerPowerUp(PowerUp powerUp) {
        availablePowerUps.put(powerUp.getName(), powerUp);
        Logger.debug("PowerUpManager: Registered power-up: " + powerUp.getName());
    }
    
    /**
     * Purchase and activate a power-up
     */
    public boolean purchaseAndActivate(String powerUpName, NetworkModel networkModel) {
        PowerUp powerUp = availablePowerUps.get(powerUpName);
        if (powerUp == null) {
            Logger.warn("PowerUpManager: Unknown power-up: " + powerUpName);
            return false;
        }
        
        // Check if player has enough coins
        if (networkModel.getPlayerCoins() < powerUp.getCost()) {
            Logger.warn("PowerUpManager: Not enough coins for " + powerUpName + 
                       ". Cost: " + powerUp.getCost() + ", Available: " + networkModel.getPlayerCoins());
            return false;
        }
        
        // Check prerequisites
        if (!powerUp.canActivate(networkModel)) {
            Logger.warn("PowerUpManager: Cannot activate " + powerUpName + " - prerequisites not met");
            return false;
        }
        
        // Deduct cost
        networkModel.setPlayerCoins(networkModel.getPlayerCoins() - powerUp.getCost());
        
        // Activate power-up
        try {
            powerUp.activate(networkModel, this);
            
            Logger.info("PowerUpManager: Purchased and activated " + powerUpName + 
                       " for " + powerUp.getCost() + " coins. Remaining: " + networkModel.getPlayerCoins());
            
            triggerStatsUpdate();
            return true;
            
        } catch (Exception e) {
            Logger.error("PowerUpManager: Error activating power-up " + powerUpName, e);
            // Refund coins on error
            networkModel.setPlayerCoins(networkModel.getPlayerCoins() + powerUp.getCost());
            return false;
        }
    }
    
    /**
     * Schedule a power-up effect to end after the specified duration
     */
    public void scheduleEffectEnd(PowerUp powerUp, long durationMs) {
        long endTime = System.currentTimeMillis() + durationMs;
        activeEffects.put(powerUp, endTime);
        Logger.debug("PowerUpManager: Scheduled " + powerUp.getName() + " to end in " + durationMs + "ms");
    }
    
    /**
     * Update active power-up effects (call this regularly)
     */
    public void updateActiveEffects(NetworkModel networkModel) {
        long currentTime = System.currentTimeMillis();
        List<PowerUp> expiredEffects = new ArrayList<>();
        
        for (Map.Entry<PowerUp, Long> entry : activeEffects.entrySet()) {
            if (currentTime >= entry.getValue()) {
                expiredEffects.add(entry.getKey());
            }
        }
        
        // End expired effects
        for (PowerUp powerUp : expiredEffects) {
            activeEffects.remove(powerUp);
            try {
                powerUp.onEffectEnd(networkModel, this);
            } catch (Exception e) {
                Logger.error("PowerUpManager: Error ending power-up effect " + powerUp.getName(), e);
            }
        }
    }
    
    /**
     * Get all available power-ups
     */
    public Collection<PowerUp> getAvailablePowerUps() {
        return new ArrayList<>(availablePowerUps.values());
    }
    
    /**
     * Get power-ups by category
     */
    public List<PowerUp> getPowerUpsByCategory(PowerUpCategory category) {
        return availablePowerUps.values().stream()
                .filter(powerUp -> powerUp.getCategory() == category)
                .collect(ArrayList::new, ArrayList::add, ArrayList::addAll);
    }
    
    /**
     * Check if a power-up is currently active
     */
    public boolean isPowerUpActive(String powerUpName) {
        PowerUp powerUp = availablePowerUps.get(powerUpName);
        return powerUp != null && activeEffects.containsKey(powerUp);
    }
    
    /**
     * Get remaining time for an active power-up effect
     */
    public long getRemainingTime(String powerUpName) {
        PowerUp powerUp = availablePowerUps.get(powerUpName);
        if (powerUp == null || !activeEffects.containsKey(powerUp)) {
            return 0;
        }
        
        long endTime = activeEffects.get(powerUp);
        return Math.max(0, endTime - System.currentTimeMillis());
    }
    
    /**
     * Get information about active effects
     */
    public Map<String, Long> getActiveEffectInfo() {
        Map<String, Long> info = new HashMap<>();
        long currentTime = System.currentTimeMillis();
        
        for (Map.Entry<PowerUp, Long> entry : activeEffects.entrySet()) {
            long remaining = entry.getValue() - currentTime;
            if (remaining > 0) {
                info.put(entry.getKey().getName(), remaining);
            }
        }
        
        return info;
    }
    
    // Power-up effect state management
    public boolean isImpactWavesEnabled() { return impactWavesEnabled; }
    public void setImpactWavesEnabled(boolean enabled) { 
        this.impactWavesEnabled = enabled;
        if (!enabled) {
            clearActiveImpactWaves();
        }
    }
    
    public boolean isCollisionDetectionEnabled() { return collisionDetectionEnabled; }
    public void setCollisionDetectionEnabled(boolean enabled) { 
        this.collisionDetectionEnabled = enabled; 
    }
    
    public boolean isAccelerationDisabled() { return accelerationDisabled; }
    public void setAccelerationDisabled(boolean disabled) { 
        this.accelerationDisabled = disabled; 
    }
    
    public boolean isCenterRealignmentActive() { return centerRealignmentActive; }
    public void setCenterRealignmentActive(boolean active) { 
        this.centerRealignmentActive = active; 
    }
    
    public boolean isSystemMovementModeActive() { return systemMovementModeActive; }
    public void setSystemMovementModeActive(boolean active) { 
        this.systemMovementModeActive = active; 
    }
    
    // Impact wave management
    public List<ImpactWave> getActiveImpactWaves() {
        return new ArrayList<>(activeImpactWaves);
    }
    
    public void addImpactWave(ImpactWave wave) {
        if (impactWavesEnabled) {
            activeImpactWaves.add(wave);
        }
    }
    
    public void clearActiveImpactWaves() {
        activeImpactWaves.clear();
    }
    
    public void updateImpactWaves() {
        if (!impactWavesEnabled) {
            activeImpactWaves.clear();
            return;
        }
        
        activeImpactWaves.removeIf(wave -> {
            wave.update();
            return !wave.isActive();
        });
    }
    
    /**
     * Clear all active effects (for game reset)
     */
    public void clearAllActiveEffects() {
        activeEffects.clear();
        impactWavesEnabled = true;
        collisionDetectionEnabled = true;
        accelerationDisabled = false;
        centerRealignmentActive = false;
        systemMovementModeActive = false;
        clearActiveImpactWaves();
        
        Logger.debug("PowerUpManager: All active effects cleared");
    }
    
    /**
     * Get power-up purchase options for UI
     */
    public List<PowerUpOption> getPowerUpOptions(NetworkModel networkModel) {
        List<PowerUpOption> options = new ArrayList<>();
        
        for (PowerUp powerUp : availablePowerUps.values()) {
            boolean canAfford = networkModel.getPlayerCoins() >= powerUp.getCost();
            boolean canActivate = powerUp.canActivate(networkModel);
            boolean isActive = activeEffects.containsKey(powerUp);
            
            options.add(new PowerUpOption(
                powerUp.getName(),
                powerUp.getDescription(),
                powerUp.getCost(),
                powerUp.getCategory(),
                canAfford,
                canActivate,
                isActive,
                getRemainingTime(powerUp.getName())
            ));
        }
        
        return options;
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
     * Data class for power-up purchase options
     */
    public static class PowerUpOption {
        private final String name;
        private final String description;
        private final int cost;
        private final PowerUpCategory category;
        private final boolean canAfford;
        private final boolean canActivate;
        private final boolean isActive;
        private final long remainingTimeMs;
        
        public PowerUpOption(String name, String description, int cost, PowerUpCategory category,
                           boolean canAfford, boolean canActivate, boolean isActive, long remainingTimeMs) {
            this.name = name;
            this.description = description;
            this.cost = cost;
            this.category = category;
            this.canAfford = canAfford;
            this.canActivate = canActivate;
            this.isActive = isActive;
            this.remainingTimeMs = remainingTimeMs;
        }
        
        // Getters
        public String getName() { return name; }
        public String getDescription() { return description; }
        public int getCost() { return cost; }
        public PowerUpCategory getCategory() { return category; }
        public boolean canAfford() { return canAfford; }
        public boolean canActivate() { return canActivate; }
        public boolean isActive() { return isActive; }
        public long getRemainingTimeMs() { return remainingTimeMs; }
        
        public boolean isPurchasable() { return canAfford && canActivate && !isActive; }
    }
}
