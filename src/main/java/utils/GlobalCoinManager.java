package utils;

/**
 * Global Coin Manager - Singleton pattern for persisting coins across levels and resets
 * Solves the "time travel" issue where coins should persist beyond level resets
 * 
 * Design Philosophy:
 * - Coins are earned by completing levels and delivering packets
 * - Coins should NOT reset when restarting a level or switching levels
 * - Coins are a persistent player progression metric
 * - Only explicit "new game" or "reset progress" should clear coins
 */
public class GlobalCoinManager {
    private static GlobalCoinManager instance;
    private int totalCoins;
    private int levelCoins; // Coins earned in current level (temporary until victory)
    private static final int STARTING_COINS = 15; // Enough for initial shopping
    
    
    private GlobalCoinManager() {
        this.totalCoins = STARTING_COINS;
        this.levelCoins = 0;
    }
    
    /**
     * Get the singleton instance
     */
    public static synchronized GlobalCoinManager getInstance() {
        if (instance == null) {
            instance = new GlobalCoinManager();
        }
        return instance;
    }
    
    /**
     * Get current total coin balance (permanent coins only)
     */
    public int getCoins() {
        return totalCoins;
    }
    
    /**
     * Get coins earned in current level (temporary until victory)
     */
    public int getLevelCoins() {
        return levelCoins;
    }
    
    /**
     * Get total coins including level coins (for display during gameplay)
     */
    public int getTotalWithLevelCoins() {
        return totalCoins + levelCoins;
    }
    
    /**
     * Add coins to permanent total (from purchases, external sources)
     */
    public void addCoins(int amount) {
        if (amount > 0) {
            totalCoins += amount;
            Logger.info("GlobalCoinManager: Added " + amount + " permanent coins. Total: " + totalCoins);
        }
    }
    
    /**
     * Add coins to current level (temporary until victory)
     */
    public void addLevelCoins(int amount) {
        if (amount > 0) {
            levelCoins += amount;
            Logger.info("GlobalCoinManager: Added " + amount + " level coins. Level total: " + levelCoins + 
                       ", Grand total: " + getTotalWithLevelCoins());
        }
    }
    
    /**
     * Spend coins (for shop purchases, power-ups, etc.)
     * Spends from permanent coins only (not level coins)
     * Returns true if purchase was successful, false if insufficient funds
     */
    public boolean spendCoins(int amount) {
        if (amount <= 0) {
            return false;
        }
        
        if (totalCoins >= amount) {
            totalCoins -= amount;
            Logger.info("GlobalCoinManager: Spent " + amount + " coins. Remaining: " + totalCoins);
            return true;
        } else {
            Logger.warn("GlobalCoinManager: Insufficient coins. Need: " + amount + ", Have: " + totalCoins);
            return false;
        }
    }
    
    /**
     * Check if player has enough coins for a purchase (permanent coins only)
     */
    public boolean canAfford(int amount) {
        return totalCoins >= amount;
    }
    
    /**
     * Start a new level - reset level coins to zero
     */
    public void startNewLevel() {
        levelCoins = 0;
        Logger.info("GlobalCoinManager: Started new level - level coins reset to 0");
    }
    
    /**
     * Complete level successfully - add level coins to permanent total
     */
    public void completeLevelSuccessfully() {
        if (levelCoins > 0) {
            totalCoins += levelCoins;
            Logger.info("GlobalCoinManager: Level completed! Added " + levelCoins + 
                       " level coins to permanent total. New total: " + totalCoins);
            levelCoins = 0;
        }
    }
    
    /**
     * Fail level - lose all level coins
     */
    public void failLevel() {
        if (levelCoins > 0) {
            Logger.info("GlobalCoinManager: Level failed! Lost " + levelCoins + " level coins");
            levelCoins = 0;
        }
    }
    
    /**
     * Set coins directly (for save/load functionality)
     */
    public void setCoins(int amount) {
        totalCoins = Math.max(0, amount);
        // Logger.info("GlobalCoinManager: Coins set to " + totalCoins);
    }
    
    // For snapshot display - these are ONLY for UI display during replay
    private int displayTotalCoins = -1;  // -1 means use real values
    private int displayLevelCoins = -1;
    
    /**
     * Set snapshot coin state for replay (DISPLAY ONLY)
     */
    public void setSnapshotDisplayState(int snapshotPermanentCoins, int snapshotLevelCoins) {
        this.displayTotalCoins = snapshotPermanentCoins;
        this.displayLevelCoins = snapshotLevelCoins;
        // Logger.debug("GlobalCoinManager: Set snapshot DISPLAY state - Permanent: " + snapshotPermanentCoins + ", Level: " + snapshotLevelCoins);
    }
    
    /**
     * Clear snapshot display state (exit snapshot mode)
     */
    public void clearSnapshotDisplayState() {
        this.displayTotalCoins = -1;
        this.displayLevelCoins = -1;
        Logger.debug("GlobalCoinManager: Cleared snapshot display state - showing real values");
    }
    
    /**
     * Check if currently showing snapshot display values
     */
    public boolean isShowingSnapshotDisplay() {
        return displayTotalCoins != -1;
    }
    
    /**
     * Get coins for UI display (may be snapshot values during replay)
     */
    public int getDisplayCoins() {
        return displayTotalCoins != -1 ? displayTotalCoins : totalCoins;
    }
    
    /**
     * Get level coins for UI display (may be snapshot values during replay)
     */
    public int getDisplayLevelCoins() {
        return displayLevelCoins != -1 ? displayLevelCoins : levelCoins;
    }
    
    /**
     * Get total with level coins for UI display (may be snapshot values during replay)
     */
    public int getDisplayTotalWithLevelCoins() {
        return getDisplayCoins() + getDisplayLevelCoins();
    }
    
    /**
     * Reset to starting coins (only for new game)
     */
    public void resetToStarting() {
        totalCoins = STARTING_COINS;
        levelCoins = 0;
        Logger.info("GlobalCoinManager: Reset to starting coins: " + STARTING_COINS);
    }
    
    /**
     * Complete reset (for debug/testing)
     */
    public void resetToZero() {
        totalCoins = 0;
        levelCoins = 0;
        Logger.info("GlobalCoinManager: Reset to zero coins");
    }
    
    /**
     * Get starting coin amount
     */
    public static int getStartingCoins() {
        return STARTING_COINS;
    }
    
    @Override
    public String toString() {
        return "GlobalCoinManager{totalCoins=" + totalCoins + ", levelCoins=" + levelCoins + 
               ", combined=" + getTotalWithLevelCoins() + "}";
    }
}
