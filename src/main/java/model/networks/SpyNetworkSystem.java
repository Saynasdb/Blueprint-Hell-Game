package model.networks;

import java.awt.Point;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.Random;
import java.util.stream.Collectors;

import model.packets.*;
import utils.Logger;

/**
 * Spy Network System (سیستم‌های جاسوسی)
 * Adds noise to packets and has a chance to convert them to trojan packets
 */
public class SpyNetworkSystem extends NetworkSystem {
    private Queue<Packet> storage;
    private int storageLimit;
    private static final double TROJAN_CONVERSION_PROBABILITY = 0.15; // 15% chance
    private static final int DEFAULT_STORAGE_LIMIT = 6; // Default for spy systems
    private Random random = new Random();

    public SpyNetworkSystem(IndicatorState indicatorState, Point position, int width, int indicator_height,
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

        // Blueprint: Confidential packets are completely destroyed by spy systems
        // Exception: ProtectedConfidentialPacket and ProtectedPacket are immune
        if (packet instanceof ConfidentialPacket && 
            !(packet instanceof ProtectedPacket) && 
            !(packet instanceof ProtectedConfidentialPacket)) {
            packet.setState(PacketState.LOST);
            networkModel.addLostPacket(packet);
            Logger.info("SpySystem " + this.getId() + " destroyed confidential packet " + packet.getId());
            return;
        }

        // Check if adding this packet would exceed storage capacity
        int currentStorageUsed = storage.stream().mapToInt(p -> p.getLogicalRadius()).sum();
        int packetSize = packet.getLogicalRadius();
        
        if (currentStorageUsed + packetSize > storageLimit) {
            packet.setState(PacketState.LOST);
            networkModel.addLostPacket(packet);
            Logger.debug("SpySystem " + getId() + " rejected packet " + packet.getId() + 
                " (size " + packetSize + ") - would exceed storage capacity " +
                "(current: " + currentStorageUsed + "/" + storageLimit + ")");
        } else {
            packet.setState(PacketState.IN_NETWORK_SYSTEM);
            
            // Spy system behavior: Add noise if packet has no noise
            if (packet.getNoise() == 0) {
                packet.addNoise(1);
            }
            
            // Convert to trojan packet with probability (only affects vulnerable packets)
            if (packet.isVulnerableToSpySystem() && !(packet instanceof ProtectedPacket) && 
                random.nextDouble() < TROJAN_CONVERSION_PROBABILITY) {
                packet.setTrojan(true);
                packet.addNoise(20.0); // Trojans start with additional noise
            }
            
            storage.offer(packet);
            updateIndicatorState();
        }
    }

    @Override
    public void attemptPacketRelease(long currentTimeMillis, NetworkModel networkModel) {
        if (storage.isEmpty()) return;
        if (!canReleasePacket(currentTimeMillis)) return;

        boolean anyPortAvailable = getOutputPorts().stream().anyMatch(p -> p.isConnected() && !p.isInUse());
        if (!anyPortAvailable) return;

        Packet packetToForward = storage.peek();
        if (packetToForward != null) {
            // Spy system teleportation: packet can exit from any spy system
            if (sendPacketToSpyNetwork(packetToForward, networkModel)) {
                storage.poll();
                recordPacketRelease(currentTimeMillis);
            }
        }
    }
    
    /**
     * Spy system teleportation: send packet to any spy system in the network
     * As per blueprint: "می‌تواند از هر یک از سیستم‌های جاسوسی موجود در شبکه خارج شود"
     */
    private boolean sendPacketToSpyNetwork(Packet packet, NetworkModel networkModel) {
        // Get all spy systems in the network
        List<SpyNetworkSystem> allSpySystems = getAllSpySystemsInNetwork(networkModel);
        
        if (allSpySystems.isEmpty()) {
            // Fallback to normal behavior if no other spy systems
            return sendPacketToWire(packet, networkModel);
        }
        
        // Randomly select a spy system (including this one)
        Random random = new Random();
        SpyNetworkSystem targetSpySystem = allSpySystems.get(random.nextInt(allSpySystems.size()));
        
        // If selected system is this one, use normal wire sending
        if (targetSpySystem == this) {
            return sendPacketToWire(packet, networkModel);
        }
        
        // Teleport to the selected spy system
        return teleportPacketToSpySystem(packet, targetSpySystem, networkModel);
    }
    
    /**
     * Get all spy systems in the network model
     */
    private List<SpyNetworkSystem> getAllSpySystemsInNetwork(NetworkModel networkModel) {
        return networkModel.getSystems().stream()
                .filter(system -> system instanceof SpyNetworkSystem)
                .map(system -> (SpyNetworkSystem) system)
                .collect(Collectors.toList());
    }
    
    /**
     * Teleport packet directly to another spy system
     */
    private boolean teleportPacketToSpySystem(Packet packet, SpyNetworkSystem targetSystem, NetworkModel networkModel) {
        // Find an available output port on the target system
        List<Port> availablePorts = targetSystem.getOutputPorts().stream()
                .filter(p -> p.isConnected() && !p.isInUse())
                .filter(p -> p.getConnectedWire() != null && !p.getConnectedWire().isDestroyed())
                .collect(Collectors.toList());
                
        if (availablePorts.isEmpty()) {
            // Target system has no available ports, try normal wire sending
            return sendPacketToWire(packet, networkModel);
        }
        
        // Select port and send from target system
        Port selectedPort = selectCompatiblePort(availablePorts, packet);
        if (selectedPort == null) {
            selectedPort = availablePorts.get(0); // Fallback to first available
        }
        
        Wire connectedWire = selectedPort.getConnectedWire();
        Port destinationPort = connectedWire.getDestinationPort();
        
        if (destinationPort == null || destinationPort.getIoType() != IOType.INPUT) {
            return false;
        }
        
        // Teleport packet to target spy system and send via its port
        packet.setOriginPort(selectedPort);
        packet.setTargetPort(destinationPort);
        packet.setCurrentWire(connectedWire);
        packet.setPosition(new Point2D.Double(selectedPort.getAbsolutePosition().x, selectedPort.getAbsolutePosition().y));
        packet.setProgressOnWire(0.0);
        packet.setState(PacketState.ON_WIRE);
        packet.setNetworkSystem(null);
        packet.initializeForWireMovement(selectedPort);
        
        selectedPort.setInUse(true);
        
        if (!networkModel.getPackets().contains(packet)) {
            networkModel.addPacketToActiveList(packet);
        }
        
        Logger.info("SpySystem " + this.getId() + " teleported packet " + packet.getId() + 
                         " to SpySystem " + targetSystem.getId() + " via port " + selectedPort.getId());
        return true;
    }
    
    /**
     * Select a compatible port for the packet
     */
    private Port selectCompatiblePort(List<Port> availablePorts, Packet packet) {
        return availablePorts.stream()
                .filter(p -> p.getShape() == packet.getShape())
                .findFirst()
                .orElse(null);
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
