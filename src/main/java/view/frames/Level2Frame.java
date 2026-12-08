package view.frames;

import controller.NetworkController;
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

public class Level2Frame extends JFrame {
    private NetworkPanel networkPanel;
    private GameModel gameModel;
    private JFrame mainMenuFrameRef;
    private JButton shopButton;

    public Level2Frame(JFrame mainMenuFrame) {
        this.mainMenuFrameRef = mainMenuFrame;
        this.gameModel = new GameModel(60);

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


        setupInitialModel_Level2(this.gameModel.getNetworkModel());

        setTitle("Level 2 - Network System Simulator");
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
            SaveLoadDialog saveLoadDialog = new SaveLoadDialog(this, gameModel, 2);
            saveLoadDialog.setVisible(true);
            
            // If a design was loaded, force complete UI refresh
            if (saveLoadDialog.wasDesignLoaded()) {
                // Force complete network panel refresh
                networkPanel.updateStatsDisplay();
                networkPanel.repaint();
                networkPanel.revalidate();
                
                // Force window refresh
                this.repaint();
                this.revalidate();
            }
            
            networkPanel.requestFocusInWindow();
        });

        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(backToMenuButton, BorderLayout.WEST);
        
        // Right panel with multiple buttons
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
     * Level 2: Messenger Packets & Basic Security Systems Test
     * Focus: Testing different messenger packet shapes and basic VPN/spy protection
     * Layout: Source -> Top Spy, VPN, Bottom Spy -> Non Source
     */
    private static void setupInitialModel_Level2(NetworkModel model) {
        if (model == null) return;

        Logger.info("Setting up Level 2: Messenger Packets & Basic Security Test");

        // Level 2: Simple messenger packet testing with basic security
        ArrayList<Packet> sourcePackets = new ArrayList<>();
        
        // Focus on messenger packets to test movement mechanics
        sourcePackets.add(PacketFactory.createRegularConfidentialPacket(new Point2D.Double(0,0)));
        sourcePackets.add(PacketFactory.createProtectedConfidentialPacket(new Point2D.Double(0,0)));
        sourcePackets.add(PacketFactory.createRegularConfidentialPacket(new Point2D.Double(0,0)));

        sourcePackets.add(PacketFactory.createCircleMessengerPacket(new Point2D.Double(0,0)));     // Size 1
        sourcePackets.add(PacketFactory.createSquareMessengerPacket(new Point2D.Double(0,0)));     // Size 2
        sourcePackets.add(PacketFactory.createTriangleMessengerPacket(new Point2D.Double(0,0)));   // Size 3
        sourcePackets.add(PacketFactory.createCircleMessengerPacket(new Point2D.Double(0,0)));     // Size 1
        sourcePackets.add(PacketFactory.createSquareMessengerPacket(new Point2D.Double(0,0)));

        Logger.info("Level2: Created " + sourcePackets.size() + " messenger packets for testing");

        // 1. Source System - positioned on the left
        ArrayList<Port> sourceInPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.CIRCLE),
            new Port(IOType.INPUT, PacketAndPortShape.SQUARE)
        ));
        ArrayList<Port> sourceOutPorts = new ArrayList<>();
        sourceOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE));    // For circles
        sourceOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.SQUARE));    // For squares
        sourceOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.TRIANGLE));  // For triangles

        SourceNetworkSystem sourceSystem = new SourceNetworkSystem(
                IndicatorState.OFF, new Point(120, 300), 140, 22, 90,
                sourceInPorts, sourceOutPorts, sourcePackets
        );
        model.addSystem(sourceSystem);

        // 2. Top Spy System - positioned in top center
        ArrayList<Port> topSpyInPorts = new ArrayList<>();
        topSpyInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.CIRCLE));
        topSpyInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.SQUARE));
        ArrayList<Port> topSpyOutPorts = new ArrayList<>();
        topSpyOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE));
        topSpyOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.SQUARE));
        
        SpyNetworkSystem topSpySystem = new SpyNetworkSystem(
                IndicatorState.OFF, new Point(450, 150), 120, 22, 80,
                topSpyInPorts, topSpyOutPorts
        );
        model.addSystem(topSpySystem);

        // 3. VPN System - positioned in bottom left of center
        ArrayList<Port> vpnInPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.TRIANGLE)
        ));
        ArrayList<Port> vpnOutPorts = new ArrayList<>(List.of(
            new Port(IOType.OUTPUT, PacketAndPortShape.TRIANGLE)
        ));
        
        VPNNetworkSystem vpnSystem = new VPNNetworkSystem(
                IndicatorState.OFF, new Point(350, 400), 120, 22, 80,
                vpnInPorts, vpnOutPorts
        );
        model.addSystem(vpnSystem);

        // 4. Bottom Spy System - positioned in bottom right of center
        ArrayList<Port> bottomSpyInPorts = new ArrayList<>();
        bottomSpyInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.TRIANGLE));
        ArrayList<Port> bottomSpyOutPorts = new ArrayList<>();
        bottomSpyOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.TRIANGLE));
        
        SpyNetworkSystem bottomSpySystem = new SpyNetworkSystem(
                IndicatorState.OFF, new Point(550, 400), 120, 22, 80,
                bottomSpyInPorts, bottomSpyOutPorts
        );
        model.addSystem(bottomSpySystem);

        // 5. Non Source System - positioned on the right
        ArrayList<Port> nonSourceInPorts = new ArrayList<>();
        nonSourceInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.CIRCLE));
        nonSourceInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.SQUARE));
        nonSourceInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.TRIANGLE));
        ArrayList<Port> nonSourceOutPorts = new ArrayList<>();
        nonSourceOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE));
        nonSourceOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.SQUARE));
        
        NonSourceNetworkSystem nonSourceSystem = new NonSourceNetworkSystem(
                IndicatorState.OFF, new Point(800, 300), 120, 20, 80,
                nonSourceInPorts, nonSourceOutPorts
        );
        model.addSystem(nonSourceSystem);

        // Set generous wire limit for easy testing
        model.setWireLengthLimit(5000.0);
        
        Logger.info("Level 2 setup complete - Test messenger packet types and basic security!");
        Logger.info("Challenge: Route different packet shapes through compatible ports");
        Logger.info("Goal: Learn packet movement mechanics and basic VPN protection");
    }


    
}