package model.game.powerups;

import model.networks.NetworkModel;
import utils.Logger;

/**
 * O' Atar Power-Up: Disables Impact Waves for 10 seconds
 * Provides protection against collision-induced impact waves
 */
public class OAtarPowerUp implements PowerUp {
    private static final String NAME = "O' Atar";
    private static final int COST = 3;
    private static final long DURATION_MS = 10_000; // 10 seconds
    private static final String DESCRIPTION = "Disables Impact Waves for 10 seconds";
    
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
        // Disable impact waves
        context.setImpactWavesEnabled(false);
        
        // Clear existing impact waves
        context.clearActiveImpactWaves();
        
        // Schedule re-enabling after duration
        context.scheduleEffectEnd(this, DURATION_MS);
        
        Logger.info("PowerUp: " + NAME + " activated - Impact waves disabled for " + 
                   (DURATION_MS / 1000) + " seconds");
    }
    
    @Override
    public void onEffectEnd(NetworkModel networkModel, PowerUpContext context) {
        // Re-enable impact waves
        context.setImpactWavesEnabled(true);
        
        Logger.info("PowerUp: " + NAME + " effect ended - Impact waves re-enabled");
    }
    
    @Override
    public boolean canActivate(NetworkModel networkModel) {
        // Can always be activated (no prerequisites)
        return true;
    }
}
