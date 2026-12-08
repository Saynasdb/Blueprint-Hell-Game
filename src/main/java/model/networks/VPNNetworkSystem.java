package model.networks;

import model.packets.Packet;
import model.packets.PacketFactory;
import model.packets.PacketState;
import model.packets.ProtectedPacket;
import utils.Logger;

import java.awt.Point;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

/**
 * VPN Network System (سیستم VPN)
 * Converts incoming packets to protected packets
 * When the VPN system fails, all packets it protected revert to their original type
 */
public class VPNNetworkSystem extends NetworkSystem {
    private Queue<Packet> storage;
    private int storageLimit;
    private boolean isActive = true;

    private static final int DEFAULT_STORAGE_LIMIT = 6; // Default for VPN systems

    public VPNNetworkSystem(IndicatorState indicatorState, Point position, int width, int indicator_height,
                            int body_height, ArrayList<Port> inputPorts, ArrayList<Port> outputPorts) {
        super(indicatorState, position, width, indicator_height, body_height, inputPorts, outputPorts);
        this.storageLimit = DEFAULT_STORAGE_LIMIT;
        this.storage = new LinkedList<>();
    }

    public int getStorageLimit() { return storageLimit; }
    public Queue<Packet> getStorage() { return storage; }
    public int getCurrentStorageSize() { return storage.size(); }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { this.isActive = active; }

    @Override
    public void processIncomingPacket(Packet packet, Port inputPort, NetworkModel networkModel) {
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
            Logger.debug("VPNSystem " + getId() + " rejected packet " + packet.getId() + 
                " (size " + packetSize + ") - would exceed storage capacity " +
                "(current: " + currentStorageUsed + "/" + storageLimit + ")");
        } else {
            packet.setState(PacketState.IN_NETWORK_SYSTEM);
            
            // VPN behavior: Convert to protected packet if VPN is active
            Packet packetToStore = packet;
            if (isActive && !(packet instanceof ProtectedPacket)) {
                packetToStore = PacketFactory.protectPacket(packet, this);
                
                // Add 5 coins to network for each packet processed
                networkModel.addCoins(5);
            }
            
            storage.offer(packetToStore);
            updateIndicatorState();
        }
    }

    @Override
    public void attemptPacketRelease(long currentTimeMillis, NetworkModel networkModel) {
        if (!isActive || storage.isEmpty()) return;
        if (!canReleasePacket(currentTimeMillis)) return;

        boolean anyPortAvailable = getOutputPorts().stream().anyMatch(p -> p.isConnected() && !p.isInUse());
        if (!anyPortAvailable) return;

        Packet packetToForward = storage.peek();
        if (packetToForward != null) {
            if (sendPacketToWire(packetToForward, networkModel)) {
                storage.poll();
                recordPacketRelease(currentTimeMillis);
            }
        }
    }

    /**
     * When VPN system fails, revert all packets it protected back to unprotected
     */
    public void failSystem(NetworkModel networkModel) {
        isActive = false;
        indicatorState = IndicatorState.ERROR;
        
        // Find all protected packets that were protected by this VPN and revert them
        List<Packet> packetsToRevert = new ArrayList<>();
        List<Packet> revertedPackets = new ArrayList<>();
        
        for (Packet packet : networkModel.getPackets()) {
            if (packet instanceof ProtectedPacket) {
                ProtectedPacket protectedPacket = (ProtectedPacket) packet;
                if (protectedPacket.getProtectingVPN() == this) {
                    packetsToRevert.add(packet);
                    revertedPackets.add(protectedPacket.revertToOriginal());
                }
            }
        }
        
        // Replace protected packets with their original forms
        for (int i = 0; i < packetsToRevert.size(); i++) {
            networkModel.removePacket(packetsToRevert.get(i));
            networkModel.addPacketToActiveList(revertedPackets.get(i));
        }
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
        
        // All ports connected - now set state based on VPN status and activity
        if (!isActive) {
            indicatorState = IndicatorState.ERROR;
        } else if (storage == null || storage.isEmpty()) {
            indicatorState = IndicatorState.ON; // Changed from IDLE to ON
        } else {
            indicatorState = IndicatorState.ACTIVE;
        }
    }

    @Override
    public void resetToDefault() {
        // Clear storage
        storage.clear();
        
        // Reset VPN state
        isActive = true;
        
        // Reset timing
        lastPacketReleaseTimeMillis = 0;
        
        // Update indicator state to reflect reset
        updateIndicatorState();
    }
}
