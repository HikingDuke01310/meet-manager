import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatIntelliJLaf;
import com.formdev.flatlaf.extras.FlatSVGIcon;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.prefs.Preferences;
import java.util.regex.Pattern;

public class Main {
      // Keep the window from shrinking so small that its buttons crowd or clip.
      private static final int MIN_WIDTH = 1024;
      private static final int MIN_HEIGHT = 576;

      // Name of the template sheet, both as a file on disk and as a resource
      // bundled inside the jar. Keeping the bundled copy means the generator
      // still works after the on-disk master sheet has been moved or deleted.
      private static final String TEMPLATE_FILE = "MasterEventSheet.xlsx";
      private static final String TEMPLATE_RESOURCE = "/" + TEMPLATE_FILE;

      // Folder used when the caller does not provide a save location and no
      // writable "output" folder exists next to the working directory.
      private static final String DEFAULT_OUTPUT_FOLDER = "Free Meet Manager";

      // Characters that cannot be used in folder or file names, plus spaces.
      private static final Pattern ILLEGAL_NAME_CHARACTERS =
              Pattern.compile("[\\\\/:*?\"<>.| ]");

      private static final String THEME_PREF_KEY = "theme";
      private static final Preferences PREFS =
              Preferences.userNodeForPackage(Main.class);

