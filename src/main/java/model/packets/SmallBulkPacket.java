package model.packets;

import model.networks.Wire;
import model.networks.Port;

import java.awt.Color;
import java.awt.geom.Point2D;

/**
 * Small Bulk Packet (پکت حجیم کوچک)
 * - Size: 8 units
 * - Coin Value: 8 coins per system entry
 * - Movement: Constant speed on straight wire segments, constant acceleration on curves
 * - Wire Damage: Causes wire damage after 3 passes (like all bulk packets)
 */
public class SmallBulkPacket extends BulkPacket {
    public static final int SMALL_BULK_SIZE = 8;
    private static final int SMALL_BULK_COIN_VALUE = 8;
    private static final double SMALL_BULK_SPEED_MULTIPLIER = 0.8; // Slightly slower due to size
    
    public SmallBulkPacket(Point2D.Double position, PacketAndPortShape shape) {
        super(position, shape, SMALL_BULK_SIZE);
    }
    
    @Override
    public String getPacketTypeName() {
        return "SmallBulkPacket";
    }
    
    @Override
    public Color getTypeSpecificColor() {
        // Use default bright circle color (same as ports) - not darkened
        return shape.getColor(); // Bright green: Color(100, 255, 100)
    }
    
    @Override
    public int getCoinValue() {
        return SMALL_BULK_COIN_VALUE;
    }
    
    @Override
    public double getMaxSpeedMultiplier() {
        return SMALL_BULK_SPEED_MULTIPLIER;
    }
    
    @Override
    public void initializeForWireMovement(Port originPort) {
        // Small bulk packets have consistent movement patterns regardless of port compatibility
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
        
        // Check if we're on a curved segment (wire has bend points)
        boolean isOnCurvedSegment = wire.hasBendPoints();
        
        double remainingDistancePixels = (1.0 - progressOnWire) * wireLength;
        double distanceToStopPixels = (currentSpeed * currentSpeed) / (2 * DECELERATION);
        boolean shouldDecelerate = (currentSpeed > 0 && remainingDistancePixels <= distanceToStopPixels && progressOnWire < 1.0);
        
        // Scroll of Aergia effect: if acceleration is disabled, maintain constant speed
        if (accelerationDisabled) {
            return;
        }
        
        if (isOnCurvedSegment) {
            // Small bulk: constant acceleration on curves
            if (!shouldDecelerate && progressOnWire < 1.0) {
                currentSpeed += ACCELERATION * speedFactor;
                if (currentSpeed > this.effectiveMaxSpeed * 1.2) {
                    currentSpeed = this.effectiveMaxSpeed * 1.2; // Slight speed boost on curves
                }
            } else if (shouldDecelerate) {
                currentSpeed -= DECELERATION * speedFactor;
                if (currentSpeed < 0) currentSpeed = 0;
            }
        } else {
            // Small bulk: constant speed on straight segments
            if (shouldDecelerate) {
                currentSpeed -= DECELERATION * speedFactor;
                if (currentSpeed < 0) currentSpeed = 0;
            }
            // Otherwise maintain constant speed
        }
        
        if (progressOnWire >= 1.0) {
            currentSpeed = 0.0;
        }
    }
}
