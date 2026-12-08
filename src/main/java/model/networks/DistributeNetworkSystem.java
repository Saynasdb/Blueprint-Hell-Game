package model.networks;

import model.packets.PacketState;
import model.packets.BulkPacket;
import model.packets.MessengerPacket;
import model.packets.Packet;
import utils.Logger;

import java.awt.Point;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

/**
 * Distribute Network System (سیستم Distribute)
 * Breaks bulk packets into bit-packets
 * Normal packets pass through normally
 */
public class DistributeNetworkSystem extends NetworkSystem {
    private Queue<Packet> storage;
    private int storageLimit;
    private static final int DEFAULT_STORAGE_LIMIT = 30; // Default for distribute systems

    public DistributeNetworkSystem(IndicatorState indicatorState, Point position, int width, int indicator_height,
                                   int body_height, ArrayList<Port> inputPorts, ArrayList<Port> outputPorts) {
        super(indicatorState, position, width, indicator_height, body_height, inputPorts, outputPorts);
        this.storageLimit = DEFAULT_STORAGE_LIMIT;
        this.storage = new LinkedList<>();
    }

    public int getStorageLimit() { return storageLimit; }
    public Queue<Packet> getStorage() { return storage; }
    public int getCurrentStorageSize() { return storage.size(); }

    @Override
    public void processIncomingPacket(Packet packet, Port inputPort, NetworkModel networkModel) {
        // Handle bulk packet entry effects (port randomization, storage clearing)
        handleBulkPacketEntry(packet, inputPort);
        
        // Handle packet entry effects (like circle messenger speed boost)
        handlePacketEntryEffects(packet, inputPort);
        
        packet.setCurrentWire(null);
        packet.setTargetPort(null);
        packet.setOriginPort(null);
        packet.setNetworkSystem(this);
        packet.setPosition(new Point2D.Double(this.position.x + this.width / 2.0, 
                                            this.position.y + getTotalHeight() / 2.0));

        // First, check if adding this packet would exceed storage capacity
        int currentStorageUsed = storage.stream().mapToInt(p -> p.getLogicalRadius()).sum();
        
        // Check if this is a bulk packet that needs to be distributed
        if (packet instanceof BulkPacket) {
            BulkPacket bulkPacket = (BulkPacket) packet;
            
            // Use the bulk packet's built-in distribution method
            List<MessengerPacket> bitPackets = bulkPacket.distributeIntoBits();
            Logger.info("DistributeSystem " + getId() + " split bulk packet into " + bitPackets.size() + " bit-packets");
            
            // Check if we have enough space for all bit-packets based on logical storage calculation
            int totalBitPacketSize = bitPackets.stream().mapToInt(p -> p.getLogicalRadius()).sum();
            
            if (currentStorageUsed + totalBitPacketSize > storageLimit) {
                // Not enough space - bulk packet is lost
                bulkPacket.setState(PacketState.LOST);
                networkModel.addLostPacket(bulkPacket);
                Logger.warn("DistributeSystem " + getId() + " rejected bulk packet " + bulkPacket.getId() + 
                    " - bit-packets would exceed storage capacity (current: " + currentStorageUsed + 
                    ", needed: " + totalBitPacketSize + ", limit: " + storageLimit + ")");
            } else {
                // We have space for all bit-packets, add them to storage
                for (MessengerPacket bitPacket : bitPackets) {
                    bitPacket.setState(PacketState.IN_NETWORK_SYSTEM);
                    bitPacket.setNetworkSystem(this);
                    storage.offer(bitPacket);
                }
                Logger.info("DistributeSystem " + getId() + " successfully stored all " + bitPackets.size() + 
                    " bit-packets. Storage now: " + (currentStorageUsed + totalBitPacketSize) + "/" + storageLimit);
            }
            
            // Original bulk packet is consumed (not added to storage)
        } else {
            // For normal packets, check if adding this packet would exceed storage capacity
            int packetSize = packet.getLogicalRadius();
            
            if (currentStorageUsed + packetSize > storageLimit) {
                packet.setState(PacketState.LOST);
                networkModel.addLostPacket(packet);
                Logger.debug("DistributeSystem " + getId() + " rejected packet " + packet.getId() + 
                    " (size " + packetSize + ") - would exceed storage capacity " +
                    "(current: " + currentStorageUsed + "/" + storageLimit + ")");
            } else {
                // Normal packet passes through unchanged
                packet.setState(PacketState.IN_NETWORK_SYSTEM);
                storage.offer(packet);
            }
        }
        
        updateIndicatorState();
    }


