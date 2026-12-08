package model.game.powerups;

import model.networks.NetworkModel;
import utils.Logger;

/**
 * O' Airyaman Power-Up: Disables Packet Collisions for 5 seconds
 * Provides protection against packet-to-packet collisions
 */
public class OAiryamanPowerUp implements PowerUp {
    private static final String NAME = "O' Airyaman";
    private static final int COST = 2;
    private static final long DURATION_MS = 5_000; // 5 seconds
    private static final String DESCRIPTION = "Disables Packet Collisions for 5 seconds";
    
    @Override
    public String getName() {
        return NAME;
    }
    
    @Override
    public int getCost() {
        return COST;
    }
    
    @Override
    public String getDescription() {
        return DESCRIPTION;
    }
    
    @Override
    public long getDurationMs() {
        return DURATION_MS;
    }
    
    @Override
    public PowerUpCategory getCategory() {
        return PowerUpCategory.DEFENSIVE;
    }
    
    @Override
    public void activate(NetworkModel networkModel, PowerUpContext context) {
        // Disable collision detection
        context.setCollisionDetectionEnabled(false);
        
        // Schedule re-enabling after duration
        context.scheduleEffectEnd(this, DURATION_MS);
        
        Logger.info("PowerUp: " + NAME + " activated - Collision detection disabled for " + 
                   (DURATION_MS / 1000) + " seconds");
    }
    
    @Override
    public void onEffectEnd(NetworkModel networkModel, PowerUpContext context) {
        // Re-enable collision detection
        context.setCollisionDetectionEnabled(true);
        
        Logger.info("PowerUp: " + NAME + " effect ended - Collision detection re-enabled");
    }
    
    @Override
    public boolean canActivate(NetworkModel networkModel) {
        // Can always be activated (no prerequisites)
        return true;
    }
}
