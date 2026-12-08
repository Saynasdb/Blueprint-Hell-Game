package model.packets;

import model.networks.VPNNetworkSystem;

import java.awt.geom.Point2D;
import java.util.List;

/**
 * Factory class for creating and transforming specific packet types
 * Uses type-based creation instead of radius-based for cleaner code
 * Handles packet type conversions and transformations
 */
public class PacketFactory {
    
    /**
     * Enumeration of all packet types with predetermined shapes and colors
     */
    public enum PacketType {
        CIRCLE_MESSENGER(PacketAndPortShape.CIRCLE),
        SQUARE_MESSENGER(PacketAndPortShape.SQUARE), 
        TRIANGLE_MESSENGER(PacketAndPortShape.TRIANGLE),
        REGULAR_CONFIDENTIAL(PacketAndPortShape.CIRCLE),
        PROTECTED_CONFIDENTIAL(PacketAndPortShape.CIRCLE),
        SMALL_BULK(PacketAndPortShape.CIRCLE),
        BIG_BULK(PacketAndPortShape.CIRCLE);
        
        private final PacketAndPortShape shape;
        
        PacketType(PacketAndPortShape shape) {
            this.shape = shape;
        }
        
        public PacketAndPortShape getShape() {
            return shape;
        }
    }
    
    
    /**
     * Create a packet based on type (preferred method) - shape is predetermined
     */
    public static Packet createPacketByType(Point2D.Double position, PacketType type) {
        switch (type) {
            case CIRCLE_MESSENGER:
                return createCircleMessengerPacket(position);
            case SQUARE_MESSENGER:
                return createSquareMessengerPacket(position);
            case TRIANGLE_MESSENGER:
                return createTriangleMessengerPacket(position);
            case REGULAR_CONFIDENTIAL:
                return createRegularConfidentialPacket(position);
            case PROTECTED_CONFIDENTIAL:
                return createProtectedConfidentialPacket(position);
            case SMALL_BULK:
                return createSmallBulkPacket(position);
            case BIG_BULK:
                return createBigBulkPacket(position);
            default:
                throw new IllegalArgumentException("Unknown packet type: " + type);
        }
    }
    
    
    /**
     * Get packet type from radius (for backward compatibility during migration)
     * This method helps transition from radius-based to type-based creation
     */
    public static PacketType getPacketTypeFromRadius(int radius) {
        if (radius <= 1) {
            return PacketType.CIRCLE_MESSENGER;
        } else if (radius == 2) {
            return PacketType.SQUARE_MESSENGER;
        } else if (radius == 3) {
            return PacketType.TRIANGLE_MESSENGER;
        } else if (radius == 4) {
            return PacketType.REGULAR_CONFIDENTIAL;
        } else if (radius == 6) {
            return PacketType.PROTECTED_CONFIDENTIAL;
        } else if (radius == 8) {
            return PacketType.SMALL_BULK;
        } else if (radius == 10) {
            return PacketType.BIG_BULK;
        } else {
            throw new IllegalArgumentException("Invalid packet size: " + radius + 
                ". Only sizes 1-3 (messenger), 4,6 (confidential), 8,10 (bulk) are allowed.");
        }
    }
    
    
    /**
     * Create a messenger packet by type (with predetermined shape)
     */
    public static MessengerPacket createMessengerPacket(Point2D.Double position, PacketType type) {
        switch (type) {
            case CIRCLE_MESSENGER:
                return createCircleMessengerPacket(position);
            case SQUARE_MESSENGER:
                return createSquareMessengerPacket(position);
            case TRIANGLE_MESSENGER:
                return createTriangleMessengerPacket(position);
            default:
                throw new IllegalArgumentException("Invalid messenger packet type: " + type);
        }
    }
    
    
    /**
     * Create a square messenger packet (size 2) - with predetermined shape
     */
    public static SquareMessengerPacket createSquareMessengerPacket(Point2D.Double position) {
        return new SquareMessengerPacket(position, PacketType.SQUARE_MESSENGER.getShape());
    }
    
    /**
     * Create a triangle messenger packet (size 3) - with predetermined shape
     */
    public static TriangleMessengerPacket createTriangleMessengerPacket(Point2D.Double position) {
        return new TriangleMessengerPacket(position, PacketType.TRIANGLE_MESSENGER.getShape());
    }
    
