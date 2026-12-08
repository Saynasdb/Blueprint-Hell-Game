package model.game;

import model.networks.*;
import model.packets.ProtectedPacket;
import model.packets.*;
import model.physics.CollisionDetector;
import model.physics.CollisionEvent;
import utils.Logger;
import utils.SoundManager;
import utils.GlobalCoinManager;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manages snapshot creation, storage, and restoration for game simulation.
 * Extracted from GameModel to follow Single Responsibility Principle.
 */
public class SnapshotManager {
    private Map<Integer, NetworkModelSnapshot> history = new HashMap<>();
    private ExecutorService snapshotExecutor = Executors.newSingleThreadExecutor();
    private Future<?> snapshotTask;
    private final AtomicBoolean shutdownRequested = new AtomicBoolean(false);
    
    // Snapshot execution callbacks
    private Runnable onSnapshotsReady;
    private Runnable onSnapshotExecutionFailed;
    
    public SnapshotManager() {
        // Initialize with empty history
    }
    
    /**
     * Execute all snapshots for the given time range
     */
    public void executeAllSnapshots(NetworkModel networkModel, GameStateManager stateManager) {
        if (shutdownRequested.get()) {
            Logger.warn("SnapshotManager: Cannot execute snapshots - shutdown requested");
            return;
        }
        
        // Cancel any existing snapshot task
        if (snapshotTask != null && !snapshotTask.isDone()) {
            snapshotTask.cancel(true);
        }
        
        snapshotTask = snapshotExecutor.submit(() -> {
            try {
                performSnapshotExecution(networkModel, stateManager);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                Logger.error("SnapshotManager: Execution was interrupted");
                notifyExecutionFailed();
            } catch (Exception e) {
                Logger.error("SnapshotManager: Error during snapshot execution", e);
                notifyExecutionFailed();
            }
        });
    }
    
    /**
     * Perform the actual snapshot execution
     */
    private void performSnapshotExecution(NetworkModel networkModel, GameStateManager stateManager) 
            throws InterruptedException {
        
        int maxTimeSteps = stateManager.getMaxTimeSteps();
        Logger.info("SnapshotManager: Pre-computing " + maxTimeSteps + " snapshots...");
        
        // Initialize simulation
        initializeSimulation(networkModel);
        
        // Store initial snapshot IMMEDIATELY after reset, before any simulation steps
        Logger.info("SnapshotManager: Capturing initial snapshot 0 with delivered count: " + networkModel.getDeliveredCount());
        history.put(0, new NetworkModelSnapshot(networkModel));
        
        // Generate snapshots for each time step
        for (int step = 1; step <= maxTimeSteps; step++) {
            checkForShutdown();
            
            updateSimulationStep(networkModel, stateManager, step);
            
            history.put(step, new NetworkModelSnapshot(networkModel));
            
            logProgress(step, maxTimeSteps);
        }
        
        // Handle end-of-simulation cleanup
        handleEndOfSimulation(networkModel);
        
        // Check final game result after all simulation is complete
        checkFinalGameResult(networkModel, stateManager);
        
        // Store final snapshot
        history.put(maxTimeSteps, new NetworkModelSnapshot(networkModel));
        
        Logger.info("SnapshotManager: All snapshots ready! Total: " + history.size());
        notifySnapshotsReady();
    }
    
    /**
     * Initialize the simulation state
     */
    private void initializeSimulation(NetworkModel networkModel) {
        networkModel.resetSimulation();
        // Initialize packet counts after level setup is complete
        networkModel.initializePacketCounts();
    }
    
    /**
     * Update simulation for one time step
     */
    private void updateSimulationStep(NetworkModel networkModel, GameStateManager stateManager, int step) {
        // This would delegate to the physics/game logic manager
        // For now, we'll keep the essential update logic here
        // TODO: Extract to PhysicsManager when created
        updateNetworkSystems(networkModel, step);
        updatePackets(networkModel);
        
        // Check for game over condition
        checkGameOverCondition(networkModel, stateManager, step);
    }
    
    /**
     * Update all network systems for packet release
     */
    private void updateNetworkSystems(NetworkModel networkModel, int step) {
        // Use simulated time that advances with each step
        // Assume each step represents ~16.67ms (60 FPS simulation)
        long simulatedTimeMillis = step * 17; // Approximately 60 FPS timing
        for (NetworkSystem system : networkModel.getSystems()) {
            // Update system state (needed for AntiTrojan cooldown tracking)
            system.update();
            
            // Attempt packet release
            system.attemptPacketRelease(simulatedTimeMillis, networkModel);
            
            // Handle AntiTrojan scanning with simulated time
            if (system instanceof AntiTrojanNetworkSystem) {
                AntiTrojanNetworkSystem antiTrojan = (AntiTrojanNetworkSystem) system;
                antiTrojan.update(simulatedTimeMillis); // Use simulated time for cooldown
                antiTrojan.scanForTrojans(networkModel, simulatedTimeMillis);
            }
        }
    }
    
