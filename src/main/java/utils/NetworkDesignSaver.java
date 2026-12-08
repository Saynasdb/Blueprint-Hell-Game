package utils;

import java.io.*;
import java.util.*;
import java.awt.Point;
import com.google.gson.*;
import model.networks.*;
import model.physics.BendPoint;

/**
 * Phase 2: Save and Load functionality for network designs
 * Allows players to save their network configurations and load them later
 * Now supports level-based organization for saved designs
 */
public class NetworkDesignSaver {
    private static final String SAVE_DIRECTORY = "saved_designs/";
    private static final String LEVEL_DIRECTORY_PREFIX = "level_";
    private static final String FILE_EXTENSION = ".json";
    private static final Gson gson = new GsonBuilder()
            .setPrettyPrinting()
            .create();
    
    // Curve/bend point cost constants (should match NetworkController)
    private static final int BEND_POINT_COST = 1;
    
    static {
        // Create save directory if it doesn't exist
        File dir = new File(SAVE_DIRECTORY);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }
    
    /**
     * Create level directory if it doesn't exist
     */
    private static void ensureLevelDirectoryExists(int level) {
        File levelDir = new File(SAVE_DIRECTORY + LEVEL_DIRECTORY_PREFIX + level + "/");
        if (!levelDir.exists()) {
            levelDir.mkdirs();
        }
    }
    
    /**
     * Save a network design to a file for a specific level - Only saves wire configurations
     */
    public static boolean saveDesign(NetworkModel networkModel, String designName, int level) {
        try {
            Logger.debug("NetworkDesignSaver: Starting save for design: " + designName + " (Level " + level + ")");
            
            ensureLevelDirectoryExists(level);
            
            WireConfigurationData configData = new WireConfigurationData();
            configData.designName = designName;
            configData.level = level; // Add level information
            
            Logger.debug("NetworkDesignSaver: Extracting wire data...");
            configData.wires = extractWireData(networkModel.getWires());
            Logger.debug("NetworkDesignSaver: Extracted " + configData.wires.size() + " wires");
            
            configData.savedTimestamp = System.currentTimeMillis();
            
            String fileName = SAVE_DIRECTORY + LEVEL_DIRECTORY_PREFIX + level + "/" + sanitizeFileName(designName) + FILE_EXTENSION;
            Logger.debug("NetworkDesignSaver: Writing to file: " + fileName);
            
            try (FileWriter writer = new FileWriter(fileName)) {
                gson.toJson(configData, writer);
            }
            
            Logger.info("Wire configuration saved successfully: " + fileName);
            return true;
        } catch (Exception e) {
            Logger.error("Failed to save wire configuration: " + designName + " (Level " + level + ")", e);
            return false;
        }
    }
    
    /**
     * Save a network design to a file - Legacy method (saves to root directory)
     * @deprecated Use saveDesign(NetworkModel, String, int) for level-specific saves
     */
    @Deprecated
    public static boolean saveDesign(NetworkModel networkModel, String designName) {
        try {
            Logger.debug("NetworkDesignSaver: Starting legacy save for design: " + designName);
            
            WireConfigurationData configData = new WireConfigurationData();
            configData.designName = designName;
            configData.level = -1; // Mark as legacy save
            
            Logger.debug("NetworkDesignSaver: Extracting wire data...");
            configData.wires = extractWireData(networkModel.getWires());
            Logger.debug("NetworkDesignSaver: Extracted " + configData.wires.size() + " wires");
            
            configData.savedTimestamp = System.currentTimeMillis();
            
            String fileName = SAVE_DIRECTORY + sanitizeFileName(designName) + FILE_EXTENSION;
            Logger.debug("NetworkDesignSaver: Writing to file: " + fileName);
            
            try (FileWriter writer = new FileWriter(fileName)) {
                gson.toJson(configData, writer);
            }
            
            Logger.info("Wire configuration saved successfully: " + fileName);
            return true;
        } catch (Exception e) {
            Logger.error("Failed to save wire configuration: " + designName, e);
            return false;
        }
    }
    
