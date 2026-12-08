package view.dialogs;

import model.game.GameModel;
import model.networks.NetworkSystem;
import utils.NetworkDesignSaver;
import utils.Logger;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/**
 * Phase 2: Save/Load Dialog for network designs
 * Allows players to save and load their network configurations
 */
public class SaveLoadDialog extends JDialog {
    private GameModel gameModel;
    private int level;
    private JList<String> designList;
    private DefaultListModel<String> listModel;
    private JTextField saveNameField;
    private JButton saveButton;
    private JButton loadButton;
    private JButton deleteButton;
    private boolean designWasLoaded = false;
    
    public SaveLoadDialog(JFrame parent, GameModel gameModel, int level) {
        super(parent, "Save/Load Network Designs - Level " + level, true);
        this.gameModel = gameModel;
        this.level = level;
        
        setSize(500, 400);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout());
        
        initializeComponents();
        refreshDesignList();
        updateButtonStates();
    }
    
    private void initializeComponents() {
        // Title panel
        JPanel titlePanel = new JPanel(new FlowLayout());
        JLabel titleLabel = new JLabel("Network Design Manager");
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        titlePanel.add(titleLabel);
        add(titlePanel, BorderLayout.NORTH);
        
        // Main content panel
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        // Saved designs list
        JPanel listPanel = new JPanel(new BorderLayout());
        listPanel.setBorder(BorderFactory.createTitledBorder("Saved Designs"));
        
        listModel = new DefaultListModel<>();
        designList = new JList<>(listModel);
        designList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        designList.addListSelectionListener(e -> updateButtonStates());
        
        JScrollPane listScrollPane = new JScrollPane(designList);
        listScrollPane.setPreferredSize(new Dimension(300, 200));
        listPanel.add(listScrollPane, BorderLayout.CENTER);
        
        mainPanel.add(listPanel, BorderLayout.CENTER);
        
        // Save panel
        JPanel savePanel = new JPanel(new BorderLayout(5, 5));
        savePanel.setBorder(BorderFactory.createTitledBorder("Save Current Design"));
        
        saveNameField = new JTextField();
        saveNameField.addActionListener(e -> saveCurrentDesign());
        
        // Add listener to update button states when text changes
        saveNameField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { updateButtonStates(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { updateButtonStates(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { updateButtonStates(); }
        });
        
        saveButton = new JButton("Save Design");
        saveButton.addActionListener(e -> saveCurrentDesign());
        
        JPanel saveInputPanel = new JPanel(new BorderLayout(5, 0));
        saveInputPanel.add(new JLabel("Design Name:"), BorderLayout.WEST);
        saveInputPanel.add(saveNameField, BorderLayout.CENTER);
        saveInputPanel.add(saveButton, BorderLayout.EAST);
        
        savePanel.add(saveInputPanel, BorderLayout.CENTER);
        
        // Add instruction label
        JLabel saveInstruction = new JLabel("Enter a name and click Save to store the current network design");
        saveInstruction.setFont(new Font("SansSerif", Font.ITALIC, 12));
        saveInstruction.setForeground(Color.GRAY);
        savePanel.add(saveInstruction, BorderLayout.SOUTH);
        
        mainPanel.add(savePanel, BorderLayout.SOUTH);
        
        add(mainPanel, BorderLayout.CENTER);
        
        // Button panel
        JPanel buttonPanel = new JPanel(new FlowLayout());
        
        loadButton = new JButton("Load Selected");
        loadButton.addActionListener(e -> loadSelectedDesign());
        
        deleteButton = new JButton("Delete Selected");
        deleteButton.addActionListener(e -> deleteSelectedDesign());
        
        JButton refreshButton = new JButton("Refresh List");
        refreshButton.addActionListener(e -> refreshDesignList());
        
        JButton closeButton = new JButton("Close");
        closeButton.addActionListener(e -> dispose());
        
        buttonPanel.add(loadButton);
        buttonPanel.add(deleteButton);
        buttonPanel.add(refreshButton);
        buttonPanel.add(closeButton);
        
        add(buttonPanel, BorderLayout.SOUTH);
    }
    
    private void refreshDesignList() {
        listModel.clear();
        List<String> savedDesigns = NetworkDesignSaver.getSavedDesigns(level);
        for (String design : savedDesigns) {
            listModel.addElement(design);
        }
        updateButtonStates();
    }
    
    private void updateButtonStates() {
        boolean hasSelection = designList.getSelectedValue() != null;
        boolean hasText = saveNameField.getText().trim().length() > 0;
        
        // Allow saving when game is not actively executing (paused, design mode, or stopped)
        boolean canSaveLoad = !gameModel.isGameExecuting();
        
        loadButton.setEnabled(hasSelection && canSaveLoad);
        deleteButton.setEnabled(hasSelection);
        saveButton.setEnabled(hasText && canSaveLoad);
        
        if (gameModel.isGameExecuting()) {
            saveNameField.setEnabled(false);
            saveNameField.setToolTipText("Cannot save while game is actively executing - pause first");
        } else {
            saveNameField.setEnabled(true);
            saveNameField.setToolTipText("Enter a name for your design");
        }
    }
    
    private void saveCurrentDesign() {
        String designName = saveNameField.getText().trim();
        
        if (designName.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "Please enter a name for your design.", 
                "No Name Provided", 
                JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        if (gameModel.isGameExecuting()) {
            JOptionPane.showMessageDialog(this,
                "Cannot save design while game is actively executing.\nPause the game first.",
                "Game Executing",
                JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // Check if design already exists
        if (listModel.contains(designName)) {
            int result = JOptionPane.showConfirmDialog(this,
                "A design with this name already exists.\nDo you want to overwrite it?",
                "Design Exists",
                JOptionPane.YES_NO_OPTION);
            
            if (result != JOptionPane.YES_OPTION) {
                return;
            }
        }
        
        // Add progress feedback
        saveButton.setEnabled(false);
        saveButton.setText("Saving...");
        
        try {
            Logger.info("SaveLoadDialog: Starting save operation for design: " + designName);
            boolean success = NetworkDesignSaver.saveDesign(gameModel.getNetworkModel(), designName, level);
            
            if (success) {
                JOptionPane.showMessageDialog(this,
                    "Design saved successfully!",
                    "Save Complete",
                    JOptionPane.INFORMATION_MESSAGE);
                
                saveNameField.setText("");
                refreshDesignList();
                
                // Select the newly saved design
                designList.setSelectedValue(designName, true);
                Logger.info("SaveLoadDialog: Save operation completed successfully");
            } else {
                JOptionPane.showMessageDialog(this,
                    "Failed to save design.\nCheck console for details.",
                    "Save Failed",
                    JOptionPane.ERROR_MESSAGE);
                Logger.warn("SaveLoadDialog: Save operation failed");
            }
        } catch (Exception e) {
            Logger.error("SaveLoadDialog: Exception during save operation", e);
            JOptionPane.showMessageDialog(this,
                "Error saving design: " + e.getMessage(),
                "Save Error",
                JOptionPane.ERROR_MESSAGE);
        } finally {
            // Reset button state
            saveButton.setText("Save Design");
            updateButtonStates();
        }
    }
    
    private void loadSelectedDesign() {
        String selectedDesign = designList.getSelectedValue();
        
        if (selectedDesign == null) {
            JOptionPane.showMessageDialog(this,
                "Please select a design to load.",
                "No Design Selected",
                JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        if (gameModel.isGameExecuting()) {
            JOptionPane.showMessageDialog(this,
                "Cannot load design while game is actively executing.\nPause the game first.",
                "Game Executing",
                JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // Confirm if current design will be lost
        if (!gameModel.getNetworkModel().getSystems().isEmpty()) {
            int result = JOptionPane.showConfirmDialog(this,
                "Loading a design will replace your current network.\nAre you sure you want to continue?",
                "Confirm Load",
                JOptionPane.YES_NO_OPTION);
            
            if (result != JOptionPane.YES_OPTION) {
                return;
            }
        }
        
        boolean success;
        try {
            success = NetworkDesignSaver.loadDesign(gameModel.getNetworkModel(), selectedDesign, level);
        } catch (RuntimeException e) {
            // Handle insufficient coins for curves
            if (e.getMessage().contains("Insufficient coins")) {
                JOptionPane.showMessageDialog(this,
                    "Cannot load design: " + e.getMessage() + "\n\n" +
                    "Earn more coins by completing levels or use a design with fewer curves.",
                    "Insufficient Coins",
                    JOptionPane.WARNING_MESSAGE);
                return;
            } else {
                throw e; // Re-throw other runtime exceptions
            }
        }
        
        if (success) {
            designWasLoaded = true;
            
            // Force complete UI refresh regardless of game state
            
            // Reset game state to design mode to ensure clean state
            if (gameModel.isGameRunning()) {
                gameModel.reDesign(); // This resets to design mode
            }
            
            // Update all UI elements
            gameModel.triggerStatsUpdate();
            
            // Force network panel to refresh by updating the network model state
            gameModel.getNetworkModel().updateTotalWireLength();
            
            // Update all system indicator states
            for (NetworkSystem system : gameModel.getNetworkModel().getSystems()) {
                system.updateIndicatorState();
            }
            
            Logger.info("SaveLoadDialog: Design loaded successfully");
            
            JOptionPane.showMessageDialog(this,
                "Design loaded successfully!",
                "Load Complete",
                JOptionPane.INFORMATION_MESSAGE);
            
            dispose(); // Close dialog after successful load
        } else {
            JOptionPane.showMessageDialog(this,
                "Failed to load design.\nCheck console for details.",
                "Load Failed",
                JOptionPane.ERROR_MESSAGE);
        }
    }
    
    private void deleteSelectedDesign() {
        String selectedDesign = designList.getSelectedValue();
        
        if (selectedDesign == null) {
            JOptionPane.showMessageDialog(this,
                "Please select a design to delete.",
                "No Design Selected",
                JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        int result = JOptionPane.showConfirmDialog(this,
            "Are you sure you want to delete the design \"" + selectedDesign + "\"?\nThis action cannot be undone.",
            "Confirm Delete",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
        
        if (result == JOptionPane.YES_OPTION) {
            boolean success = NetworkDesignSaver.deleteDesign(selectedDesign, level);
            
            if (success) {
                JOptionPane.showMessageDialog(this,
                    "Design deleted successfully.",
                    "Delete Complete",
                    JOptionPane.INFORMATION_MESSAGE);
                
                refreshDesignList();
            } else {
                JOptionPane.showMessageDialog(this,
                    "Failed to delete design.\nCheck console for details.",
                    "Delete Failed",
                    JOptionPane.ERROR_MESSAGE);
            }
        }
    }
    
    /**
     * Check if a design was loaded during this dialog session
     */
    public boolean wasDesignLoaded() {
        return designWasLoaded;
    }
}