    /**
     * Update all packets (movement, collisions, etc.)
     */
    private void updatePackets(NetworkModel networkModel) {
        // Basic packet state management
        // TODO: Move detailed physics to PhysicsManager
        List<Packet> packetsToProcess = new ArrayList<>(networkModel.getPackets());
        
        // Check for packets on destroyed wires first
        for (Packet packet : new ArrayList<>(packetsToProcess)) {
            if (packet.getState() == PacketState.ON_WIRE && 
                packet.getCurrentWire() != null && 
                packet.getCurrentWire().isDestroyed()) {
                
                Logger.warn("SnapshotManager: Packet " + packet.getId() + " lost due to wire destruction");
                packet.setState(PacketState.LOST);
                packet.freeOriginPort();
                networkModel.addLostPacket(packet);
                networkModel.getPackets().remove(packet);
                
                // Remove from processing list to prevent further updates
                packetsToProcess.remove(packet);
            }
        }
        
        // Update packet movement
        for (Packet packet : new ArrayList<>(packetsToProcess)) {
            // Double-check that packet is still valid and wire is not destroyed
            if (packet.getState() == PacketState.ON_WIRE) {
                if (packet.getCurrentWire() != null && packet.getCurrentWire().isDestroyed()) {
                    // Wire got destroyed, mark packet as lost
                    System.out.println("DEBUG: Packet " + packet.getId() + " lost during movement - wire destroyed");
                    packet.setState(PacketState.LOST);
                    packet.freeOriginPort();
                    networkModel.addLostPacket(packet);
                    networkModel.getPackets().remove(packet);
                    packetsToProcess.remove(packet);
                } else {
                    // Basic movement and state updates
                    updatePacketOnWire(packet);
                }
            } else if (packet.getState() == PacketState.ARRIVED_AT_PORT) {
                // Handle packets that have reached their destination
                processArrivedPacket(packet, networkModel);
            }
        }
        
        // Check for collisions between packets on wires
        processPacketCollisions(networkModel);
        
        // Final cleanup: check again for any packets on destroyed wires after collisions
        for (Packet packet : new ArrayList<>(networkModel.getPackets())) {
            if (packet.getState() == PacketState.ON_WIRE && 
                packet.getCurrentWire() != null && 
                packet.getCurrentWire().isDestroyed()) {
                
                System.out.println("DEBUG: Packet " + packet.getId() + " lost after collisions - wire destroyed");
                packet.setState(PacketState.LOST);
                packet.freeOriginPort();
                networkModel.addLostPacket(packet);
                networkModel.getPackets().remove(packet);
            }
        }
    }
    
    /**
     * Basic packet movement update
     */
    private void updatePacketOnWire(Packet packet) {
        Wire wire = packet.getCurrentWire();
        if (wire != null) {
            // Check if wire is destroyed - packet should be lost
            if (wire.isDestroyed()) {
                System.out.println("DEBUG: Packet " + packet.getId() + " lost due to wire destruction during movement");
                packet.setState(PacketState.LOST);
                packet.freeOriginPort();
                return;
            }
            
            double wireLength = wire.getLength();
            if (wireLength < 0.001) {
                // Wire too short, immediately arrive
                packet.setState(PacketState.ARRIVED_AT_PORT);
                return;
            }
            
            // Initialize packet movement if needed
            if (packet.getCurrentSpeed() == 0.0 && packet.getProgressOnWire() == 0.0) {
                packet.initializeForWireMovement(packet.getOriginPort());
            }
            
            // Update packet speed using proper physics
            packet.updateCurrentSpeedOnWire(1.0, wire); // speedFactor = 1.0 for normal simulation
            
            // Calculate progress increment based on current speed
            double currentSpeed = packet.getCurrentSpeed();
            double progressIncrement = currentSpeed / wireLength;
            
            // Update progress
            double newProgress = packet.getProgressOnWire() + progressIncrement;
            packet.setProgressOnWire(Math.min(1.0, newProgress));
            
            // Update packet position along the wire
            java.awt.Point wirePosition = wire.getPointAt(packet.getProgressOnWire());
            if (wirePosition != null) {
                packet.setPosition(wirePosition.x, wirePosition.y);
            }
            
            if (newProgress >= 1.0) {
                // Packet reached destination
                packet.setState(PacketState.ARRIVED_AT_PORT);
            }
        }
    }
    
