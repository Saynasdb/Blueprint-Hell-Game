package view.frames;
import utils.Logger;

import controller.NetworkController;
import model.networks.Port;
import model.networks.SabotageNetworkSystem;
import model.networks.SourceNetworkSystem;
import model.networks.SpyNetworkSystem;
import model.networks.VPNNetworkSystem;
import model.networks.Wire;
import model.game.GameModel;
import model.networks.*;
import model.packets.Packet;
import model.packets.PacketAndPortShape;
import model.packets.PacketState;
import model.physics.BendPoint;
import model.physics.ImpactWave;
import utils.SoundManager;
import utils.GlobalCoinManager;
import view.dialogs.GameOverDialog;
import view.dialogs.VictoryDialog;

import java.awt.geom.Point2D;
import java.awt.geom.Path2D;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

public class NetworkPanel extends JPanel {
    private GameModel gameModel;
    private NetworkController controller;
    private transient Port firstPortForWire = null;
    private transient Point currentMouseForWire = null;
    private transient Color temporaryWireColor = Color.gray;

    private JLabel statsLabel;
    private JProgressBar wireUsageBar;
    private JLabel wireLimitLabel;
    private JLabel coinsLabel;
    private JSlider timeSlider;
    private JButton stepBackButton;
    private JButton stepForwardButton;
    private JButton executeButton;
    private JButton tryAgainButton;
    private JLabel timeStepLabel;
    
    // Coin notification system
    private String lastCoinNotification = "";
    private long lastCoinNotificationTime = 0;
    private static final long COIN_NOTIFICATION_DURATION = 2000; // 2 seconds
    
    // Level coin tracking
    private int coinsAtLevelStart = 0;
    private boolean levelStartCoinsRecorded = false;
    
    // UI visual constants
    private static final Color BACKGROUND_COLOR = new Color(20, 25, 30);
    private static final Color GRID_COLOR = new Color(40, 45, 50);
    private static final int GRID_SIZE = 25;
    private static final int ERROR_MESSAGE_X = 50;
    private static final int ERROR_MESSAGE_Y = 50;
    
    // Game threshold constants
    private static final double HIGH_PACKET_LOSS_THRESHOLD = 40.0;
    private static final double MEDIUM_PACKET_LOSS_THRESHOLD = 25.0;
    private static final double HIGH_WIRE_USAGE_THRESHOLD = 90.0;
    private static final double MEDIUM_WIRE_USAGE_THRESHOLD = 75.0;
    
    private JLabel levelDurationInfoLabel;
    private boolean isSliderBeingAdjusted = false;
    

    public NetworkPanel(GameModel model) {
        this.gameModel = model;
        this.setLayout(new BorderLayout());        this.setBackground(BACKGROUND_COLOR);

        initializeHud();
        this.setFocusable(true);
        this.requestFocusInWindow();
    }

    public void setController(NetworkController controller) {
        this.controller = controller;
        this.addMouseListener(controller);
        this.addMouseMotionListener(controller);
        this.addKeyListener(controller);
        executeButton.addActionListener(e -> {
            controller.toggleExecutionAction();
            this.requestFocusInWindow();
        });
        tryAgainButton.addActionListener(e -> {
            controller.restartLevel();
            this.requestFocusInWindow();
        });
        stepBackButton.addActionListener(e -> {
            gameModel.timeStepBackward();
            updateStatsDisplay();
            this.requestFocusInWindow();
        });
        stepForwardButton.addActionListener(e -> {
            gameModel.timeStepForward();
            updateStatsDisplay();
            this.requestFocusInWindow();
        });
    }


