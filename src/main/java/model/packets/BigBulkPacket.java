package model.packets;

import model.networks.Port;
import model.networks.Wire;

import java.awt.Color;
import java.awt.geom.Point2D;

/**
 * Big Bulk Packet (پکت حجیم بزرگ)
 * - Size: 10 units
 * - Coin Value: 10 coins per system entry
 * - Movement: Constant speed on all wire segments, but center deviates periodically (Impact-like effect)
 * - Wire Damage: Causes wire damage after 3 passes (like all bulk packets)
 * - Special: Center deviates from wire path periodically while maintaining forward movement
 */
public class BigBulkPacket extends BulkPacket {
    public static final int BIG_BULK_SIZE = 10;
    private static final int BIG_BULK_COIN_VALUE = 10;
    private static final double BIG_BULK_SPEED_MULTIPLIER = 0.7; // Slower due to larger size
    
    // Big bulk packet deviation constants
    private static final double MAX_DEVIATION_DISTANCE = 15.0; // Maximum deviation from wire center
    private static final double DEVIATION_FREQUENCY = 0.02; // How often deviation changes
    private static final double DISTANCE_THRESHOLD = 50.0; // Distance traveled before deviation kicks in
    private static final double DEVIATION_THRESHOLD = 1.0; // Minimum deviation to be considered "deviating"
    
    // Deviation properties for the "Impact-like" center deviation effect
    private double deviationDistance = 0.0;
    private double maxDeviationDistance = MAX_DEVIATION_DISTANCE;
    private double deviationCycle = 0.0; // Tracks the deviation cycle
    private double totalDistanceTraveled = 0.0;
    
    public BigBulkPacket(Point2D.Double position, PacketAndPortShape shape) {
        super(position, shape, BIG_BULK_SIZE);
    }
    
    @Override
    public String getPacketTypeName() {
        return "BigBulkPacket";
    }
    
    @Override
    public Color getTypeSpecificColor() {
        // Use default bright circle color (same as ports) - not darkened
        return shape.getColor(); // Bright green: Color(100, 255, 100)
    }
    
    @Override
    public int getCoinValue() {
        return BIG_BULK_COIN_VALUE;
    }
    
    @Override
    public double getMaxSpeedMultiplier() {
        return BIG_BULK_SPEED_MULTIPLIER;
    }
    
    @Override
    public void initializeForWireMovement(Port originPort) {
        // Big bulk packets have constant movement regardless of port compatibility
        this.effectiveMaxSpeed = MAX_SPEED * getMaxSpeedMultiplier();
        this.currentSpeed = this.effectiveMaxSpeed; // Start at constant speed
        this.timeOnWireStart = System.currentTimeMillis();
        
        // Reset deviation tracking
        this.deviationDistance = 0.0;
        this.deviationCycle = 0.0;
        this.totalDistanceTraveled = 0.0;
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
        
        // Track distance traveled for deviation effect
        totalDistanceTraveled += currentSpeed * speedFactor;
        
        // Apply center deviation effect if enough distance has been traveled
        if (totalDistanceTraveled >= DISTANCE_THRESHOLD) {
            applyPeriodicCenterDeviation();
        }
        
        double remainingDistancePixels = (1.0 - progressOnWire) * wireLength;
        double distanceToStopPixels = (currentSpeed * currentSpeed) / (2 * DECELERATION);
        boolean shouldDecelerate = (currentSpeed > 0 && remainingDistancePixels <= distanceToStopPixels && progressOnWire < 1.0);
        
        // Scroll of Aergia effect: if acceleration is disabled, maintain constant speed
        if (accelerationDisabled) {
            return;
        }
        
        // Big bulk: constant speed on all segments, only decelerate at end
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
     * Apply periodic center deviation (similar to Impact effect)
     * As per blueprint: "به ازای طی مسافت مشخصی روی سیم‌ها، مرکز آن به مقدار مشخصی از روی سیم منحرف می‌شود"
     */
    private void applyPeriodicCenterDeviation() {
        if (currentWire == null || position == null) {
            return;
        }
        
        // Update deviation cycle
        deviationCycle += DEVIATION_FREQUENCY;
        
        // Calculate sinusoidal deviation
        double deviationAmount = Math.sin(deviationCycle) * maxDeviationDistance;
        
        // Get current position on wire
        java.awt.Point wirePosition = currentWire.getPointAt(progressOnWire);
        
        if (wirePosition != null) {
            // Calculate perpendicular offset direction
            double wireAngle = currentWire.getAngleAt(progressOnWire);
            double perpendicularAngle = wireAngle + Math.PI / 2;
            
            // Apply deviation perpendicular to wire direction
            double deviatedX = wirePosition.x + Math.cos(perpendicularAngle) * deviationAmount;
            double deviatedY = wirePosition.y + Math.sin(perpendicularAngle) * deviationAmount;
            
            // Update packet position with deviation
            this.setPosition(deviatedX, deviatedY);
            
            // Store current deviation for physics calculations
            this.deviationDistance = deviationAmount;
        }
    }
    
    /**
     * Get the current center deviation amount
     */
    public double getCurrentDeviation() {
        return deviationDistance;
    }
    
    /**
     * Check if the packet is currently deviating from the wire center
     */
    public boolean isDeviating() {
        return Math.abs(deviationDistance) > DEVIATION_THRESHOLD; // Consider deviating if more than threshold off center
    }
    
    @Override
    public void setPosition(double x, double y) {
        super.setPosition(x, y);
        // Note: Position changes due to periodic deviation are handled by applyPeriodicCenterDeviation
    }
}
