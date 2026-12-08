package model.game;

import utils.Logger;

import javax.swing.SwingUtilities;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manages the high-precision game loop and timing.
 * Extracted from GameModel to follow Single Responsibility Principle.
 */
public class GameLoopManager {
    // High-precision game loop timing constants
    public static final int TARGET_FPS = 60;
    public static final long TARGET_FRAME_TIME_NANOS = 1_000_000_000L / TARGET_FPS; // ~16.67ms in nanos
    
    // Game loop control
    private Thread gameLoopThread;
    private final AtomicBoolean gameLoopRunning = new AtomicBoolean(false);
    private volatile long lastFrameTimeNanos = 0;
    
    // Game update callback
    private GameUpdateCallback gameUpdateCallback;
    
    // UI callbacks
    private Runnable repaintCallback;
    private Runnable updateStatsCallback;
    
    /**
     * Interface for game update logic
     */
    public interface GameUpdateCallback {
        void updateGameFrame(double deltaTimeSeconds);
        boolean shouldContinueLoop();
        boolean isGameLoopPaused();
    }
    
    public GameLoopManager() {
        // Initialize with default values
    }
    
    /**
     * Start the high-precision game loop
     */
    public void startGameLoop() {
        if (gameLoopRunning.get()) {
            Logger.warn("GameLoopManager: Game loop already running");
            return;
        }
        
        if (gameUpdateCallback == null) {
            Logger.error("GameLoopManager: Cannot start game loop - no update callback set");
            return;
        }
        
        gameLoopRunning.set(true);
        lastFrameTimeNanos = System.nanoTime();
        
        gameLoopThread = new Thread(this::runGameLoop, "GameLoop");
        gameLoopThread.setDaemon(true);
        gameLoopThread.start();
        
        Logger.info("GameLoopManager: Started high-precision game loop at " + TARGET_FPS + " FPS");
    }
    
    /**
     * Stop the game loop
     */
    public void stopGameLoop() {
        gameLoopRunning.set(false);
        
        if (gameLoopThread != null && gameLoopThread.isAlive()) {
            try {
                gameLoopThread.interrupt();
                gameLoopThread.join(1000); // Wait up to 1 second for clean shutdown
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                Logger.warn("GameLoopManager: Interrupted while stopping game loop");
            }
        }
        
        Logger.info("GameLoopManager: Game loop stopped");
    }
    
    /**
     * Main game loop execution
     */
    private void runGameLoop() {
        Logger.info("GameLoopManager: Game loop thread started");
        
        while (gameLoopRunning.get() && !Thread.currentThread().isInterrupted()) {
            try {
                executeGameFrame();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                Logger.error("GameLoopManager: Error in game loop", e);
                // Continue running despite errors
            }
        }
        
        Logger.info("GameLoopManager: Game loop thread stopped");
    }
    
    /**
     * Execute a single game frame
     */
    private void executeGameFrame() throws InterruptedException {
        long currentTimeNanos = System.nanoTime();
        long deltaTimeNanos = currentTimeNanos - lastFrameTimeNanos;
        lastFrameTimeNanos = currentTimeNanos;
        
        // Convert to seconds for game logic
        double deltaTimeSeconds = deltaTimeNanos / 1_000_000_000.0;
        
        // Update game state if not paused
        if (gameUpdateCallback.shouldContinueLoop() && !gameUpdateCallback.isGameLoopPaused()) {
            gameUpdateCallback.updateGameFrame(deltaTimeSeconds);
            
            // Update UI on EDT
            SwingUtilities.invokeLater(this::triggerUICallbacks);
        }
        
        // Frame rate limiting
        performFrameRateLimiting(currentTimeNanos);
    }
    
    /**
     * Limit frame rate to target FPS
     */
    private void performFrameRateLimiting(long frameStartTimeNanos) throws InterruptedException {
        long frameEndTimeNanos = System.nanoTime();
        long frameProcessingTimeNanos = frameEndTimeNanos - frameStartTimeNanos;
        long sleepTimeNanos = TARGET_FRAME_TIME_NANOS - frameProcessingTimeNanos;
        
        if (sleepTimeNanos > 0) {
            // Convert to milliseconds and nanoseconds for Thread.sleep
            long sleepMillis = sleepTimeNanos / 1_000_000;
            int sleepNanos = (int) (sleepTimeNanos % 1_000_000);
            Thread.sleep(sleepMillis, sleepNanos);
        } else if (sleepTimeNanos < -TARGET_FRAME_TIME_NANOS * 3) {
            // Only log if we're significantly behind (3+ frames) to reduce spam
            Logger.warn("GameLoopManager: Frame time significantly exceeded target - Processing time: " + 
                      (frameProcessingTimeNanos / 1_000_000.0) + "ms, Target: " + 
                      (TARGET_FRAME_TIME_NANOS / 1_000_000.0) + "ms");
        }
    }
    
