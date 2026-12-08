package view.frames;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import utils.SoundManager;

public class LevelSelectionFrame extends JFrame implements ActionListener {

    private JButton level1Button;
    private JButton level2Button;
    private JButton level3Button;
    private JButton level4Button;
    private JButton level5Button;
    private JButton backButton;
    private JFrame parentMenu;

    public LevelSelectionFrame(JFrame parentMenu) {
        this.parentMenu = parentMenu;
        setTitle("Select Level");
        setSize(450, 550);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(parentMenu);
        setLayout(new GridLayout(8, 1, 10, 10));

        level1Button = new JButton("Level 1 - Basic Connection");
        level2Button = new JButton("Level 2 - Shape Compatibility");
        level3Button = new JButton("Level 3 - Complete Network");
        level4Button = new JButton("Level 4 - VPN & Security Test");
        level5Button = new JButton("Level 5 - Bulk Distribution Test");
        backButton = new JButton("Back to Main Menu");

        level1Button.addActionListener(this);
        level2Button.addActionListener(this);
        level3Button.addActionListener(this);
        level4Button.addActionListener(this);
        level5Button.addActionListener(this);
        backButton.addActionListener(this);

        add(createButtonPanel(level1Button));
        add(createButtonPanel(level2Button));
        add(createButtonPanel(level3Button));
        add(createButtonPanel(level4Button));
        add(createButtonPanel(level5Button));
        add(createButtonPanel(backButton));


        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (parentMenu != null && !parentMenu.isVisible()) {
                    parentMenu.setVisible(true);
                }
            }
        });
    }

    private JPanel createButtonPanel(JButton button) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        button.setPreferredSize(new Dimension(200, 40));
        panel.add(button);
        return panel;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (e.getSource() == level1Button) {
            SoundManager.stopSound(SoundManager.SoundEffect.BACKGROUND_MUSIC);
            JFrame mainMenuRef = this.parentMenu;
            SwingUtilities.invokeLater(() -> {
                Level1Frame level1 = new Level1Frame(mainMenuRef);
                level1.setVisible(true);
            });
            this.dispose();
        } else if (e.getSource() == level2Button) {
            SoundManager.stopSound(SoundManager.SoundEffect.BACKGROUND_MUSIC);
            JFrame mainMenuRef = this.parentMenu;
            SwingUtilities.invokeLater(() -> {
                Level2Frame level2 = new Level2Frame(mainMenuRef);
                level2.setVisible(true);
            });
            this.dispose();
        } else if (e.getSource() == level3Button) {
            SoundManager.stopSound(SoundManager.SoundEffect.BACKGROUND_MUSIC);
            JFrame mainMenuRef = this.parentMenu;
            SwingUtilities.invokeLater(() -> {
                Level3Frame level3 = new Level3Frame(mainMenuRef);
                level3.setVisible(true);
            });
            this.dispose();
        } else if (e.getSource() == level4Button) {
            SoundManager.stopSound(SoundManager.SoundEffect.BACKGROUND_MUSIC);
            JFrame mainMenuRef = this.parentMenu;
            SwingUtilities.invokeLater(() -> {
                Level4Frame level4 = new Level4Frame(mainMenuRef);
                level4.setVisible(true);
            });
            this.dispose();
        } else if (e.getSource() == level5Button) {
            SoundManager.stopSound(SoundManager.SoundEffect.BACKGROUND_MUSIC);
            JFrame mainMenuRef = this.parentMenu;
            SwingUtilities.invokeLater(() -> {
                Level5Frame level5 = new Level5Frame(mainMenuRef);
                level5.setVisible(true);
            });
            this.dispose();
        } else if (e.getSource() == backButton) {
            this.dispose();
            if (parentMenu != null) {
                parentMenu.setVisible(true);
            }
        }
    }
} 