    private void initializeHud() {
        statsLabel = new JLabel("Packets: D 0 | L 0 | A 0", SwingConstants.CENTER);
        coinsLabel = new JLabel("Coins: 0", SwingConstants.CENTER);
        wireUsageBar = new JProgressBar(0, 100);
        wireUsageBar.setStringPainted(true);
        wireUsageBar.setString("Wire Usage: 0%");
        wireUsageBar.setForeground(new Color(100, 255, 100));
        wireLimitLabel = new JLabel("Limit: 1000.0", SwingConstants.LEFT);
        timeStepLabel = new JLabel("Time: 0.0s / 0.0s", SwingConstants.CENTER);
        levelDurationInfoLabel = new JLabel("Level Duration: 0.0s");
        levelDurationInfoLabel.setFont(new Font("SansSerif", Font.PLAIN, 20));
        levelDurationInfoLabel.setForeground(Color.black);

        timeSlider = new JSlider(0, 100, 0);        timeSlider.addChangeListener(e -> {
            JSlider source = (JSlider) e.getSource();
            if (source.getValueIsAdjusting()) {
                isSliderBeingAdjusted = true;
                double currentTime = (double) source.getValue() / gameModel.getMaxTimeSteps() * gameModel.getTimeLimitSeconds();
                timeStepLabel.setText(String.format("Time: %.2fs / %.1fs", currentTime, gameModel.getTimeLimitSeconds()));
            } else {
                if (isSliderBeingAdjusted) {
                    int newStep = source.getValue();
                    if (newStep != gameModel.getCurrentTimeStep()) {
                        gameModel.goToTimeStep(newStep);
                    }
                }
                isSliderBeingAdjusted = false;
                updateStatsDisplay();
            }
        });

        stepBackButton = new JButton("<");
        stepForwardButton = new JButton(">");
        executeButton = new JButton("Execute");
        tryAgainButton = new JButton("Try Again");
        tryAgainButton.setVisible(false);
        
        stepBackButton.setVisible(false);
        stepForwardButton.setVisible(false);
        timeSlider.setVisible(false);
        timeStepLabel.setVisible(false);

        JPanel hudPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        hudPanel.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 3; gbc.anchor = GridBagConstraints.LINE_START;
        gbc.fill = GridBagConstraints.HORIZONTAL; gbc.insets = new Insets(0,0,5,0);
        hudPanel.add(levelDurationInfoLabel, gbc);

        JPanel timeControlPanel = new JPanel(new BorderLayout(5, 0));
        timeControlPanel.add(stepBackButton, BorderLayout.WEST);
        timeControlPanel.add(timeSlider, BorderLayout.CENTER);
        timeControlPanel.add(stepForwardButton, BorderLayout.EAST);

        JPanel timePanel = new JPanel(new BorderLayout());
        timePanel.add(timeStepLabel, BorderLayout.NORTH);
        timePanel.add(timeControlPanel, BorderLayout.CENTER);

        gbc.gridy = 2;
        hudPanel.add(timePanel, gbc);

        JPanel statsPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbcStats = new GridBagConstraints();
        gbcStats.gridx = 0; gbcStats.gridy = 0; gbcStats.weightx = 0.30; gbcStats.anchor = GridBagConstraints.LINE_START;
        statsLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        statsPanel.add(statsLabel, gbcStats);
        gbcStats.gridx = 1; gbcStats.weightx = 0.20; gbcStats.anchor = GridBagConstraints.CENTER;
        coinsLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        statsPanel.add(coinsLabel, gbcStats);
        gbcStats.gridx = 2; gbcStats.weightx = 0.20; gbcStats.anchor = GridBagConstraints.CENTER;
        
        JPanel executePanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        executePanel.add(executeButton);
        executePanel.add(tryAgainButton);
        statsPanel.add(executePanel, gbcStats);
        
        JPanel wirePanel = new JPanel(new BorderLayout(5,0));
        wireLimitLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
        wirePanel.add(wireLimitLabel, BorderLayout.WEST);
        wirePanel.add(wireUsageBar, BorderLayout.CENTER);
        gbcStats.gridx = 3; gbcStats.weightx = 0.30; gbcStats.anchor = GridBagConstraints.LINE_END;
        statsPanel.add(wirePanel, gbcStats);
        gbc.gridy = 3; gbc.insets = new Insets(5,0,0,0);
        hudPanel.add(statsPanel, gbc);

        this.add(hudPanel, BorderLayout.SOUTH);
    }

