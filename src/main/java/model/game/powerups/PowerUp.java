package model.game.powerups;

import model.networks.NetworkModel;

/**
 * Interface for all power-ups in the game.
 * Implements Strategy Pattern to make power-ups extensible without modifying existing code.
 * This follows the Open/Closed Principle.
 */
public interface PowerUp {
    /**
     * Get the name of this power-up
     */
    String getName();
    
    /**
     * Get the cost in coins for this power-up
     */
    int getCost();
    
    /**
     * Get the description of what this power-up does
     */
    String getDescription();
    
    /**
     * Get the duration in milliseconds (0 for instant effects)
     */
    long getDurationMs();
    
    /**
     * Activate this power-up's effect
     * @param networkModel The network model to affect
     * @param context The power-up context for state tracking
     */
    void activate(NetworkModel networkModel, PowerUpContext context);
    
    /**
     * Check if this power-up can be activated (prerequisites, etc.)
     */
    default boolean canActivate(NetworkModel networkModel) {
        return true;
    }
    
    /**
     * Called when the power-up effect ends (for timed effects)
     */
    default void onEffectEnd(NetworkModel networkModel, PowerUpContext context) {
        // Default implementation does nothing
    }
    
    /**
     * Get the power-up category for UI grouping
     */
    default PowerUpCategory getCategory() {
        return PowerUpCategory.DEFENSIVE;
    }
}
