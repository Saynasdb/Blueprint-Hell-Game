package model.game.powerups;

import model.networks.NetworkModel;
import model.packets.Packet;
import utils.Logger;

/**
 * O' Anahita Power-Up: Set noise of all current packets to zero
 * Instant effect that clears all packet noise
 */
public class OAnahitaPowerUp implements PowerUp {
    private static final String NAME = "O' Anahita";
    private static final int COST = 4;
    private static final long DURATION_MS = 0; // Instant effect
    private static final String DESCRIPTION = "Clears noise from all current packets";
    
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
        int clearedCount = 0;
        
        // Clear noise from all active packets
        for (Packet packet : networkModel.getPackets()) {
            if (packet.getNoise() > 0) {
                packet.setNoise(0.0);
                clearedCount++;
            }
        }
        
        Logger.info("PowerUp: " + NAME + " activated - Cleared noise from " + 
                   clearedCount + " packets");
    }
    
    @Override
    public boolean canActivate(NetworkModel networkModel) {
        // Only activate if there are packets with noise
        return networkModel.getPackets().stream()
                .anyMatch(packet -> packet.getNoise() > 0);
    }
}
