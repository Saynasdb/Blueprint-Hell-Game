package model.networks;

import utils.Logger;
import java.awt.Point;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

import model.packets.*;

public class SourceNetworkSystem extends NetworkSystem {
    private Queue<Packet> senderStorage;
    private ArrayList<Packet> initialPackets; // Store initial packets for reset

    public SourceNetworkSystem(IndicatorState indicatorState, Point position, int width, int indicator_height, int body_height,
                               ArrayList<Port> inputPorts, ArrayList<Port> outputPorts,
                               ArrayList<Packet> initialPackets) {
        super(indicatorState, position, width, indicator_height, body_height, inputPorts, outputPorts);
        this.senderStorage = new LinkedList<>();
        this.initialPackets = (initialPackets != null) ? new ArrayList<>(initialPackets) : new ArrayList<>();
        if (initialPackets != null) {
            for (Packet p : initialPackets) {
                addPacketToSenderStorage(p);
            }
        }
    }


    private void addPacketToSenderStorage(Packet packet){
        packet.setNetworkSystem(this);
        packet.setState(PacketState.IN_NETWORK_SYSTEM);
        packet.setPosition(new Point2D.Double(this.position.x + this.width / 2.0,
                                            this.position.y + this.getTotalHeight() / 2.0));
        this.senderStorage.offer(packet);
    }


    public Queue<Packet> getSenderStorage() {
        return senderStorage;
    }


    
    /**
     * Generate and store packet by type (preferred method)
     */
    public void generateAndStorePacket(PacketFactory.PacketType type) {
        Point2D.Double position = new Point2D.Double(this.position.x + this.width / 2.0, this.position.y + getTotalHeight() / 2.0);
        Packet newPacket = PacketFactory.createPacketByType(position, type);
        addPacketToSenderStorage(newPacket);
    }


    @Override
    public void processIncomingPacket(Packet packet, Port inputPort, NetworkModel networkModel) {
        Logger.info("SourceSystem " + getId() + ": Packet " + packet.getId() + " DELIVERED (returned to source)");
        
        packet.setState(PacketState.DELIVERED);
        packet.setNetworkSystem(this);
        packet.setPosition(new Point2D.Double(this.position.x + this.width / 2.0, 
                                            this.position.y + getTotalHeight() / 2.0));
        packet.setCurrentWire(null);
        packet.setTargetPort(null);
        packet.setOriginPort(null);
        networkModel.addDeliveredPacket(packet);
    }

    @Override
    public void attemptPacketRelease(long currentTimeMillis, NetworkModel networkModel) {
        // Only log if we have packets to release
        if (!senderStorage.isEmpty()) {
            // Logger.info("SourceSystem " + getId() + " has " + senderStorage.size() + " packets, attempting release");
        }
        
        if (canReleasePacket(currentTimeMillis) && !senderStorage.isEmpty()) {
            boolean anyPortAvailable = getOutputPorts().stream().anyMatch(p -> p.isConnected() && !p.isInUse());
            if (!anyPortAvailable) {
                // Only log if this persists (could indicate design issue)
                return;
            }

            Packet packetToSend = senderStorage.peek();
            if (packetToSend != null) {
                if (sendPacketToWire(packetToSend, networkModel)) {
                    senderStorage.poll();
                    recordPacketRelease(currentTimeMillis);
                    Logger.info("SourceSystem " + getId() + " released packet " + packetToSend.getId() + ". Storage now: " + senderStorage.size());
                } else {
                    Logger.warn("SourceSystem " + getId() + " failed to send packet " + packetToSend.getId() + " (no suitable port, or port selection failed).");
                }
            }
        }
        // Removed debug logging for normal cooldown/empty storage states
    }

    @Override
    public void resetToDefault() {
        Logger.debug("SourceNetworkSystem " + getId() + ": Resetting to default state");
        
        // Clear current storage
        senderStorage.clear();
        
        // Restore initial packets
        if (initialPackets != null) {
            for (Packet originalPacket : initialPackets) {
                // Create a new packet with same properties as the original
                // Create a new packet of the same type as the original
                Packet newPacket = clonePacket(originalPacket);
                
                addPacketToSenderStorage(newPacket);
            }
        }
        
        // Reset timing
        lastPacketReleaseTimeMillis = 0;
        
        Logger.debug("SourceNetworkSystem " + getId() + ": Reset complete, storage size: " + senderStorage.size());
    }
    
    @Override
    public void updateIndicatorState() {
        // First check if all ports are connected (base requirement)
        List<Port> allPorts = getAllPorts();
        if (allPorts.isEmpty()) {
            this.indicatorState = IndicatorState.OFF;
            return;
        }
        
        boolean allConnected = true;
        for (Port port : allPorts) {
            if (!port.isConnected()) {
                allConnected = false;
                break;
            }
        }
        
        if (!allConnected) {
            this.indicatorState = IndicatorState.OFF;
            return;
        }
        
        // All ports connected - now set state based on storage activity
        if (senderStorage == null || senderStorage.isEmpty()) {
            indicatorState = IndicatorState.ON; // Ready but no packets to send
        } else {
            indicatorState = IndicatorState.ACTIVE; // Has packets waiting to be sent
        }
    }

    /**
     * Clone a packet preserving its type and properties
     */
    private Packet clonePacket(Packet originalPacket) {
        Point2D.Double position = new Point2D.Double(0, 0); // Position will be set by addPacketToSenderStorage
        
        // Create new packet of the same type
        if (originalPacket instanceof SquareMessengerPacket) {
            return PacketFactory.createSquareMessengerPacket(position);
        } else if (originalPacket instanceof TriangleMessengerPacket) {
            return PacketFactory.createTriangleMessengerPacket(position);
        } else if (originalPacket instanceof CircleMessengerPacket) {
            return PacketFactory.createCircleMessengerPacket(position);
        } else if (originalPacket instanceof RegularConfidentialPacket) {
            return PacketFactory.createRegularConfidentialPacket(position);
        } else if (originalPacket instanceof ProtectedConfidentialPacket) {
            return PacketFactory.createProtectedConfidentialPacket(position);
        } else if (originalPacket instanceof SmallBulkPacket) {
            return PacketFactory.createSmallBulkPacket(position);
        } else if (originalPacket instanceof BigBulkPacket) {
            return PacketFactory.createBigBulkPacket(position);
        } else if (originalPacket.isTrojan()) {
            // For trojans, clone the packet and set trojan flag
            Packet clone = clonePacket(originalPacket);
            clone.setTrojan(true);
            return clone;
        } else if (originalPacket instanceof ProtectedPacket) {
            // For protected packets, clone the original and protect it
            ProtectedPacket protectedPacket = (ProtectedPacket) originalPacket;
            Packet baseClone = clonePacket(protectedPacket.getOriginalPacket());
            return PacketFactory.protectPacket(baseClone, protectedPacket.getProtectingVPN());
        } else {
            // Default packet - create by type to maintain type consistency
            PacketFactory.PacketType type = PacketFactory.getPacketTypeFromRadius(originalPacket.getLogicalRadius());
            return PacketFactory.createPacketByType(position, type);
        }
    }
}