package utils;

import model.networks.NetworkModel;
import java.util.List;

/**
 * Utility class for managing level-based network design saves and loads
 * Provides convenience methods for level-specific design management
 */
public class LevelBasedDesignManager {
    
    /**
     * Save a design for the current level
     */
    public static boolean saveForLevel(NetworkModel networkModel, String designName, int currentLevel) {
        return NetworkDesignSaver.saveDesign(networkModel, designName, currentLevel);
    }
    
    /**
     * Load a design for the current level
     */
    public static boolean loadForLevel(NetworkModel networkModel, String designName, int currentLevel) {
        return NetworkDesignSaver.loadDesign(networkModel, designName, currentLevel);
    }
    
    /**
     * Get all saved designs for the current level
     */
    public static List<String> getDesignsForLevel(int currentLevel) {
        return NetworkDesignSaver.getSavedDesigns(currentLevel);
    }
    
    /**
     * Delete a design for the current level
     */
    public static boolean deleteForLevel(String designName, int currentLevel) {
        return NetworkDesignSaver.deleteDesign(designName, currentLevel);
    }
    
    /**
     * Check if a design exists for the current level
     */
    public static boolean designExistsForLevel(String designName, int currentLevel) {
        return getDesignsForLevel(currentLevel).contains(designName);
    }
    
    /**
     * Get all levels that have saved designs
     */
    public static List<Integer> getLevelsWithDesigns() {
        return NetworkDesignSaver.getAvailableLevels();
    }
    
    /**
     * Get count of designs for a specific level
     */
    public static int getDesignCountForLevel(int level) {
        return NetworkDesignSaver.getSavedDesigns(level).size();
    }
    
    /**
     * Check if a level has any saved designs
     */
    public static boolean levelHasDesigns(int level) {
        return getDesignCountForLevel(level) > 0;
    }
}



