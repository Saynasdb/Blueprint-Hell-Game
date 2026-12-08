package model.packets;

import model.networks.Wire;
import model.networks.Port;
import model.physics.Vector;

import java.awt.Color;
import java.awt.geom.Point2D;

/**
 * Triangle Messenger Packet (پکت پیام‌رسان مثلثی)
 * - Size: 3 units
 * - Coin Value: 3 coins per system entry
 * - Movement: Constant speed from compatible port, accelerated movement from incompatible port
 * - Movement Type: Constant from compatible, accelerated from incompatible (except Impact effects)
 */
public class TriangleMessengerPacket extends MessengerPacket {
    public static final int TRIANGLE_MESSENGER_SIZE = 3;
    private static final int TRIANGLE_COIN_VALUE = 3;
    
    public TriangleMessengerPacket(Point2D.Double position, PacketAndPortShape shape) {
        super(position, shape, TRIANGLE_MESSENGER_SIZE);
    }
    
    @Override
    public String getPacketTypeName() {
        return "TriangleMessengerPacket";
    }
    
    @Override
    public Color getTypeSpecificColor() {
        // Triangle messenger packets have a distinct yellow/gold tint
        Color baseColor = shape.getColor();
        return new Color(
            Math.min(255, (int)(baseColor.getRed() * 1.1)),
            Math.min(255, (int)(baseColor.getGreen() * 1.1)),
            Math.max(0, (int)(baseColor.getBlue() * 0.7))
        );
    }
    
    @Override
    public int getCoinValue() {
        return TRIANGLE_COIN_VALUE;
    }
    
    @Override
    public double getMaxSpeedMultiplier() {
        // Speed depends on port compatibility - handled in initializeForWireMovement
        return 1.0; // Base multiplier, actual speed set during wire initialization
    }
    
    @Override
    public void initializeForWireMovement(Port originPort) {
        PacketAndPortShape packetShape = this.getShape();
        PacketAndPortShape portShape = originPort.getShape();
        boolean isCompatible = (packetShape == portShape);
        
        // Triangle messenger specific movement pattern
        if (isCompatible) {
            // Constant speed from compatible port
            this.effectiveMaxSpeed = MAX_SPEED;
            this.currentSpeed = this.effectiveMaxSpeed; // Start at max speed (constant)
        } else {
            // Accelerated movement from incompatible port
            this.effectiveMaxSpeed = MAX_SPEED * 1.5; // Higher max speed for acceleration
            this.currentSpeed = 0.0; // Start slow and accelerate
        }
        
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
        
        PacketAndPortShape packetShape = this.getShape();
        Port originPort = this.getOriginPort();
        boolean isIncompatibleOrigin = (originPort != null && originPort.getShape() != packetShape);
        
        double remainingDistancePixels = (1.0 - progressOnWire) * wireLength;
        double distanceToStopPixels = (currentSpeed * currentSpeed) / (2 * DECELERATION);
        boolean shouldDecelerate = (currentSpeed > 0 && remainingDistancePixels <= distanceToStopPixels && progressOnWire < 1.0);
        
        // Scroll of Aergia effect: if acceleration is disabled, maintain constant speed
        if (accelerationDisabled) {
            return;
        }
        
        if (isIncompatibleOrigin) {
            // Triangle from incompatible: accelerated movement
            if (!shouldDecelerate && progressOnWire < 1.0) {
                currentSpeed += ACCELERATION * 2.0 * speedFactor; // Double acceleration
                if (currentSpeed > this.effectiveMaxSpeed) currentSpeed = this.effectiveMaxSpeed;
            } else if (shouldDecelerate) {
                currentSpeed -= DECELERATION * speedFactor;
                if (currentSpeed < 0) currentSpeed = 0;
            }
        } else {
            // Triangle from compatible: constant speed (no acceleration/deceleration except at end)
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
    
    @Override
    public void applyImpactForce(Vector forceFromCollisionOrWave) {
        // Triangle messenger packets: normal collision handling (NO direction reversal)
        // Apply a reduced impact force due to smaller size but don't reverse direction
        Vector reducedForce = forceFromCollisionOrWave.multiply(0.5);
        super.applyImpactForce(reducedForce);
        
        // Triangle packets continue in their original direction after collision
        // No collision reversal behavior unlike CircleMessengerPackets
    }
}
