package model.packets;

import model.networks.SabotageNetworkSystem;
import model.networks.SpyNetworkSystem;
import model.networks.VPNNetworkSystem;
import model.networks.*;

import java.awt.Color;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Abstract base class for Bulk Packets (پکت‌های حجیم)
 * Two specific types: SmallBulkPacket (size 8), BigBulkPacket (size 10)
 * - Distribution: Can be split by Distributor systems
 * - Merging: Bit packets can be merged back into bulk
 * - Formula: Packet loss calculation with mathematical formula
 * - Each type has specific movement behavior
 */
public abstract class BulkPacket extends Packet {
    public static final int MIN_BULK_SIZE = 8;
    
    // Bulk packet distribution metadata
    private String originalBulkPacketId;
    private List<MessengerPacket> distributedBits;
    private boolean hasBeenDistributed = false;
    
    public BulkPacket(Point2D.Double position, PacketAndPortShape shape, int radius) {
        super(position, shape, Math.max(radius, MIN_BULK_SIZE));
        this.distributedBits = new ArrayList<>();
        this.originalBulkPacketId = this.getId(); // Use packet ID as bulk ID
        
        this.maxNoise = DEFAULT_MAX_NOISE;
    }
    
    @Override
    public abstract String getPacketTypeName();
    
    @Override
    public abstract Color getTypeSpecificColor();
    
    @Override
    public abstract int getCoinValue();
    
