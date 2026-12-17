import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

public class Main {
      // Keep the window from shrinking so small that its buttons crowd or clip.
      private static final int MIN_WIDTH = 1024;
      private static final int MIN_HEIGHT = 576;

      void main(String[] args) {
         // Setup
        JFrame frame = new JFrame("Free Meet Manager 1.0");
        frame.setSize(1280, 720);
        frame.setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(null);
        JButton newMeet = new JButton("New Meet");
        JButton openMeet = new JButton("Open Meet File");
        mainPanel.add(newMeet);
        mainPanel.add(openMeet);

        int newMeetWidth = 400;
        int newMeetHeight = 200;
        int newMeetYOffset = 30;

         int openMeetWidth = 200;
         int openMeetHeight = 100;
         int openMeetYOffset = (int) Math.floor((newMeetYOffset-22.5) + newMeetHeight);



        //Scaling
         mainPanel.addComponentListener(new ComponentAdapter() {
             @Override
             public void componentResized(ComponentEvent e) {
                 int nMx = (mainPanel.getWidth() - newMeetWidth) / 2;
                 int nMy = ((mainPanel.getHeight() - newMeetHeight) / 2) + newMeetYOffset;

                 newMeet.setBounds(nMx, nMy, newMeetWidth, newMeetHeight);

                 int oMx = (mainPanel.getWidth() - openMeetWidth) / 2;
                 int oMy = ((mainPanel.getHeight() - openMeetHeight) / 2) + openMeetYOffset;

                 openMeet.setBounds(oMx, oMy, openMeetWidth, openMeetHeight);
             }
         });

         //Button Press Detection

         newMeet.addActionListener(new ActionListener() {
             @Override
             public void actionPerformed(ActionEvent e) {
                 Dimension frameSize = frame.getSize();
                 newMeet(frame, frameSize);
             }
         });

         openMeet.addActionListener(new ActionListener() {
             @Override
             public void actionPerformed(ActionEvent e) {
             }
         });

        frame.add(mainPanel);
        frame.setVisible(true);


     }
    public void newMeet(JFrame frame, Dimension sizeOfFrame){
         clearScreen(frame, 0);
         print("New Meet Created \n \n");
        JPanel newMeetPanel = new JPanel();
        newMeetPanel.setLayout(null);


        clearScreen(frame, 1);
        clearScreen(frame, 0);

        NewMeetGUI.newMeet(sizeOfFrame);

        clearScreen(frame, 1);

        frame.setVisible(false);


    }

    public void clearScreen(JFrame frame, int func){
        if (func == 0) {
            frame.getContentPane().removeAll();
        }
        if (func == 1) {
            frame.getContentPane().revalidate();
            frame.getContentPane().repaint();
        }
    }


    public static void print(String Text) {
         System.out.println(Text);
    }
} // End of class Main