        public void updateStatsDisplay() {
        if (gameModel == null || gameModel.getNetworkModel() == null) return;
        
        // Record coins at level start (when not in game mode yet)
        if (!gameModel.isGameRunning() && !levelStartCoinsRecorded) {
            coinsAtLevelStart = GlobalCoinManager.getInstance().getCoins();
            levelStartCoinsRecorded = true;
            Logger.debug("NetworkPanel: Recorded level start coins: " + coinsAtLevelStart);
        }
        
        // Reset the flag when coming back to design mode (for restart/redesign)
        if (!gameModel.isGameRunning() && gameModel.areSnapshotsReady()) {
            // We're back in design mode after a game, reset for next game
            levelStartCoinsRecorded = false;
        }

        NetworkModel nm = gameModel.getNetworkModel();
        
        // Use the new correct packet counting methods
        int totalPackets = nm.getInitialTotalPacketCount(); // Constant total from level setup
        int pendingCount = nm.getPendingPacketCount(); // Packets in source + intermediate systems
        int activeCount = nm.getPackets().size(); // Packets currently on wires
        int deliveredCount = nm.getDeliveredCount(); // Packets that reached source
        int lostCount = nm.getLostCount(); // Packets that were lost

        double lossPercentage = gameModel.getPacketLossPercentage();
        String lossText = String.format("%.1f%%", lossPercentage);
        
        if (lossPercentage > HIGH_PACKET_LOSS_THRESHOLD) {
            statsLabel.setForeground(Color.RED);
        } else if (lossPercentage > MEDIUM_PACKET_LOSS_THRESHOLD) {
            statsLabel.setForeground(Color.ORANGE);
        } else {
            statsLabel.setForeground(Color.RED);
        }
        
        statsLabel.setText(String.format("Packets: Total %d | Pending %d | Active %d | Delivered %d | Lost %d (%s)",
                totalPackets, pendingCount, activeCount, deliveredCount, lostCount, lossText));
        
        // Use GlobalCoinManager as the authoritative source for coins (for change detection)
        int currentCoins = GlobalCoinManager.getInstance().getCoins();
        
        // Use display coins for UI synchronization
        int displayCoins = GlobalCoinManager.getInstance().getDisplayTotalWithLevelCoins();
        
        // Check for coin changes to show notifications (only during actual execution, not replay)
        int previousCoins = nm.getPlayerCoins();
        if (currentCoins != previousCoins && gameModel.isGameExecuting() && 
            !GlobalCoinManager.getInstance().isShowingSnapshotDisplay()) {
            int coinDifference = currentCoins - previousCoins;
            if (coinDifference > 0) {
                showCoinEarnedNotification(coinDifference);
            }
        }
        
        // Display both permanent and level coins (may show snapshot values during replay)
        int displayPermanentCoins = GlobalCoinManager.getInstance().getDisplayCoins();
        int displayLevelCoins = GlobalCoinManager.getInstance().getDisplayLevelCoins();
        
        // Show actual permanent coins (never changes during replay) and current level coins
        int actualPermanentCoins = GlobalCoinManager.getInstance().getCoins();
        
        if (GlobalCoinManager.getInstance().isShowingSnapshotDisplay()) {
            // During replay: show snapshot progression
            coinsLabel.setText(String.format("Coins: %d (Total: %d + Level: %d) [Replay]", 
                              displayPermanentCoins + displayLevelCoins, displayPermanentCoins, displayLevelCoins));
        } else {
            // Normal mode: show actual values
            coinsLabel.setText(String.format("Coins: %d (Total: %d + Level: %d)", 
                              actualPermanentCoins + displayLevelCoins, actualPermanentCoins, displayLevelCoins));
        }
        
        // Ensure NetworkModel stays in sync with display values (defensive programming)
        if (nm.getPlayerCoins() != displayCoins) {
            nm.setPlayerCoins(displayCoins);
        }

        double actualCommittedWireLength = nm.getCurrentWireLength();
        double temporaryWireLength = gameModel.getTemporaryWireLength();
        double totalLengthToDisplay = actualCommittedWireLength + temporaryWireLength;
        double wireLengthLimit = nm.getWireLengthLimit();
        double usagePercentage = (wireLengthLimit > 0) ? (totalLengthToDisplay / wireLengthLimit) * 100.0 : 0.0;
        int barValue = (int) Math.round(Math.max(0, Math.min(100, usagePercentage)));
        wireUsageBar.setValue(barValue);
        wireUsageBar.setString(String.format("Wire: %.0f / %.0f", totalLengthToDisplay, wireLengthLimit));
        if (usagePercentage >= HIGH_WIRE_USAGE_THRESHOLD) wireUsageBar.setForeground(new Color(255, 100, 100));
        else if (usagePercentage >= MEDIUM_WIRE_USAGE_THRESHOLD) wireUsageBar.setForeground(new Color(255, 200, 100));
        else wireUsageBar.setForeground(new Color(100, 255, 100));
        wireLimitLabel.setText(String.format("Limit: %.0f", wireLengthLimit));

        int currentStep = gameModel.getCurrentTimeStep();
        int maxSteps = gameModel.getMaxTimeSteps();
        double currentTime = gameModel.getCurrentTimeSeconds();
        double maxTime = gameModel.getTimeLimitSeconds();
        
        if (timeSlider.getMaximum() != maxSteps) {
            timeSlider.setMaximum(maxSteps);
        }
        
        timeStepLabel.setText(String.format("Elapsed: %.3fs / Total: %.1fs", currentTime, maxTime));
        timeStepLabel.setForeground(Color.WHITE);

        // Only show result dialogs immediately after execution finishes (snapshots ready and game is paused)
        if (gameModel.areSnapshotsReady() && gameModel.isGameRunning() && gameModel.isGamePaused()) {
            if (gameModel.isGameOverTriggered() && gameModel.hasJustGotGameOver()) {
                gameModel.acknowledgeGameOver(); 
                
                // Level failed - lose all level coins
                GlobalCoinManager.getInstance().failLevel();
                
                // Delay the dialog slightly to ensure all coin updates have been processed
                SwingUtilities.invokeLater(() -> {
                    // Force a final update to ensure coins are fully synchronized
                    nm.setPlayerCoins(GlobalCoinManager.getInstance().getTotalWithLevelCoins());
                    showGameOverDialog(lossPercentage, nm);
                });
            }
            
            if (gameModel.isGameWonTriggered() && gameModel.hasJustGotGameWon()) {
                gameModel.acknowledgeGameWon();
                
                // Get level coins BEFORE completing level (which moves them to permanent)
                final int levelCoinsEarned = GlobalCoinManager.getInstance().getLevelCoins();
                
                // Level completed successfully - add level coins to permanent total
                GlobalCoinManager.getInstance().completeLevelSuccessfully();
                
                // Delay the dialog slightly to ensure all coin updates have been processed
                SwingUtilities.invokeLater(() -> {
                    // Force a final update to ensure coins are fully synchronized
                    nm.setPlayerCoins(GlobalCoinManager.getInstance().getTotalWithLevelCoins());
                    showVictoryDialog(lossPercentage, nm, levelCoinsEarned);
                });
            }
        }
        
        if (!isSliderBeingAdjusted && timeSlider.getValue() != currentStep) {
            timeSlider.setValue(currentStep);
        }

        if (gameModel.isExecutingSnapshots()) {
            executeButton.setText("Executing...");
            executeButton.setEnabled(false);
        } else if (!gameModel.isGameRunning()) {
            executeButton.setText("Execute");
            executeButton.setEnabled(true);
        } else if (gameModel.isGamePaused()) {
            executeButton.setText("Resume");
            executeButton.setEnabled(true);
        } else {
            executeButton.setText("Pause");
            executeButton.setEnabled(true);
        }
        
        tryAgainButton.setVisible(gameModel.isGameRunning());
        
        stepBackButton.setEnabled(!gameModel.isGameExecuting());
        stepForwardButton.setEnabled(!gameModel.isGameExecuting());
        timeSlider.setEnabled(!gameModel.isGameExecuting());
        
        stepBackButton.setVisible(gameModel.isGameRunning());
        stepForwardButton.setVisible(gameModel.isGameRunning());
        timeSlider.setVisible(gameModel.isGameRunning());
        timeStepLabel.setVisible(gameModel.isGameRunning());

        levelDurationInfoLabel.setText(String.format("Level Duration: %.1fs", gameModel.getTimeLimitSeconds()));
    }

