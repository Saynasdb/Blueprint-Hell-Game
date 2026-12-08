package model.networks;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.awt.Point;

import model.packets.Packet;
import utils.Logger;
import utils.GlobalCoinManager;

public class NetworkModel {
    // Game configuration constants
    private static final double DEFAULT_WIRE_LENGTH_LIMIT = 2000.0;
    
    private List<NetworkSystem> systems;
    private List<Wire> wires;
    private List<Packet> activePackets;
    private List<Packet> deliveredPackets;
    private List<Packet> lostPackets;
    private List<Wire> initialWires;
    @Deprecated // Use GlobalCoinManager.getInstance().getCoins() instead
    private int playerCoins;
    private int initialTotalPacketCount; // Track the original number of packets for consistent total
    private int initialTotalPacketValue; // Cache total packet value at level start for packet loss calculation
    

    private double wireLengthLimit;
    private double currentWireLength;

    public NetworkModel() {
        this.systems = new ArrayList<>();
        this.wires = new ArrayList<>();
        this.activePackets = new CopyOnWriteArrayList<>();
        this.deliveredPackets = new ArrayList<>();
        this.lostPackets = new ArrayList<>();
        this.playerCoins = GlobalCoinManager.getInstance().getCoins(); // Get coins from global manager
        this.wireLengthLimit = DEFAULT_WIRE_LENGTH_LIMIT;
        this.currentWireLength = 0.0;
        this.initialTotalPacketCount = 0; // Will be set when systems are added
    }

    public void addSystem(NetworkSystem system) {
        this.systems.add(system);


        system.updateIndicatorState();
        
        // Recalculate packet counts when systems are added
        initializePacketCounts();
    }

    public void addWire(Wire wire) {
        this.wires.add(wire);
        this.currentWireLength += wire.getLength();
        

        Port port1 = wire.getSourcePort();
        Port port2 = wire.getDestinationPort();

        if (port1 != null) {
            port1.setConnectedWire(wire);
            if (port1.getNetworkSystem() != null) {
                port1.getNetworkSystem().updateIndicatorState();
            }
        }
        if (port2 != null) {
            port2.setConnectedWire(wire);
            if (port2.getNetworkSystem() != null) {
                port2.getNetworkSystem().updateIndicatorState();
            }
        }
    }


    public void addPacketToActiveList(Packet packet) {
        if (!this.activePackets.contains(packet)) {
            this.activePackets.add(packet);
        }
    }




    public List<NetworkSystem> getSystems() { return new ArrayList<>(systems); }
    public List<Wire> getWires() { return new ArrayList<>(wires); }

    public void setWires(List<Wire> wires) {
        // Clear existing wire connections
        for (Wire existingWire : this.wires) {
            Port port1 = existingWire.getSourcePort();
            Port port2 = existingWire.getDestinationPort();
            if (port1 != null) {
                port1.setConnectedWire(null);
            }
            if (port2 != null) {
                port2.setConnectedWire(null);
            }
        }
        
        this.wires = wires;
        
        // Establish connections for new wires
        for (Wire wire : this.wires) {
            Port port1 = wire.getSourcePort();
            Port port2 = wire.getDestinationPort();
            
            if (port1 != null) {
                port1.setConnectedWire(wire);
                if (port1.getNetworkSystem() != null) {
                    port1.getNetworkSystem().updateIndicatorState();
                }
            }
            if (port2 != null) {
                port2.setConnectedWire(wire);
                if (port2.getNetworkSystem() != null) {
                    port2.getNetworkSystem().updateIndicatorState();
                }
            }
        }
        
        // Recalculate wire length after updating wires
        updateTotalWireLength();
    }

    public List<Packet> getPackets() { return activePackets; }

    public List<Packet> getDeliveredPackets() { return new ArrayList<>(deliveredPackets); }
    public List<Packet> getLostPackets() { return new ArrayList<>(lostPackets); }
    public int getDeliveredCount() { return deliveredPackets.size(); }
    public int getLostCount() { return lostPackets.size(); }
    
