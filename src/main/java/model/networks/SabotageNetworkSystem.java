package model.networks;

import java.awt.Point;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.Random;

import model.packets.Packet;
import model.packets.PacketState;
import model.packets.ProtectedPacket;
import utils.Logger;

/**
 * Sabotage Network System (سیستم‌های خراب‌کار)
 * Sends packets to incompatible ports and adds noise
 * Converts packets to trojans with probability
 * Does not affect protected packets
 */
public class SabotageNetworkSystem extends NetworkSystem {
    private Queue<Packet> storage;
    private int storageLimit;
    private static final double TROJAN_CONVERSION_PROBABILITY = 0.9; // 20% chance
    private Random random = new Random();

    private static final int DEFAULT_STORAGE_LIMIT = 6; // Default for sabotage systems

    public SabotageNetworkSystem(IndicatorState indicatorState, Point position, int width, int indicator_height,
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
            Logger.debug("SabotageSystem " + getId() + " rejected packet " + packet.getId() + 
                " (size " + packetSize + ") - would exceed storage capacity " +
                "(current: " + currentStorageUsed + "/" + storageLimit + ")");
        } else {
            packet.setState(PacketState.IN_NETWORK_SYSTEM);
            
            // Sabotage system behavior: Only affects vulnerable, non-protected packets
            if (packet.isVulnerableToSabotageSystem() && !(packet instanceof ProtectedPacket)) {
                // Add noise if packet has no noise
                if (packet.getNoise() == 0) {
                    packet.addNoise(1);
                }
                
                // Convert to trojan packet with probability
                if (random.nextDouble() < TROJAN_CONVERSION_PROBABILITY) {
                    packet.setTrojan(true);
                    packet.addNoise(20.0); // Trojans start with additional noise
                    Logger.info("SabotageSystem " + this.getId() + " converted packet " + packet.getId() + " to TROJAN");
                }
            }
            
            storage.offer(packet);
            updateIndicatorState();
        }
    }

    @Override
    public void attemptPacketRelease(long currentTimeMillis, NetworkModel networkModel) {
        if (storage.isEmpty()) return;
        if (!canReleasePacket(currentTimeMillis)) return;

        boolean anyPortAvailable = getOutputPorts().stream().anyMatch(p -> p.isConnected() && !p.isInUse() && p.getConnectedWire() != null && !p.getConnectedWire().isDestroyed());
        if (!anyPortAvailable) return;

        Packet packetToForward = storage.peek();
        if (packetToForward != null) {
            // Sabotage system: prefer incompatible ports for disruption
            if (sendPacketToIncompatiblePort(packetToForward, networkModel)) {
                storage.poll();
                recordPacketRelease(currentTimeMillis);
            }
        }
    }
    
    /**
     * Send packet preferring incompatible ports for maximum sabotage
     * As per blueprint: sabotage systems send packets to incompatible ports
     */
    private boolean sendPacketToIncompatiblePort(Packet packet, NetworkModel networkModel) {
        // First try to find an incompatible port
        Port incompatiblePort = findIncompatibleOutputPort(packet);
        
        if (incompatiblePort != null && !incompatiblePort.isInUse()) {
            return sendPacketViaSpecificPort(packet, incompatiblePort, networkModel);
        }
        
        // If no incompatible port available, try any available port
        Port anyAvailablePort = findAnyConnectedOutputPort();
        
        if (anyAvailablePort != null && !anyAvailablePort.isInUse()) {
            return sendPacketViaSpecificPort(packet, anyAvailablePort, networkModel);
        }
        
        return false;
    }
    
    /**
     * Send packet via a specific port
     */
    private boolean sendPacketViaSpecificPort(Packet packet, Port outputPort, NetworkModel networkModel) {
        Wire connectedWire = outputPort.getConnectedWire();
        Port destinationPort = connectedWire.getDestinationPort();
        
        if (destinationPort == null || destinationPort.getIoType() != IOType.INPUT) {
            return false;
        }
        
        packet.setOriginPort(outputPort);
        packet.setTargetPort(destinationPort);
        packet.setCurrentWire(connectedWire);
        packet.setPosition(new Point2D.Double(outputPort.getAbsolutePosition().x, outputPort.getAbsolutePosition().y));
        packet.setProgressOnWire(0.0);
        packet.setState(PacketState.ON_WIRE);
        packet.setNetworkSystem(null);
        packet.initializeForWireMovement(outputPort);
        
        outputPort.setInUse(true);
        
        if (!networkModel.getPackets().contains(packet)) {
            networkModel.addPacketToActiveList(packet);
        }
        
        Logger.info("SabotageSystem " + this.getId() + " sending packet " + packet.getId() + 
                         (packet.isTrojan() ? " (TROJAN)" : "") +
                         " via " + (outputPort.getShape() == packet.getShape() ? "compatible" : "INCOMPATIBLE") + 
                         " port " + outputPort.getId());
        return true;
    }

    /**
     * Find an incompatible output port to sabotage the packet
     */
    private Port findIncompatibleOutputPort(Packet packet) {
        for (Port port : outputPorts) {
            if (port.isConnected() && port.getShape() != packet.getShape() && 
                port.getConnectedWire() != null && !port.getConnectedWire().isDestroyed()) {
                return port;
            }
        }
        return null;
    }

    /**
     * Find any connected output port as fallback
     */
    private Port findAnyConnectedOutputPort() {
        for (Port port : outputPorts) {
            if (port.isConnected() && port.getConnectedWire() != null && !port.getConnectedWire().isDestroyed()) {
                return port;
            }
        }
        return null;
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