    /**
     * Create a circle messenger packet (size 1) - with predetermined shape
     */
    public static CircleMessengerPacket createCircleMessengerPacket(Point2D.Double position) {
        return new CircleMessengerPacket(position, PacketType.CIRCLE_MESSENGER.getShape());
    }
    
    
    /**
     * Create a confidential packet by type (with predetermined shape)
     */
    public static ConfidentialPacket createConfidentialPacket(Point2D.Double position, PacketType type) {
        switch (type) {
            case REGULAR_CONFIDENTIAL:
                return createRegularConfidentialPacket(position);
            case PROTECTED_CONFIDENTIAL:
                return createProtectedConfidentialPacket(position);
            default:
                throw new IllegalArgumentException("Invalid confidential packet type: " + type);
        }
    }
    
    /**
     * Create a regular confidential packet (size 4) - with predetermined shape
     */
    public static RegularConfidentialPacket createRegularConfidentialPacket(Point2D.Double position) {
        return new RegularConfidentialPacket(position, PacketType.REGULAR_CONFIDENTIAL.getShape());
    }
    
    /**
     * Create a protected confidential packet (size 6) - with predetermined shape
     */
    public static ProtectedConfidentialPacket createProtectedConfidentialPacket(Point2D.Double position) {
        return new ProtectedConfidentialPacket(position, PacketType.PROTECTED_CONFIDENTIAL.getShape());
    }
    
    
    /**
     * Create a bulk packet by type (with predetermined shape)
     */
    public static BulkPacket createBulkPacket(Point2D.Double position, PacketType type) {
        switch (type) {
            case SMALL_BULK:
                return createSmallBulkPacket(position);
            case BIG_BULK:
                return createBigBulkPacket(position);
            default:
                throw new IllegalArgumentException("Invalid bulk packet type: " + type);
        }
    }
    
    /**
     * Create a small bulk packet (size 8) - with predetermined shape
     * Bulk packets are always circles
     */
    public static SmallBulkPacket createSmallBulkPacket(Point2D.Double position) {
        return new SmallBulkPacket(position, PacketType.SMALL_BULK.getShape());
    }
    
    /**
     * Create a big bulk packet (size 10) - with predetermined shape  
     * Bulk packets are always circles
     */
    public static BigBulkPacket createBigBulkPacket(Point2D.Double position) {
        return new BigBulkPacket(position, PacketType.BIG_BULK.getShape());
    }
    
    
    /**
     * Convert a packet to protected packet via VPN
     */
    public static ProtectedPacket protectPacket(Packet originalPacket, VPNNetworkSystem vpnSystem) {
        return new ProtectedPacket(originalPacket, vpnSystem);
    }
    
    /**
     * Convert a packet to messenger packet (used by AntiTrojan systems)
     * Creates a circle messenger packet by default
     */
    public static MessengerPacket convertToMessenger(Packet originalPacket) {
        CircleMessengerPacket messenger = new CircleMessengerPacket(originalPacket.getPosition(), originalPacket.getShape());
        
        // Copy relevant state
        messenger.setState(originalPacket.getState());
        messenger.setNoise(originalPacket.getNoise() * 0.5); // Reduce noise when cleaning
        messenger.setCurrentWire(originalPacket.getCurrentWire());
        messenger.setNetworkSystem(originalPacket.getNetworkSystem());
        messenger.setTargetPort(originalPacket.getTargetPort());
        messenger.setOriginPort(originalPacket.getOriginPort());
        messenger.setProgressOnWire(originalPacket.getProgressOnWire());
        
        return messenger;
    }
    
    /**
     * Distribute a bulk packet into messenger packets
     */
    public static List<MessengerPacket> distributeBulkPacket(BulkPacket bulkPacket) {
        return bulkPacket.distributeIntoBits();
    }
    
    /**
     * Merge messenger packets back into a bulk packet
     */
    public static BulkPacket mergeBitPackets(List<MessengerPacket> bitPackets, Point2D.Double position) {
        return BulkPacket.createFromMergedBits(bitPackets, position);
    }
    
    /**
     * Check if a packet is a trojan
     */
    public static boolean isTrojanPacket(Packet packet) {
        return packet.isTrojan();
    }
    
    /**
     * Revert a protected packet to its original type
     */
    public static Packet revertProtectedPacket(ProtectedPacket protectedPacket) {
        return protectedPacket.revertToOriginal();
    }
    
}
