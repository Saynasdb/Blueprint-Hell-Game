package view.frames;

import controller.NetworkController;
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

/**
 * Level 4: VPN and Security Systems Test
 * Focus: Testing VPN protection, Spy detection, and Sabotage resistance
 */
public class Level4Frame extends JFrame {
    private NetworkPanel networkPanel;
    private GameModel gameModel;
    private JFrame mainMenuFrameRef;
    private JButton shopButton;

    public Level4Frame(JFrame mainMenuFrame) {
        this.mainMenuFrameRef = mainMenuFrame;
        this.gameModel = new GameModel(40); // 40 seconds for security testing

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

        setupInitialModel_Level4(this.gameModel.getNetworkModel());

        setTitle("Level 4 - VPN & Security Systems Test");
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
            SaveLoadDialog saveLoadDialog = new SaveLoadDialog(this, gameModel, 4);
            saveLoadDialog.setVisible(true);
            
            if (saveLoadDialog.wasDesignLoaded()) {
                networkPanel.updateStatsDisplay();
                networkPanel.repaint();
                networkPanel.revalidate();
                this.repaint();
                this.revalidate();
            }
            
            networkPanel.requestFocusInWindow();
        });

        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(backToMenuButton, BorderLayout.WEST);
        
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        rightPanel.add(saveLoadButton);
        rightPanel.add(shopButton);
        topPanel.add(rightPanel, BorderLayout.EAST);
        add(topPanel, BorderLayout.NORTH);

        setPreferredSize(new Dimension(1200, 800));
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
     * Level 4: Confidential Packets & Advanced Security Test
     * Focus: Testing confidential packet behavior and advanced security systems
     * Features tested:
     * - Regular confidential packets (size 4) - slow down to avoid other packets in systems
     * - Protected confidential packets (size 6) - maintain distance from other packets
     * - VPN system protection and packet conversion
     * - Spy system interaction with confidential packets
     * - Packet avoidance behavior and collision detection
     * - Complex security layering
     */
    private static void setupInitialModel_Level4(NetworkModel model) {
        if (model == null) return;

        Logger.info("Setting up Level 4: Confidential Packets & Advanced Security Test");

        // Level 4: Focus on confidential packets and security interactions
        ArrayList<Packet> sourcePackets = new ArrayList<>();
        
        // Mix of confidential and regular packets to test interactions
        sourcePackets.add(PacketFactory.createRegularConfidentialPacket(new Point2D.Double(0,0)));   // Size 4, vulnerable to spy
        sourcePackets.add(PacketFactory.createProtectedConfidentialPacket(new Point2D.Double(0,0))); // Size 6, protected
        sourcePackets.add(PacketFactory.createCircleMessengerPacket(new Point2D.Double(0,0)));       // Size 1, for comparison
        sourcePackets.add(PacketFactory.createSquareMessengerPacket(new Point2D.Double(0,0)));
        sourcePackets.add(PacketFactory.createRegularConfidentialPacket(new Point2D.Double(0,0)));   // Size 4, vulnerable// Size 2, for filler
        sourcePackets.add(PacketFactory.createRegularConfidentialPacket(new Point2D.Double(0,0)));   // Size 4, vulnerable

        Logger.info("Level4: Created " + sourcePackets.size() + " packets (3 regular confidential, 1 protected, 2 messenger)");

        // 1. Source System - multiple routing options
        ArrayList<Port> sourceInPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.CIRCLE)
        ));
        ArrayList<Port> sourceOutPorts = new ArrayList<>();
        sourceOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE));    // Route to VPN
        sourceOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.SQUARE));  // Direct route


        SourceNetworkSystem sourceSystem = new SourceNetworkSystem(
                IndicatorState.OFF, new Point(60, 180), 140, 22, 90,
                sourceInPorts, sourceOutPorts, sourcePackets
        );
        model.addSystem(sourceSystem);

        // 2. VPN System - converts to protected packets
        ArrayList<Port> vpnInPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.CIRCLE)
        ));
        ArrayList<Port> vpnOutPorts = new ArrayList<>(List.of(
            new Port(IOType.OUTPUT, PacketAndPortShape.TRIANGLE)
        ));
        
        VPNNetworkSystem vpnSystem = new VPNNetworkSystem(
                IndicatorState.OFF, new Point(320, 80), 120, 22, 80,
                vpnInPorts, vpnOutPorts
        );
        model.addSystem(vpnSystem);

        // 4. Sabotage System - creates noise and trojans
        ArrayList<Port> sabotageInPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.TRIANGLE),
                new Port(IOType.INPUT, PacketAndPortShape.SQUARE)

        ));
        ArrayList<Port> sabotageOutPorts = new ArrayList<>(List.of(
            new Port(IOType.OUTPUT, PacketAndPortShape.SQUARE),
        new Port(IOType.OUTPUT, PacketAndPortShape.TRIANGLE)

        ));
        
        SabotageNetworkSystem sabotageSystem = new SabotageNetworkSystem(
                IndicatorState.OFF, new Point(500, 200), 120, 22, 80,
                sabotageInPorts, sabotageOutPorts
        );
        model.addSystem(sabotageSystem);

        // 5. Router System - converges different paths
        ArrayList<Port> routerInPorts = new ArrayList<>();
        routerInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.SQUARE));    // From spy/sabotage
        routerInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.TRIANGLE));  // From spy
        ArrayList<Port> routerOutPorts = new ArrayList<>();
        routerOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE));

        NonSourceNetworkSystem routerSystem = new NonSourceNetworkSystem(
                IndicatorState.OFF, new Point(700, 250), 120, 20, 80,
                routerInPorts, routerOutPorts
        );
        model.addSystem(routerSystem);


        // Set generous wire limit for complex routing
        model.setWireLengthLimit(5000.0);
        
        Logger.info("Level 4 setup complete - Test confidential packet behavior and advanced security!");
        Logger.info("Challenge: Route confidential packets through security systems and observe avoidance behavior");
        Logger.info("Goal: Understand packet collision avoidance and VPN protection mechanisms");
    }
}
