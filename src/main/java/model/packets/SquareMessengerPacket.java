package model.packets;

import model.networks.Wire;
import model.networks.Port;
import model.physics.Vector;

import java.awt.Color;
import java.awt.geom.Point2D;

/**
 * Square Messenger Packet (پکت پیام‌رسان مربعی)
 * - Size: 2 units
 * - Coin Value: 2 coins per system entry
 * - Movement: Half speed from compatible port, normal speed from incompatible port
 * - Movement Type: Constant speed (except Impact effects)
 */
public class SquareMessengerPacket extends MessengerPacket {
    public static final int SQUARE_MESSENGER_SIZE = 2;
    private static final int SQUARE_COIN_VALUE = 2;
    
    public SquareMessengerPacket(Point2D.Double position, PacketAndPortShape shape) {
        super(position, shape, SQUARE_MESSENGER_SIZE);
    }
    
    @Override
    public String getPacketTypeName() {
        return "SquareMessengerPacket";
    }
    
    @Override
    public Color getTypeSpecificColor() {
        // Square messenger packets have a distinct green tint
        Color baseColor = shape.getColor();
        return new Color(
            Math.max(0, (int)(baseColor.getRed() * 0.8)),
            Math.min(255, (int)(baseColor.getGreen() * 1.2)),
            Math.max(0, (int)(baseColor.getBlue() * 0.8))
        );
    }
    
    @Override
    public int getCoinValue() {
        return SQUARE_COIN_VALUE;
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
        
        // Square messenger specific movement pattern
        if (isCompatible) {
            // Half speed from compatible port
            this.effectiveMaxSpeed = (MAX_SPEED * 0.5);
            this.currentSpeed = this.effectiveMaxSpeed; // Start at constant speed
        } else {
            // Normal speed from incompatible port
            this.effectiveMaxSpeed = MAX_SPEED;
            this.currentSpeed = this.effectiveMaxSpeed; // Start at constant speed
        }
        
        this.timeOnWireStart = System.currentTimeMillis();
    }
    
    @Override
    public void updateCurrentSpeedOnWire(double speedFactor, Wire wire, boolean accelerationDisabled) {
        if (wire == null || state != PacketState.ON_WIRE) {
            return;
        }
        
        // Square messenger packets maintain CONSTANT SPEED throughout wire movement
        // No acceleration or deceleration - only Impact effects can change speed
        if (accelerationDisabled) {
            // Maintain current speed when acceleration is disabled (Scroll of Aergia)
            return;
        }
        
        double wireLength = wire.getLength();
        if (wireLength < 0.001) {
            // Wire too short, set to zero speed
            this.currentSpeed = 0.1;
            return;
        }
        
        // Square packets maintain constant speed throughout the entire journey
        // Speed was set in initializeForWireMovement() based on port compatibility:
        // - Compatible port: half speed (effectiveMaxSpeed * 0.5)
        // - Incompatible port: normal speed (effectiveMaxSpeed)
        
        // Only set speed to zero when packet has completed the journey
        if (progressOnWire >= 1.0) {
            currentSpeed = 0.0;
        }
        // Otherwise, maintain the constant speed set during initialization
    }
    
    @Override
    public void applyImpactForce(Vector forceFromCollisionOrWave) {
        // Square messenger packets: normal collision handling (NO direction reversal)
        // Apply a reduced impact force due to smaller size but don't reverse direction
        Vector reducedForce = forceFromCollisionOrWave.multiply(0.5);
        super.applyImpactForce(reducedForce);
        
        // Square packets continue in their original direction after collision
        // No collision reversal behavior unlike CircleMessengerPackets
    }
}
