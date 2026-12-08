package utils;

public class Logger {
    
    public enum LogLevel {
        DEBUG(0),
        INFO(1), 
        WARN(2),
        ERROR(3),
        OFF(4);
        
        private final int value;
        
        LogLevel(int value) {
            this.value = value;
        }
        
        public int getValue() {
            return value;
        }
    }
    
    private static LogLevel currentLevel = LogLevel.INFO; // Default to INFO to reduce log spam
    
    /**
     * Set the current logging level
     */
    public static void setLogLevel(LogLevel level) {
        currentLevel = level;
    }
    
    /**
     * Get the current logging level
     */
    public static LogLevel getLogLevel() {
        return currentLevel;
    }
    
    /**
     * Log a debug message
     */
    public static void debug(String message) {
        log(LogLevel.DEBUG, message);
    }
    
    /**
     * Log an info message
     */
    public static void info(String message) {
        log(LogLevel.INFO, message);
    }
    
    /**
     * Log a warning message
     */
    public static void warn(String message) {
        log(LogLevel.WARN, message);
    }
    
    /**
     * Log an error message
     */
    public static void error(String message) {
        log(LogLevel.ERROR, message);
    }
    
    /**
     * Log an error message with exception
     */
    public static void error(String message, Throwable throwable) {
        if (shouldLog(LogLevel.ERROR)) {
            System.err.println("[ERROR] " + message);
            if (throwable != null) {
                throwable.printStackTrace();
            }
        }
    }
    
    /**
     * Internal logging method
     */
    private static void log(LogLevel level, String message) {
        if (shouldLog(level)) {
            String prefix = "[" + level.name() + "] ";
            if (level == LogLevel.ERROR) {
                System.err.println(prefix + message);
            } else {
                System.out.println(prefix + message);
            }
        }
    }
    
    /**
     * Check if we should log at this level
     */
    private static boolean shouldLog(LogLevel level) {
        return level.getValue() >= currentLevel.getValue();
    }
    
    /**
     * Enable debug mode (shows all log messages)
     */
    public static void enableDebugMode() {
        setLogLevel(LogLevel.DEBUG);
    }
    
    /**
     * Disable all logging
     */
    public static void disableLogging() {
        setLogLevel(LogLevel.OFF);
    }
}