    /**
     * Load a wire configuration from a file for a specific level
     */
    public static boolean loadDesign(NetworkModel networkModel, String designName, int level) {
        try {
            Logger.info("NetworkDesignSaver: Starting load operation for design: " + designName + " (Level " + level + ")");
            
            String fileName = SAVE_DIRECTORY + LEVEL_DIRECTORY_PREFIX + level + "/" + sanitizeFileName(designName) + FILE_EXTENSION;
            File file = new File(fileName);
            
            Logger.debug("NetworkDesignSaver: Looking for file: " + fileName);
            
            if (!file.exists()) {
                Logger.warn("Design file not found: " + fileName);
                return false;
            }
            
            Logger.debug("NetworkDesignSaver: File found, size: " + file.length() + " bytes");
            
            WireConfigurationData configData;
            try (FileReader reader = new FileReader(fileName)) {
                Logger.debug("NetworkDesignSaver: Reading JSON data...");
                configData = gson.fromJson(reader, WireConfigurationData.class);
                Logger.debug("NetworkDesignSaver: JSON parsing completed");
            }
            
            if (configData == null) {
                Logger.error("NetworkDesignSaver: Configuration data is null after parsing");
                return false;
            }
            
            // Validate level compatibility
            if (configData.level != -1 && configData.level != level) {
                Logger.warn("NetworkDesignSaver: Level mismatch - Expected: " + level + ", Found: " + configData.level);
                return false;
            }
            
            Logger.info("NetworkDesignSaver: Loaded wire configuration - Name: " + configData.designName + 
                       ", Level: " + configData.level + ", Wires: " + (configData.wires != null ? configData.wires.size() : "null"));
            
            return loadConfigurationData(networkModel, configData);
        } catch (Exception e) {
            Logger.error("Failed to load wire configuration: " + designName + " (Level " + level + ")", e);
            return false;
        }
    }
    
    /**
     * Load a wire configuration from a file - Legacy method (loads from root directory)
     * @deprecated Use loadDesign(NetworkModel, String, int) for level-specific loads
     */
    @Deprecated
    public static boolean loadDesign(NetworkModel networkModel, String designName) {
        try {
            Logger.info("NetworkDesignSaver: Starting legacy load operation for design: " + designName);
            
            String fileName = SAVE_DIRECTORY + sanitizeFileName(designName) + FILE_EXTENSION;
            File file = new File(fileName);
            
            Logger.debug("NetworkDesignSaver: Looking for file: " + fileName);
            
            if (!file.exists()) {
                Logger.warn("Design file not found: " + fileName);
                return false;
            }
            
            Logger.debug("NetworkDesignSaver: File found, size: " + file.length() + " bytes");
            
            WireConfigurationData configData;
            try (FileReader reader = new FileReader(fileName)) {
                Logger.debug("NetworkDesignSaver: Reading JSON data...");
                configData = gson.fromJson(reader, WireConfigurationData.class);
                Logger.debug("NetworkDesignSaver: JSON parsing completed");
            }
            
            if (configData == null) {
                Logger.error("NetworkDesignSaver: Configuration data is null after parsing");
                return false;
            }
            
            Logger.info("NetworkDesignSaver: Loaded legacy wire configuration - Name: " + configData.designName + 
                       ", Wires: " + (configData.wires != null ? configData.wires.size() : "null"));
            
            return loadConfigurationData(networkModel, configData);
        } catch (Exception e) {
            Logger.error("Failed to load wire configuration: " + designName, e);
            return false;
        }
    }
    
