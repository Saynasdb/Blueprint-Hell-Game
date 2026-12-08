package model.game.powerups;

import model.networks.NetworkModel;
import utils.Logger;

/**
 * Scroll of Eliphas Power-Up: Realign packet centers for 30 seconds
 * Helps packets stay centered on their wires
 */
public class ScrollOfEliphasPowerUp implements PowerUp {
    private static final String NAME = "Scroll of Eliphas";
    private static final int COST = 3;
    private static final long DURATION_MS = 30_000; // 30 seconds
    private static final String DESCRIPTION = "Realigns packet centers to wires for 30 seconds";
    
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
        return PowerUpCategory.ENHANCEMENT;
    }
    
    @Override
    public void activate(NetworkModel networkModel, PowerUpContext context) {
        // Enable center realignment
        context.setCenterRealignmentActive(true);
        
        // Schedule disabling after duration
        context.scheduleEffectEnd(this, DURATION_MS);
        
        Logger.info("PowerUp: " + NAME + " activated - Center realignment enabled for " + 
                   (DURATION_MS / 1000) + " seconds");
    }
    
    @Override
    public void onEffectEnd(NetworkModel networkModel, PowerUpContext context) {
        // Disable center realignment
        context.setCenterRealignmentActive(false);
        
        Logger.info("PowerUp: " + NAME + " effect ended - Center realignment disabled");
    }
    
    @Override
    public boolean canActivate(NetworkModel networkModel) {
        // Can activate if there are packets on wires
        return networkModel.getPackets().stream()
                .anyMatch(packet -> packet.getCurrentWire() != null);
    }
}