    /**
     * Trigger UI update callbacks
     */
    private void triggerUICallbacks() {
        if (repaintCallback != null) repaintCallback.run();
        if (updateStatsCallback != null) updateStatsCallback.run();
    }
    
    /**
     * Check if the game loop is currently running
     */
    public boolean isGameLoopRunning() {
        return gameLoopRunning.get();
    }
    
    /**
     * Get the current frame time in nanoseconds
     */
    public long getLastFrameTimeNanos() {
        return lastFrameTimeNanos;
    }
    
    /**
     * Reset frame timing for smooth resume after pause
     */
    public void resetFrameTiming() {
        lastFrameTimeNanos = System.nanoTime();
        // Removed debug log to reduce spam
    }
    
    /**
     * Validate and display timing configuration
     */
    public void validateTimingConfiguration() {
        Logger.info("=== GameLoopManager Configuration ===");
        Logger.info("TARGET_FPS: " + TARGET_FPS);
        Logger.info("TARGET_FRAME_TIME_NANOS: " + TARGET_FRAME_TIME_NANOS + 
                   " (" + (TARGET_FRAME_TIME_NANOS / 1_000_000.0) + "ms)");
        Logger.info("Expected frame time: " + (1000.0/TARGET_FPS) + "ms");
        Logger.info("Game loop thread: " + (gameLoopRunning.get() ? "RUNNING" : "STOPPED"));
        Logger.info("Thread state: " + (gameLoopThread != null ? gameLoopThread.getState() : "NULL"));
        Logger.info("=====================================");
    }
    
    /**
     * Get timing statistics
     */
    public TimingStats getTimingStats() {
        return new TimingStats(
            TARGET_FPS,
            TARGET_FRAME_TIME_NANOS / 1_000_000.0, // Convert to milliseconds
            1000.0 / TARGET_FPS,
            gameLoopRunning.get(),
            gameLoopThread != null ? gameLoopThread.getState().toString() : "NULL"
        );
    }
    
    /**
     * Calculate expected total frames for a given duration
     */
    public int calculateExpectedFrames(double durationSeconds) {
        return (int) Math.ceil(durationSeconds * TARGET_FPS);
    }
    
    /**
     * Calculate duration for a given number of frames
     */
    public double calculateDuration(int frames) {
        return (double) frames / TARGET_FPS;
    }
    
    /**
     * Check if frame timing is healthy
     */
    public boolean isFrameTimingHealthy() {
        // Consider timing healthy if we're not falling too far behind
        long currentTime = System.nanoTime();
        long timeSinceLastFrame = currentTime - lastFrameTimeNanos;
        return timeSinceLastFrame <= TARGET_FRAME_TIME_NANOS * 2; // Allow up to 2x target time
    }
    
    // Callback setters
    public void setGameUpdateCallback(GameUpdateCallback callback) {
        this.gameUpdateCallback = callback;
    }
    
    public void setRepaintCallback(Runnable callback) {
        this.repaintCallback = callback;
    }
    
    public void setUpdateStatsCallback(Runnable callback) {
        this.updateStatsCallback = callback;
    }
    
    /**
     * Cleanup resources
     */
    public void shutdown() {
        stopGameLoop();
        gameUpdateCallback = null;
        repaintCallback = null;
        updateStatsCallback = null;
        Logger.info("GameLoopManager: Shutdown complete");
    }
    
    /**
     * Immutable timing statistics
     */
    public static class TimingStats {
        private final int targetFps;
        private final double targetFrameTimeMs;
        private final double expectedFrameTimeMs;
        private final boolean isRunning;
        private final String threadState;
        
        public TimingStats(int targetFps, double targetFrameTimeMs, double expectedFrameTimeMs, 
                          boolean isRunning, String threadState) {
            this.targetFps = targetFps;
            this.targetFrameTimeMs = targetFrameTimeMs;
            this.expectedFrameTimeMs = expectedFrameTimeMs;
            this.isRunning = isRunning;
            this.threadState = threadState;
        }
        
        public int getTargetFps() { return targetFps; }
        public double getTargetFrameTimeMs() { return targetFrameTimeMs; }
        public double getExpectedFrameTimeMs() { return expectedFrameTimeMs; }
        public boolean isRunning() { return isRunning; }
        public String getThreadState() { return threadState; }
        
        @Override
        public String toString() {
            return String.format("TimingStats{fps=%d, frameTime=%.2fms, expected=%.2fms, running=%s, thread=%s}",
                    targetFps, targetFrameTimeMs, expectedFrameTimeMs, isRunning, threadState);
        }
    }
}
