package model.game.powerups;

import model.networks.NetworkModel;
import utils.Logger;

/**
 * Scroll of Aergia Power-Up: Zero acceleration for packets for 20 seconds
 * Makes packets maintain constant speed without acceleration/deceleration
 */
public class ScrollOfAergiaPowerUp implements PowerUp {
    private static final String NAME = "Scroll of Aergia";
    private static final int COST = 5;
    private static final long DURATION_MS = 20_000; // 20 seconds
    private static final String DESCRIPTION = "Disables packet acceleration for 20 seconds";
    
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
        return PowerUpCategory.UTILITY;
    }
    
    @Override
    public void activate(NetworkModel networkModel, PowerUpContext context) {
        // Disable acceleration for packets
        context.setAccelerationDisabled(true);
        
        // Schedule re-enabling after duration
        context.scheduleEffectEnd(this, DURATION_MS);
        
        Logger.info("PowerUp: " + NAME + " activated - Packet acceleration disabled for " + 
                   (DURATION_MS / 1000) + " seconds");
    }
    
    @Override
    public void onEffectEnd(NetworkModel networkModel, PowerUpContext context) {
        // Re-enable acceleration
        context.setAccelerationDisabled(false);
        
        Logger.info("PowerUp: " + NAME + " effect ended - Packet acceleration re-enabled");
    }
    
    @Override
    public boolean canActivate(NetworkModel networkModel) {
        // Can activate if there are packets currently moving
        return !networkModel.getPackets().isEmpty();
    }
}