    /**
     * Process collisions between packets on wires
     */
    private void processPacketCollisions(NetworkModel networkModel) {
        // Get all packets currently on wires
        List<Packet> packetsOnWires = new ArrayList<>();
        for (Packet packet : networkModel.getPackets()) {
            if (packet.getState() == PacketState.ON_WIRE && packet.getPosition() != null) {
                packetsOnWires.add(packet);
            }
        }
        
        // Skip collision detection if less than 2 packets
        if (packetsOnWires.size() < 2) {
            return;
        }
        
        // Detect collisions using the CollisionDetector
        List<List<Packet>> collidingPairs = CollisionDetector.detectCollisions(packetsOnWires);
        
        // Process each collision
        for (List<Packet> pair : collidingPairs) {
            if (pair.size() == 2) {
                Packet packet1 = pair.get(0);
                Packet packet2 = pair.get(1);
                
                // Store states before collision to detect destruction
                PacketState state1Before = packet1.getState();
                PacketState state2Before = packet2.getState();
                
                // Create and process collision event
                CollisionEvent collision = new CollisionEvent(packet1, packet2);
                collision.processCollision();
                
                // Apply displacement and noise effects for both packets
                packet1.applyDisplacementAndNoiseEffects();
                packet2.applyDisplacementAndNoiseEffects();
                
                // Check if packets were destroyed in collision and add to lost list immediately
                if (state1Before != PacketState.LOST && packet1.getState() == PacketState.LOST) {
                    networkModel.addLostPacket(packet1);
                    Logger.info("SnapshotManager: Packet " + packet1.getId() + " destroyed in collision and added to lost packets");
                    
                    // Process wire durability if this was a bulk packet destroyed on wire
                    if (packet1 instanceof model.packets.BulkPacket && packet1.getCurrentWire() != null) {
                        processBulkPacketWireDurability(packet1.getCurrentWire(), packet1, networkModel, "destroyed in collision");
                    }
                }
                if (state2Before != PacketState.LOST && packet2.getState() == PacketState.LOST) {
                    networkModel.addLostPacket(packet2);
                    Logger.info("SnapshotManager: Packet " + packet2.getId() + " destroyed in collision and added to lost packets");
                    
                    // Process wire durability if this was a bulk packet destroyed on wire
                    if (packet2 instanceof model.packets.BulkPacket && packet2.getCurrentWire() != null) {
                        processBulkPacketWireDurability(packet2.getCurrentWire(), packet2, networkModel, "destroyed in collision");
                    }
                }
                
                Logger.info("SnapshotManager: Collision detected between " + 
                           packet1.getPacketTypeName() + " (ID: " + packet1.getId() + ") and " +
                           packet2.getPacketTypeName() + " (ID: " + packet2.getId() + 
                           ") - Impact: " + collision.getImpactStrength());
            }
        }
    }
    
    /**
     * Process packets that have arrived at their destination port
     */
    private void processArrivedPacket(Packet packet, NetworkModel networkModel) {
        Port targetPort = packet.getTargetPort();
        Wire wire = packet.getCurrentWire();
        
        // Process wire durability if this is a bulk packet completing its journey
        boolean wireDestroyed = false;
        if (wire != null && packet instanceof model.packets.BulkPacket) {
            // Check if wire will be destroyed by this packet
            boolean wireWillSurvive = wire.getDurabilityRemaining() > 1;
            processBulkPacketWireDurability(wire, packet, networkModel, "completed journey");
            wireDestroyed = !wireWillSurvive && wire.getDurabilityRemaining() <= 0;
        }
        
        // If the wire was just destroyed by this packet, the packet should be lost
        if (wireDestroyed) {
            System.out.println("DEBUG: Packet " + packet.getId() + " lost - destroyed its own wire");
            packet.setState(PacketState.LOST);
            packet.freeOriginPort();
            networkModel.addLostPacket(packet);
            networkModel.getPackets().remove(packet);
            return;
        }
        
        if (targetPort != null && targetPort.getNetworkSystem() != null) {
            NetworkSystem destinationSystem = targetPort.getNetworkSystem();
            
            // Remove packet from active list before processing
            networkModel.getPackets().remove(packet);
            
            // Free the origin port
            packet.freeOriginPort();
            
            // Process the packet in the destination system
            destinationSystem.processIncomingPacket(packet, targetPort, networkModel);
            
            Logger.info("SnapshotManager: Packet " + packet.getId() + " delivered to " + 
                       destinationSystem.getClass().getSimpleName() + " " + destinationSystem.getId());
        } else {
            // No valid destination - mark as lost
            packet.setState(PacketState.LOST);
            packet.freeOriginPort();
            networkModel.addLostPacket(packet);
            Logger.warn("SnapshotManager: Packet " + packet.getId() + " lost - no valid destination port");
        }
    }
    
