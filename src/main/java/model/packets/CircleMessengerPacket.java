package model.packets;

import java.awt.Color;
import java.awt.geom.Point2D;

import model.networks.Port;
import model.networks.Wire;
import model.physics.Vector;
import utils.Logger;

/**
 * Circle Messenger Packet (پکت پیام‌رسان دایره‌ای)
 * - Size: 1 unit
 * - Coin Value: 1 coin per system entry
 * - Movement: Constant acceleration from compatible port, deceleration from incompatible port
 * - Special: Collision reversal - returns to source and retries when colliding with other packets
 * - Speed boost: 2x speed when entering from incompatible port
 */
public class CircleMessengerPacket extends MessengerPacket {
    // Circle messenger packet constants
    public static final int CIRCLE_MESSENGER_SIZE = 1;
    private static final int CIRCLE_COIN_VALUE = 1;
    private static final double CIRCLE_SPEED_MULTIPLIER = 2.0;
    private static final double CIRCLE_INCOMPATIBLE_SPEED_MULTIPLIER = 0.8;
    private static final double CIRCLE_COLOR_RED_MULTIPLIER = 1.1;
    private static final double CIRCLE_COLOR_GREEN_MULTIPLIER = 0.8;
    private static final double CIRCLE_COLOR_BLUE_MULTIPLIER = 1.2;
    private static final double CIRCLE_WIRE_LENGTH_THRESHOLD = 0.001;
    private static final double CIRCLE_DECELERATION_FACTOR = 0.5;
    private static final double CIRCLE_MIN_SPEED_FACTOR = 0.8;
    
    // Physics constants for collision and movement
    private static final double CIRCLE_COLLISION_FORCE_REDUCTION = 0.5; // Reduced impact force due to smaller size
    private static final double CIRCLE_RETURN_SPEED_FACTOR = 0.8; // Slightly slower return speed
    private static final double CIRCLE_SPEED_BOOST_MULTIPLIER = 2.0; // 2x speed boost for incompatible ports
    
    // Custom color for bit-packets from bulk distribution
    private Color customBitPacketColor;
    
    public CircleMessengerPacket(Point2D.Double position, PacketAndPortShape shape) {
        super(position, shape, CIRCLE_MESSENGER_SIZE);
        this.customBitPacketColor = null; // Default to null for normal circle messenger packets
    }
    
    /**
     * Constructor for bit-packets with custom color
     */
    public CircleMessengerPacket(Point2D.Double position, PacketAndPortShape shape, Color customColor) {
        super(position, shape, CIRCLE_MESSENGER_SIZE);
        this.customBitPacketColor = customColor;
    }
    
    @Override
    public String getPacketTypeName() {
        return "CircleMessengerPacket";
    }
    
    @Override
    public Color getTypeSpecificColor() {
        // If this is a bit-packet with custom color, use that
        if (customBitPacketColor != null) {
            return customBitPacketColor;
        }
        
        // Otherwise use default circle messenger packet color (purple/magenta tint)
        Color baseColor = shape.getColor();
        return new Color(
            Math.min(255, (int)(baseColor.getRed() * CIRCLE_COLOR_RED_MULTIPLIER)),
            Math.max(0, (int)(baseColor.getGreen() * CIRCLE_COLOR_GREEN_MULTIPLIER)),
            Math.min(255, (int)(baseColor.getBlue() * CIRCLE_COLOR_BLUE_MULTIPLIER))
        );
    }
    
    @Override
    public int getCoinValue() {
        return CIRCLE_COIN_VALUE;
    }
    
    @Override
    public double getMaxSpeedMultiplier() {
        // Speed depends on port compatibility - handled in initializeForWireMovement
        return CIRCLE_SPEED_MULTIPLIER; // Base multiplier, actual speed set during wire initialization
    }
    
    @Override
    public void initializeForWireMovement(Port originPort) {
        PacketAndPortShape packetShape = this.getShape();
        PacketAndPortShape portShape = originPort.getShape();
        boolean isCompatible = (packetShape == portShape);
        
        // Circle messenger specific movement pattern
        if (isCompatible) {
            // Constant acceleration from compatible port
            this.effectiveMaxSpeed = MAX_SPEED;
            this.currentSpeed = 0.0; // Start with constant acceleration
        } else {
            // Deceleration from incompatible port, but 2x speed boost when entering system
            this.effectiveMaxSpeed = MAX_SPEED * CIRCLE_INCOMPATIBLE_SPEED_MULTIPLIER; // Lower max speed due to deceleration
            this.currentSpeed = this.effectiveMaxSpeed; // Start fast but decelerate
        }
        
        this.timeOnWireStart = System.currentTimeMillis();
    }
    