    public void setFirstPortForWire(Port port) {
        if (this.firstPortForWire != null) {
            this.firstPortForWire.setSelectedForConnection(false);
        }
        this.firstPortForWire = port;
        if (port != null) {
            port.setSelectedForConnection(true);
        }
        repaint();
    }

    public Port getFirstPortForWire() { return this.firstPortForWire; }
    public void setCurrentMouseForWire(Point mousePoint) { this.currentMouseForWire = mousePoint; }
    public void setTemporaryWireColor(Color color) {
        this.temporaryWireColor = color;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);        Graphics2D g2d = (Graphics2D) g.create();


        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        g2d.setColor(BACKGROUND_COLOR);
        g2d.fillRect(0, 0, getWidth(), getHeight());
        drawGrid(g2d);

        if (gameModel == null || gameModel.getNetworkModel() == null) {
            g2d.setColor(Color.RED);
            g2d.drawString("Error: GameModel or NetworkModel is null!", ERROR_MESSAGE_X, ERROR_MESSAGE_Y);
            g2d.dispose();
            return;
        }

        if (gameModel.isExecutingSnapshots()) {
            g2d.setColor(Color.YELLOW);
            g2d.setFont(new Font("SansSerif", Font.BOLD, 24));
            String loadingText = "Executing the level...";
            FontMetrics fm = g2d.getFontMetrics();
            int textWidth = fm.stringWidth(loadingText);
            int textHeight = fm.getHeight();
            int x = (getWidth() - textWidth) / 2;
            int y = (getHeight() - textHeight) / 2 + fm.getAscent();
            g2d.drawString(loadingText, x, y);
            g2d.dispose();
            return;
        }

        NetworkModel networkModel = gameModel.getNetworkModel();

        for (NetworkSystem system : networkModel.getSystems()) {
            drawNetworkSystem(g2d, system);
        }
        for (Wire wire : networkModel.getWires()) {
            drawWire(g2d, wire);
        }
        if (firstPortForWire != null && currentMouseForWire != null && firstPortForWire.getAbsolutePosition() != null) {
            drawTemporaryWire(g2d, firstPortForWire.getAbsolutePosition(), currentMouseForWire, temporaryWireColor);
        }
        for (Packet packet : networkModel.getPackets()) {
            if (packet.getState() == PacketState.ON_WIRE || packet.getState() == PacketState.IN_NETWORK_SYSTEM) {
                drawPacket(g2d, packet);
            }
        }
        
        for (ImpactWave wave : gameModel.getActiveImpactWaves()) {
            drawImpactWave(g2d, wave);
        }

        // Draw coin notifications (should be last to appear on top)
        drawCoinNotification(g2d);