      void main(String[] args) {
        applySavedTheme();

         // Setup
        JFrame frame = new JFrame("Free Meet Manager 1.0");
        frame.setSize(1280, 720);
        frame.setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel mainPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.insets = new Insets(0, 0, 8, 0);

        JLabel titleLabel = new JLabel("Free Meet Manager");
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 28f));
        gbc.gridy = 0;
        mainPanel.add(titleLabel, gbc);

        JLabel subtitleLabel = new JLabel("Simple swim meet setup and event management");
        subtitleLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 24, 0);
        mainPanel.add(subtitleLabel, gbc);

        JButton newMeet = new JButton("New Meet");
        newMeet.setPreferredSize(new Dimension(320, 55));
        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 12, 0);
        mainPanel.add(newMeet, gbc);

        JButton openMeet = new JButton("Open Meet File");
        openMeet.setPreferredSize(new Dimension(320, 55));
        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 20, 0);
        mainPanel.add(openMeet, gbc);

        JToggleButton themeButton = createThemeToggleButton();
        gbc.gridy = 4;
        gbc.insets = new Insets(0, 0, 0, 0);
        mainPanel.add(themeButton, gbc);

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
                 Dimension frameSize = frame.getSize();
                 OpenMeetGUI.openMeet(frame, frameSize);
             }
         });

        frame.add(mainPanel);
        frame.setVisible(true);


     }

    // ========================================================
    // THEME (FlatLaf light / dark)
    // ========================================================

    public static boolean isDarkMode() {
        return "dark".equalsIgnoreCase(PREFS.get(THEME_PREF_KEY, "light"));
    }

    public static void applySavedTheme() {
        applyTheme(isDarkMode());
    }

    public static void setDarkMode(boolean dark) {
        PREFS.put(THEME_PREF_KEY, dark ? "dark" : "light");
        applyTheme(dark);
    }

    private static void applyTheme(boolean dark) {
        try {
            if (dark) {
                FlatDarculaLaf.setup();
            } else {
                FlatIntelliJLaf.setup();
            }
        } catch (Exception e) {
            System.err.println("Could not apply theme: " + describe(e));
        }

        SwingUtilities.invokeLater(() -> {
            for (Window window : Window.getWindows()) {
                SwingUtilities.updateComponentTreeUI(window);
                window.repaint();
            }
        });
    }

    private static final DateTimeFormatter MEET_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    public static boolean isValidMeetDate(String value) {
        if (value == null) {
            return false;
        }
        String trimmed = value.trim();
        if (!trimmed.matches("\\d{2}/\\d{2}/\\d{4}")) {
            return false;
        }
        try {
            LocalDate.parse(trimmed, MEET_DATE_FORMAT);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static JToggleButton createThemeToggleButton() {
        Icon sunIcon = loadThemeIcon("sun.svg", 14);
        Icon moonIcon = loadThemeIcon("moon.svg", 14);

        ThemeSwitch toggle = new ThemeSwitch(sunIcon, moonIcon);
        toggle.setSelected(isDarkMode());
        toggle.setToolTipText(isDarkMode()
                ? "Switch to light mode"
                : "Switch to dark mode");
        toggle.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                boolean dark = toggle.isSelected();
                setDarkMode(dark);
                toggle.setToolTipText(dark
                        ? "Switch to light mode"
                        : "Switch to dark mode");
                toggle.repaint();
            }
        });
        return toggle;
    }

    private static Icon loadThemeIcon(String fileName, int size) {
        try {
            String svg = readThemeSvg(fileName);
            if (svg != null) {
                FlatSVGIcon icon = new FlatSVGIcon(new ByteArrayInputStream(
                        prepareSvg(svg).getBytes(StandardCharsets.UTF_8)));
                if (icon.hasFound()) {
                    return icon.derive(size, size);
                }
            }
        } catch (IOException ignored) {
            // Return null below so the switch still renders without icons.
        }

        return null;
    }

    private static String readThemeSvg(String fileName) throws IOException {
        try (InputStream in = Main.class.getResourceAsStream("/" + fileName)) {
            if (in != null) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        }

        // Fall back to the source folder when running from an IDE build
        // that has not copied src/ resources yet.
        Path fallback = Paths.get("src", fileName);
        if (Files.isReadable(fallback)) {
            return Files.readString(fallback);
        }

        return null;
    }

    private static String prepareSvg(String svg) {
        // SVGs from SVG Repo carry style="width: 1em; height: 1em;
        // overflow: hidden; ...". JSVG mis-scales the viewBox when that
        // style is present, clipping the right and bottom edges.
        String cleaned = svg.replaceAll("\\s+style=\"[^\"]*\"", "");
        cleaned = cleaned.replaceAll("\\s+class=\"[^\"]*\"", "");
        return cleaned;
    }

    /**
     * Small pill-shaped light/dark switch with the active icon in its knob.
     */
    private static class ThemeSwitch extends JToggleButton {
        private static final int TRACK_WIDTH = 56;
        private static final int TRACK_HEIGHT = 28;

        private final Icon sunIcon;
        private final Icon moonIcon;

        ThemeSwitch(Icon sunIcon, Icon moonIcon) {
            this.sunIcon = sunIcon;
            this.moonIcon = moonIcon;

            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setFocusable(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(TRACK_WIDTH, TRACK_HEIGHT));
            setMinimumSize(new Dimension(TRACK_WIDTH, TRACK_HEIGHT));
            setMaximumSize(new Dimension(TRACK_WIDTH, TRACK_HEIGHT));
            getAccessibleContext().setAccessibleName("Dark mode switch");
            getAccessibleContext().setAccessibleDescription(
                    "Switch between light and dark mode");

            getModel().addChangeListener(e -> repaint());
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            int width = getWidth();
            int height = getHeight();
            int trackHeight = Math.min(TRACK_HEIGHT, height - 2);
            int trackY = (height - trackHeight) / 2;
            boolean dark = isSelected();

            Color trackColor = dark
                    ? new Color(0x4C6EF5)
                    : new Color(0x9AA7B8);
            if (isEnabled() && getModel().isRollover()) {
                trackColor = dark
                        ? new Color(0x5C7CFA)
                        : new Color(0x8896A8);
            }
            g2.setColor(trackColor);
            g2.fillRoundRect(1, trackY, width - 2, trackHeight,
                    trackHeight, trackHeight);

            int knobSize = trackHeight - 6;
            int knobX = dark ? width - knobSize - 4 : 4;
            int knobY = (height - knobSize) / 2;

            g2.setColor(new Color(0, 0, 0, 35));
            g2.fillOval(knobX, knobY + 1, knobSize, knobSize);
            g2.setColor(new Color(255, 255, 255));
            g2.fillOval(knobX, knobY, knobSize, knobSize);

            Icon icon = dark ? moonIcon : sunIcon;
            if (icon != null) {
                int iconX = knobX + (knobSize - icon.getIconWidth()) / 2;
                int iconY = knobY + (knobSize - icon.getIconHeight()) / 2;
                icon.paintIcon(this, g2, iconX, iconY);
            }

            g2.dispose();
        }
    }
    public void newMeet(JFrame frame, Dimension sizeOfFrame){
         boolean fullscreen = isFullscreen(frame);

         clearScreen(frame, 0);
         print("New Meet Created \n \n");
        JPanel newMeetPanel = new JPanel();
        newMeetPanel.setLayout(null);


        clearScreen(frame, 1);
        clearScreen(frame, 0);

        // Hide the previous window before opening the next one, so the new
        // window can take focus properly (especially when the previous window
        // was in fullscreen).
        frame.setVisible(false);

        NewMeetGUI.newMeet(sizeOfFrame, fullscreen);


    }

    /**
     * True when the frame is maximized or in fullscreen mode. On macOS the
     * green fullscreen button can fill the screen without setting
     * MAXIMIZED_BOTH, so the screen bounds are checked as a fallback too.
     */
    public static boolean isFullscreen(JFrame frame) {

        if (frame == null) {
            return false;
        }

        if ((frame.getExtendedState() & Frame.MAXIMIZED_BOTH)
                == Frame.MAXIMIZED_BOTH) {
            return true;
        }

        GraphicsConfiguration config = frame.getGraphicsConfiguration();

        if (config == null) {
            return false;
        }

        if (config.getDevice().getFullScreenWindow() == frame) {
            return true;
        }

        Rectangle screen = config.getBounds();

        return frame.getWidth() >= screen.width
                && frame.getHeight() >= screen.height;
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



    /**
     * Builds the event workbook from the master template.
     *
     * @param saveDirectory folder the meet file was saved to; when null or not
     *                      usable, a fallback output folder is chosen.
     * @return the generated workbook, or null when generation failed.
     */
    public static Path genEventSheet(String name, String date, String saveDirectory){

        Path destination;

        try {

            Path outputDirectory = resolveOutputDirectory(saveDirectory);

            destination = outputDirectory.resolve(fileNameFor(name) + ".xlsx");

            WorkbookCopier copier = new WorkbookCopier();

            System.out.println("==================================");
            System.out.println("     EXCEL WORKBOOK REBUILDER");
            System.out.println("==================================");

            System.out.println("Analyzing master workbook...");

            WorkbookBlueprint blueprint;

            // Open the template from a stream so it can come either from a
            // real file or from inside the packaged jar.
            try (InputStream template = openTemplate()) {

                blueprint = copier.analyse(template);
            }

            System.out.println("Analysis completed.");
            System.out.println("Worksheets found: " + blueprint.sheets.size());

            System.out.println("Reconstructing workbook...");

            copier.setCellValue(blueprint, "Sheet1", "B1", name);
            copier.setCellValue(blueprint, "Sheet1", "B2", date);
            copier.generate(blueprint, destination);

            System.out.println("----------------------------------");
            System.out.println("Workbook successfully recreated!");
            System.out.println("Output: " + destination.toAbsolutePath());
            System.out.println("----------------------------------");

            return destination;

        } catch (Exception e) {

            System.err.println("ERROR: Workbook reconstruction failed.");

            e.printStackTrace();

            showError(
                    "Could not create the event spreadsheet.\n\n"
                            + describe(e)
            );

            return null;
        }
    }

    /**
     * Opens the master template, preferring a real file so it can be edited
     * without rebuilding, and falling back to the copy bundled in the jar.
     */
    private static InputStream openTemplate() throws IOException {

        // 1. Explicit override, handy for testing or custom templates.
        String override = System.getProperty("meetmanager.template");

        if (override != null && !override.isBlank()) {

            Path custom = Paths.get(override);

            if (Files.isReadable(custom)) {
                return Files.newInputStream(custom);
            }
        }

        // 2. A master sheet sitting next to the working directory or in src,
        //    which is where it lives when running from source.
        for (Path candidate : new Path[]{
                Paths.get(TEMPLATE_FILE),
                Paths.get("src", TEMPLATE_FILE)
        }) {

            if (Files.isReadable(candidate)) {
                return Files.newInputStream(candidate);
            }
        }

        // 3. The copy packaged into the application jar. This is what keeps
        //    the generator working inside the .app, and after the on-disk
        //    master sheet has been deleted.
        InputStream bundled =
                Main.class.getResourceAsStream(TEMPLATE_RESOURCE);

        if (bundled != null) {
            return bundled;
        }

        throw new FileNotFoundException(
                "Master template not found. Looked for " + TEMPLATE_FILE
                        + " on disk and inside the application."
        );
    }

    /**
     * Turns user-typed paths into a real path, expanding a leading "~" to the
     * current user's home folder so "~/meets" works instead of
     * "/Users/username/meets". Every other form is left as typed.
     */
    public static Path expandUserPath(String rawPath) {

        String text = rawPath == null ? "" : rawPath.trim();

        if (text.equals("~")
                || text.startsWith("~/")
                || text.startsWith("~\\")) {

            String home = System.getProperty("user.home", ".");

            String rest = text.length() > 1 ? text.substring(2) : "";

            if (rest.isEmpty()) {
                return Paths.get(home);
            }

            // On Windows the separator may be "\" while the home path uses "\"
            // too; resolving a relative path either way is safe.
            return Paths.get(home).resolve(rest);
        }

        return Paths.get(text);
    }

    /**
     * Chooses a folder the application is allowed to write to. Inside a .app
     * the working directory is "/", so relative paths are not usable.
     */
    private static Path resolveOutputDirectory(String saveDirectory)
            throws IOException {

        // Prefer the folder the meet file was saved in, so the spreadsheet
        // lands next to it.
        if (saveDirectory != null && !saveDirectory.isBlank()) {

            Path chosen = expandUserPath(saveDirectory).toAbsolutePath();

            if (Files.isDirectory(chosen) && Files.isWritable(chosen)) {
                return chosen;
            }
        }

        // Otherwise keep the original "output" folder when it is usable.
        Path relativeOutput = Paths.get("output").toAbsolutePath();

        if (Files.isDirectory(relativeOutput)
                && Files.isWritable(relativeOutput)) {

            return relativeOutput;
        }

        // Documents is the natural place for generated files on macOS.
        Path documents =
                Paths.get(System.getProperty("user.home", "."), "Documents",
                        DEFAULT_OUTPUT_FOLDER);

        if (createWritableDirectory(documents)) {
            return documents;
        }

        // Last resort: the user's home folder.
        Path home = Paths.get(System.getProperty("user.home", "."));

        if (Files.isDirectory(home) && Files.isWritable(home)) {
            return home;
        }

        throw new IOException("No writable folder available for the output.");
    }

    private static boolean createWritableDirectory(Path directory) {

        try {

            Files.createDirectories(directory);

            return Files.isWritable(directory);

        } catch (IOException e) {

            return false;
        }
    }

    /**
     * Turns a meet name into something safe to use as a folder or file name.
     */
    public static String fileNameFor(String name) {

        String trimmed = name == null ? "" : name.trim();

        if (trimmed.isEmpty()) {
            trimmed = "Event Sheet";
        }

        return ILLEGAL_NAME_CHARACTERS.matcher(trimmed).replaceAll("_");
    }

    /**
     * True when the meet name contains a character that {@link #fileNameFor}
     * will replace with an underscore.
     */
    public static boolean hasIllegalCharacters(String name) {

        String trimmed = name == null ? "" : name.trim();

        return !trimmed.isEmpty()
                && ILLEGAL_NAME_CHARACTERS.matcher(trimmed).find();
    }

    public static String describe(Exception e) {

        String message = e.getMessage();

        return message == null || message.isBlank()
                ? e.getClass().getSimpleName()
                : message;
    }

    /**
     * A packaged .app has no console, so failures have to be shown on screen.
     */
    static void showError(String message) {

        showMessage(message, JOptionPane.ERROR_MESSAGE);
    }

    static void showInfo(String message) {

        showMessage(message, JOptionPane.INFORMATION_MESSAGE);
    }

    public static void showMessage(String message, int type) {

        Runnable show = () -> JOptionPane.showMessageDialog(
                null,
                message,
                "Free Meet Manager",
                type
        );

        if (SwingUtilities.isEventDispatchThread()) {
            show.run();
        } else {
            SwingUtilities.invokeLater(show);
        }
    }






    public static void print(String Text) {
         System.out.println(Text);
    }
} // End of class Main
