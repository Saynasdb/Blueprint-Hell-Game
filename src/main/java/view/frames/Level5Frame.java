package view.frames;

import controller.NetworkController;
import model.networks.Port;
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
 * Level 5: Bulk Packet Distribution & Merging Test
 * Focus: Testing DistributeNetworkSystem and MergeNetworkSystem functionality
 */
public class Level5Frame extends JFrame {
    private NetworkPanel networkPanel;
    private GameModel gameModel;
    private JFrame mainMenuFrameRef;
    private JButton shopButton;

    public Level5Frame(JFrame mainMenuFrame) {
        this.mainMenuFrameRef = mainMenuFrame;
        this.gameModel = new GameModel(100); // 50 seconds for distribution/merge testing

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

        setupInitialModel_Level5(this.gameModel.getNetworkModel());

        setTitle("Level 5 - Bulk Packet Distribution & Merging");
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
            SaveLoadDialog saveLoadDialog = new SaveLoadDialog(this, gameModel, 5);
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
     * Level 5: Bulk Packet Distribution & Merging Master Test
     * Focus: Testing bulk packet distribution and merging systems with complex routing
     * Features tested:
     * - Big bulk packets (size 10) distribution into 10 bit packets
     * - Small bulk packets (size 8) distribution into 8 bit packets  
     * - Bit packet merging back into bulk packets
     * - Packet loss calculation using mathematical formula
     * - Wire durability under bulk packet stress
     * - Complex multi-path routing for distributed packets
     * - Port randomization effects from bulk packets
     * - Distribute and Merge system coordination
     */
    private static void setupInitialModel_Level5(NetworkModel model) {
        if (model == null) return;

        Logger.info("Setting up Level 5: Bulk Packet Distribution & Merging Master Test");

        // Level 5: Simple bulk packet distribution and merging cycle
        ArrayList<Packet> sourcePackets = new ArrayList<>();
        
        // Some messenger packets at the beginning
        sourcePackets.add(PacketFactory.createSmallBulkPacket(new Point2D.Double(0,0)));   // Size 8 → 8 bit packets
        sourcePackets.add(PacketFactory.createSquareMessengerPacket(new Point2D.Double(0,0)));
        sourcePackets.add(PacketFactory.createTriangleMessengerPacket(new Point2D.Double(0,0)));
        sourcePackets.add(PacketFactory.createTriangleMessengerPacket(new Point2D.Double(0,0)));


        // 3 bulk packets of different kinds
        sourcePackets.add(PacketFactory.createBigBulkPacket(new Point2D.Double(0,0)));     // Size 10 → 10 bit packets
        sourcePackets.add(PacketFactory.createBigBulkPacket(new Point2D.Double(0,0)));     // Size 10 → 10 bit packets

        Logger.info("Level5: Created " + sourcePackets.size() + " packets (2 messenger, 3 bulk for distribution)");

        // 1. Source System - with return connection from merger
        ArrayList<Port> sourceInPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.CIRCLE)    // For packets returning from merger
        ));
        ArrayList<Port> sourceOutPorts = new ArrayList<>(List.of(
            new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE)   // To Distributor
        ));
        
        SourceNetworkSystem sourceSystem = new SourceNetworkSystem(
                IndicatorState.OFF, new Point(100, 200), 140, 22, 90,
                sourceInPorts, sourceOutPorts, sourcePackets
        );
        model.addSystem(sourceSystem);

        // 2. Distributor System - splits bulk packets into 3 paths
        ArrayList<Port> distributeInPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.CIRCLE)
        ));
        ArrayList<Port> distributeOutPorts = new ArrayList<>();
        distributeOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.TRIANGLE));    // Path 1
        distributeOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.SQUARE));    // Path 2
        distributeOutPorts.add(new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE));    // Path 3
        
        DistributeNetworkSystem distributeSystem = new DistributeNetworkSystem(
                IndicatorState.OFF, new Point(350, 200), 150, 22, 90,
                distributeInPorts, distributeOutPorts
        );
        model.addSystem(distributeSystem);

        // 3. NonSource System 1 - handles first distributed path
        ArrayList<Port> nonSource1InPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.TRIANGLE)
        ));
        ArrayList<Port> nonSource1OutPorts = new ArrayList<>(List.of(
            new Port(IOType.OUTPUT, PacketAndPortShape.TRIANGLE)
        ));
        
        NonSourceNetworkSystem nonSource1System = new NonSourceNetworkSystem(
                IndicatorState.OFF, new Point(600, 100), 120, 20, 80,
                nonSource1InPorts, nonSource1OutPorts
        );
        model.addSystem(nonSource1System);

        // 4. NonSource System 2 - handles second distributed path
        ArrayList<Port> nonSource2InPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.SQUARE)
        ));
        ArrayList<Port> nonSource2OutPorts = new ArrayList<>(List.of(
            new Port(IOType.OUTPUT, PacketAndPortShape.SQUARE)
        ));
        
        NonSourceNetworkSystem nonSource2System = new NonSourceNetworkSystem(
                IndicatorState.OFF, new Point(600, 200), 120, 20, 80,
                nonSource2InPorts, nonSource2OutPorts
        );
        model.addSystem(nonSource2System);

        // 5. NonSource System 3 - handles third distributed path
        ArrayList<Port> nonSource3InPorts = new ArrayList<>(List.of(
            new Port(IOType.INPUT, PacketAndPortShape.CIRCLE)
        ));
        ArrayList<Port> nonSource3OutPorts = new ArrayList<>(List.of(
            new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE)
        ));
        
        NonSourceNetworkSystem nonSource3System = new NonSourceNetworkSystem(
                IndicatorState.OFF, new Point(600, 300), 120, 20, 80,
                nonSource3InPorts, nonSource3OutPorts
        );
        model.addSystem(nonSource3System);

        // 6. Merger System - recombines bit packets and connects back to source
        ArrayList<Port> mergeInPorts = new ArrayList<>();
        mergeInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.TRIANGLE));    // From NonSource 1
        mergeInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.SQUARE));    // From NonSource 2
        mergeInPorts.add(new Port(IOType.INPUT, PacketAndPortShape.CIRCLE));    // From NonSource 3
        ArrayList<Port> mergeOutPorts = new ArrayList<>(List.of(
            new Port(IOType.OUTPUT, PacketAndPortShape.CIRCLE)    // Back to Source
        ));
        
        MergeNetworkSystem mergeSystem = new MergeNetworkSystem(
                IndicatorState.OFF, new Point(850, 220), 140, 22, 90,
                mergeInPorts, mergeOutPorts
        );
        model.addSystem(mergeSystem);

        // Set generous wire limit for bulk distribution routing
        model.setWireLengthLimit(6000.0);
        
        Logger.info("Level 5 setup complete - Bulk packet distribution and merging master test!");
        Logger.info("Challenge: Route bulk packets through distribution, then collect bit packets and merge them back");
        Logger.info("Expected: Test distribute→route→merge workflow with minimal packet loss");
        Logger.info("Note: Watch for wire durability - bulk packets can damage wires after 3 passes!");
    }
}