    @Override
    public void updateCurrentSpeedOnWire(double speedFactor, Wire wire, boolean accelerationDisabled) {
        if (wire == null || state != PacketState.ON_WIRE) {
            return;
        }
        
        double wireLength = wire.getLength();
        if (wireLength < CIRCLE_WIRE_LENGTH_THRESHOLD) {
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
            // Circle from incompatible: deceleration pattern
            if (progressOnWire < 1.0) {
                currentSpeed -= DECELERATION * CIRCLE_DECELERATION_FACTOR * speedFactor; // Gradual deceleration
                if (currentSpeed < this.effectiveMaxSpeed * CIRCLE_MIN_SPEED_FACTOR) {
                    currentSpeed = this.effectiveMaxSpeed * CIRCLE_MIN_SPEED_FACTOR; // Minimum speed
                }
            }
        } else {
            // Circle from compatible: constant acceleration
            if (shouldDecelerate) {
                currentSpeed -= DECELERATION * speedFactor;
                if (currentSpeed < 0) currentSpeed = 0;
            } else {
                if (progressOnWire < 1.0) {
                    currentSpeed += ACCELERATION * speedFactor;
                    if (currentSpeed > this.effectiveMaxSpeed) currentSpeed = this.effectiveMaxSpeed;
                }
            }
        }
        
        if (progressOnWire >= 1.0) {
            currentSpeed = 0.0;
        }
    }
    
    @Override
    public void applyImpactForce(Vector forceFromCollisionOrWave) {
        // Circle messenger packets have collision reversal behavior
        // Apply a reduced impact force due to smaller size
        Vector reducedForce = forceFromCollisionOrWave.multiply(CIRCLE_COLLISION_FORCE_REDUCTION);
        super.applyImpactForce(reducedForce);
        
        // Circle messenger packet collision reversal: return to source and retry
        if (this.getState() == PacketState.ON_WIRE) {
            reverseDirectionToSource();
        }
    }
    
    /**
     * Reverse direction and return to source system for retry
     * As per blueprint: circle messenger packets reverse on collision and retry delivery
     */
    private void reverseDirectionToSource() {
        if (this.getCurrentWire() == null || this.getOriginPort() == null) {
            return;
        }
        
        // Swap origin and target to reverse direction
        Port originalOrigin = this.getOriginPort();
        Port originalTarget = this.getTargetPort();
        
        this.setTargetPort(originalOrigin);
        this.setOriginPort(originalTarget);
        
        // Reverse progress on wire (1.0 - current progress)
        double currentProgress = this.getProgressOnWire();
        this.setProgressOnWire(1.0 - currentProgress);
        
        // Set speed to ensure movement back to source
        this.setCurrentSpeed(this.effectiveMaxSpeed * CIRCLE_RETURN_SPEED_FACTOR); // Slightly slower return
        
        Logger.debug("CircleMessengerPacket " + this.getId() + " reversing direction due to collision");
    }
    
    /**
     * Apply 2x speed boost when entering a system from incompatible port
     * As per blueprint: "اگر یک پیام متنی از یک پورت ناسازگار وارد یک سیستم از شبکه شود، با سرعتی دو برابر حالت عادی از سیستم خارج خواهد شد"
     */
    public void applyIncompatiblePortSpeedBoost() {
        this.effectiveMaxSpeed *= CIRCLE_SPEED_BOOST_MULTIPLIER;
        this.currentSpeed = Math.min(this.currentSpeed * CIRCLE_SPEED_BOOST_MULTIPLIER, this.effectiveMaxSpeed);
    }
    
    /**
     * Set custom color for bit-packets from bulk distribution
     */
    public void setCustomBitPacketColor(Color color) {
        this.customBitPacketColor = color;
    }
    
    /**
     * Get custom bit-packet color (null if not a bit-packet with custom color)
     */
    public Color getCustomBitPacketColor() {
        return this.customBitPacketColor;
    }
    
    /**
     * Check if this circle messenger packet is using a custom color (i.e., is a bit-packet)
     */
    public boolean hasCustomColor() {
        return this.customBitPacketColor != null;
    }
}
