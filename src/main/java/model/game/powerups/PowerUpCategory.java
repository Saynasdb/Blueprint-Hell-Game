package model.game.powerups;

/**
 * Categories for power-ups to help with UI organization and game balance
 */
public enum PowerUpCategory {
    DEFENSIVE("Defensive", "Protects against threats"),
    OFFENSIVE("Offensive", "Affects enemy systems"),
    UTILITY("Utility", "Improves network efficiency"),
    EMERGENCY("Emergency", "Crisis management"),
    ENHANCEMENT("Enhancement", "Boosts capabilities");
    
    private final String displayName;
    private final String description;
    
    PowerUpCategory(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }
    
    public String getDisplayName() { return displayName; }
    public String getDescription() { return description; }
}