    // Methods for snapshot restoration to clear internal lists directly
    public void clearDeliveredPackets() { deliveredPackets.clear(); }
    public void clearLostPackets() { lostPackets.clear(); }
    
    /**
     * Initialize or recalculate the initial total packet count and packet value from all source systems
     * Should be called after level setup is complete
     */
    public void initializePacketCounts() {
        this.initialTotalPacketCount = 0;
        this.initialTotalPacketValue = 0;
        for (NetworkSystem system : systems) {
            if (system instanceof SourceNetworkSystem) {
                SourceNetworkSystem sourceSystem = (SourceNetworkSystem) system;
                this.initialTotalPacketCount += sourceSystem.getSenderStorage().size();
                // Calculate total packet value based on logicalRadius
                for (Packet p : sourceSystem.getSenderStorage()) {
                    this.initialTotalPacketValue += p.getLogicalRadius();
                }
            }
        }
        Logger.info("NetworkModel: Initialized total packet count: " + this.initialTotalPacketCount + 
                   ", total packet value: " + this.initialTotalPacketValue);
    }
    
    /**
     * Get the original total number of packets (constant throughout simulation)
     */
    public int getInitialTotalPacketCount() {
        return initialTotalPacketCount;
    }
    
    /**
     * Get the original total packet value (constant throughout simulation)
     */
    public int getInitialTotalPacketValue() {
        return initialTotalPacketValue;
    }
    
    /**
     * Count packets stored in intermediate network systems (not source systems)
     */
    public int getPacketsInIntermediateSystems() {
        int count = 0;
        for (NetworkSystem system : systems) {
            if (system instanceof NonSourceNetworkSystem) {
                count += ((NonSourceNetworkSystem) system).getCurrentStorageSize();
            } else if (system instanceof DistributeNetworkSystem) {
                count += ((DistributeNetworkSystem) system).getCurrentStorageSize();
            } else if (system instanceof VPNNetworkSystem) {
                count += ((VPNNetworkSystem) system).getCurrentStorageSize();
            } else if (system instanceof SpyNetworkSystem) {
                count += ((SpyNetworkSystem) system).getCurrentStorageSize();
            } else if (system instanceof AntiTrojanNetworkSystem) {
                count += ((AntiTrojanNetworkSystem) system).getCurrentStorageSize();
            } else if (system instanceof SabotageNetworkSystem) {
                count += ((SabotageNetworkSystem) system).getCurrentStorageSize();
            } else if (system instanceof MergeNetworkSystem) {
                count += ((MergeNetworkSystem) system).getCurrentStorageSize();
            }
        }
        return count;
    }
    
    /**
     * Count packets still in source system storage (not yet released)
     */
    public int getPacketsInSourceStorage() {
        int count = 0;
        for (NetworkSystem system : systems) {
            if (system instanceof SourceNetworkSystem) {
                count += ((SourceNetworkSystem) system).getSenderStorage().size();
            }
        }
        return count;
    }
    
    /**
     * Calculate pending packets: packets that are not delivered, not lost, and not active
     * This includes packets in source storage + packets in intermediate systems
     */
    public int getPendingPacketCount() {
        return getPacketsInSourceStorage() + getPacketsInIntermediateSystems();
    }
    public int getPlayerCoins() { 
        // Sync with global manager - return combined total for display (may be snapshot values)
        this.playerCoins = GlobalCoinManager.getInstance().getDisplayTotalWithLevelCoins();
        return playerCoins; 
    }
    
    public void setPlayerCoins(int coins) { 
        // This should only set the combined total for display purposes
        this.playerCoins = coins; // Keep local cache in sync
    }
    
    public void addCoins(int coins) { 
        // Add to permanent coins (used for external additions, not packet delivery)
        GlobalCoinManager.getInstance().addCoins(coins);
        this.playerCoins = GlobalCoinManager.getInstance().getDisplayTotalWithLevelCoins(); // Update local cache
    }
    
