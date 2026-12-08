package view.dialogs;

import model.game.GameModel;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import utils.Logger;

public class ShopDialog extends JDialog {
    private GameModel gameModel;
    private JLabel coinsLabel;

    // UI layout constants
    private static final int DIALOG_WIDTH = 450;
    private static final int DIALOG_HEIGHT = 450;
    private static final int GRID_SPACING = 10;
    private static final int BORDER_PADDING = 10;
    private static final int GRID_COLUMNS = 1;
    
    // Power-up names
    private static final String ATAR_NAME = "O' Atar";
    private static final String AIRYAMAN_NAME = "O' Airyaman";
    private static final String ANAHITA_NAME = "O' Anahita";
    private static final String AERGIA_NAME = "Scroll of Aergia";
    private static final String SISYPHUS_NAME = "Scroll of Sisyphus";
    private static final String ELIPHAS_NAME = "Scroll of Eliphas";
    
    // Power-up costs
    private static final int ATAR_COST = 3;
    private static final int AIRYAMAN_COST = 4;
    private static final int ANAHITA_COST = 5;
    private static final int AERGIA_COST = 10;
    private static final int SISYPHUS_COST = 15;
    private static final int ELIPHAS_COST = 20;


    public ShopDialog(JFrame parent, GameModel gameModel) {
        super(parent, " (Shop)", true);        this.gameModel = gameModel;

        setSize(DIALOG_WIDTH, DIALOG_HEIGHT);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout());

        coinsLabel = new JLabel("Coins: " + gameModel.getCoins());
        coinsLabel.setHorizontalAlignment(SwingConstants.CENTER);
        add(coinsLabel, BorderLayout.NORTH);

        JPanel powerUpsPanel = new JPanel(new GridLayout(GRID_COLUMNS, 1, GRID_SPACING, GRID_SPACING));
        powerUpsPanel.setBorder(BorderFactory.createEmptyBorder(BORDER_PADDING, BORDER_PADDING, BORDER_PADDING, BORDER_PADDING));

        JButton atarButton = createPowerUpButton(ATAR_NAME, ATAR_COST, "Disable Impact Waves for 10s");
        JButton airyamanButton = createPowerUpButton(AIRYAMAN_NAME, AIRYAMAN_COST, "Disable Packet Collisions for 5s");
        JButton anahitaButton = createPowerUpButton(ANAHITA_NAME, ANAHITA_COST, "Set noise of all current packets to zero");
        
        // Phase 2: New scroll items
        JButton aergiaButton = createPowerUpButton(AERGIA_NAME, AERGIA_COST, "Zero acceleration for packets for 20s");
        JButton sisyphusButton = createPowerUpButton(SISYPHUS_NAME, SISYPHUS_COST, "Move network system within radius");
        JButton eliphasButton = createPowerUpButton(ELIPHAS_NAME, ELIPHAS_COST, "Realign packet centers for 30s");

        powerUpsPanel.add(atarButton);
        powerUpsPanel.add(airyamanButton);
        powerUpsPanel.add(anahitaButton);
        powerUpsPanel.add(aergiaButton);
        powerUpsPanel.add(sisyphusButton);
        powerUpsPanel.add(eliphasButton);

        add(powerUpsPanel, BorderLayout.CENTER);

        JButton closeButton = new JButton("Close & Resume Game");
        closeButton.addActionListener(e -> dispose());
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        bottomPanel.add(closeButton);
        add(bottomPanel, BorderLayout.SOUTH);

        updateButtonStates();    }

    private JButton createPowerUpButton(String name, int cost, String description) {
        JButton button = new JButton(String.format("<html>%s (%d Coins)<br><small>%s</small></html>", name, cost, description));
        button.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (gameModel.getCoins() >= cost) {
                    gameModel.purchasePowerUp(name, cost);                    coinsLabel.setText("Coins: " + gameModel.getCoins());
                    Logger.info(name + " bought!");                    updateButtonStates();                } else {
                    JOptionPane.showMessageDialog(ShopDialog.this,
                            "Not enough coins to purchase " + name + ".",
                            "Insufficient Coins",
                            JOptionPane.WARNING_MESSAGE);
                }
            }
        });
        return button;
    }

    private void updateButtonStates() {
        Component[] components = ((JPanel)getContentPane().getComponent(1)).getComponents();        for (Component component : components) {
            if (component instanceof JButton) {
                JButton button = (JButton) component;
                if (button.getText().contains(ATAR_NAME)) {
                    button.setEnabled(gameModel.getCoins() >= ATAR_COST);
                } else if (button.getText().contains(AIRYAMAN_NAME)) {
                    button.setEnabled(gameModel.getCoins() >= AIRYAMAN_COST);
                } else if (button.getText().contains(ANAHITA_NAME)) {
                    button.setEnabled(gameModel.getCoins() >= ANAHITA_COST);
                } else if (button.getText().contains(AERGIA_NAME)) {
                    button.setEnabled(gameModel.getCoins() >= AERGIA_COST);
                } else if (button.getText().contains(SISYPHUS_NAME)) {
                    button.setEnabled(gameModel.getCoins() >= SISYPHUS_COST);
                } else if (button.getText().contains(ELIPHAS_NAME)) {
                    button.setEnabled(gameModel.getCoins() >= ELIPHAS_COST);
                }
            }
        }
    }
} 