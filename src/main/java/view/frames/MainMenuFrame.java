package view.frames;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import utils.SoundManager;
import utils.Logger;
import utils.GlobalCoinManager;
import view.dialogs.SettingsDialog;

public class MainMenuFrame extends JFrame implements ActionListener {

    private JButton playGameButton;
    private JButton settingsButton;
    private JButton exitButton;
    private JButton resetCoinsButton;
    private JLabel coinDisplay;

    public MainMenuFrame() {
        setTitle("Main Menu - Network Simulator");
        setSize(400, 350);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new GridLayout(5, 1, 10, 10));

        playGameButton = new JButton("Play Game");
        settingsButton = new JButton("Settings");
        exitButton = new JButton("Exit");
        resetCoinsButton = new JButton("Reset Coins (Debug)");
        coinDisplay = new JLabel("Coins: " + GlobalCoinManager.getInstance().getCoins(), JLabel.CENTER);

        playGameButton.addActionListener(this);
        settingsButton.addActionListener(this);
        exitButton.addActionListener(this);
        resetCoinsButton.addActionListener(this);
        

        // Coin display at top
        JPanel coinPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        coinPanel.add(coinDisplay);
        add(coinPanel);

        JPanel panel1 = new JPanel(new FlowLayout(FlowLayout.CENTER));
        panel1.add(playGameButton);
        add(panel1);

        JPanel panel2 = new JPanel(new FlowLayout(FlowLayout.CENTER));
        panel2.add(settingsButton);
        add(panel2);

        JPanel panel3 = new JPanel(new FlowLayout(FlowLayout.CENTER));
        panel3.add(exitButton);
        add(panel3);

        // Debug coin reset button at bottom
        JPanel debugPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        debugPanel.add(resetCoinsButton);
        add(debugPanel);

        SoundManager.loopSound(SoundManager.SoundEffect.BACKGROUND_MUSIC);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (e.getSource() == playGameButton) {

            SwingUtilities.invokeLater(() -> {
                LevelSelectionFrame levelSelectionFrame = new LevelSelectionFrame(this);
                levelSelectionFrame.setVisible(true);
                this.setVisible(false);
            });
        } else if (e.getSource() == settingsButton) {

            SwingUtilities.invokeLater(() -> {
                SettingsDialog settingsDialog = new SettingsDialog(this);
                settingsDialog.setVisible(true);
            });
        } else if (e.getSource() == exitButton) {
            SoundManager.cleanup();
            System.exit(0);
        } else if (e.getSource() == resetCoinsButton) {
            // Debug function to reset coins to starting amount
            int result = JOptionPane.showConfirmDialog(this, 
                "Reset coins to starting amount (" + GlobalCoinManager.getStartingCoins() + ")?\n" +
                "Current coins: " + GlobalCoinManager.getInstance().getCoins(),
                "Reset Coins", 
                JOptionPane.YES_NO_OPTION);
            
            if (result == JOptionPane.YES_OPTION) {
                GlobalCoinManager.getInstance().resetToStarting();
                updateCoinDisplay();
                JOptionPane.showMessageDialog(this, "Coins reset to " + GlobalCoinManager.getInstance().getCoins());
            }
        }
    }

    /**
     * Update the coin display with current coin count
     */
    private void updateCoinDisplay() {
        if (coinDisplay != null) {
            coinDisplay.setText("Coins: " + GlobalCoinManager.getInstance().getCoins());
        }
    }

    @Override
    public void setVisible(boolean visible) {
        // Update coin display when menu becomes visible
        if (visible) {
            updateCoinDisplay();
        }
        super.setVisible(visible);
    }

    public static void main(String[] args) {
        // Initialize logging level based on command line arguments
        for (String arg : args) {
            if (arg.equals("--debug")) {
                Logger.enableDebugMode();
                break;
            } else if (arg.equals("--quiet")) {
                Logger.disableLogging();
                break;
            }
        }
        
        Logger.info("Starting Network Simulator...");
        
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e) {
                Logger.error("Failed to set look and feel", e);
            }
            MainMenuFrame menu = new MainMenuFrame();
            menu.setVisible(true);
        });
    }
} 