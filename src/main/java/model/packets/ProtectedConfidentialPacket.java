package model.packets;

import model.networks.Wire;
import model.networks.NetworkModel;
import model.networks.Port;

import java.awt.Color;
import java.awt.geom.Point2D;
import java.util.List;

/**
 * Protected Confidential Packet (پکت محرمانه محافظت شده)
 * - Size: 6 units
 * - Coin Value: 4 coins per system entry
 * - Movement: Constant speed on all wire segments
 * - Special: Created via VPN from regular confidential packets
 * - Distance Maintenance: Maintains specific distance from all other packets on wires
 */
public class ProtectedConfidentialPacket extends ConfidentialPacket {
    public static final int PROTECTED_CONFIDENTIAL_SIZE = 6;
    private static final int PROTECTED_CONFIDENTIAL_COIN_VALUE = 4;
    private static final double SAFE_DISTANCE_PIXELS = 50.0; // Minimum distance to maintain from other packets
    
    public ProtectedConfidentialPacket(Point2D.Double position, PacketAndPortShape shape) {
        super(position, shape, PROTECTED_CONFIDENTIAL_SIZE);
    }
    
    @Override
    public String getPacketTypeName() {
        return "ProtectedConfidentialPacket";
    }
    
    @Override
    public Color getTypeSpecificColor() {
        // Protected confidential packets are dark gray circles
        return new Color(100, 100, 100); // Dark gray
    }
    
    @Override
    public int getCoinValue() {
        return PROTECTED_CONFIDENTIAL_COIN_VALUE;
    }
    
    @Override
    public double getMaxSpeedMultiplier() {
        return 1.0; // Normal speed
    }
    
    @Override
    public void initializeForWireMovement(Port originPort) {
        // Protected confidential packets move at constant speed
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
        
        // Protected confidential: constant speed on all segments, only decelerate at end
        if (shouldDecelerate) {
            currentSpeed -= DECELERATION * speedFactor;
            if (currentSpeed < 0) currentSpeed = 0;
        }
        // Otherwise maintain constant speed throughout the journey
        
        if (progressOnWire >= 1.0) {
            currentSpeed = 0.0;
        }
    }
    
    /**
     * Maintain safe distance from all other packets on network wires
     * As per blueprint: "این پکت در هر لحظه تلاش خواهد کرد فاصله مشخصی را با تمام پکت‌های دیگر موجود روی سیم‌های شبکه حفظ کند"
     */
    public void maintainSafeDistance(NetworkModel networkModel) {
        if (currentWire == null || state != PacketState.ON_WIRE) {
            return;
        }
        
        List<Packet> allPackets = networkModel.getPackets();
        boolean needsAdjustment = false;
        double adjustmentDirection = 0.0; // -1 for backward, +1 for forward
        
        for (Packet otherPacket : allPackets) {
            if (otherPacket == this || otherPacket.getState() != PacketState.ON_WIRE) {
                continue;
            }
            
            // Check distance to other packets on any wire in the network
            double distance = calculateDistanceToPacket(otherPacket);
            
            if (distance < SAFE_DISTANCE_PIXELS && distance > 0) {
                // Too close - need to adjust
                needsAdjustment = true;
                
                // Determine direction to move (away from the closest packet)
                if (otherPacket.getCurrentWire() == this.currentWire) {
                    // Same wire - compare progress
                    if (otherPacket.getProgressOnWire() > this.progressOnWire) {
                        // Other packet is ahead - move backward
                        adjustmentDirection = Math.min(adjustmentDirection, -1.0);
                    } else {
                        // Other packet is behind - move forward
                        adjustmentDirection = Math.max(adjustmentDirection, 1.0);
                    }
                } else {
                    // Different wires - adjust based on proximity
                    adjustmentDirection = (Math.random() < 0.5) ? -1.0 : 1.0;
                }
            }
        }
        
        if (needsAdjustment) {
            applyDistanceAdjustment(adjustmentDirection);
        }
    }
    
    /**
     * Calculate distance to another packet (considering wire positions)
     */
    private double calculateDistanceToPacket(Packet otherPacket) {
        if (this.position == null || otherPacket.getPosition() == null) {
            return Double.MAX_VALUE;
        }
        
        double dx = this.position.x - otherPacket.getPosition().x;
        double dy = this.position.y - otherPacket.getPosition().y;
        return Math.sqrt(dx * dx + dy * dy);
    }
    
    /**
     * Apply movement adjustment to maintain safe distance
     */
    private void applyDistanceAdjustment(double direction) {
        if (currentWire == null) return;
        
        // Adjust speed based on direction
        if (direction < 0) {
            // Move backward (slower or reverse)
            this.currentSpeed = Math.max(0, this.currentSpeed * 0.5);
        } else if (direction > 0) {
            // Move forward (faster)
            this.currentSpeed = Math.min(this.effectiveMaxSpeed * 1.2, this.currentSpeed * 1.5);
        }
        
        // Also slightly adjust progress to create immediate distance
        double progressAdjustment = direction * 0.001; // Small adjustment
        double newProgress = this.progressOnWire + progressAdjustment;
        newProgress = Math.max(0.0, Math.min(1.0, newProgress));
        this.setProgressOnWire(newProgress);
        
        // Update position on wire
        if (currentWire != null) {
            java.awt.Point wirePosition = currentWire.getPointAt(newProgress);
            if (wirePosition != null) {
                this.setPosition(wirePosition.x, wirePosition.y);
            }
        }
    }
    
    /**
     * Check if this packet is maintaining safe distance from others
     */
    public boolean isMaintainingSafeDistance(NetworkModel networkModel) {
        List<Packet> allPackets = networkModel.getPackets();
        
        for (Packet otherPacket : allPackets) {
            if (otherPacket == this || otherPacket.getState() != PacketState.ON_WIRE) {
                continue;
            }
            
            double distance = calculateDistanceToPacket(otherPacket);
            if (distance < SAFE_DISTANCE_PIXELS && distance > 0) {
                return false;
            }
        }
        
        return true;
    }
    
    public double getSafeDistance() {
        return SAFE_DISTANCE_PIXELS;
    }
    
    @Override
    public boolean isVulnerableToSpySystem() {
        return false; // Protected confidential packets are immune to spy systems
    }
    
    @Override
    public boolean isVulnerableToSabotageSystem() {
        return false; // Protected confidential packets are immune to sabotage systems
    }
}