    /**
     * Spend coins for purchases (returns true if successful)
     */
    public boolean spendCoins(int cost) {
        boolean success = GlobalCoinManager.getInstance().spendCoins(cost);
        this.playerCoins = GlobalCoinManager.getInstance().getDisplayTotalWithLevelCoins(); // Update local cache with combined total
        return success;
    }
    
    /**
     * Check if player can afford a purchase (uses permanent coins only)
     */
    public boolean canAfford(int cost) {
        return GlobalCoinManager.getInstance().canAfford(cost);
    }


    public double getWireLengthLimit() { return wireLengthLimit; }
    public void setWireLengthLimit(double limit) { this.wireLengthLimit = limit; }
    public double getCurrentWireLength() { return currentWireLength; }
    public void setCurrentWireLength(double length) { this.currentWireLength = length; }
    
    /**
     * Recalculate total wire length from all wires (needed when bend points change)
     */
    public void updateTotalWireLength() {
        this.currentWireLength = 0.0;
        for (Wire wire : wires) {
            this.currentWireLength += wire.getLength();
        }
    }
    public double getRemainingWireLength() { return wireLengthLimit - currentWireLength; }
    public double getWireUsagePercentage() { return (currentWireLength / wireLengthLimit) * 100.0; }
    

    public boolean canAddWire(double wireLength) {
        return (currentWireLength + wireLength) <= wireLengthLimit;
    }
    

    public static double calculateWireLength(Point p1, Point p2) {
        return p1.distance(p2);
    }

    public void addDeliveredPacket(Packet packet) {
        addDeliveredPacket(packet, true); // Default: award coins
    }
    
    public void addDeliveredPacket(Packet packet, boolean awardCoins) {
        if (!deliveredPackets.contains(packet)) {
//            Logger.info("NetworkModel: Packet " + packet.getId() + " added to delivered packets (count: " + (deliveredPackets.size() + 1) + ")");
            deliveredPackets.add(packet);
            
            // Award coins for delivered packet to level coins (temporary until victory)
            // Only award coins during simulation, not during snapshot restoration
            if (awardCoins && packet.getShape() != null) {
                int coinsEarned = packet.getShape().getCoinValue();
                GlobalCoinManager.getInstance().addLevelCoins(coinsEarned);
                this.playerCoins = GlobalCoinManager.getInstance().getTotalWithLevelCoins(); // Sync local cache with combined total
                
                Logger.info("NetworkModel: Packet delivered! Earned " + coinsEarned + 
                           " level coins. Level total: " + GlobalCoinManager.getInstance().getLevelCoins() + 
                           ", Grand total: " + this.playerCoins);
            }
        }
        // Remove from active packets if present
        activePackets.remove(packet);
    }

    public void addLostPacket(Packet packet) {
        if (!lostPackets.contains(packet)) {
            lostPackets.add(packet);
        }
        // Remove from active packets if present
        activePackets.remove(packet);
    }

    public void removeWire(Wire wire) {
        if (wires.contains(wire)) {
            wires.remove(wire);
            // Update wire length
            updateTotalWireLength();
            
            // Disconnect ports
            Port port1 = wire.getSourcePort();
            Port port2 = wire.getDestinationPort();
            
            if (port1 != null) {
                port1.setConnectedWire(null);
                if (port1.getNetworkSystem() != null) {
                    port1.getNetworkSystem().updateIndicatorState();
                }
            }
            if (port2 != null) {
                port2.setConnectedWire(null);
                if (port2.getNetworkSystem() != null) {
                    port2.getNetworkSystem().updateIndicatorState();
                }
            }
        }
    }

    public void removePacket(Packet packet) {
        // Remove from active packets
        activePackets.remove(packet);
        
        // Remove from source storage if present
        for (NetworkSystem s : systems) {
            if (s instanceof SourceNetworkSystem) {
                ((SourceNetworkSystem)s).getSenderStorage().remove(packet);
            }
        }

        // Note: This method only removes packets from lists, it does NOT mark them as delivered
        // Packets should only be marked as delivered when they actually reach a SourceNetworkSystem
        // The delivered marking is handled in SourceNetworkSystem.processIncomingPacket()
    }