    /**
     * Process wire durability when a bulk packet uses a wire (completed journey or destroyed)
     */
    private void processBulkPacketWireDurability(Wire wire, Packet bulkPacket, NetworkModel networkModel, String reason) {
        // Find the corresponding wire in the NetworkModel by matching source and destination ports
        Wire networkModelWire = null;
        for (Wire w : networkModel.getWires()) {
            if (w.getSourcePort() == wire.getSourcePort() && w.getDestinationPort() == wire.getDestinationPort()) {
                networkModelWire = w;
                break;
            }
        }
        
        if (networkModelWire != null) {
            // Don't process durability on already destroyed wires
            if (networkModelWire.isDestroyed()) {
                Logger.debug("SnapshotManager: Skipping durability processing - wire already destroyed");
                return;
            }
            
            boolean wireStillExists = networkModelWire.processBulkPacketPassage();
            Logger.info("SnapshotManager: Bulk packet " + bulkPacket.getId() + " " + reason + " on wire. Durability remaining: " + 
                       networkModelWire.getDurabilityRemaining() + "/3");
            
            // CRITICAL: Update ALL packets that are using this wire to point to the NetworkModel wire
            for (Packet p : networkModel.getPackets()) {
                if (p.getCurrentWire() != null && 
                    p.getCurrentWire().getSourcePort() == networkModelWire.getSourcePort() && 
                    p.getCurrentWire().getDestinationPort() == networkModelWire.getDestinationPort()) {
                    p.setCurrentWire(networkModelWire);
                }
            }
            
            if (!wireStillExists) {
                Logger.warn("SnapshotManager: Wire destroyed after 3rd bulk packet usage!");
                System.out.println("DEBUG: Wire destroyed! Checking " + networkModel.getPackets().size() + " packets for cleanup");
                // Immediately mark all packets on this destroyed wire as lost
                int packetsRemoved = 0;
                for (Packet p : new ArrayList<>(networkModel.getPackets())) {
                    if (p.getState() == PacketState.ON_WIRE && p.getCurrentWire() == networkModelWire) {
                        System.out.println("DEBUG: Packet " + p.getId() + " immediately lost - wire just destroyed");
                        p.setState(PacketState.LOST);
                        p.freeOriginPort();
                        networkModel.addLostPacket(p);
                        networkModel.getPackets().remove(p);
                        packetsRemoved++;
                    }
                }
                System.out.println("DEBUG: Removed " + packetsRemoved + " packets from destroyed wire");
                
                // CRITICAL: Remove the destroyed wire from the network model to prevent any future packet routing through it
                networkModel.removeWire(networkModelWire);
                System.out.println("DEBUG: Destroyed wire removed from network model");
            }
        } else {
            Logger.warn("SnapshotManager: Could not find wire in NetworkModel for durability processing");
        }
    }
    
    /**
     * Check for game over conditions and all packets processed
     */
    private void checkGameOverCondition(NetworkModel networkModel, GameStateManager stateManager, int step) {
        double packetLossPercentage = calculatePacketLossPercentage(networkModel);
        
        // Check for immediate game over (loss >= 50%)
        if (!stateManager.isGameOverTriggered() && !stateManager.isGameWonTriggered()) {
            stateManager.triggerGameOver(packetLossPercentage);
        }
        
        // Check if all packets are processed (third end condition)
        if (stateManager.shouldEndGameAllPacketsProcessed(networkModel)) {
            // Handle end of simulation early if all packets are done
            handleEndOfSimulation(networkModel);
            
            // Recalculate packet loss after marking remaining as lost
            double finalPacketLoss = calculatePacketLossPercentage(networkModel);
            if (finalPacketLoss < stateManager.getPacketLossThreshold()) {
                stateManager.triggerGameWon(finalPacketLoss);
            } else {
                stateManager.triggerGameOver(finalPacketLoss);
            }
        }
    }
    
    /**
     * Check final game result after simulation is complete
     */
    private void checkFinalGameResult(NetworkModel networkModel, GameStateManager stateManager) {
        if (!stateManager.isGameOverTriggered() && !stateManager.isGameWonTriggered()) {
            double finalPacketLoss = calculatePacketLossPercentage(networkModel);
            Logger.info("SnapshotManager: Final packet loss: " + String.format("%.1f%%", finalPacketLoss));
            
            if (finalPacketLoss < stateManager.getPacketLossThreshold()) {
                stateManager.triggerGameWon(finalPacketLoss);
                Logger.info("SnapshotManager: Game Won - packet loss below threshold");
            } else {
                stateManager.triggerGameOver(finalPacketLoss);
                Logger.info("SnapshotManager: Game Over - packet loss above threshold");
            }
        }
    }
    
