package view.frames;

import controller.NetworkController;
import model.networks.Port;
import model.networks.SabotageNetworkSystem;
import model.networks.SourceNetworkSystem;
import model.game.GameModel;
import model.networks.IndicatorState;
import model.networks.*;
import model.packets.Packet;
import model.packets.PacketAndPortShape;
import model.packets.PacketFactory;
import utils.SoundManager;
import utils.Logger;
import view.dialogs.SaveLoadDialog;
import view.dialogs.ShopDialog;

import java.awt.geom.Point2D;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class Level3Frame extends JFrame {
    private NetworkPanel networkPanel;
    private GameModel gameModel;
    private JFrame mainMenuFrameRef;
    private JButton shopButton;

    public Level3Frame(JFrame mainMenuFrame) {
        this.mainMenuFrameRef = mainMenuFrame;
        this.gameModel = new GameModel(45); // 45 seconds for more complex level

        setUndecorated(true);

        networkPanel = new NetworkPanel(this.gameModel);

        gameModel.setRepaintCallback(() -> {
            if (networkPanel != null) networkPanel.repaint();
            updateButtonStates(); 
        });
        gameModel.setUpdateStatsCallback(() -> {
            if (networkPanel != null) networkPanel.updateStatsDisplay();
            updateButtonStates(); 
        });

        setupInitialModel_Level3(this.gameModel.getNetworkModel());

        setTitle("Level 3 - Advanced Network Systems");
        setResizable(false);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLayout(new BorderLayout());

        add(networkPanel, BorderLayout.CENTER);

        NetworkController controller = new NetworkController(this.gameModel, networkPanel);
        networkPanel.setController(controller);

        JButton backToMenuButton = new JButton("Main Menu");
        backToMenuButton.addActionListener(e -> returnToMainMenu());

        shopButton = new JButton("Shop (فروشگاه)");
        shopButton.addActionListener(e -> {
            gameModel.openShop();
            if (gameModel.isShopOpen()) {
                ShopDialog shopDialog = new ShopDialog(this, gameModel);
                shopDialog.setVisible(true);
                gameModel.closeShop();
            }
            networkPanel.requestFocusInWindow();
        });
        shopButton.setVisible(false);

        JButton saveLoadButton = new JButton("Save/Load");
        saveLoadButton.addActionListener(e -> {
            SaveLoadDialog saveLoadDialog = new SaveLoadDialog(this, gameModel, 3);
            saveLoadDialog.setVisible(true);
            
            // If a design was loaded, force complete UI refresh
            if (saveLoadDialog.wasDesignLoaded()) {
                Logger.info("Level3Frame: Design was loaded, refreshing UI");
                
                // Force complete network panel refresh
                networkPanel.updateStatsDisplay();
                networkPanel.repaint();
                networkPanel.revalidate();
                
                // Force window refresh
                this.repaint();
                this.revalidate();
                
                Logger.info("Level3Frame: UI refresh completed");
            }
            
            networkPanel.requestFocusInWindow();
        });

        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(backToMenuButton, BorderLayout.WEST);
        
        // Add level info label
        JLabel levelInfoLabel = new JLabel("Level 3: Advanced Network Systems - Test Merge, Distribute, VPN, Spy & Sabotage", JLabel.CENTER);
        levelInfoLabel.setForeground(Color.WHITE);
        levelInfoLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        topPanel.add(levelInfoLabel, BorderLayout.CENTER);
        
        // Right panel with multiple buttons
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        rightPanel.add(saveLoadButton);
        rightPanel.add(shopButton);
        topPanel.add(rightPanel, BorderLayout.EAST);
        topPanel.setBackground(new Color(40, 45, 50));
        add(topPanel, BorderLayout.NORTH);

        setPreferredSize(new Dimension(1400, 900)); // Larger for more systems
        pack();
        setLocationRelativeTo(null);
        
        updateButtonStates();
        networkPanel.updateStatsDisplay();
        networkPanel.requestFocusInWindow();
    }

    private void updateButtonStates() {
        if (gameModel != null && shopButton != null) {
            boolean visible = gameModel.isGameRunning() && gameModel.areSnapshotsReady() && !gameModel.isGameOverTriggered();
            shopButton.setVisible(visible);
        }
    }

    public void returnToMainMenu() {
        // Properly cleanup resources
        if (gameModel != null) {
            gameModel.shutdown();
        }
        SoundManager.stopAllSounds();
        SoundManager.loopSound(SoundManager.SoundEffect.BACKGROUND_MUSIC);
        this.dispose();
        if (this.mainMenuFrameRef != null) {
            this.mainMenuFrameRef.setVisible(true);
        }
    }

    /**
     * Level 3: Sabotage & Anti-Trojan Systems Test
     * Focus: Testing sabotage system corruption and anti-trojan detection/conversion
     * Features tested:
     * - Sabotage system packet corruption and trojan conversion
     * - Anti-trojan system packet detection and conversion back to messenger
     * - Messenger packet movement through hostile environment
     * - System interaction between sabotage and anti-trojan
     * - Noise injection and trojan packet handling
     */
    private static void setupInitialModel_Level3(NetworkModel model) {
        if (model == null) return;

        Logger.info("Setting up Level 3: Sabotage & Anti-Trojan Systems Test");

        // Level 3: Focus on sabotage/anti-trojan interaction
        ArrayList<Packet> sourcePackets = new ArrayList<>();
        
        // Messenger packets that will be corrupted by sabotage systems
        sourcePackets.add(PacketFactory.createCircleMessengerPacket(new Point2D.Double(0,0)));     // Size 1
        sourcePackets.add(PacketFactory.createSquareMessengerPacket(new Point2D.Double(0,0)));     // Size 2
        sourcePackets.add(PacketFactory.createTriangleMessengerPacket(new Point2D.Double(0,0)));   // Size 3
        sourcePackets.add(PacketFactory.createCircleMessengerPacket(new Point2D.Double(0,0)));     // Size 1
        sourcePackets.add(PacketFactory.createSquareMessengerPacket(new Point2D.Double(0,0)));     // Size 2
        sourcePackets.add(PacketFactory.createTriangleMessengerPacket(new Point2D.Double(0,0)));   // Size 3

        Logger.info("Level3: Created " + sourcePackets.size() + " messenger packets for corruption testing");

        // 1. Source System
        ArrayList<Port> sourceInPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.CIRCLE)
        ));
        ArrayList<Port> sourceOutPorts = new ArrayList<>();
        sourceOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE));
        sourceOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.SQUARE));
        SourceNetworkSystem sourceSystem = new SourceNetworkSystem(
                IndicatorState.OFF, new Point(70, 150), 140, 22, 90,
                sourceInPorts, sourceOutPorts, sourcePackets
        );
        model.addSystem(sourceSystem);

        // 2. Sabotage System - corrupts packets and converts to trojan
        ArrayList<Port> sabotageInPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.CIRCLE)
        ));
        ArrayList<Port> sabotageOutPorts = new ArrayList<>();
        sabotageOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.TRIANGLE));  // Incompatible output
        
        SabotageNetworkSystem sabotageSystem = new SabotageNetworkSystem(
                IndicatorState.OFF, new Point(300, 80), 130, 22, 80,
                sabotageInPorts, sabotageOutPorts
        );
        model.addSystem(sabotageSystem);

        // 3. Second Sabotage System - more corruption opportunity
        ArrayList<Port> sabotage2InPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.SQUARE)
        ));
        ArrayList<Port> sabotage2OutPorts = new ArrayList<>(List.of(
            new Port(IOType.OUTPUT, PacketAndPortShape.TRIANGLE)    // Incompatible output
        ));
        
        SabotageNetworkSystem sabotage2System = new SabotageNetworkSystem(
                IndicatorState.OFF, new Point(300, 220), 130, 22, 80,
                sabotage2InPorts, sabotage2OutPorts
        );
        model.addSystem(sabotage2System);

        // 4. Anti-Trojan System - detects and converts trojan packets
        ArrayList<Port> antiTrojanInPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.TRIANGLE)
        ));
        ArrayList<Port> antiTrojanOutPorts = new ArrayList<>(List.of(
            new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE)
        ));
        
        AntiTrojanNetworkSystem antiTrojanSystem = new AntiTrojanNetworkSystem(
                IndicatorState.OFF, new Point(550, 100), 140, 22, 80,
                antiTrojanInPorts, antiTrojanOutPorts, 120.0 // scanRadius for trojan detection
        );
        model.addSystem(antiTrojanSystem);

        // 5. Router System - handles different packet shapes
        ArrayList<Port> sabInPorts = new ArrayList<>();
        sabInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.TRIANGLE));
        ArrayList<Port> sabOuterList = new ArrayList<>();
        sabOuterList.add(new Port(IOType.OUTPUT, PacketAndPortShape.TRIANGLE));
        
        SabotageNetworkSystem sabSystem3 = new SabotageNetworkSystem(
                IndicatorState.OFF, new Point(550, 300), 120, 20, 80,
                sabInPorts, sabOuterList
        );
        model.addSystem(sabSystem3);

        // 6. Final Destination System
        ArrayList<Port> destInPorts = new ArrayList<>();
        destInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.CIRCLE));
        destInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.TRIANGLE));
        ArrayList<Port> destOutPorts = new ArrayList<>(List.of(
            new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE)
        ));
        
        NonSourceNetworkSystem destSystem = new NonSourceNetworkSystem(
                IndicatorState.OFF, new Point(800, 150), 120, 20, 80,
                destInPorts, destOutPorts
        );
        model.addSystem(destSystem);

        // Set generous wire length limit
        model.setWireLengthLimit(5000.0);

        Logger.info("Level 3 setup complete - Test sabotage corruption and anti-trojan detection!");
        Logger.info("Challenge: Route packets through sabotage systems while using anti-trojan for cleanup");
        Logger.info("Goal: Understand trojan packet conversion and how anti-trojan systems protect the network");
    }
}