    @Override
    public boolean canBecomeBulkPacket() {
        return true; // Already is a bulk packet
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
    
    /**
     * Distribute this bulk packet into messenger packets (bit packets)
     * This is called by DistributeNetworkSystem
     */
    public List<MessengerPacket> distributeIntoBits() {
        if (hasBeenDistributed) {
            return distributedBits; // Already distributed
        }
        
        distributedBits.clear();
        
        // Generate a random color for all bit-packets from this bulk packet
        // This ensures all bits from the same bulk have the same color for visual distinction
        // Use multiple entropy sources to ensure truly unique colors for each bulk packet
        Random random = new Random(System.nanoTime() ^ this.getId().hashCode() ^ (long)(Math.random() * 1000000));
        
        // Generate highly distinct colors for testing - use predefined vibrant colors
        Color[] testColors = {
            new Color(255, 0, 0),   // Bright Red
            new Color(0, 0, 255),   // Bright Blue  
            new Color(255, 255, 0), // Bright Yellow
            new Color(255, 0, 255), // Bright Magenta
            new Color(0, 255, 255), // Bright Cyan
            new Color(255, 128, 0), // Bright Orange
            new Color(128, 0, 255), // Bright Purple
            new Color(0, 255, 128)  // Bright Green-Blue
        };
        
        Color bulkBitColor = testColors[random.nextInt(testColors.length)];
        
        // Debug logging
        utils.Logger.debug("BulkPacket " + this.getId() + " distributing into " + logicalRadius + 
            " bit-packets with color RGB(" + bulkBitColor.getRed() + ", " + bulkBitColor.getGreen() + ", " + bulkBitColor.getBlue() + ")");
        
        // Create circle messenger packets equal to the logical bulk size (bit packets are always size 1)
        for (int i = 0; i < logicalRadius; i++) {
            CircleMessengerPacket bitPacket = new CircleMessengerPacket(
                new Point2D.Double(position.x, position.y),
                PacketAndPortShape.CIRCLE,
                bulkBitColor // All bit-packets from this bulk get the same random color
            );
            
            // Set metadata linking back to this bulk packet
            bitPacket.setNetworkSystem(this.networkSystem);
            bitPacket.setState(PacketState.IN_NETWORK_SYSTEM);
            // CRITICAL: Store original bulk packet ID and type in bit packet for tracking
            bitPacket.setOriginalBulkPacketId(this.originalBulkPacketId);
            bitPacket.setOriginalBulkPacketType(this.getPacketTypeName());
            
            distributedBits.add(bitPacket);
        }
        
        hasBeenDistributed = true;
        return new ArrayList<>(distributedBits);
    }
    
    /**
     * Create a new bulk packet from merging bit packets
     * This implements the mathematical formula from the documentation
     */
    public static BulkPacket createFromMergedBits(List<MessengerPacket> bitPackets, Point2D.Double position) {
        if (bitPackets.isEmpty()) {
            return null;
        }
        
        // Use the shape of the first bit packet
        // Calculate merged size using packet loss formula
        // From documentation: |ki√(n1 + ... + nk)| where n1 + ... + nk = N
        int totalBits = bitPackets.size();
        double lossCoefficient = 0.9; // ki coefficient (10% loss)
        int mergedSize = (int) Math.max(MIN_BULK_SIZE, 
                                       Math.floor(lossCoefficient * Math.sqrt(totalBits) * totalBits));
        
        // Create appropriate bulk packet type based on size
        // Bulk packets are always circles regardless of input bit-packet shapes
        BulkPacket mergedPacket;
        if (mergedSize == 10) {
            mergedPacket = new BigBulkPacket(position, PacketAndPortShape.CIRCLE);
        } else {
            // Default to size 8 (SmallBulkPacket) for any other merged size
            mergedPacket = new SmallBulkPacket(position, PacketAndPortShape.CIRCLE);
        }
        
        // Set noise based on average of input packets
        double averageNoise = bitPackets.stream()
                                       .mapToDouble(Packet::getNoise)
                                       .average()
                                       .orElse(0.0);
        mergedPacket.setNoise(averageNoise * 0.8); // Slight noise reduction from merging
        
        return mergedPacket;
    }
    
    /**
     * Calculate the theoretical packet loss when this bulk packet is distributed and merged
     */
    public double calculatePacketLossPercentage() {
        // Based on the mathematical formula from documentation
        double n = radius; // Total bits
        double lossCoefficient = 0.1; // 10% loss coefficient
        
        double theoreticalLoss = lossCoefficient * Math.sqrt(n);
        return (theoreticalLoss / n) * 100.0;
    }
    
    /**
     * Check if this bulk packet can be distributed
     */
    public boolean canBeDistributed() {
        return radius >= MIN_BULK_SIZE && !hasBeenDistributed;
    }
    
    /**
     * Get the expected number of bit packets when distributed
     */
    public int getExpectedBitCount() {
        return radius;
    }
    
    // Getters
    public String getOriginalBulkPacketId() {
        return originalBulkPacketId;
    }
    
    public List<MessengerPacket> getDistributedBits() {
        return new ArrayList<>(distributedBits);
    }
    
    public boolean hasBeenDistributed() {
        return hasBeenDistributed;
    }
    
    /**
     * Randomly transform a port when bulk packet enters a system
     * As per blueprint: "با ورود به هر سیستم از طریق یک پورت، این پورت را به صورت تصادفی به یک پورت دیگر تبدیل می‌کند"
     */
    public static void randomizePortOnEntry(Port port) {
        if (port == null) return;
        
        Random random = new Random();
        PacketAndPortShape[] shapes = PacketAndPortShape.values();
        PacketAndPortShape newShape;
        
        // Select a random shape different from current (if possible)
        do {
            newShape = shapes[random.nextInt(shapes.length)];
        } while (newShape == port.getShape() && shapes.length > 1);
        
        port.setShape(newShape);
    }
    
    /**
     * Apply bulk packet effects when entering a system
     * This includes port randomization and clearing stored packets
     */
    public void applySystemEntryEffects(NetworkSystem system, Port entryPort) {
        // Randomize the entry port
        randomizePortOnEntry(entryPort);
        
        // Clear all stored packets in the system (as per blueprint)
        if (system instanceof SpyNetworkSystem) {
            ((SpyNetworkSystem) system).getStorage().clear();
        } else if (system instanceof SabotageNetworkSystem) {
            ((SabotageNetworkSystem) system).getStorage().clear();
        } else if (system instanceof VPNNetworkSystem) {
            ((VPNNetworkSystem) system).getStorage().clear();
        } else if (system instanceof AntiTrojanNetworkSystem) {
            ((AntiTrojanNetworkSystem) system).getStorage().clear();
        } else if (system instanceof DistributeNetworkSystem) {
            ((DistributeNetworkSystem) system).getStorage().clear();
        } else if (system instanceof MergeNetworkSystem) {
            ((MergeNetworkSystem) system).getStorage().clear();
        }
    }
}
