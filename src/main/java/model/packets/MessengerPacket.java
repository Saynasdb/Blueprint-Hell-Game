package model.packets;

import java.awt.Color;
import java.awt.geom.Point2D;

import model.networks.DistributeNetworkSystem;
import model.physics.Vector;

/**
 * Abstract base class for Messenger Packets (پکت‌های پیام‌رسان)
 * Three specific types: SquareMessengerPacket, TriangleMessengerPacket, CircleMessengerPacket
 * - Special: Cannot be turned into bulk packets
 * - Each type has specific size, coin value, and movement behavior
 */
public abstract class MessengerPacket extends Packet {
    
    public MessengerPacket(Point2D.Double position, PacketAndPortShape shape, int radius) {
        super(position, shape, radius);
    }
    
    @Override
    public abstract String getPacketTypeName();
    
    @Override
    public abstract Color getTypeSpecificColor();
    
    @Override
    public abstract int getCoinValue();
    
    @Override
    public boolean canBecomeBulkPacket() {
        return false; // Messenger packets cannot become bulk packets
    }
    
    @Override
    public abstract double getMaxSpeedMultiplier();
    
    @Override
    public boolean isVulnerableToSpySystem() {
        return true; // Can be affected by spy systems
    }
    
    @Override
    public boolean isVulnerableToSabotageSystem() {
        return true; // Can be affected by sabotage systems
    }
    
    @Override
    public void applyImpactForce(Vector forceFromCollisionOrWave) {
        // Base impact behavior for messenger packets
        // Apply a reduced impact force due to smaller size
        Vector reducedForce = forceFromCollisionOrWave.multiply(0.5);
        super.applyImpactForce(reducedForce);
        
        // Individual messenger types override this method to implement their specific collision behavior
        // Circle: reverses direction, Square/Triangle: normal collision handling
    }
    
    /**
     * Check if this is a bit packet (created from bulk packet distribution)
     */
    public boolean isBitPacket() {
        // Messenger packets created from bulk distribution are bit packets
        return this.networkSystem instanceof DistributeNetworkSystem;
    }
}