    public void storeInitialWireState() {
        if (this.initialWires == null) {
            this.initialWires = new ArrayList<>();
            for (Wire w : this.wires) {
                this.initialWires.add(new Wire(w));
            }
        }
    }

    /**
     * Clear the stored initial wire state.
     * This should be called after loading a design to ensure modifications after loading
     * are properly tracked when execution starts.
     */
    public void clearInitialWireState() {
        this.initialWires = null;
        Logger.debug("NetworkModel: Initial wire state cleared");
    }

    public void resetSimulation() {
        Logger.info("NetworkModel: Resetting simulation - delivered count before: " + deliveredPackets.size());
        activePackets.clear();
        deliveredPackets.clear();
        lostPackets.clear();
        // FIXED: Do NOT reset coins - they should persist across level resets
        // playerCoins = RESET_PLAYER_COINS; // REMOVED: This was the bug causing coin loss
        this.playerCoins = GlobalCoinManager.getInstance().getCoins(); // Sync with global manager

        if (this.initialWires != null) {
            this.wires = new ArrayList<>();
            for (Wire w : this.initialWires) {
                this.wires.add(new Wire(w));
            }
            updateTotalWireLength();
        }

        for(NetworkSystem ns : systems) {
            // Reset all system-specific state (storage, bit groups, etc.)
            ns.resetToDefault();
            
            // Reset timing and port states
            ns.lastPacketReleaseTimeMillis = 0;
            for(Port p : ns.getAllPorts()) {
                p.setInUse(false);
            }
            
            // Update indicator state after reset
            ns.updateIndicatorState();
        }
        Logger.info("NetworkModel: Simulation reset complete - delivered count after: " + deliveredPackets.size());
    }

    /**
     * Get total packet value (uses cached value calculated at level start)
     * This is optimized to avoid recalculating the total on every call
     */
    public int getTotalPacketValue() {
        // Debug logging to verify optimization is working
        Logger.debug("NetworkModel: Using cached total packet value: " + initialTotalPacketValue);
        return initialTotalPacketValue;
    }

    /**
     * Calculate lost packet value based on logicalRadius
     */
    public int getLostPacketValue() {
        int lostValue = 0;
        for (Packet p : lostPackets) {
            lostValue += p.getLogicalRadius();
        }
        return lostValue;
    }

    /**
     * Calculate delivered packet value based on logicalRadius
     */
    public int getDeliveredPacketValue() {
        int deliveredValue = 0;
        for (Packet p : deliveredPackets) {
            deliveredValue += p.getLogicalRadius();
        }
        return deliveredValue;
    }

    /**
     * Calculate packet loss percentage using logicalRadius values
     */
    public double getPacketLossPercentage() {
        int totalValue = getTotalPacketValue();
        if (totalValue == 0) return 0.0;
        int deliveredPacketsTotalSize = getDeliveredPacketValue();
        return 100.0 - ((double) deliveredPacketsTotalSize / totalValue * 100.0);
    }

    /**
     * Check if all packets have been either delivered or lost
     */
    public boolean areAllPacketsProcessed() {
        // No active packets and no packets in source storage
        if (!activePackets.isEmpty()) {
            return false;
        }
        
        for (NetworkSystem system : systems) {
            if (system instanceof SourceNetworkSystem) {
                SourceNetworkSystem sourceSystem = (SourceNetworkSystem) system;
                if (!sourceSystem.getSenderStorage().isEmpty()) {
                    return false;
                }
            }
        }
        
        // Debug logging to understand what's happening
        Logger.debug("NetworkModel: areAllPacketsProcessed() = true - Active: " + activePackets.size() + 
                    ", Delivered: " + deliveredPackets.size() + ", Lost: " + lostPackets.size());
        return true;
    }
}