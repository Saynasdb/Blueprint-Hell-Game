package model.game.powerups;

import model.networks.NetworkModel;
import utils.Logger;

/**
 * Scroll of Sisyphus Power-Up: Move network system within radius
 * Requires UI interaction - user clicks on a system to move it
 */
public class ScrollOfSisyphusPowerUp implements PowerUp {
    private static final String NAME = "Scroll of Sisyphus";
    private static final int COST = 6;
    private static final long DURATION_MS = 0; // Interactive effect
    private static final String DESCRIPTION = "Click on a system to move it within radius";
    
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
        // Enable system movement mode
        context.setSystemMovementModeActive(true);
        
        Logger.info("PowerUp: " + NAME + " activated - Click on a system to move it");
    }
    
    @Override
    public boolean canActivate(NetworkModel networkModel) {
        // Can activate if there are systems in the network
        return !networkModel.getSystems().isEmpty();
    }
}