        g2d.dispose();

    }

    private void drawGrid(Graphics2D g2d) {
        g2d.setColor(GRID_COLOR);
        int gridSize = GRID_SIZE;
        for (int x = 0; x < getWidth(); x += gridSize) g2d.drawLine(x, 0, x, getHeight());
        for (int y = 0; y < getHeight(); y += gridSize) g2d.drawLine(0, y, getWidth(), y);
    }
    private void drawNetworkSystem(Graphics2D g2d, NetworkSystem system) {
        Point sysPos = system.getPosition();
        int width = system.getWidth();
        int bodyH = system.getBodyHeight();
        int indH = system.getIndicatorHeight();
        
        // Get system-specific visual properties
        SystemVisualStyle style = getSystemVisualStyle(system);
        float arc = style.cornerRadius;
        Color bodyFillColor = style.bodyColor;
        Color bodyBorderColor = style.borderColor;
        Color indicatorFillColor = system.getIndicatorState().getColor();
        
        // Draw main body with system-specific style
        g2d.setColor(bodyFillColor);
        if (style.useRoundedCorners) {
            g2d.fill(new RoundRectangle2D.Float(sysPos.x, sysPos.y + indH, width, bodyH, arc, arc));
        } else {
            g2d.fillRect(sysPos.x, sysPos.y + indH, width, bodyH);
        }
        
        // Draw border with system-specific style
        g2d.setColor(bodyBorderColor);
        g2d.setStroke(new BasicStroke(style.borderWidth));
        if (style.useRoundedCorners) {
            g2d.draw(new RoundRectangle2D.Float(sysPos.x, sysPos.y + indH, width, bodyH, arc, arc));
        } else {
            g2d.drawRect(sysPos.x, sysPos.y + indH, width, bodyH);
        }
        
        // Draw indicator
        g2d.setColor(indicatorFillColor);
        g2d.fill(new RoundRectangle2D.Float(sysPos.x, sysPos.y, width, indH, arc / 2f, arc / 2f));
        g2d.setColor(indicatorFillColor.darker());
        g2d.draw(new RoundRectangle2D.Float(sysPos.x, sysPos.y, width, indH, arc / 2f, arc / 2f));
        
        // Draw system type icon/pattern
        drawSystemTypeIcon(g2d, system, sysPos, width, bodyH, indH, style);
        
        // Draw system type label
        drawSystemTypeLabel(g2d, system, sysPos, width, bodyH, indH, style);
        
        // Reset stroke and draw ports
        g2d.setStroke(new BasicStroke(1f));
        for (Port port : system.getAllPorts()) {
            if (port.getRelativePosition() != null) drawPort(g2d, port);
        }
    }
    private void drawPort(Graphics2D g2d, Port port) {
        Point absPortPos = port.getAbsolutePosition();
        if (absPortPos == null) return;
        int s = NetworkSystem.PORT_VISUAL_SIZE;
        PacketAndPortShape shapeType = port.getShape();
        g2d.setColor(shapeType.getColor());
        Polygon portPolygon = new Polygon();
        if (shapeType == PacketAndPortShape.SQUARE) {
            portPolygon.addPoint(absPortPos.x - s / 2, absPortPos.y - s / 2);
            portPolygon.addPoint(absPortPos.x + s / 2, absPortPos.y - s / 2);
            portPolygon.addPoint(absPortPos.x + s / 2, absPortPos.y + s / 2);
            portPolygon.addPoint(absPortPos.x - s / 2, absPortPos.y + s / 2);
        } else if (shapeType == PacketAndPortShape.TRIANGLE) {
            if (port.getIoType() == IOType.OUTPUT) {
                portPolygon.addPoint(absPortPos.x - s / 2, absPortPos.y - s / 2);
                portPolygon.addPoint(absPortPos.x + s / 2, absPortPos.y);
                portPolygon.addPoint(absPortPos.x - s / 2, absPortPos.y + s / 2);
            } else {
                portPolygon.addPoint(absPortPos.x + s / 2, absPortPos.y - s / 2);
                portPolygon.addPoint(absPortPos.x - s / 2, absPortPos.y);
                portPolygon.addPoint(absPortPos.x + s / 2, absPortPos.y + s / 2);
            }
        } else { g2d.fillOval(absPortPos.x - s/2, absPortPos.y - s/2, s,s); }
        if (portPolygon.npoints > 0) { g2d.fillPolygon(portPolygon); g2d.setColor(shapeType.getColor().darker()); g2d.drawPolygon(portPolygon); }
        if (port.isSelectedForConnection()) g2d.setColor(Color.YELLOW);
        else if (port.isInUse()) g2d.setColor(Color.ORANGE.darker());
        if (port.isSelectedForConnection() || port.isInUse()) {
            g2d.setStroke(new BasicStroke(2f));
            if (portPolygon.npoints > 0) g2d.drawPolygon(portPolygon); else g2d.drawOval(absPortPos.x - s/2, absPortPos.y - s/2, s,s);
            g2d.setStroke(new BasicStroke(1f));
        }
    }
    private void drawWire(Graphics2D g2d, Wire wire) {
        Port source = wire.getSource(); 
        Port dest = wire.getDestination();
        if (source == null || dest == null || source.getAbsolutePosition() == null || dest.getAbsolutePosition() == null) return;
        
        // Check wire health and render accordingly
        if (wire.isDestroyed()) {
            // Draw destroyed wire in red with dashed line
            g2d.setColor(Color.RED);
            g2d.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10.0f, new float[]{10.0f, 5.0f}, 0.0f));
        } else if (wire.getDurabilityRemaining() == 2) {
            // Draw damaged wire in orange
            g2d.setColor(Color.ORANGE);
            g2d.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        } else if (wire.getDurabilityRemaining() == 1) {
            // Draw heavily damaged wire in yellow
            g2d.setColor(Color.YELLOW);
            g2d.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        } else {
            // Draw normal wire
            g2d.setColor(wire.getColor());
            g2d.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        }
        
        // Phase 2: Use Path2D for rendering like reference implementation
        Path2D.Double path = wire.getPath();
        g2d.draw(path);
        
        // Draw bend points (curves) as yellow circles
        for (BendPoint curve : wire.getCurves()) {
            Point2D.Double curvePos = curve.getPosition();
            g2d.setColor(new Color(255, 255, 0, 100));
            g2d.fillOval((int)curvePos.x - 5, (int)curvePos.y - 5, 10, 10);
            g2d.setColor(Color.YELLOW);
            g2d.drawOval((int)curvePos.x - 5, (int)curvePos.y - 5, 10, 10);
        }
        
        g2d.setStroke(new BasicStroke(1f));
    }

    
    private void drawTemporaryWire(Graphics2D g2d, Point start, Point end, Color color) {
        g2d.setColor(color);
        g2d.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, new float[]{5.0f, 5.0f}, 0.0f));
        g2d.drawLine(start.x, start.y, end.x, end.y);
        g2d.setStroke(new BasicStroke(1f));
    }
    private void drawPacket(Graphics2D g2d, Packet packet) {
        // Protected packets are invisible - don't render them
        if (packet instanceof model.packets.ProtectedPacket) {
            return;
        }
        
        if (packet.getPosition() == null || packet.getShape() == null) return;
        java.util.List<Point2D.Double> verticesList = packet.getVertices();
        if (verticesList.isEmpty()) return;
        
        Polygon polygon = new Polygon();
        for (Point2D.Double vertex : verticesList) {
            polygon.addPoint((int)Math.round(vertex.getX()), (int)Math.round(vertex.getY()));
        }
        // Use packet.getColor() which already handles trojan packets (returns BLACK for trojans)
        g2d.setColor(packet.getColor());
        g2d.fillPolygon(polygon);
        g2d.setColor(packet.getColor().darker().darker());
        g2d.setStroke(new BasicStroke(1.5f));
        g2d.drawPolygon(polygon);
        g2d.setStroke(new BasicStroke(1f));
        
    }
    
    private void drawImpactWave(Graphics2D g2d, ImpactWave wave) {
        if (!wave.isActive()) return;
        
        Point2D.Double origin = wave.getOrigin();
        double radius = wave.getCurrentRadius();
        
        double fadeRatio = Math.max(0.0, 1.0 - (radius / wave.getMaxRadius()));
        int alpha = (int) (255 * fadeRatio * 0.6);        
        if (alpha <= 0) return;
        
        Color waveColor = new Color(255, 255, 100, alpha);        g2d.setColor(waveColor);
        
        g2d.setStroke(new BasicStroke(3.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int waveRadius = (int) radius;
        g2d.drawOval((int)Math.round(origin.getX()) - waveRadius, 
                     (int)Math.round(origin.getY()) - waveRadius, 
                     waveRadius * 2, waveRadius * 2);
        
        int innerAlpha = (int) (alpha * 0.5);
        if (innerAlpha > 0 && radius > 10) {
            Color innerWaveColor = new Color(255, 200, 50, innerAlpha);
            g2d.setColor(innerWaveColor);
            int innerRadius = (int) (radius * 0.7);
            g2d.drawOval((int)Math.round(origin.getX()) - innerRadius, 
                         (int)Math.round(origin.getY()) - innerRadius, 
                         innerRadius * 2, innerRadius * 2);
        }
        
        g2d.setStroke(new BasicStroke(1f));    }

    /**
     * Visual style configuration for different network system types
     */
    private static class SystemVisualStyle {
        Color bodyColor;
        Color borderColor;
        float cornerRadius;
        float borderWidth;
        boolean useRoundedCorners;
        String iconType;
        
        SystemVisualStyle(Color bodyColor, Color borderColor, float cornerRadius, 
                         float borderWidth, boolean useRoundedCorners, String iconType) {
            this.bodyColor = bodyColor;
            this.borderColor = borderColor;
            this.cornerRadius = cornerRadius;
            this.borderWidth = borderWidth;
            this.useRoundedCorners = useRoundedCorners;
            this.iconType = iconType;
        }
    }
    
    /**
     * Get visual style configuration for a specific network system type
     */
    private SystemVisualStyle getSystemVisualStyle(NetworkSystem system) {
        if (system instanceof SourceNetworkSystem) {
            // Green theme for source systems
            return new SystemVisualStyle(
                new Color(60, 120, 60),    // Brighter green body
                new Color(40, 80, 40),     // Darker green border
                15.0f, 2.0f, true, "source"
            );
        } else if (system instanceof DistributeNetworkSystem) {
            // Purple theme for distribute systems
            return new SystemVisualStyle(
                new Color(120, 60, 120),   // Purple body
                new Color(80, 40, 80),     // Darker purple border
                8.0f, 2.5f, true, "distribute"
            );
        } else if (system instanceof MergeNetworkSystem) {
            // Orange theme for merge systems
            return new SystemVisualStyle(
                new Color(140, 100, 60),   // Orange/brown body
                new Color(100, 70, 40),    // Darker orange border
                8.0f, 2.5f, true, "merge"
            );
        } else if (system instanceof VPNNetworkSystem) {
            // Blue theme for VPN systems (security)
            return new SystemVisualStyle(
                new Color(60, 100, 140),   // Blue body
                new Color(40, 70, 100),    // Darker blue border
                12.0f, 2.0f, true, "vpn"
            );
        } else if (system instanceof SpyNetworkSystem) {
            // Dark red theme for spy systems
            return new SystemVisualStyle(
                new Color(120, 60, 60),    // Dark red body
                new Color(80, 40, 40),     // Darker red border
                5.0f, 1.5f, false, "spy"  // Sharp corners for stealth
            );
        } else if (system instanceof SabotageNetworkSystem) {
            // Black/red theme for sabotage systems
            return new SystemVisualStyle(
                new Color(80, 40, 40),     // Very dark red body
                new Color(120, 60, 60),    // Red border (inverted)
                3.0f, 3.0f, false, "sabotage"  // Sharp corners, thick border
            );
        } else if (system instanceof AntiTrojanNetworkSystem) {
            // Cyan theme for antivirus systems
            return new SystemVisualStyle(
                new Color(60, 120, 120),   // Cyan body
                new Color(40, 80, 80),     // Darker cyan border
                10.0f, 2.0f, true, "antitrojan"
            );
        } else {
            // Default theme for NonSourceNetworkSystem and others
            return new SystemVisualStyle(
                new Color(70, 75, 80),     // Default gray body
                new Color(50, 55, 60),     // Darker gray border
                15.0f, 1.5f, true, "default"
            );
        }
    }
    
    /**
     * Draw system-specific icons and patterns to further distinguish system types
     */
    private void drawSystemTypeIcon(Graphics2D g2d, NetworkSystem system, Point sysPos, 
                                  int width, int bodyH, int indH, SystemVisualStyle style) {
        g2d.setStroke(new BasicStroke(1.5f));
        Color iconColor = style.borderColor.brighter();
        g2d.setColor(iconColor);
        
        int centerX = sysPos.x + width / 2;
        int centerY = sysPos.y + indH + bodyH / 2;
        int iconSize = Math.min(width, bodyH) / 4;
        
        switch (style.iconType) {
            case "source":
                // Draw arrow pointing right (source)
                int[] xArrow = {centerX - iconSize, centerX + iconSize, centerX - iconSize};
                int[] yArrow = {centerY - iconSize/2, centerY, centerY + iconSize/2};
                g2d.drawPolygon(new Polygon(xArrow, yArrow, 3));
                break;
                
            case "distribute":
                // Draw branching lines (distribute)
                g2d.drawLine(centerX - iconSize, centerY, centerX, centerY);
                g2d.drawLine(centerX, centerY, centerX + iconSize/2, centerY - iconSize/2);
                g2d.drawLine(centerX, centerY, centerX + iconSize/2, centerY + iconSize/2);
                break;
                
            case "merge":
                // Draw converging lines (merge)
                g2d.drawLine(centerX - iconSize/2, centerY - iconSize/2, centerX, centerY);
                g2d.drawLine(centerX - iconSize/2, centerY + iconSize/2, centerX, centerY);
                g2d.drawLine(centerX, centerY, centerX + iconSize, centerY);
                break;
                
            case "vpn":
                // Draw lock symbol (VPN/security)
                g2d.drawRect(centerX - iconSize/2, centerY - iconSize/4, iconSize, iconSize/2);
                g2d.drawArc(centerX - iconSize/3, centerY - iconSize/2, 2*iconSize/3, iconSize/2, 0, 180);
                break;
                
            case "spy":
                // Draw eye symbol (spy)
                g2d.drawOval(centerX - iconSize, centerY - iconSize/2, 2*iconSize, iconSize);
                g2d.fillOval(centerX - iconSize/4, centerY - iconSize/4, iconSize/2, iconSize/2);
                break;
                
            case "sabotage":
                // Draw X symbol (sabotage)
                g2d.drawLine(centerX - iconSize/2, centerY - iconSize/2, centerX + iconSize/2, centerY + iconSize/2);
                g2d.drawLine(centerX + iconSize/2, centerY - iconSize/2, centerX - iconSize/2, centerY + iconSize/2);
                break;
                
            case "antitrojan":
                // Draw shield symbol (antivirus)
                int[] xShield = {centerX, centerX - iconSize/2, centerX - iconSize/2, centerX + iconSize/2, centerX + iconSize/2};
                int[] yShield = {centerY - iconSize/2, centerY - iconSize/4, centerY + iconSize/2, centerY + iconSize/2, centerY - iconSize/4};
                g2d.drawPolygon(new Polygon(xShield, yShield, 5));
                break;
                
            default:
                // Draw simple circle for default systems
                g2d.drawOval(centerX - iconSize/2, centerY - iconSize/2, iconSize, iconSize);
                break;
        }
    }
    
    /**
     * Draw system type label for clear identification
     */
    private void drawSystemTypeLabel(Graphics2D g2d, NetworkSystem system, Point sysPos, 
                                   int width, int bodyH, int indH, SystemVisualStyle style) {
        String label = getSystemTypeLabel(system);
        if (label == null || label.isEmpty()) return;
        
        // Set font and color for label
        g2d.setFont(new Font("SansSerif", Font.BOLD, 10));
        FontMetrics fm = g2d.getFontMetrics();
        
        // Calculate position (bottom of the system)
        int labelWidth = fm.stringWidth(label);
        int labelX = sysPos.x + (width - labelWidth) / 2;
        int labelY = sysPos.y + indH + bodyH + fm.getHeight() + 2;
        
        // Draw label background for better readability
        g2d.setColor(new Color(0, 0, 0, 120)); // Semi-transparent black
        g2d.fillRoundRect(labelX - 2, labelY - fm.getAscent() - 1, 
                         labelWidth + 4, fm.getHeight() + 2, 4, 4);
        
        // Draw label text
        g2d.setColor(Color.WHITE);
        g2d.drawString(label, labelX, labelY);
    }
    
    /**
     * Get display label for system type
     */
    private String getSystemTypeLabel(NetworkSystem system) {
        if (system instanceof SourceNetworkSystem) {
            return "SOURCE";
        } else if (system instanceof DistributeNetworkSystem) {
            return "DISTRIBUTE";
        } else if (system instanceof MergeNetworkSystem) {
            return "MERGE";
        } else if (system instanceof VPNNetworkSystem) {
            return "VPN";
        } else if (system instanceof SpyNetworkSystem) {
            return "SPY";
        } else if (system instanceof SabotageNetworkSystem) {
            return "SABOTAGE";
        } else if (system instanceof AntiTrojanNetworkSystem) {
            return "ANTIVIRUS";
        } else if (system instanceof NonSourceNetworkSystem) {
            return "DEST";
        } else {
            return "SYSTEM";
        }
    }

    /**
     * Show a notification when coins are earned
     */
    private void showCoinEarnedNotification(int coinsEarned) {
        lastCoinNotification = "+" + coinsEarned + " coins!";
        lastCoinNotificationTime = System.currentTimeMillis();
        repaint(); // Trigger a repaint to show the notification
    }
    
    /**
     * Draw coin notification if active
     */
    private void drawCoinNotification(Graphics2D g2d) {
        if (lastCoinNotification != null && !lastCoinNotification.isEmpty()) {
            long currentTime = System.currentTimeMillis();
            long elapsed = currentTime - lastCoinNotificationTime;
            
            if (elapsed < COIN_NOTIFICATION_DURATION) {
                // Calculate fade-out alpha
                float alpha = 1.0f - (float) elapsed / COIN_NOTIFICATION_DURATION;
                
                // Set up notification appearance
                g2d.setFont(new Font("SansSerif", Font.BOLD, 24));
                FontMetrics fm = g2d.getFontMetrics();
                int textWidth = fm.stringWidth(lastCoinNotification);
                int textHeight = fm.getHeight();
                
                // Position at top-center of screen
                int x = (getWidth() - textWidth) / 2;
                int y = 100;
                
                // Draw background
                g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha * 0.8f));
                g2d.setColor(new Color(255, 215, 0, 150)); // Gold background
                g2d.fillRoundRect(x - 10, y - textHeight + 5, textWidth + 20, textHeight + 10, 10, 10);
                
                // Draw text
                g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                g2d.setColor(Color.BLACK);
                g2d.drawString(lastCoinNotification, x, y);
                
                // Reset composite
                g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));
            } else {
                // Clear notification after duration
                lastCoinNotification = "";
            }
        }
    }

    /**
     * Calculate coins earned in this level only (not total accumulated coins)
     */

        private void showGameOverDialog(double lossPercentage, NetworkModel nm) {
        JFrame parentFrame = (JFrame) SwingUtilities.getWindowAncestor(this);
        
        SoundManager.playSound(SoundManager.SoundEffect.GAME_OVER);
        
        GameOverDialog dialog = new GameOverDialog(
            parentFrame, 
            lossPercentage, 
            nm.getDeliveredCount(), 
            nm.getLostCount(), 
            this.controller
        );
        
        dialog.showDialog();        
        if (dialog.isReturnToMenuClicked()) {
            if (parentFrame instanceof Level1Frame) {
                ((Level1Frame) parentFrame).returnToMainMenu();
            } else if (parentFrame instanceof Level2Frame) {
                ((Level2Frame) parentFrame).returnToMainMenu();
            }
        }
    }

    private void showVictoryDialog(double lossPercentage, NetworkModel nm, int levelCoinsEarned) {
        JFrame parentFrame = (JFrame) SwingUtilities.getWindowAncestor(this);
        
        SoundManager.playSound(SoundManager.SoundEffect.LEVEL_END);
        
        VictoryDialog dialog = new VictoryDialog(
            parentFrame, 
            lossPercentage, 
            nm.getDeliveredCount(), 
            nm.getLostCount(), 
            levelCoinsEarned, // Show level coins earned
            this.controller
        );
        
        dialog.showDialog();        
        if (dialog.isReturnToMenuClicked()) {
            if (parentFrame instanceof Level1Frame) {
                ((Level1Frame) parentFrame).returnToMainMenu();
            } else if (parentFrame instanceof Level2Frame) {
                ((Level2Frame) parentFrame).returnToMainMenu();
            } else if (parentFrame instanceof Level3Frame) {
                ((Level3Frame) parentFrame).returnToMainMenu();
            } else if (parentFrame instanceof Level4Frame) {
                ((Level4Frame) parentFrame).returnToMainMenu();
            } else if (parentFrame instanceof Level5Frame) {
                ((Level5Frame) parentFrame).returnToMainMenu();
            }
        }
    }

}