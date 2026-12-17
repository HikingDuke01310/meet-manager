import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

import java.io.*;

public class MeetInterface {

    // Keep the window from shrinking so small that its contents crowd or clip.
    private static final int MIN_WIDTH = 1024;
    private static final int MIN_HEIGHT = 576;

    public static void showMeetInterface(Dimension frameSize){

        /* SETTING UP JFRAME */
        JFrame meetUI = new JFrame();
        meetUI.setSize((int) frameSize.getWidth(), (int) frameSize.getHeight());
        meetUI.setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));

        meetUI.setVisible(true);

        /* SETTING UP JPANEL */

        /* SET UP MAIN UI*/






    }

}
