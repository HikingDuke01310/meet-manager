import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

import java.io.*;
public class NewMeetGUI {

    public static void newMeet(Dimension MainFrameSize){
        JFrame meetSetupFrame = new JFrame("General Setup");

        /* SETUP JFRAME AND JPANEL */

        meetSetupFrame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        meetSetupFrame.setSize(MainFrameSize.width, MainFrameSize.height);
        JPanel meetSetupPanel = new JPanel();
        meetSetupFrame.add(meetSetupPanel);

        /* SETUP MEET NAME */
        JLabel meetNameLabel = new JLabel("Enter Meet Name:");
        meetNameLabel.setBounds(100, 100, 150, 100);
        JTextField meetNameTextField = new JTextField(25);
        meetNameTextField.setBounds(250, 125, 150, 50);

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

        laneSelection.setBounds(300, 300, 150, 100);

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
        JLabel pathLabel = new JLabel("Enter FULL path to save meet file: ");

        path.setBounds(810, 400, 250, 50);
        pathLabel.setBounds(600, 400, 400, 50);

        meetSetupPanel.add(path);
        meetSetupPanel.add(pathLabel);

        /* SUBMIT BUTTON */

        JButton submit = new JButton("Submit");
        submit.setBounds(500, 500, 400, 100);

        meetSetupPanel.add(submit);

        submit.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
               String meetName = meetNameTextField.getText();
                var length = poolLength.getSelection().getActionCommand();
                var  numberLanes = laneSelection.getSelectedItem();
                String meetDate = dateChooser.getText();
                String defaultPath = path.getText();


                Main.print("Name: " + meetName);
                Main.print("Pool Length:" + length);
                Main.print("Number of Lanes: " + (String) numberLanes);
                Main.print("Meet Date: " + meetDate);

               writeFile(defaultPath, meetName, length, (String) numberLanes, meetDate);

               MeetInterface.showMeetInterface(meetSetupFrame.getSize());

                meetSetupFrame.getContentPane().removeAll();
                meetSetupFrame.setVisible(false);






            }
        });


        /* FINAL SETUP */
        meetSetupPanel.add(meetNameLabel);
        meetSetupPanel.add(meetNameTextField);
        meetSetupPanel.setLayout(null);
        meetSetupFrame.setVisible(true);

        meetSetupPanel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                //Resizer.resize(meetSetupPanel, meetNameLabel, 100, 100, 150, 100);
                //Resizer.resize(meetSetupPanel, poolLengthLabel, 100, 200, 150, 100);
            }
        });

    }

    public static void writeFile(String path, String fileName, String poolLength, String numberLanes, String date){
        try {
            // Create the file
            File file = new File(path, fileName + ".swim");

            if (file.createNewFile()) {
                System.out.println("File created: " + file.getName());
            } else {
                System.out.println("File already exists.");
            }

            // Write data to the file
            FileWriter writer = new FileWriter(file);

            writer.write(fileName + "\n");
            writer.write(poolLength + "\n");
            writer.write(numberLanes + "\n");
            writer.write(date + "\n");

            writer.close();

            System.out.println("Data successfully written!");

        } catch (IOException e) {
            System.err.println("An error occurred.");
            e.printStackTrace();
        }
    }

}