    /**
     * Common method to load configuration data
     */
    private static boolean loadConfigurationData(NetworkModel networkModel, WireConfigurationData configData) {
        try {
            // Step 1: Clear all existing wires first and refund curve costs
            Logger.debug("NetworkDesignSaver: Step 1 - Clearing existing wires...");
            int oldWireCount = networkModel.getWires().size();
            int totalCurvesRefunded = 0;
            
            // Clear wires from the model and refund curve costs
            List<Wire> wiresToRemove = new ArrayList<>(networkModel.getWires());
            for (Wire wire : wiresToRemove) {
                // Count curves in this wire and refund their costs
                int curvesInWire = wire.getCurveCount();
                if (curvesInWire > 0) {
                    int refundAmount = curvesInWire * BEND_POINT_COST;
                    GlobalCoinManager.getInstance().addCoins(refundAmount);
                    totalCurvesRefunded += curvesInWire;
                    Logger.debug("NetworkDesignSaver: Refunded " + refundAmount + 
                               " coins for " + curvesInWire + " curves in removed wire");
                }
                networkModel.removeWire(wire);
            }
            
            if (totalCurvesRefunded > 0) {
                Logger.info("NetworkDesignSaver: Refunded " + (totalCurvesRefunded * BEND_POINT_COST) + 
                           " coins for " + totalCurvesRefunded + " curves from " + oldWireCount + " removed wires");
            }
            Logger.info("NetworkDesignSaver: Step 1 COMPLETE - Removed " + oldWireCount + " wires");
            
            // Step 2: Reset all systems to their default state
            Logger.debug("NetworkDesignSaver: Step 2 - Resetting all systems to default state...");
            List<NetworkSystem> systems = networkModel.getSystems();
            for (NetworkSystem system : systems) {
                system.resetToDefault();
            }
            Logger.info("NetworkDesignSaver: Step 2 COMPLETE - Reset " + systems.size() + " systems");
            
            // Step 3: Restore wire configuration
            Logger.debug("NetworkDesignSaver: Step 3 - Restoring wire configuration...");
            restoreWireData(networkModel, configData.wires);
            int restoredWires = networkModel.getWires().size();
            Logger.info("NetworkDesignSaver: Step 3 COMPLETE - Restored " + restoredWires + " wires " +
                       "(expected: " + (configData.wires != null ? configData.wires.size() : 0) + ")");
            
            // CRITICAL: Clear any existing initial wire state since we just loaded a new design
            // This ensures that when the user clicks Execute, it will store the CURRENT state
            // (including any modifications made after loading) as the initial state, not the loaded state
            Logger.debug("NetworkDesignSaver: Step 4 - Clearing initial wire state to allow proper modification tracking");
            networkModel.clearInitialWireState();
            Logger.info("NetworkDesignSaver: Step 4 COMPLETE - Initial wire state cleared");
            
            Logger.info("NetworkDesignSaver: Wire configuration loaded successfully - Final wire count: " + networkModel.getWires().size());
            return true;
        } catch (Exception e) {
            Logger.error("Failed to load configuration data", e);
            return false;
        }
    }
    
    /**
     * Get list of saved design names for a specific level
     */
    public static List<String> getSavedDesigns(int level) {
        File levelDir = new File(SAVE_DIRECTORY + LEVEL_DIRECTORY_PREFIX + level + "/");
        List<String> designs = new ArrayList<>();
        
        if (levelDir.exists() && levelDir.isDirectory()) {
            File[] files = levelDir.listFiles((d, name) -> name.endsWith(FILE_EXTENSION));
            if (files != null) {
                for (File file : files) {
                    String name = file.getName();
                    name = name.substring(0, name.length() - FILE_EXTENSION.length());
                    designs.add(name);
                }
            }
        }
        
        return designs;
    }
    
    /**
     * Get list of saved design names (legacy - from root directory)
     * @deprecated Use getSavedDesigns(int) for level-specific designs
     */
    @Deprecated
    public static List<String> getSavedDesigns() {
        File dir = new File(SAVE_DIRECTORY);
        List<String> designs = new ArrayList<>();
        
        if (dir.exists() && dir.isDirectory()) {
            File[] files = dir.listFiles((d, name) -> name.endsWith(FILE_EXTENSION));
            if (files != null) {
                for (File file : files) {
                    String name = file.getName();
                    name = name.substring(0, name.length() - FILE_EXTENSION.length());
                    designs.add(name);
                }
            }
        }
        
        return designs;
    }
    
