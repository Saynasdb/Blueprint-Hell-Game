package model.game.powerups;

/**
 * Interface providing context for power-up execution.
 * This avoids circular dependencies between PowerUp and PowerUpManager.
 */
public interface PowerUpContext {
    // Impact wave management
    void setImpactWavesEnabled(boolean enabled);
    void clearActiveImpactWaves();
    
    // Collision detection
    void setCollisionDetectionEnabled(boolean enabled);
    
    // Packet behavior
    void setAccelerationDisabled(boolean disabled);
    void setCenterRealignmentActive(boolean active);
    
    // System interaction
    void setSystemMovementModeActive(boolean active);
    
    // Effect scheduling
    void scheduleEffectEnd(PowerUp powerUp, long durationMs);
}
