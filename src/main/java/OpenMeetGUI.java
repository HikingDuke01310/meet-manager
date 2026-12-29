import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.nio.file.Path;

public class OpenMeetGUI {

    public static void openMeet(JFrame frame, Dimension frameSize) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Open Meet (.swim)");
        chooser.setFileFilter(new FileNameExtensionFilter("Swim Meet (*.swim)", "swim"));

        if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File selected = chooser.getSelectedFile();
        if (selected == null) {
            return;
        }

        Path swimFile = selected.toPath();
        try {
            boolean fullscreen = Main.isFullscreen(frame);
            UI.openFromSwimFile(swimFile, frameSize, fullscreen);
            frame.setVisible(false);
            frame.dispose();
        } catch (Exception e) {
            Main.showError("Could not open the selected .swim file.\n\n" + Main.describe(e));
        }
    }
}