    /**
     * Get all available levels that have saved designs
     */
    public static List<Integer> getAvailableLevels() {
        File saveDir = new File(SAVE_DIRECTORY);
        List<Integer> levels = new ArrayList<>();
        
        if (saveDir.exists() && saveDir.isDirectory()) {
            File[] levelDirs = saveDir.listFiles((d, name) -> name.startsWith(LEVEL_DIRECTORY_PREFIX));
            if (levelDirs != null) {
                for (File levelDir : levelDirs) {
                    if (levelDir.isDirectory()) {
                        try {
                            String levelStr = levelDir.getName().substring(LEVEL_DIRECTORY_PREFIX.length());
                            int level = Integer.parseInt(levelStr);
                            
                            // Only include levels that have saved designs
                            if (getSavedDesigns(level).size() > 0) {
                                levels.add(level);
                            }
                        } catch (NumberFormatException e) {
                            Logger.warn("Invalid level directory name: " + levelDir.getName());
                        }
                    }
                }
            }
        }
        
        Collections.sort(levels);
        return levels;
    }
    
    
    /**
     * Delete a saved design for a specific level
     */
    public static boolean deleteDesign(String designName, int level) {
        try {
            String fileName = SAVE_DIRECTORY + LEVEL_DIRECTORY_PREFIX + level + "/" + sanitizeFileName(designName) + FILE_EXTENSION;
            File file = new File(fileName);
            boolean deleted = file.delete();
            
            if (deleted) {
                Logger.info("Design deleted: " + fileName);
            } else {
                Logger.warn("Failed to delete design: " + fileName);
            }
            
            return deleted;
        } catch (Exception e) {
            Logger.error("Error deleting design: " + designName + " (Level " + level + ")", e);
            return false;
        }
    }
    
    /**
     * Delete a saved design (legacy - from root directory)
     * @deprecated Use deleteDesign(String, int) for level-specific designs
     */
    @Deprecated
    public static boolean deleteDesign(String designName) {
        try {
            String fileName = SAVE_DIRECTORY + sanitizeFileName(designName) + FILE_EXTENSION;
            File file = new File(fileName);
            boolean deleted = file.delete();
            
            if (deleted) {
                Logger.info("Legacy design deleted: " + fileName);
            } else {
                Logger.warn("Failed to delete legacy design: " + fileName);
            }
            
            return deleted;
        } catch (Exception e) {
            Logger.error("Error deleting legacy design: " + designName, e);
            return false;
        }
    }
    
