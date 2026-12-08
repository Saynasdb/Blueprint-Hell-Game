package model.networks;

import model.packets.PacketState;
import model.packets.Packet;
import utils.Logger;

import java.awt.Point;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

/**
 * Anti-Trojan Network System (سیستم آنتی‌تروجان)
 * Scans for trojan packets in a radius and converts them to messenger packets
 * Goes offline for a specified time after each successful operation
 */
public class AntiTrojanNetworkSystem extends NetworkSystem {
    private Queue<Packet> storage;
    private int storageLimit;
    private double scanRadius;
    private boolean isOnline = true;
    private long cooldownStartTime = 0;
    private static final long COOLDOWN_DURATION_MS = 3000; // 3 seconds offline after each operation
    private static final int DEFAULT_STORAGE_LIMIT = 6; // Default for anti-trojan systems

    public AntiTrojanNetworkSystem(IndicatorState indicatorState, Point position, int width, int indicator_height,
                                   int body_height, ArrayList<Port> inputPorts, ArrayList<Port> outputPorts,
                                   double scanRadius) {
        super(indicatorState, position, width, indicator_height, body_height, inputPorts, outputPorts);
        this.storageLimit = DEFAULT_STORAGE_LIMIT;
        this.storage = new LinkedList<>();
        this.scanRadius = scanRadius;
    }

    public int getStorageLimit() { return storageLimit; }
    public Queue<Packet> getStorage() { return storage; }
    public int getCurrentStorageSize() { return storage.size(); }
    public double getScanRadius() { return scanRadius; }
    public boolean isOnline() { return isOnline; }

    /**
     * Update the system state - check if cooldown has expired
     */
    @Override
    public void update() {
        // This is the default update method - the simulated time version is below
    }
    
    /**
     * Update the system state with simulated time - check if cooldown has expired
     */
    public void update(long simulatedTimeMillis) {
        if (!isOnline && simulatedTimeMillis - cooldownStartTime >= COOLDOWN_DURATION_MS) {
            Logger.info("AntiTrojanSystem " + getId() + " coming back online after cooldown (simulated time: " + simulatedTimeMillis + ")");
            isOnline = true;
            updateIndicatorState();
        }
    }

    @Override
    public void processIncomingPacket(Packet packet, Port inputPort, NetworkModel networkModel) {
        if (!isOnline) {
            // System is offline, reject packet
            packet.setState(PacketState.LOST);
            networkModel.addLostPacket(packet);
            return;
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
            Logger.debug("AntiTrojanSystem " + getId() + " rejected packet " + packet.getId() + 
                " (size " + packetSize + ") - would exceed storage capacity " +
                "(current: " + currentStorageUsed + "/" + storageLimit + ")");
        } else {
            packet.setState(PacketState.IN_NETWORK_SYSTEM);
            storage.offer(packet);
            updateIndicatorState();
        }
    }

    @Override
    public void attemptPacketRelease(long currentTimeMillis, NetworkModel networkModel) {
        if (storage.isEmpty() || !isOnline) return;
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
     * Scan for trojan packets in the network within the scan radius
     */
    public void scanForTrojans(NetworkModel networkModel, long simulatedTimeMillis) {
        if (!isOnline) return;

        Point2D.Double systemCenter = new Point2D.Double(
            position.x + width / 2.0, 
            position.y + getTotalHeight() / 2.0
        );

        boolean foundTrojan = false;

        // Scan all packets in the network for trojans
        List<Packet> trojansToClean = new ArrayList<>();
        
        for (Packet packet : networkModel.getPackets()) {
            if (packet.isTrojan() && packet.getPosition() != null) {
                double distance = systemCenter.distance(packet.getPosition());
                
                if (distance <= scanRadius) {
                    trojansToClean.add(packet);
                    foundTrojan = true;
                }
            }
        }
        
        // Clean trojans by clearing the trojan flag and reducing noise
        for (Packet trojanPacket : trojansToClean) {
            Logger.info("AntiTrojanSystem " + getId() + " converting TROJAN packet " + trojanPacket.getId() + 
                       " back to normal (distance: " + String.format("%.1f", systemCenter.distance(trojanPacket.getPosition())) + 
                       "/" + scanRadius + ")");
            trojanPacket.setTrojan(false);
            trojanPacket.setNoise(trojanPacket.getNoise() * 0.2); // Significantly reduce noise
        }

        // If we found and cleaned a trojan, go offline for cooldown
        if (foundTrojan) {
            Logger.info("AntiTrojanSystem " + getId() + " going offline for " + (COOLDOWN_DURATION_MS/1000.0) + "s cooldown after cleaning " + trojansToClean.size() + " trojan(s) (simulated time: " + simulatedTimeMillis + ")");
            isOnline = false;
            cooldownStartTime = simulatedTimeMillis;
            updateIndicatorState();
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
        
        // All ports connected - now set state based on antivirus status and activity
        if (!isOnline) {
            indicatorState = IndicatorState.ERROR; // Red indicator when offline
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
        
        // Reset anti-trojan state
        isOnline = true;
        cooldownStartTime = 0;
        
        // Reset timing
        lastPacketReleaseTimeMillis = 0;
        
        // Update indicator state to reflect reset
        updateIndicatorState();
    }
}
