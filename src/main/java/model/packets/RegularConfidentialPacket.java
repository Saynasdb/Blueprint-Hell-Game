package model.packets;

import model.networks.VPNNetworkSystem;
import model.networks.*;

import java.awt.Color;
import java.awt.geom.Point2D;

/**
 * Regular Confidential Packet (پکت محرمانه عادی)
 * - Size: 4 units
 * - Coin Value: 3 coins per system entry
 * - Movement: Constant speed on all wire segments (except Impact effects)
 * - Special: Speed reduction when target system has stored packets to avoid simultaneous presence
 */
public class RegularConfidentialPacket extends ConfidentialPacket {
    public static final int REGULAR_CONFIDENTIAL_SIZE = 4;
    private static final int REGULAR_CONFIDENTIAL_COIN_VALUE = 3;
    
    public RegularConfidentialPacket(Point2D.Double position, PacketAndPortShape shape) {
        super(position, shape, REGULAR_CONFIDENTIAL_SIZE);
    }
    
    @Override
    public String getPacketTypeName() {
        return "RegularConfidentialPacket";
    }
    
    @Override
    public Color getTypeSpecificColor() {
        // Regular confidential packets are light gray circles
        return new Color(160, 160, 160); // Light gray
    }
    
    @Override
    public int getCoinValue() {
        return REGULAR_CONFIDENTIAL_COIN_VALUE;
    }
    
    @Override
    public double getMaxSpeedMultiplier() {
        return 1.0; // Normal speed
    }
    
    @Override
    public void initializeForWireMovement(Port originPort) {
        // Regular confidential packets move at constant speed
        this.effectiveMaxSpeed = MAX_SPEED * getMaxSpeedMultiplier();
        this.currentSpeed = this.effectiveMaxSpeed; // Start at constant speed
        this.timeOnWireStart = System.currentTimeMillis();
    }
    
    @Override
    public void updateCurrentSpeedOnWire(double speedFactor, Wire wire, boolean accelerationDisabled) {
        if (wire == null || state != PacketState.ON_WIRE) {
            return;
        }
        
        double wireLength = wire.getLength();
        if (wireLength < 0.001) {
            this.currentSpeed = 0.0;
            return;
        }
        
        double remainingDistancePixels = (1.0 - progressOnWire) * wireLength;
        double distanceToStopPixels = (currentSpeed * currentSpeed) / (2 * DECELERATION);
        boolean shouldDecelerate = (currentSpeed > 0 && remainingDistancePixels <= distanceToStopPixels && progressOnWire < 1.0);
        
        // Scroll of Aergia effect: if acceleration is disabled, maintain constant speed
        if (accelerationDisabled) {
            return;
        }
        
        // Regular confidential: constant speed on all segments, only decelerate at end
        if (shouldDecelerate) {
            currentSpeed -= DECELERATION * speedFactor;
            if (currentSpeed < 0) currentSpeed = 0;
        }
        // Otherwise maintain constant speed throughout the journey
        
        if (progressOnWire >= 1.0) {
            currentSpeed = 0.0;
        }
    }
    
    @Override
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