    private static String sanitizeFileName(String fileName) {
        return fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
    
    private static List<WireData> extractWireData(List<Wire> wires) {
        List<WireData> wireDataList = new ArrayList<>();
        
        if (wires == null) {
            Logger.warn("NetworkDesignSaver: Wires list is null");
            return wireDataList;
        }
        
        Logger.debug("NetworkDesignSaver: Processing " + wires.size() + " wires");
        
        for (Wire wire : wires) {
            if (wire == null) {
                Logger.warn("NetworkDesignSaver: Null wire found, skipping");
                continue;
            }
            WireData data = new WireData();
            NetworkSystem sourceSystem = wire.getSourcePort().getNetworkSystem();
            NetworkSystem destSystem = wire.getDestinationPort().getNetworkSystem();
            
            data.sourceSystemType = sourceSystem.getClass().getSimpleName();
            data.sourceSystemPosition = new Point(sourceSystem.getPosition().x, sourceSystem.getPosition().y);
            data.sourcePortIndex = getPortIndex(wire.getSourcePort());
            
            data.destSystemType = destSystem.getClass().getSimpleName();
            data.destSystemPosition = new Point(destSystem.getPosition().x, destSystem.getPosition().y);
            data.destPortIndex = getPortIndex(wire.getDestinationPort());
            
            data.color = String.format("#%06X", wire.getColor().getRGB() & 0xFFFFFF);
            
            // Extract bend points
            data.bendPoints = new ArrayList<>();
            for (BendPoint bend : wire.getCurves()) {
                BendPointData bendData = new BendPointData();
                bendData.x = bend.getPosition().x;
                bendData.y = bend.getPosition().y;
                bendData.maxRadius = bend.getMaxRadius();
                data.bendPoints.add(bendData);
            }
            
            wireDataList.add(data);
        }
        
        return wireDataList;
    }
    
    private static int getPortIndex(Port port) {
        NetworkSystem system = port.getNetworkSystem();
        if (port.getIoType() == IOType.INPUT) {
            return system.getInputPorts().indexOf(port);
        } else {
            return system.getOutputPorts().indexOf(port);
        }
    }
    
    
    private static void restoreWireData(NetworkModel networkModel, List<WireData> wiresData) {
        Logger.debug("NetworkDesignSaver: restoreWireData called with " + 
                    (wiresData != null ? wiresData.size() : "null") + " wires");
        
        if (wiresData == null || wiresData.isEmpty()) {
            Logger.warn("NetworkDesignSaver: No wire data to restore");
            return;
        }
        
        // First, count total curves needed and check if player can afford them
        int totalCurvesNeeded = 0;
        for (WireData data : wiresData) {
            if (data.bendPoints != null) {
                totalCurvesNeeded += data.bendPoints.size();
            }
        }
        
        int totalCurveCost = totalCurvesNeeded * BEND_POINT_COST;
        int currentCoins = GlobalCoinManager.getInstance().getCoins();
        
        if (totalCurvesNeeded > 0) {
            if (currentCoins < totalCurveCost) {
                Logger.warn("NetworkDesignSaver: Not enough coins to load design with " + totalCurvesNeeded + 
                           " curves. Required: " + totalCurveCost + ", Available: " + currentCoins);
                // We could either fail the load or load without curves - let's ask the user
                throw new RuntimeException("Insufficient coins for design curves. Need " + totalCurveCost + 
                                         " coins for " + totalCurvesNeeded + " curves, but only have " + currentCoins);
            }
            
            Logger.info("NetworkDesignSaver: Loading design with " + totalCurvesNeeded + 
                       " curves will cost " + totalCurveCost + " coins");
        }
        
        List<NetworkSystem> systems = networkModel.getSystems();
        Logger.debug("NetworkDesignSaver: Available systems for wire restoration: " + systems.size());
        
        int restoredCount = 0;
        for (int i = 0; i < wiresData.size(); i++) {
            WireData data = wiresData.get(i);
            Logger.debug("NetworkDesignSaver: Restoring wire " + (i+1) + "/" + wiresData.size() + 
                        " - Source: " + data.sourceSystemType + " at " + data.sourceSystemPosition + " Port: " + data.sourcePortIndex + 
                        " -> Dest: " + data.destSystemType + " at " + data.destSystemPosition + " Port: " + data.destPortIndex);
            try {
                NetworkSystem sourceSystem = findSystemByTypeAndPosition(systems, data.sourceSystemType, data.sourceSystemPosition);
                NetworkSystem destSystem = findSystemByTypeAndPosition(systems, data.destSystemType, data.destSystemPosition);
                
                Logger.debug("NetworkDesignSaver: Found systems - Source: " + (sourceSystem != null) + 
                           ", Dest: " + (destSystem != null));
                
                if (sourceSystem != null && destSystem != null) {
                    Port sourcePort = getPortByIndex(sourceSystem, data.sourcePortIndex, IOType.OUTPUT);
                    Port destPort = getPortByIndex(destSystem, data.destPortIndex, IOType.INPUT);
                    
                    Logger.debug("NetworkDesignSaver: Found ports - Source: " + (sourcePort != null) + 
                               ", Dest: " + (destPort != null));
                    
                    if (sourcePort != null && destPort != null) {
                        // Validate connection before creating wire
                        if (!isValidWireConnection(sourcePort, destPort)) {
                            Logger.warn("NetworkDesignSaver: Invalid connection in saved design - " + 
                                       getWireConnectionErrorMessage(sourcePort, destPort));
                            continue; // Skip this invalid wire
                        }
                        
                        Wire wire = new Wire(sourcePort, destPort, java.awt.Color.decode(data.color));
                        
                        // Restore bend points and charge for each curve
                        if (data.bendPoints != null && !data.bendPoints.isEmpty()) {
                            Logger.debug("NetworkDesignSaver: Restoring " + data.bendPoints.size() + " bend points");
                            for (BendPointData bendData : data.bendPoints) {
                                Point position = new Point((int)bendData.x, (int)bendData.y);
                                wire.addCurve(position, bendData.maxRadius);
                                
                                // Charge coin for this curve
                                GlobalCoinManager.getInstance().spendCoins(BEND_POINT_COST);
                                Logger.debug("NetworkDesignSaver: Charged " + BEND_POINT_COST + 
                                           " coin for curve. Remaining: " + GlobalCoinManager.getInstance().getCoins());
                            }
                        }
                        
                        networkModel.addWire(wire);
                        restoredCount++;
                        Logger.debug("NetworkDesignSaver: Successfully restored wire " + restoredCount);
                    } else {
                        Logger.warn("NetworkDesignSaver: Failed to find ports for wire - Source port: " + 
                                   data.sourcePortIndex + ", Dest port: " + data.destPortIndex);
                    }
                } else {
                    Logger.warn("NetworkDesignSaver: Failed to find systems for wire - Source: " + 
                               data.sourceSystemType + " at " + data.sourceSystemPosition + ", Dest: " + 
                               data.destSystemType + " at " + data.destSystemPosition);
                }
            } catch (Exception e) {
                Logger.error("NetworkDesignSaver: Failed to restore wire " + (i+1), e);
            }
        }
        
        Logger.info("NetworkDesignSaver: Restored " + restoredCount + " out of " + wiresData.size() + " wires");
    }
    
    private static NetworkSystem findSystemByTypeAndPosition(List<NetworkSystem> systems, String type, Point position) {
        return systems.stream()
                .filter(s -> s.getClass().getSimpleName().equals(type) && 
                           s.getPosition().x == position.x && 
                           s.getPosition().y == position.y)
                .findFirst()
                .orElse(null);
    }
    
    private static Port getPortByIndex(NetworkSystem system, int index, IOType ioType) {
        List<Port> ports = (ioType == IOType.INPUT) ? system.getInputPorts() : system.getOutputPorts();
        return (index >= 0 && index < ports.size()) ? ports.get(index) : null;
    }
    
    // Data classes for JSON serialization
    private static class WireConfigurationData {
        String designName;
        int level = -1; // -1 indicates legacy save (no level specified)
        List<WireData> wires;
        long savedTimestamp;
    }
    
    
    private static class WireData {
        String sourceSystemType;
        Point sourceSystemPosition;
        int sourcePortIndex;
        String destSystemType;
        Point destSystemPosition;
        int destPortIndex;
        String color;
        List<BendPointData> bendPoints;
    }
    
    
    
    private static class BendPointData {
        double x;
        double y;
        double maxRadius;
    }
    
    /**
     * Validate wire connection between two ports (same logic as NetworkController)
     */
    private static boolean isValidWireConnection(Port port1, Port port2) {
        if (port1 == null || port2 == null) return false;
        if (port1.getNetworkSystem() == port2.getNetworkSystem()) return false;
        if (port1.isConnected() || port2.isConnected()) return false;
        boolean validIo = (port1.getIoType() == IOType.OUTPUT && port2.getIoType() == IOType.INPUT) ||
                (port1.getIoType() == IOType.INPUT && port2.getIoType() == IOType.OUTPUT);
        if (!validIo) return false;
        return port1.getShape() == port2.getShape(); // Must match shapes
    }
    
    /**
     * Get detailed error message for invalid wire connection attempts
     */
    private static String getWireConnectionErrorMessage(Port port1, Port port2) {
        if (port1 == null || port2 == null) {
            return "One or both ports are null";
        }
        if (port1.getNetworkSystem() == port2.getNetworkSystem()) {
            return "Cannot connect ports on the same system (port cannot connect to itself)";
        }
        if (port1.isConnected() || port2.isConnected()) {
            return "One or both ports are already connected";
        }
        boolean validIo = (port1.getIoType() == IOType.OUTPUT && port2.getIoType() == IOType.INPUT) ||
                (port1.getIoType() == IOType.INPUT && port2.getIoType() == IOType.OUTPUT);
        if (!validIo) {
            return "Invalid port types - must connect INPUT to OUTPUT (got " + 
                   port1.getIoType() + " to " + port2.getIoType() + ")";
        }
        if (port1.getShape() != port2.getShape()) {
            return "Port shapes must match (got " + port1.getShape() + " to " + port2.getShape() + ")";
        }
        return "Unknown connection error";
    }
}
