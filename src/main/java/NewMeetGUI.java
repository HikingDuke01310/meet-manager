import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;

public class NewMeetGUI {

    // Smallest window size that still keeps every element clear of its
    // neighbours; below this the fixed-size components would crowd together.
    private static final int MIN_WIDTH = 1024;
    private static final int MIN_HEIGHT = 576;

    public static void newMeet(Dimension MainFrameSize, boolean fullscreen){
        JFrame meetSetupFrame = new JFrame("General Setup");

        /* SETUP JFRAME AND JPANEL */

        meetSetupFrame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        meetSetupFrame.setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));
        meetSetupFrame.setSize(
                Math.max(MainFrameSize.width, MIN_WIDTH),
                Math.max(MainFrameSize.height, MIN_HEIGHT));

        // Apply fullscreen before showing the window so the maximized state
        // sticks when the previous window was fullscreen too.
        if (fullscreen) {
            meetSetupFrame.setExtendedState(
                    meetSetupFrame.getExtendedState() | Frame.MAXIMIZED_BOTH);
        }

        JPanel meetSetupPanel = new JPanel();
        meetSetupFrame.add(meetSetupPanel);

        /* SETUP MEET NAME */
        JLabel meetNameLabel = new JLabel("Enter Meet Name:");
        meetNameLabel.setBounds(100, 100, 150, 100);
        JTextField meetNameTextField = new JTextField();
        meetNameTextField.setBounds(250, 125, 500, 50);

        meetNameTextField.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String text = meetNameTextField.getText();
                Main.print(text);
            }
        });

        /* SETUP POOL LENGTH */
        JLabel poolLengthLabel = new JLabel("Enter Pool Length:");
        poolLengthLabel.setBounds(100, 200, 150, 100);


        JRadioButton SC = new JRadioButton("Short Course (25m)");
        SC.setActionCommand("Short Course");
        SC.setBounds(300, 200, 200, 50);
        JRadioButton LC = new JRadioButton("Long Course (50m)");
        LC.setActionCommand("Long Course");
        LC.setBounds(500, 200, 200, 50);
        JRadioButton SCyd = new JRadioButton("25 yards");
        SCyd.setActionCommand("25 yards");
        SCyd.setBounds(300, 250, 200, 50);
        JRadioButton LCyd = new JRadioButton("50 yards");
        LCyd.setActionCommand("50 yards");
        LCyd.setBounds(500, 250, 200, 50);


        ButtonGroup poolLength = new ButtonGroup();
        poolLength.add(SC);
        poolLength.add(LC);
        poolLength.add(SCyd);
        poolLength.add(LCyd);

        meetSetupPanel.add(SC);
        meetSetupPanel.add(LC);
        meetSetupPanel.add(SCyd);
        meetSetupPanel.add(LCyd);
        meetSetupPanel.add(poolLengthLabel);

        /* LANE SETUP */

        JComboBox laneSelection = new JComboBox();

        laneSelection.addItem("4 lanes");
        laneSelection.addItem("5 lanes");
        laneSelection.addItem("6 lanes");
        laneSelection.addItem("7 lanes");
        laneSelection.addItem("8 lanes");
        laneSelection.addItem("9 lanes");
        laneSelection.addItem("10 lanes");

        laneSelection.setBounds(300, 336, 150, 28);

        meetSetupPanel.add(laneSelection);


        /* DATES */

       JTextField dateChooser = new JTextField();
       JLabel dateLabel = new JLabel("Enter Meet Date (DD/MM/YYYY):");
        dateChooser.setBounds(300, 400, 250, 50);
        dateLabel.setBounds(100, 400, 250, 50);

        meetSetupPanel.add(dateChooser);
        meetSetupPanel.add(dateLabel);

        /* PATH */

        JTextField path = new JTextField();
        JLabel pathLabel = new JLabel("Enter save folder: ");

        path.setBounds(810, 400, 200, 50);
        pathLabel.setBounds(600, 400, 400, 50);

        meetSetupPanel.add(path);
        meetSetupPanel.add(pathLabel);

        /* SUBMIT BUTTON */

        JButton submit = new JButton("Submit");
        submit.setBounds(500, 500, 360, 80);

        meetSetupPanel.add(submit);

        submit.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
               String meetName = meetNameTextField.getText().trim();
                ButtonModel selection = poolLength.getSelection();
                String length = selection == null ? null : selection.getActionCommand();
                var numberLanes = (String) laneSelection.getSelectedItem();
                String meetDate = dateChooser.getText().trim();
                String defaultPath = path.getText().trim();

                if (meetName.isEmpty()) {
                    Main.showError("Please enter a meet name.");
                    return;
                }

                if (length == null) {
                    Main.showError("Please choose a pool length.");
                    return;
                }

                if (meetDate.isEmpty()) {
                    Main.showError("Please enter the meet date (DD/MM/YYYY).");
                    return;
                }

                if (defaultPath.isEmpty()) {
                    Main.showError("Please enter the full path to the folder where the meet file should be saved.");
                    return;
                }

                Main.print("Name: " + meetName);
                Main.print("Pool Length:" + length);
                Main.print("Number of Lanes: " + numberLanes);
                Main.print("Meet Date: " + meetDate);

                if (Main.hasIllegalCharacters(meetName)) {
                    Main.showInfo(
                            "Illegal characters were replaced with underscores.\n\n"
                                    + "Meet name: " + meetName + "\n"
                                    + "Folder/file name: " + Main.fileNameFor(meetName)
                    );
                }

                Path meetFolder = writeFile(defaultPath, meetName, length, numberLanes, meetDate);

                if (meetFolder == null) {
                    return;
                }

                Path sheet = Main.genEventSheet(meetName, meetDate, meetFolder.toString());

                // Remember the window state before hiding it so the next
                // window can stay fullscreen too.
                Dimension setupFrameSize = meetSetupFrame.getSize();
                boolean fullscreen = Main.isFullscreen(meetSetupFrame);

                meetSetupFrame.getContentPane().removeAll();
                meetSetupFrame.setVisible(false);

                if (sheet != null) {
                    JOptionPane.showMessageDialog(
                            null,
                            "Meet folder created:\n"
                                    + meetFolder.toAbsolutePath()
                                    + "\n\nEvent spreadsheet:\n"
                                    + sheet.toAbsolutePath(),
                            "Free Meet Manager",
                            JOptionPane.INFORMATION_MESSAGE
                    );
                }

                // Pass the sanitized name, created meet folder and window state to the next screen.
                UI.showUI(meetFolder, Main.fileNameFor(meetName), setupFrameSize, fullscreen);
            }
        });


        /* FINAL SETUP */
        meetSetupPanel.add(meetNameLabel);
        meetSetupPanel.add(meetNameTextField);
        meetSetupPanel.setLayout(null);

        // Attach the listener BEFORE the frame is shown, so the panel's initial
        // layout event is always seen and the design-size baseline is captured
        // from the original bounds (not from the user's first resize).
        meetSetupPanel.addComponentListener(new ComponentAdapter() {
            @Override
            /* WINDOW RESIZING */ public void componentResized(ComponentEvent e) {
                // Each call keeps the component's original size and moves it
                // proportionally with the panel.
                Resizer.resize(meetSetupPanel, meetNameLabel, 100, 100, 150, 100);
                Resizer.resize(meetSetupPanel, meetNameTextField, 250, 125, 150, 50);
                // Keep each text field right beside its label instead of letting
                // the gap between them grow as the window gets wider.
                meetNameTextField.setLocation(meetNameLabel.getX() + (250 - 100), meetNameTextField.getY());
                Resizer.resize(meetSetupPanel, poolLengthLabel, 100, 200, 150, 100);
                Resizer.resize(meetSetupPanel, SC, 300, 200, 200, 50);
                Resizer.resize(meetSetupPanel, LC, 500, 200, 200, 50);
                Resizer.resize(meetSetupPanel, SCyd, 300, 250, 200, 50);
                Resizer.resize(meetSetupPanel, LCyd, 500, 250, 200, 50);
                // Keep the right-hand radios a fixed 200px from the left-hand
                // ones so the two columns never crowd each other on narrow windows.
                LC.setLocation(SC.getX() + (500 - 300), LC.getY());
                LCyd.setLocation(SCyd.getX() + (500 - 300), LCyd.getY());
                Resizer.resize(meetSetupPanel, laneSelection, 300, 336, 150, 28);
                Resizer.resize(meetSetupPanel, dateLabel, 100, 400, 250, 50);
                Resizer.resize(meetSetupPanel, dateChooser, 300, 400, 250, 50);
                // Keep each text field right beside its label instead of letting
                // the gap between them grow as the window gets wider.
                dateChooser.setLocation(dateLabel.getX() + (300 - 100), dateChooser.getY());
                Resizer.resize(meetSetupPanel, pathLabel, 600, 400, 400, 50);
                Resizer.resize(meetSetupPanel, path, 810, 400, 250, 50);
                // On narrow windows keep the path pair to the right of the date
                // field so the two rows never run into each other.
                int minPathLabelX = dateChooser.getX() + dateChooser.getWidth() + 16;
                if (pathLabel.getX() < minPathLabelX) {
                    pathLabel.setLocation(minPathLabelX, pathLabel.getY());
                }
                // Keep the path field right beside its label.
                path.setLocation(pathLabel.getX() + (810 - 600), path.getY());
                Resizer.resize(meetSetupPanel, submit, 500, 500, 360, 80);
                // Never let the button hang off the panel.
                submit.setLocation(
                        Math.max(8, Math.min(submit.getX(), meetSetupPanel.getWidth() - submit.getWidth() - 8)),
                        Math.max(8, Math.min(submit.getY(), meetSetupPanel.getHeight() - submit.getHeight() - 8)));
            }
        });

        meetSetupFrame.setVisible(true);

        // Bring the new window to the front so its controls receive clicks
        // when the previous window was fullscreen.
        SwingUtilities.invokeLater(() -> {
            meetSetupFrame.toFront();
            meetSetupFrame.requestFocus();
        });

    }

    /**
     * Creates a folder for the meet inside the chosen directory, writes the
     * meet file into it, and returns that folder so the spreadsheet can be
     * placed alongside it. Returns null when anything failed.
     */
    public static Path writeFile(String path, String fileName, String poolLength, String numberLanes, String date){
        try {
            // The typed path is a folder; "~" is expanded to the home folder
            // and we make sure the folder really exists before writing.
            Path directory = Main.expandUserPath(path).toAbsolutePath();

            if (!Files.isDirectory(directory)) {
                Main.showError(
                        "The folder does not exist:\n" + directory
                );
                return null;
            }

            if (!Files.isWritable(directory)) {
                Main.showError(
                        "The folder is not writable:\n" + directory
                );
                return null;
            }

            String safeName = Main.fileNameFor(fileName);

            // Create a new folder for this meet's files.
            Path meetFolder = directory.resolve(safeName);

            try {
                Files.createDirectories(meetFolder);
            } catch (IOException e) {
                Main.showError(
                        "Could not create the meet folder:\n" + meetFolder
                                + "\n\n" + e.getMessage()
                );
                return null;
            }

            if (!Files.isWritable(meetFolder)) {
                Main.showError(
                        "The meet folder is not writable:\n" + meetFolder
                );
                return null;
            }

            // Create the file inside the new meet folder
            File file = meetFolder.resolve(safeName + ".swim").toFile();

            if (file.createNewFile()) {
                System.out.println("File created: " + file.getName());
            } else {
                System.out.println("File already exists.");
            }

            // Write data to the file
            try (FileWriter writer = new FileWriter(file)) {

                writer.write(fileName + "\n");
                writer.write(poolLength + "\n");
                writer.write(numberLanes + "\n");
                writer.write(date + "\n");
            }

            System.out.println("Data successfully written!");

            return meetFolder;

        } catch (IOException e) {

            System.err.println("An error occurred.");

            e.printStackTrace();

            Main.showError("Could not create the meet file.\n\n" + e.getMessage());

            return null;
        }
    }

}