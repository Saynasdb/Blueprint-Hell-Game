package model.networks;

import model.packets.PacketState;
import model.packets.Packet;

import java.awt.Point;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

public class NonSourceNetworkSystem extends NetworkSystem {
    private Queue<Packet> storage;
    private int storageLimit;

    private static final int DEFAULT_STORAGE_LIMIT = 6; // Default for non-source systems

    public NonSourceNetworkSystem(IndicatorState indicatorState, Point position, int width, int indicator_height, int body_height,
                                  ArrayList<Port> inputPorts, ArrayList<Port> outputPorts) {
        super(indicatorState, position, width, indicator_height, body_height, inputPorts, outputPorts);
        this.storageLimit = DEFAULT_STORAGE_LIMIT;
        this.storage = new LinkedList<>();
    }

    public int getStorageLimit() { return storageLimit; }
    public Queue<Packet> getStorage() { return storage; }
    public int getCurrentStorageSize() { return storage.size(); }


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
            utils.Logger.debug("NonSourceSystem " + getId() + " rejected packet " + packet.getId() + 
                " (size " + packetSize + ") - would exceed storage capacity " +
                "(current: " + currentStorageUsed + "/" + storageLimit + ")");
        } else {
            packet.setState(PacketState.IN_NETWORK_SYSTEM);
            storage.offer(packet);
            utils.Logger.debug("NonSourceSystem " + getId() + " accepted packet " + packet.getId() + 
                " (size " + packetSize + ") - storage now: " + 
                (currentStorageUsed + packetSize) + "/" + storageLimit);
        }
    }

    @Override
    public void attemptPacketRelease(long currentTimeMillis, NetworkModel networkModel) {
        if (canReleasePacket(currentTimeMillis) && !storage.isEmpty()) {

            boolean anyPortAvailable = getOutputPorts().stream().anyMatch(p -> p.isConnected() && !p.isInUse());
            if (!anyPortAvailable) {
                // Debug: Log why no ports are available
                for (Port port : getOutputPorts()) {
                    utils.Logger.debug("NonSourceSystem " + getId() + " port " + port.getId() + 
                        " - connected: " + port.isConnected() + ", inUse: " + port.isInUse() + 
                        ", wireDestroyed: " + (port.getConnectedWire() != null ? port.getConnectedWire().isDestroyed() : "N/A"));
                }
                return;
            }

            Packet packetToForward = storage.peek();
            if (packetToForward != null) {
                utils.Logger.debug("NonSourceSystem " + getId() + " attempting to release packet " + 
                    packetToForward.getId() + " (shape: " + packetToForward.getShape() + ")");

                if (sendPacketToWire(packetToForward, networkModel)) {
                    storage.poll();
                    recordPacketRelease(currentTimeMillis);
                    utils.Logger.debug("NonSourceSystem " + getId() + " successfully released packet " + packetToForward.getId());
                } else {
                    utils.Logger.warn("NonSourceSystem " + getId() + " failed to send packet " + 
                        packetToForward.getId() + " to wire. Storage size: " + storage.size());
                }
            }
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
        
        // All ports connected - now set state based on storage activity
        if (storage == null || storage.isEmpty()) {
            indicatorState = IndicatorState.ON; // Ready but no packets in storage
        } else {
            indicatorState = IndicatorState.ACTIVE; // Has packets being processed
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