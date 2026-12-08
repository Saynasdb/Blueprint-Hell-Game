package model.packets;

import model.networks.SabotageNetworkSystem;
import model.networks.SpyNetworkSystem;
import model.networks.VPNNetworkSystem;
import model.networks.Wire;
import model.networks.*;

import java.awt.Color;
import java.awt.geom.Point2D;

/**
 * Abstract base class for Confidential Packets (پکت‌های محرمانه)
 * Two specific types: RegularConfidentialPacket (size 4), ProtectedConfidentialPacket (size 6)
 * - Security: High-value targets for spy systems
 * - Storage: Requires special storage systems
 * - Vulnerability: More susceptible to espionage
 * - Each type has specific movement behavior
 */
public abstract class ConfidentialPacket extends Packet {
    protected static final double CONFIDENTIAL_SPY_VULNERABILITY = 2.0; // 2x more vulnerable
    
    public ConfidentialPacket(Point2D.Double position, PacketAndPortShape shape, int radius) {
        super(position, shape, radius);
        // Confidential packets are more sensitive to noise
        this.maxNoise = DEFAULT_MAX_NOISE * 0.8; // 20% more sensitive
    }
    
    @Override
    public abstract String getPacketTypeName();
    
    @Override
    public abstract Color getTypeSpecificColor();
    
    @Override
    public abstract int getCoinValue();
    
    @Override
    public boolean canBecomeBulkPacket() {
        return true; // Confidential packets can become bulk packets
    }
    
    @Override
    public double getMaxSpeedMultiplier() {
        return 1.0; // Normal speed
    }
    
    @Override
    public boolean isVulnerableToSpySystem() {
        return true; // Highly vulnerable to spy systems
    }
    
    @Override
    public boolean isVulnerableToSabotageSystem() {
        return true; // Vulnerable to sabotage systems
    }
    
    @Override
    public void addNoise(double amount) {
        // Confidential packets are more sensitive to noise
        super.addNoise(amount * CONFIDENTIAL_SPY_VULNERABILITY);
    }
    
    /**
     * Check if this packet requires special storage
     */
    public boolean requiresSpecialStorage() {
        return true;
    }
    
    /**
     * Get the espionage attractiveness factor
     * Higher values make this packet more likely to be targeted by spy systems
     */
    public double getEspionageAttractiveness() {
        return CONFIDENTIAL_SPY_VULNERABILITY;
    }
    
    /**
     * Apply confidential packet specific vulnerability
     */
    public void applySpySystemEffect(double baseProbability) {
        // Confidential packets have higher probability of being affected
        double enhancedProbability = baseProbability * CONFIDENTIAL_SPY_VULNERABILITY;
        
        // Apply enhanced noise
        if (Math.random() < enhancedProbability) {
            addNoise(COLLISION_NOISE_INCREMENT * 0.5); // Moderate noise addition
        }
    }
    
    /**
     * Check if confidential packet should slow down due to occupied systems ahead
     * As per blueprint: confidential packets slow down to avoid simultaneous presence in systems
     */
    public double calculateSpeedReduction(NetworkModel networkModel) {
        if (this.getTargetPort() == null || this.getCurrentWire() == null) {
            return 1.0; // No reduction
        }
        
        NetworkSystem targetSystem = this.getTargetPort().getNetworkSystem();
        if (targetSystem == null) {
            return 1.0; // No reduction
        }
        
        // Check if target system has stored packets
        boolean hasStoredPackets = false;
        
        if (targetSystem instanceof SpyNetworkSystem) {
            hasStoredPackets = !((SpyNetworkSystem) targetSystem).getStorage().isEmpty();
        } else if (targetSystem instanceof SabotageNetworkSystem) {
            hasStoredPackets = !((SabotageNetworkSystem) targetSystem).getStorage().isEmpty();
        } else if (targetSystem instanceof VPNNetworkSystem) {
            hasStoredPackets = !((VPNNetworkSystem) targetSystem).getStorage().isEmpty();
        } else if (targetSystem instanceof AntiTrojanNetworkSystem) {
            hasStoredPackets = !((AntiTrojanNetworkSystem) targetSystem).getStorage().isEmpty();
        } else if (targetSystem instanceof DistributeNetworkSystem) {
            hasStoredPackets = !((DistributeNetworkSystem) targetSystem).getStorage().isEmpty();
        } else if (targetSystem instanceof MergeNetworkSystem) {
            hasStoredPackets = !((MergeNetworkSystem) targetSystem).getStorage().isEmpty();
        }
        
        // If target system has stored packets, slow down significantly
        if (hasStoredPackets) {
            return 0.3; // Reduce to 30% speed to avoid collision
        }
        
        return 1.0; // No reduction
    }
    
    @Override
    public void updateCurrentSpeedOnWire(double speedFactor, Wire wire) {
        // First apply normal speed update
        super.updateCurrentSpeedOnWire(speedFactor, wire);
        
        // Then apply confidential packet specific speed reduction
        // This requires access to NetworkModel, so we'll need to modify the method signature
        // For now, we'll implement a simpler version that can be called from GameModel
    }
    
    /**
     * Apply speed reduction for confidential packet collision avoidance
     */
    public void applyConfidentialSpeedReduction(NetworkModel networkModel) {
        double reductionFactor = calculateSpeedReduction(networkModel);
        if (reductionFactor < 1.0) {
            this.setCurrentSpeed(this.getCurrentSpeed() * reductionFactor);
        }
    }
}