    @Override
    public void attemptPacketRelease(long currentTimeMillis, NetworkModel networkModel) {
        if (storage.isEmpty()) {
            // Logger.debug("DistributeSystem " + getId() + " storage is empty");
            return;
        }
        
        if (!canReleasePacket(currentTimeMillis)) {
            Logger.debug("DistributeSystem " + getId() + " cannot release - cooldown active (storage: " + storage.size() + ")");
            return;
        }

        boolean anyPortAvailable = getOutputPorts().stream().anyMatch(p -> p.isConnected() && !p.isInUse());
        if (!anyPortAvailable) {
            Logger.debug("DistributeSystem " + getId() + " cannot release - no available output ports (storage: " + storage.size() + ")");
            return;
        }

        Logger.debug("DistributeSystem " + getId() + " attempting release from storage (size: " + storage.size() + "/" + storageLimit + ")");

        // Find the first non-bit packet (regular messenger packet) for priority release
        Packet priorityPacket = findNonBitPacket();
        if (priorityPacket != null) {
            // Release regular messenger packets with priority
            if (sendPacketToWire(priorityPacket, networkModel)) {
                storage.remove(priorityPacket);
                recordPacketRelease(currentTimeMillis);
                Logger.debug("DistributeSystem " + getId() + " released priority regular packet: " + priorityPacket.getId() + " (storage now: " + storage.size() + ")");
            } else {
                Logger.debug("DistributeSystem " + getId() + " failed to send priority packet to wire");
            }
        } else {
            // No regular packets, release bit-packets normally (FIFO)
            Packet packetToForward = storage.peek();
            if (packetToForward != null) {
                if (sendPacketToWire(packetToForward, networkModel)) {
                    storage.poll();
                    recordPacketRelease(currentTimeMillis);
                    Logger.debug("DistributeSystem " + getId() + " released bit-packet: " + packetToForward.getId() + " (storage now: " + storage.size() + ")");
                } else {
                    Logger.debug("DistributeSystem " + getId() + " failed to send bit-packet to wire");
                }
            }
        }
    }
    
    /**
     * Find the first non-bit packet (regular messenger packet) in storage for priority release
     * Bit-packets have originalBulkPacketId set, regular packets don't
     */
    private Packet findNonBitPacket() {
        for (Packet packet : storage) {
            if (packet instanceof MessengerPacket) {
                MessengerPacket mp = (MessengerPacket) packet;
                if (mp.getOriginalBulkPacketId() == null) {
                    // This is a regular messenger packet, not a bit-packet
                    return packet;
                }
            } else {
                // This is not a messenger packet at all (shouldn't happen in distributor, but handle it)
                return packet;
            }
        }
        return null; // No regular packets found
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
        
        // All ports connected - now set state based on activity
        // Null check needed because superclass constructor calls this before storage is initialized
        if (storage == null || storage.isEmpty()) {
            indicatorState = IndicatorState.ON; // Changed from IDLE to ON
        } else {
            indicatorState = IndicatorState.ACTIVE;
        }
    }

    @Override
    public void resetToDefault() {
        // Clear storage
        storage.clear();
        
        // Reset timing
        lastPacketReleaseTimeMillis = 0;
    }
}
