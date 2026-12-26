/* Imports */

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;



public class UI {

    private static final int MIN_WIDTH = 1024;
    private static final int MIN_HEIGHT = 576;

    public static void showUI(Path dir, String name, Dimension newMeetGUIFrameSize, boolean fullscreen) {
        JFrame mainUIFrame = new JFrame("Meet: " + name);

        /* SETUP JFRAME AND JPANEL */

        mainUIFrame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        mainUIFrame.setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));
        mainUIFrame.setSize(
                Math.max(newMeetGUIFrameSize.width, MIN_WIDTH),
                Math.max(newMeetGUIFrameSize.height, MIN_HEIGHT));

        // Apply fullscreen before showing the window so the maximized state
        // sticks when the previous window was fullscreen too.
        if (fullscreen) {
            mainUIFrame.setExtendedState(
                    mainUIFrame.getExtendedState() | Frame.MAXIMIZED_BOTH);
        }

        JPanel mainUIPanel = new JPanel();
        mainUIFrame.add(mainUIPanel);

        mainUIFrame.setVisible(true);

        // Bring the new window to the front so its controls receive clicks
        // when the previous window was fullscreen.
        SwingUtilities.invokeLater(() -> {
            mainUIFrame.toFront();
            mainUIFrame.requestFocus();
        });
    }



}
