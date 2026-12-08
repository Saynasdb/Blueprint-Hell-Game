package model.packets;

import model.networks.VPNNetworkSystem;

import java.awt.Color;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Protected Packets (پکت‌های محافظت شده)
 * - Protection: Created by VPN systems
 * - Immunity: Resistant to spy and sabotage systems
 * - Reversion: If VPN fails, reverts to original type
 * - Visual: Lock icon indicator
 */
public class ProtectedPacket extends Packet {
    private VPNNetworkSystem protectingVPN;
    private Packet originalPacket; // Store original packet for reversion
    
    public ProtectedPacket(Packet originalPacket, VPNNetworkSystem protectingVPN) {
        super(originalPacket.getPosition(), originalPacket.getShape(), originalPacket.getRadius());
        this.originalPacket = originalPacket;
        this.protectingVPN = protectingVPN;
        
        // Copy state from original packet
        this.setState(originalPacket.getState());
        this.setNoise(originalPacket.getNoise());
        this.setCurrentWire(originalPacket.getCurrentWire());
        this.setNetworkSystem(originalPacket.getNetworkSystem());
        this.setTargetPort(originalPacket.getTargetPort());
        this.setOriginPort(originalPacket.getOriginPort());
        this.setProgressOnWire(originalPacket.getProgressOnWire());
    }
    
    @Override
    public String getPacketTypeName() {
        return "ProtectedPacket(" + originalPacket.getPacketTypeName() + ")";
    }
    
    @Override
    public Color getTypeSpecificColor() {
        // Protected packets have a distinctive shield-like golden color
        return new Color(255, 215, 0); // Gold color for protection/shield theme
    }
    
    @Override
    public List<Point2D.Double> getVertices() {
        if (position == null) {
            return new ArrayList<>();
        }
        
        // Create a shield-like shape for protected packets
        List<Point2D.Double> vertices = new ArrayList<>();
        Point2D.Double center = this.position;
        double r = this.radius;
        
        // Shield shape: wider at top, pointed at bottom
        // Top edge (flat)
        vertices.add(new Point2D.Double(center.getX() - r * 0.6, center.getY() - r * 0.8));
        vertices.add(new Point2D.Double(center.getX() + r * 0.6, center.getY() - r * 0.8));
        
        // Right side curve
        vertices.add(new Point2D.Double(center.getX() + r * 0.8, center.getY() - r * 0.4));
        vertices.add(new Point2D.Double(center.getX() + r * 0.7, center.getY()));
        vertices.add(new Point2D.Double(center.getX() + r * 0.5, center.getY() + r * 0.4));
        
        // Bottom point
        vertices.add(new Point2D.Double(center.getX(), center.getY() + r * 0.9));
        
        // Left side curve
        vertices.add(new Point2D.Double(center.getX() - r * 0.5, center.getY() + r * 0.4));
        vertices.add(new Point2D.Double(center.getX() - r * 0.7, center.getY()));
        vertices.add(new Point2D.Double(center.getX() - r * 0.8, center.getY() - r * 0.4));
        
        return vertices;
    }
    
    @Override
    public int getCoinValue() {
        return originalPacket.getCoinValue() + 2; // Bonus for protection
    }
    
    @Override
    public boolean canBecomeBulkPacket() {
        return originalPacket.canBecomeBulkPacket();
    }
    
    @Override
    public double getMaxSpeedMultiplier() {
        return originalPacket.getMaxSpeedMultiplier();
    }
    
    @Override
    public boolean isVulnerableToSpySystem() {
        return false; // Protected packets are immune to spy systems
    }
    
    @Override
    public boolean isVulnerableToSabotageSystem() {
        return false; // Protected packets are immune to sabotage systems
    }
    
    @Override
    public void addNoise(double amount) {
        // Protected packets resist noise addition
        // Only apply 10% of the noise
        super.addNoise(amount * 0.1);
    }
    
    /**
     * Revert this protected packet back to its original type
     * Called when the protecting VPN system fails
     */
    public Packet revertToOriginal() {
        // Copy current state back to original packet
        originalPacket.setPosition(this.getPosition());
        originalPacket.setState(this.getState());
        originalPacket.setNoise(this.getNoise());
        originalPacket.setCurrentWire(this.getCurrentWire());
        originalPacket.setNetworkSystem(this.getNetworkSystem());
        originalPacket.setTargetPort(this.getTargetPort());
        originalPacket.setOriginPort(this.getOriginPort());
        originalPacket.setProgressOnWire(this.getProgressOnWire());
        
        return originalPacket;
    }
    
    /**
     * Check if the protecting VPN is still active
     */
    public boolean isProtectionValid() {
        return protectingVPN != null && protectingVPN.isActive();
    }
    
    public VPNNetworkSystem getProtectingVPN() {
        return protectingVPN;
    }
    
    public Packet getOriginalPacket() {
        return originalPacket;
    }
}