    /**
     * Calculate current packet loss percentage
     */
    private double calculatePacketLossPercentage(NetworkModel networkModel) {
        return networkModel.getPacketLossPercentage();
    }
    
    /**
     * Handle end of simulation processing
     */
    private void handleEndOfSimulation(NetworkModel networkModel) {
//        Logger.info("SnapshotManager: Time limit reached, marking remaining packets as LOST");
        
        // Mark active packets as lost
        List<Packet> activePacketsCopy = new ArrayList<>(networkModel.getPackets());
        for (Packet packet : activePacketsCopy) {
            if (packet.getState() != PacketState.DELIVERED) {
                packet.setState(PacketState.LOST);
                packet.freeOriginPort();
                networkModel.addLostPacket(packet);
                SoundManager.playSound(SoundManager.SoundEffect.PACKET_DAMAGE);
            }
        }
        
        // Mark stored packets as lost
        markStoredPacketsAsLost(networkModel);
    }
    
    /**
     * Mark packets still in source systems as lost
     */
    private void markStoredPacketsAsLost(NetworkModel networkModel) {
        for (NetworkSystem system : networkModel.getSystems()) {
            if (system instanceof SourceNetworkSystem) {
                SourceNetworkSystem sourceSystem = (SourceNetworkSystem) system;
                while (!sourceSystem.getSenderStorage().isEmpty()) {
                    Packet packet = sourceSystem.getSenderStorage().poll();
                    if (packet != null) {
                        packet.setState(PacketState.LOST);
                        networkModel.addLostPacket(packet);
                        SoundManager.playSound(SoundManager.SoundEffect.PACKET_DAMAGE);
                    }
                }
            }
        }
    }
    
    /**
     * Log progress during snapshot generation
     */
    private void logProgress(int step, int maxSteps) {
        // Only log at 25%, 50%, 75% and 100% to reduce spam
        if (maxSteps > 0 && (step % (Math.max(1, maxSteps / 4)) == 0 || step == maxSteps)) {
            Logger.info("SnapshotManager: Progress: " + step + "/" + maxSteps);
        }
    }
    
    /**
     * Check if shutdown has been requested
     */
    private void checkForShutdown() throws InterruptedException {
        if (shutdownRequested.get() || Thread.currentThread().isInterrupted()) {
            throw new InterruptedException("Shutdown requested during snapshot execution");
        }
    }
    
    /**
     * Load a specific snapshot into the network model
     */
    public boolean loadSnapshot(int step, NetworkModel networkModel) {
        NetworkModelSnapshot snapshot = history.get(step);
        if (snapshot != null) {
            snapshot.restoreToModel(networkModel);
            Logger.debug("SnapshotManager: Loaded snapshot for step " + step);
            return true;
        } else {
            Logger.error("SnapshotManager: No snapshot found for step " + step);
            return false;
        }
    }
    
    /**
     * Check if snapshots exist for the given range
     */
    public boolean hasSnapshots() {
        return !history.isEmpty();
    }
    
    /**
     * Get the number of available snapshots
     */
    public int getSnapshotCount() {
        return history.size();
    }
    
    /**
     * Clear all snapshots
     */
    public void clearSnapshots() {
        history.clear();
        Logger.debug("SnapshotManager: All snapshots cleared");
    }
    
    /**
     * Check if a specific snapshot exists
     */
    public boolean hasSnapshot(int step) {
        return history.containsKey(step);
    }
    
    /**
     * Get available snapshot steps
     */
    public List<Integer> getAvailableSteps() {
        return new ArrayList<>(history.keySet());
    }
    
    // Callback management
    public void setOnSnapshotsReady(Runnable callback) {
        this.onSnapshotsReady = callback;
    }
    
    public void setOnSnapshotExecutionFailed(Runnable callback) {
        this.onSnapshotExecutionFailed = callback;
    }
    
    private void notifySnapshotsReady() {
        if (onSnapshotsReady != null) {
            onSnapshotsReady.run();
        }
    }
    
    private void notifyExecutionFailed() {
        if (onSnapshotExecutionFailed != null) {
            onSnapshotExecutionFailed.run();
        }
    }
    
