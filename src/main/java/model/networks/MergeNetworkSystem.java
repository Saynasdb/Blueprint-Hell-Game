package model.networks;

import model.packets.*;
import utils.Logger;

import java.awt.Point;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;

/**
 * Merge Network System (سیستم Merge)
 * Collects bit-packets and merges them back into bulk packets
 * Normal packets pass through normally
 */
public class MergeNetworkSystem extends NetworkSystem {
    private Queue<Packet> storage;
    private int storageLimit;
    private Map<String, ArrayList<Packet>> bitPacketGroups; // Group bit-packets by original bulk packet ID
    private Map<String, Integer> expectedBitCounts; // Track expected total bit count for each original bulk packet
    private Map<String, String> originalBulkTypes; // Track the original bulk packet type (SmallBulkPacket or BigBulkPacket)
    private static final int DEFAULT_STORAGE_LIMIT = 30; // Default for merge systems

    public MergeNetworkSystem(IndicatorState indicatorState, Point position, int width, int indicator_height,
                              int body_height, ArrayList<Port> inputPorts, ArrayList<Port> outputPorts) {
        super(indicatorState, position, width, indicator_height, body_height, inputPorts, outputPorts);
        this.storageLimit = DEFAULT_STORAGE_LIMIT;
        this.storage = new LinkedList<>();
        this.bitPacketGroups = new HashMap<>();
        this.expectedBitCounts = new HashMap<>();
        this.originalBulkTypes = new HashMap<>();
    }

    public int getStorageLimit() { return storageLimit; }
    public Queue<Packet> getStorage() { return storage; }
    public int getCurrentStorageSize() { return storage.size(); }

    @Override
    public void processIncomingPacket(Packet packet, Port inputPort, NetworkModel networkModel) {
        // Only log for debugging specific packet types
        if (packet instanceof MessengerPacket) {
            MessengerPacket mp = (MessengerPacket) packet;
            if (mp.getOriginalBulkPacketId() != null) {
                Logger.info("MergeSystem " + getId() + " processing bit-packet from bulk " + mp.getOriginalBulkPacketId());
            }
        }
        
        // Handle packet entry effects (like circle messenger speed boost)
        handlePacketEntryEffects(packet, inputPort);
        
        packet.setCurrentWire(null);
        packet.setTargetPort(null);
        packet.setOriginPort(null);
        packet.setNetworkSystem(this);
        packet.setPosition(new Point2D.Double(this.position.x + this.width / 2.0, 
                                            this.position.y + getTotalHeight() / 2.0));

        // Check if adding this packet would exceed storage capacity
        int currentStorageUsed = storage.stream().mapToInt(p -> p.getLogicalRadius()).sum();
        int packetSize = packet.getLogicalRadius();
        
        if (currentStorageUsed + packetSize > storageLimit) {
            packet.setState(PacketState.LOST);
            networkModel.addLostPacket(packet);
            Logger.debug("MergeSystem " + getId() + " rejected packet " + packet.getId() + 
                " (size " + packetSize + ") - would exceed storage capacity " +
                "(current: " + currentStorageUsed + "/" + storageLimit + ")");
        } else {
            packet.setState(PacketState.IN_NETWORK_SYSTEM);
            
            // Check if this is a messenger packet that could be a bit-packet
            if (packet instanceof MessengerPacket) {
                MessengerPacket messengerPacket = (MessengerPacket) packet;
                String originalBulkId = messengerPacket.getOriginalBulkPacketId();
                
                if (originalBulkId != null) {
                    // This is a bit-packet from a distributed bulk packet
                    bitPacketGroups.computeIfAbsent(originalBulkId, k -> new ArrayList<>()).add(packet);
                    
                    // Store the original bulk packet type for proper merging logic
                    String originalBulkType = messengerPacket.getOriginalBulkPacketType();
                    if (originalBulkType != null) {
                        originalBulkTypes.put(originalBulkId, originalBulkType);
                        expectedBitCounts.put(originalBulkId, getExpectedBitCount(originalBulkType));
                    }
                    
                    Logger.info("MergeSystem " + this.getId() + " received bit-packet (" + 
                               bitPacketGroups.get(originalBulkId).size() + " total for bulk " + originalBulkId + 
                               ", type: " + originalBulkType + ")");
                    
                    // Update indicator state immediately after adding bit-packet
                    updateIndicatorState();
                    
                    // Check if ANY group can now form a complete bulk packet
                    checkAndCreateBulkPackets();
                    
                    // Note: Individual bit-packets are NOT added to storage until ALL are collected
                } else {
                    // This is a regular messenger packet, not a bit-packet
                    storage.offer(packet);
                }
            } else {
                // Normal packet passes through unchanged
                storage.offer(packet);
            }
            
            updateIndicatorState();
        }
    }


