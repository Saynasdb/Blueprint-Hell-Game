package view.dialogs;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class VictoryDialog extends JDialog {

    private boolean returnToMenuClicked = false;
    private controller.NetworkController controller;
    
    public VictoryDialog(Frame parent, double packetLossPercentage, int deliveredPackets, int lostPackets, int coins, controller.NetworkController controller) {
        super(parent, "Level Complete!", true);
        this.controller = controller;
        
        setupDialog(packetLossPercentage, deliveredPackets, lostPackets, coins);
    }
    
    private void setupDialog(double lossPercentage, int delivered, int lost, int coins) {
        setLayout(new BorderLayout());
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        
        // Title panel with victory message
        JPanel titlePanel = new JPanel();
        titlePanel.setBackground(new Color(34, 139, 34)); // Forest green
        JLabel titleLabel = new JLabel("VICTORY!", JLabel.CENTER);
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 24));
        titleLabel.setForeground(Color.WHITE);
        titlePanel.add(titleLabel);
        
        // Stats panel with results
        JPanel statsPanel = new JPanel(new GridLayout(6, 1, 5, 5));
        statsPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        
        JLabel successLabel = new JLabel(String.format("Packet Loss: %.1f%% (< 50.0%%)", lossPercentage), JLabel.CENTER);
        successLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        successLabel.setForeground(new Color(34, 139, 34)); // Forest green
        
        JLabel deliveredLabel = new JLabel(String.format("Packets Delivered: %d", delivered), JLabel.CENTER);
        deliveredLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));
        
        JLabel lostLabel = new JLabel(String.format("Packets Lost: %d", lost), JLabel.CENTER);
        lostLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));
        
        JLabel coinsLabel = new JLabel(String.format("Coins Earned: %d", coins), JLabel.CENTER);
        coinsLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        coinsLabel.setForeground(new Color(255, 215, 0)); // Gold
        
        // Calculate score (same formula as GameOverDialog for consistency)
        int score = Math.max(0, delivered * 10 - lost * 5 + coins);
        JLabel scoreLabel = new JLabel(String.format("Final Score: %d", score), JLabel.CENTER);
        scoreLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        scoreLabel.setForeground(Color.BLUE);
        
        // Performance rating based on packet loss
        String rating;
        Color ratingColor;
        if (lossPercentage <= 10.0) {
            rating = "Excellent!";
            ratingColor = new Color(34, 139, 34);
        } else if (lossPercentage <= 25.0) {
            rating = "Good!";
            ratingColor = new Color(255, 140, 0);
        } else {
            rating = "Passed";
            ratingColor = new Color(184, 134, 11);
        }
        
        JLabel ratingLabel = new JLabel("Performance: " + rating, JLabel.CENTER);
        ratingLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        ratingLabel.setForeground(ratingColor);
        
        statsPanel.add(successLabel);
        statsPanel.add(deliveredLabel);
        statsPanel.add(lostLabel);
        statsPanel.add(coinsLabel);
        statsPanel.add(scoreLabel);
        statsPanel.add(ratingLabel);
        
        // Button panel
        JPanel buttonPanel = new JPanel(new FlowLayout());
        
        JButton restartButton = new JButton("Play Again");
        restartButton.setPreferredSize(new Dimension(120, 35));
        restartButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (VictoryDialog.this.controller != null) {
                    VictoryDialog.this.controller.restartLevel();
                }
                dispose();
            }
        });
        
        JButton menuButton = new JButton("Return to Menu");
        menuButton.setPreferredSize(new Dimension(120, 35));
        menuButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                returnToMenuClicked = true;
                dispose();
            }
        });
        
        buttonPanel.add(restartButton);
        buttonPanel.add(menuButton);
        
        // Add components to dialog
        add(titlePanel, BorderLayout.NORTH);
        add(statsPanel, BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.SOUTH);
        
        // Dialog properties
        pack();
        setLocationRelativeTo(getParent());
        setResizable(false);
    }
    
    public boolean isReturnToMenuClicked() {
        return returnToMenuClicked;
    }
    
    public void showDialog() {
        setVisible(true);
    }
}