    /**
     * Shutdown the snapshot manager and cleanup resources
     */
    public void shutdown() {
        shutdownRequested.set(true);
        
        // Cancel current snapshot task
        if (snapshotTask != null && !snapshotTask.isDone()) {
            snapshotTask.cancel(true);
        }
        
        // Shutdown executor service
        if (snapshotExecutor != null && !snapshotExecutor.isShutdown()) {
            snapshotExecutor.shutdown();
            try {
                if (!snapshotExecutor.awaitTermination(1000, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                    snapshotExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                snapshotExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        
        // Clear snapshots to free memory
        clearSnapshots();
        
        Logger.info("SnapshotManager: Shutdown complete");
    }
    
    /**
     * Inner class for network model snapshots
     * (Moved from GameModel for better organization)
     */
    private static class NetworkModelSnapshot {
        private final List<Packet> activePackets;
        private final List<Packet> deliveredPackets;
        private final List<Packet> lostPackets;
        private final int playerCoins;
        private final int permanentCoins;  // Coins from GlobalCoinManager
        private final int levelCoins;      // Level coins from GlobalCoinManager
        private final List<Wire> wires;
        
        private final Map<String, List<Packet>> systemStorages;
        private final Map<String, Long> systemLastReleaseTime;

        NetworkModelSnapshot(NetworkModel modelToCopy) {
            this.activePackets = deepCopyPacketList(modelToCopy.getPackets());
            this.deliveredPackets = deepCopyPacketList(modelToCopy.getDeliveredPackets());
            this.lostPackets = deepCopyPacketList(modelToCopy.getLostPackets());
            this.playerCoins = modelToCopy.getPlayerCoins();
            this.permanentCoins = GlobalCoinManager.getInstance().getCoins();
            this.levelCoins = GlobalCoinManager.getInstance().getLevelCoins();
            this.wires = deepCopyWireList(modelToCopy.getWires());
            
            this.systemStorages = new HashMap<>();
            this.systemLastReleaseTime = new HashMap<>();
            
            for (NetworkSystem system : modelToCopy.getSystems()) {
                captureSystemState(system);
            }
        }
        
        private void captureSystemState(NetworkSystem system) {
            if (system instanceof SourceNetworkSystem) {
                SourceNetworkSystem source = (SourceNetworkSystem) system;
                this.systemStorages.put(system.getId(), 
                    deepCopyPacketList(new ArrayList<>(source.getSenderStorage())));
            } else if (system instanceof MergeNetworkSystem) {
                MergeNetworkSystem merge = (MergeNetworkSystem) system;
                this.systemStorages.put(system.getId(), 
                    deepCopyPacketList(new ArrayList<>(merge.getStorage())));
            } else if (system instanceof DistributeNetworkSystem) {
                DistributeNetworkSystem distribute = (DistributeNetworkSystem) system;
                this.systemStorages.put(system.getId(), 
                    deepCopyPacketList(new ArrayList<>(distribute.getStorage())));
            } else if (system instanceof SpyNetworkSystem) {
                SpyNetworkSystem spy = (SpyNetworkSystem) system;
                this.systemStorages.put(system.getId(), 
                    deepCopyPacketList(new ArrayList<>(spy.getStorage())));
            } else if (system instanceof SabotageNetworkSystem) {
                SabotageNetworkSystem sabotage = (SabotageNetworkSystem) system;
                this.systemStorages.put(system.getId(), 
                    deepCopyPacketList(new ArrayList<>(sabotage.getStorage())));
            } else if (system instanceof VPNNetworkSystem) {
                VPNNetworkSystem vpn = (VPNNetworkSystem) system;
                this.systemStorages.put(system.getId(), 
                    deepCopyPacketList(new ArrayList<>(vpn.getStorage())));
            } else if (system instanceof AntiTrojanNetworkSystem) {
                AntiTrojanNetworkSystem antiTrojan = (AntiTrojanNetworkSystem) system;
                this.systemStorages.put(system.getId(), 
                    deepCopyPacketList(new ArrayList<>(antiTrojan.getStorage())));
            } else if (system instanceof NonSourceNetworkSystem) {
                NonSourceNetworkSystem nonSource = (NonSourceNetworkSystem) system;
                this.systemStorages.put(system.getId(), 
                    deepCopyPacketList(new ArrayList<>(nonSource.getStorage())));
            }
            this.systemLastReleaseTime.put(system.getId(), system.getLastPacketReleaseTimeMillis());
        }
        
        private List<Wire> deepCopyWireList(List<Wire> original) {
            List<Wire> copy = new ArrayList<>();
            for (Wire w : original) {
                copy.add(new Wire(w));
            }
            return copy;
        }

        private List<Packet> deepCopyPacketList(List<Packet> original) {
            List<Packet> copy = new ArrayList<>();
            for (Packet p : original) {
                copy.add(deepCopyPacket(p));
            }
            return copy;
        }
        
        private Packet deepCopyPacket(Packet original) {
            Point2D.Double position = new Point2D.Double(original.getPosition().getX(), original.getPosition().getY());
            Packet copy;
            
            // Create a copy of the same type as the original
            if (original instanceof CircleMessengerPacket) {
                copy = PacketFactory.createCircleMessengerPacket(position);
            } else if (original instanceof SquareMessengerPacket) {
                copy = PacketFactory.createSquareMessengerPacket(position);
            } else if (original instanceof TriangleMessengerPacket) {
                copy = PacketFactory.createTriangleMessengerPacket(position);
            } else if (original instanceof MessengerPacket) {
                // Fallback for any other messenger types
                copy = PacketFactory.createCircleMessengerPacket(position);
            } else if (original instanceof RegularConfidentialPacket) {
                copy = PacketFactory.createRegularConfidentialPacket(position);
            } else if (original instanceof ProtectedConfidentialPacket) {
                copy = PacketFactory.createProtectedConfidentialPacket(position);
            } else if (original instanceof SmallBulkPacket) {
                copy = PacketFactory.createSmallBulkPacket(position);
            } else if (original instanceof BigBulkPacket) {
                copy = PacketFactory.createBigBulkPacket(position);
            } else if (original.isTrojan()) {
                // Create by type instead of radius for cleaner code
                PacketFactory.PacketType type = PacketFactory.getPacketTypeFromRadius(original.getLogicalRadius());
                copy = PacketFactory.createPacketByType(position, type);
                copy.setTrojan(true);
            } else if (original instanceof ProtectedPacket) {
                ProtectedPacket protectedPacket = (ProtectedPacket) original;
                Packet baseClone = deepCopyPacket(protectedPacket.getOriginalPacket());
                copy = PacketFactory.protectPacket(baseClone, protectedPacket.getProtectingVPN());
            } else {
                // Create by type instead of radius for cleaner code
                PacketFactory.PacketType type = PacketFactory.getPacketTypeFromRadius(original.getLogicalRadius());
                copy = PacketFactory.createPacketByType(position, type);
            }
            
            // Copy state and properties
            copyPacketState(original, copy);
            
            return copy;
        }
        
        private void copyPacketState(Packet original, Packet copy) {
            // CRITICAL: Preserve the original packet ID to prevent duplicate counting
            copy.setId(original.getId());
            
            copy.setState(original.getState());
            copy.setCurrentWire(original.getCurrentWire());
            copy.setTargetPort(original.getTargetPort());
            copy.setOriginPort(original.getOriginPort());
            copy.setProgressOnWire(original.getProgressOnWire());
            copy.setNetworkSystem(original.getNetworkSystem());
            copy.setNoise(original.getNoise());
            copy.setKnockedOffWire(original.isKnockedOffWire());
            // CRITICAL: Preserve the trojan flag!
            copy.setTrojan(original.isTrojan());
        }
        
        private void restoreCoinState() {
            // Set display-only values for UI during replay (doesn't affect actual coin state)
            GlobalCoinManager.getInstance().setSnapshotDisplayState(this.permanentCoins, this.levelCoins);
        }
        
        void restoreToModel(NetworkModel model) {
//            Logger.info("SnapshotManager: Starting restore - model delivered count before: " + model.getDeliveredCount());
            
            // Clear current state - use proper clearing methods
            model.getPackets().clear();
            model.clearDeliveredPackets();  // Clear the actual internal list
            model.clearLostPackets();       // Clear the actual internal list
            
            model.setPlayerCoins(this.playerCoins);
            
            // Restore coin states to GlobalCoinManager (for proper UI display during replay)
            // Temporarily override the coin manager state to show snapshot values
            restoreCoinState();
            
            // Restore wires
            model.setWires(deepCopyWireList(this.wires));
            
//            Logger.info("SnapshotManager: After clearing - model delivered count: " + model.getDeliveredCount());
            
            // Restore packet lists
            restorePacketLists(model);
            
            // Restore system states
            restoreSystemStates(model);
            
//            Logger.info("SnapshotManager: Restore complete - final delivered count: " + model.getDeliveredCount());
        }
        
        private void restorePacketLists(NetworkModel model) {
//            Logger.info("SnapshotManager: Restoring packets - delivered in snapshot: " + deliveredPackets.size());
            for (Packet p : activePackets) {
                model.addPacketToActiveList(deepCopyPacket(p));
            }
            for (Packet p : deliveredPackets) {
                model.addDeliveredPacket(deepCopyPacket(p), false); // Don't award coins during restoration
            }
            for (Packet p : lostPackets) {
                model.addLostPacket(deepCopyPacket(p));
            }
//            Logger.info("SnapshotManager: Packet restoration complete - model delivered count: " + model.getDeliveredCount());
        }
        
        private void restoreSystemStates(NetworkModel model) {
            for (NetworkSystem system : model.getSystems()) {
                restoreSystemState(system);
            }
        }
        
        private void restoreSystemState(NetworkSystem system) {
            if (system instanceof SourceNetworkSystem) {
                restoreSourceSystemState((SourceNetworkSystem) system);
            } else if (system instanceof MergeNetworkSystem) {
                restoreMergeSystemState((MergeNetworkSystem) system);
            } else if (system instanceof DistributeNetworkSystem) {
                restoreGenericSystemState((DistributeNetworkSystem) system);
            } else if (system instanceof SpyNetworkSystem) {
                restoreGenericSystemState((SpyNetworkSystem) system);
            } else if (system instanceof SabotageNetworkSystem) {
                restoreGenericSystemState((SabotageNetworkSystem) system);
            } else if (system instanceof VPNNetworkSystem) {
                restoreGenericSystemState((VPNNetworkSystem) system);
            } else if (system instanceof AntiTrojanNetworkSystem) {
                restoreGenericSystemState((AntiTrojanNetworkSystem) system);
            } else if (system instanceof NonSourceNetworkSystem) {
                restoreNonSourceSystemState((NonSourceNetworkSystem) system);
            }
            
            // Restore timing and port states
            Long lastReleaseTime = systemLastReleaseTime.get(system.getId());
            if (lastReleaseTime != null) {
                system.recordPacketRelease(lastReleaseTime);
            }
            
            for (Port port : system.getAllPorts()) {
                port.setInUse(false);
            }
            
            // CRITICAL: Update indicator state after restoring storage state
            // This ensures indicators reflect the actual storage contents during playback
            system.updateIndicatorState();
        }
        
        private void restoreSourceSystemState(SourceNetworkSystem source) {
            source.getSenderStorage().clear();
            List<Packet> storedPackets = systemStorages.get(source.getId());
            if (storedPackets != null) {
                for (Packet p : storedPackets) {
                    Packet freshPacketCopy = deepCopyPacket(p);
                    configurePacketForSystem(freshPacketCopy, source);
                    source.getSenderStorage().offer(freshPacketCopy);
                }
            }
        }
        
        private void restoreMergeSystemState(MergeNetworkSystem merge) {
            // Clear both storage and bit packet groups
            merge.getStorage().clear();
            merge.resetToDefault(); // This clears bitPacketGroups too
            
            List<Packet> storedPackets = systemStorages.get(merge.getId());
            if (storedPackets != null) {
                for (Packet p : storedPackets) {
                    merge.getStorage().offer(deepCopyPacket(p));
                }
            }
        }
        
        private void restoreGenericSystemState(NetworkSystem system) {
            // Reset system to clear all internal state
            system.resetToDefault();
            
            // Get the storage using reflection or casting
            Queue<Packet> storage = null;
            if (system instanceof DistributeNetworkSystem) {
                storage = ((DistributeNetworkSystem) system).getStorage();
            } else if (system instanceof SpyNetworkSystem) {
                storage = ((SpyNetworkSystem) system).getStorage();
            } else if (system instanceof SabotageNetworkSystem) {
                storage = ((SabotageNetworkSystem) system).getStorage();
            } else if (system instanceof VPNNetworkSystem) {
                storage = ((VPNNetworkSystem) system).getStorage();
            } else if (system instanceof AntiTrojanNetworkSystem) {
                storage = ((AntiTrojanNetworkSystem) system).getStorage();
            }
            
            if (storage != null) {
                storage.clear();
                List<Packet> storedPackets = systemStorages.get(system.getId());
                if (storedPackets != null) {
                    for (Packet p : storedPackets) {
                        storage.offer(deepCopyPacket(p));
                    }
                }
            }
        }
        
        private void restoreNonSourceSystemState(NonSourceNetworkSystem nonSource) {
            nonSource.getStorage().clear();
            List<Packet> storedPackets = systemStorages.get(nonSource.getId());
            if (storedPackets != null) {
                for (Packet p : storedPackets) {
                    nonSource.getStorage().offer(deepCopyPacket(p));
                }
            }
        }
        
        private void configurePacketForSystem(Packet packet, SourceNetworkSystem source) {
            packet.setNetworkSystem(source);
            packet.setState(PacketState.IN_NETWORK_SYSTEM);
            packet.setPosition(new Point2D.Double(
                source.getPosition().x + source.getWidth() / 2.0,
                source.getPosition().y + source.getTotalHeight() / 2.0
            ));
            packet.setCurrentWire(null);
            packet.setTargetPort(null);
            packet.setOriginPort(null);
            packet.setProgressOnWire(0.0);
            packet.setKnockedOffWire(false);
        }
    }
}