    @Override
    public void attemptPacketRelease(long currentTimeMillis, NetworkModel networkModel) {
        if (!canReleasePacket(currentTimeMillis)) {
            Logger.debug("MergeSystem " + getId() + " cannot release - cooldown active");
            return;
        }

        boolean anyPortAvailable = getOutputPorts().stream().anyMatch(p -> p.isConnected() && !p.isInUse());
        if (!anyPortAvailable) {
            Logger.debug("MergeSystem " + getId() + " cannot release - no available output ports");
            return;
        }

        // First check if we can create any bulk packets from collected groups
        checkAndCreateBulkPackets();
        
        // Try to release packets from storage with priority system
        if (!storage.isEmpty()) {
            Logger.debug("MergeSystem " + getId() + " attempting to release from storage (size: " + storage.size() + ")");
            // Find the first non-bit packet (regular messenger packet) for priority release
            Packet priorityPacket = findNonBitPacket();
            if (priorityPacket != null) {
                Logger.debug("MergeSystem " + getId() + " found priority packet: " + priorityPacket.getClass().getSimpleName());
                // Release regular messenger packets with priority
                if (sendPacketToWire(priorityPacket, networkModel)) {
                    storage.remove(priorityPacket);
                    recordPacketRelease(currentTimeMillis);
                    Logger.debug("MergeSystem " + getId() + " released priority regular packet: " + priorityPacket.getId());
                } else {
                    Logger.debug("MergeSystem " + getId() + " failed to send priority packet to wire");
                }
            } else {
                // No regular packets, release other packets normally (FIFO)
                Packet packetToForward = storage.peek();
                if (packetToForward != null) {
                    Logger.debug("MergeSystem " + getId() + " attempting to release FIFO packet: " + packetToForward.getClass().getSimpleName());
                    if (sendPacketToWire(packetToForward, networkModel)) {
                        storage.poll();
                        recordPacketRelease(currentTimeMillis);
                        if (packetToForward instanceof BulkPacket) {
                            Logger.info("MergeSystem " + getId() + " released merged bulk packet: " + packetToForward.getId());
                        } else {
                            Logger.debug("MergeSystem " + getId() + " released packet: " + packetToForward.getId());
                        }
                    } else {
                        Logger.debug("MergeSystem " + getId() + " failed to send FIFO packet to wire");
                    }
                }
            }
        } else {
            Logger.debug("MergeSystem " + getId() + " storage is empty");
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
                // This is not a messenger packet at all (bulk packets, etc.)
                return packet;
            }
        }
        return null; // No regular packets found
    }

    /**
     * Check all bit-packet groups and create bulk packets for any complete groups
     * This method prioritizes the first complete group found
     */
    private void checkAndCreateBulkPackets() {
        if (bitPacketGroups.isEmpty()) return;
        
        // Check each group to see if we can create a bulk packet
        for (Map.Entry<String, ArrayList<Packet>> entry : bitPacketGroups.entrySet()) {
            String bulkId = entry.getKey();
            ArrayList<Packet> group = entry.getValue();
            
            // Check if this group has enough packets to form a bulk
            if (canFormBulkPacket(group)) {
                // We have a complete group! Create the bulk packet
                List<MessengerPacket> messengerPackets = new ArrayList<>();
                for (Packet p : group) {
                    messengerPackets.add((MessengerPacket) p);
                }
                
                // Create merged bulk packet using the corrected formula
                BulkPacket mergedBulkPacket = createBulkPacketFromBitPackets(messengerPackets, group.get(0).getPosition());
                if (mergedBulkPacket != null) {
                    mergedBulkPacket.setState(PacketState.IN_NETWORK_SYSTEM);
                    mergedBulkPacket.setNetworkSystem(this);
                    storage.offer(mergedBulkPacket);
                    
                    // Reset release cooldown to allow immediate release of merged bulk packet
                    lastPacketReleaseTimeMillis = 0;
                    
                    // Remove the merged packets
                    Logger.info("MergeSystem " + this.getId() + " merged " + group.size() + " bits back to bulk packet - ready for immediate release");
                    bitPacketGroups.remove(bulkId);
                    expectedBitCounts.remove(bulkId);
                    originalBulkTypes.remove(bulkId);
                    
                    // Only process one group at a time, exit after first successful merge
                    break;
                }
            }
        }
    }
    
    /**
     * Get the expected bit count for a given bulk packet type
     */
    private int getExpectedBitCount(String bulkPacketType) {
        if ("SmallBulkPacket".equals(bulkPacketType)) {
            return SmallBulkPacket.SMALL_BULK_SIZE; // 8
        } else if ("BigBulkPacket".equals(bulkPacketType)) {
            return BigBulkPacket.BIG_BULK_SIZE; // 10
        }
        return 0; // Unknown type
    }

    /**
     * Check if a group of bit-packets can form a complete bulk packet
     * Uses the stored original bulk packet type to determine exact expected count
     */
    private boolean canFormBulkPacket(ArrayList<Packet> group) {
        if (group == null || group.isEmpty()) return false;
        
        // Get the bulk ID to look up the expected type and count
        String bulkId = null;
        if (!group.isEmpty() && group.get(0) instanceof MessengerPacket) {
            MessengerPacket mp = (MessengerPacket) group.get(0);
            bulkId = mp.getOriginalBulkPacketId();
        }
        
        if (bulkId == null) return false;
        
        int currentCount = group.size();
        String expectedType = originalBulkTypes.get(bulkId);
        Integer expectedCount = expectedBitCounts.get(bulkId);
        
        if (expectedType != null && expectedCount != null) {
            // We know exactly what type this should be
            if (currentCount >= expectedCount) {
                Logger.info("Group of " + currentCount + " packets can form " + expectedType + " (expected: " + expectedCount + ")");
                return true;
            } else {
                Logger.debug("Group of " + currentCount + " packets waiting for " + expectedType + " (expected: " + expectedCount + ")");
                return false;
            }
        } else {
            // Fallback to old logic if type information is not available
            if (currentCount >= BigBulkPacket.BIG_BULK_SIZE) {
                Logger.warn("Group of " + currentCount + " packets, no type info - assuming BigBulkPacket");
                return true;
            } else if (currentCount >= SmallBulkPacket.SMALL_BULK_SIZE) {
                Logger.warn("Group of " + currentCount + " packets, no type info - assuming SmallBulkPacket");
                return true;
            }
        }
        
        return false;
    }

    /**
     * Get the count of bit-packet groups currently being assembled
     */
    public int getBitPacketGroupCount() {
        return bitPacketGroups.size();
    }

    /**
     * Get the total number of bit-packets currently stored
     */
    public int getTotalBitPacketsStored() {
        return bitPacketGroups.values().stream()
                .mapToInt(ArrayList::size)
                .sum();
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
            Logger.debug("MergeSystem " + getId() + ": Indicator OFF - not all ports connected");
            return;
        }
        
        // All ports connected - now set state based on activity
        // Null check needed because superclass constructor calls this before storage is initialized
        boolean hasMainStorage = storage != null && !storage.isEmpty();
        boolean hasBitPackets = bitPacketGroups != null && !bitPacketGroups.isEmpty();
        
        if (!hasMainStorage && !hasBitPackets) {
            indicatorState = IndicatorState.ON; // Ready but empty
        } else {
            indicatorState = IndicatorState.ACTIVE; // Has packets to process (either in storage or bit groups)
//            Logger.info("MergeSystem " + getId() + " indicator now ACTIVE - groups: " +
//                       ((bitPacketGroups != null) ? bitPacketGroups.size() : 0) +
//                       ", storage: " + ((storage != null) ? storage.size() : 0));
        }
    }

    
    /**
     * Create a bulk packet from collected bit-packets using the correct formula
     * Formula: ⌊k×√(n1×n2×...×nk)⌋ where k=number of groups, ni=size of each group
     */
    private BulkPacket createBulkPacketFromBitPackets(List<MessengerPacket> bitPackets, Point2D.Double position) {
        if (bitPackets.isEmpty()) {
            return null;
        }
        
        // For now, treat all bit-packets as one group (k=1)
        // The formula becomes: ⌊1×√(n1)⌋ = ⌊√n⌋ where n = total bit count
        int totalBits = bitPackets.size();
        int mergedSize = (int) Math.floor(Math.sqrt(totalBits));
        
        // Ensure minimum bulk size
        mergedSize = Math.max(BulkPacket.MIN_BULK_SIZE, mergedSize);
        
        // Create appropriate bulk packet type based on size
        // Bulk packets are always circles regardless of input bit-packet shapes
        BulkPacket mergedPacket;
        if (mergedSize >= 10) {
            mergedPacket = new BigBulkPacket(position, PacketAndPortShape.CIRCLE);
        } else {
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

    @Override
    public void resetToDefault() {
        // Clear storage and bit packet groups
        storage.clear();
        bitPacketGroups.clear();
        expectedBitCounts.clear();
        originalBulkTypes.clear();
        
        // Reset timing
        lastPacketReleaseTimeMillis = 0;
    }
}
