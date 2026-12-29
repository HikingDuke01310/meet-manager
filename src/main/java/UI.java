/* Imports */

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.*;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;



public class UI {

    private static final int MIN_WIDTH = 1024;
    private static final int MIN_HEIGHT = 576;

    private static final Pattern EVENT_HEADER =
            Pattern.compile("^(?:event|ev|events)\\s*#?\\.?\\s*(?:\\d+)?"
                    + "(?:\\s*[:\\-\u2013\u2014].*)?$"
                    + "|^(?:event|ev)\\s*number\\s*\\d*$");
    private static final Pattern EVENT_HEADER_NUMBER =
            Pattern.compile("^(?:event|ev|events)\\s*#?\\.?\\s*(\\d+)");
    private static final Pattern HEADER_NUMBER =
            Pattern.compile("(\\d+)\\s*$");
    private static final Pattern NUMBER =
            Pattern.compile("\\d+(?:\\.0+)?");
    private static final Pattern TRUTHY_MARKER =
            Pattern.compile("(?i)^(x|yes|y|true|t|✓|✔|check|checked)$");

    private static final String SWIM_SECTION_SEPARATOR = "========================================";

    private enum ImportMode {
        EVENTS,
        ATHLETES,
        ANY
    }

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

        JPanel mainUIPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.insets = new Insets(0, 0, 8, 0);

        JLabel titleLabel = new JLabel("Meet Manager");
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 20f));
        gbc.gridy = 0;
        mainUIPanel.add(titleLabel, gbc);

        JLabel hintLabel = new JLabel("Import or add events and athlete names, then generate a heat sheet.");
        hintLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 16, 0);
        mainUIPanel.add(hintLabel, gbc);

        JButton eventSheetButton = new JButton("Import Event Sheet (.xlsx)");
        eventSheetButton.setPreferredSize(new Dimension(320, 55));

        JButton athleteSheetButton = new JButton("Import AthleteEvent Sheet (.xlsx)");
        athleteSheetButton.setPreferredSize(new Dimension(320, 55));

        JButton editDataButton = new JButton("Edit Names & Events");
        editDataButton.setPreferredSize(new Dimension(320, 50));
        editDataButton.setToolTipText(
                "Add or edit events and athlete names directly in the app.");

        JButton openEventSheetButton = new JButton("Open Event Sheet (.xlsx)");
        openEventSheetButton.setPreferredSize(new Dimension(320, 45));
        openEventSheetButton.setToolTipText(
                "Open the meet's event spreadsheet in the app with checkboxes for Relay.");

        JButton openAthleteSheetButton = new JButton("Open AthleteEvent Sheet (.xlsx)");
        openAthleteSheetButton.setPreferredSize(new Dimension(320, 45));
        openAthleteSheetButton.setToolTipText(
                "Open the meet's athlete spreadsheet in the app with checkboxes for participation.");

        JButton heatSheetButton = new JButton("Generate Heat Sheet");
        heatSheetButton.setPreferredSize(new Dimension(320, 45));

        JButton resultsButton = new JButton("Enter Times / DQs");
        resultsButton.setPreferredSize(new Dimension(320, 45));

        JButton resultsSheetButton = new JButton("Generate Results Sheet");
        resultsSheetButton.setPreferredSize(new Dimension(320, 45));

        Runnable refreshActions = new Runnable() {
            @Override
            public void run() {
                boolean ready = hasAthletesAndEvents(dir, name);
                boolean hasResults = hasSavedResults(dir, name);
                heatSheetButton.setEnabled(ready);
                resultsButton.setEnabled(ready);
                resultsSheetButton.setEnabled(ready && hasResults);
                String tooltip = ready
                        ? "Generate a PDF heat sheet and open the results entry screen."
                        : "Import an Event Sheet and an AthleteEvent Sheet first.";
                heatSheetButton.setToolTipText(tooltip);
                resultsButton.setToolTipText(ready
                        ? "Open the results entry screen to enter times and DQs."
                        : "Import an Event Sheet and an AthleteEvent Sheet first.");
                resultsSheetButton.setToolTipText(ready
                        ? (hasResults
                        ? "Generate a PDF results sheet from saved times and DQs."
                        : "Enter times or DQs first to generate a results sheet.")
                        : "Import an Event Sheet and an AthleteEvent Sheet first.");
            }
        };

        eventSheetButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showImportScreen(mainUIFrame, dir, name, ImportMode.EVENTS, refreshActions);
            }
        });
        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 10, 0);
        mainUIPanel.add(eventSheetButton, gbc);

        athleteSheetButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showImportScreen(mainUIFrame, dir, name, ImportMode.ATHLETES, refreshActions);
            }
        });
        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 0, 0);
        mainUIPanel.add(athleteSheetButton, gbc);

        editDataButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openMeetDataEditorFromMeet(mainUIFrame, dir, name);
            }
        });
        gbc.gridy = 4;
        gbc.insets = new Insets(10, 0, 0, 0);
        mainUIPanel.add(editDataButton, gbc);

        openEventSheetButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openSpreadsheetFromMeet(mainUIFrame, dir, name, true);
            }
        });
        gbc.gridy = 5;
        gbc.insets = new Insets(8, 0, 0, 0);
        mainUIPanel.add(openEventSheetButton, gbc);

        openAthleteSheetButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openSpreadsheetFromMeet(mainUIFrame, dir, name, false);
            }
        });
        gbc.gridy = 6;
        gbc.insets = new Insets(8, 0, 0, 0);
        mainUIPanel.add(openAthleteSheetButton, gbc);

        heatSheetButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                generateHeatSheetAndOpenResults(mainUIFrame, dir, name);
            }
        });
        gbc.gridy = 7;
        gbc.insets = new Insets(10, 0, 0, 0);
        mainUIPanel.add(heatSheetButton, gbc);

        resultsSheetButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                generateResultsSheetFromMeet(mainUIFrame, dir, name);
            }
        });
        gbc.gridy = 8;
        gbc.insets = new Insets(8, 0, 0, 0);
        mainUIPanel.add(resultsSheetButton, gbc);

        resultsButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openResultsEntryFromMeet(mainUIFrame, dir, name);
            }
        });
        gbc.gridy = 9;
        gbc.insets = new Insets(8, 0, 0, 0);
        mainUIPanel.add(resultsButton, gbc);

        JToggleButton themeButton = Main.createThemeToggleButton();
        gbc.gridy = 10;
        gbc.insets = new Insets(18, 0, 0, 0);
        mainUIPanel.add(themeButton, gbc);
        mainUIFrame.add(mainUIPanel);

        refreshActions.run();

        mainUIFrame.setVisible(true);

        // Bring the new window to the front so its controls receive clicks
        // when the previous window was fullscreen.
        SwingUtilities.invokeLater(() -> {
            mainUIFrame.toFront();
            mainUIFrame.requestFocus();
        });
    }

    private static void openSpreadsheetFromMeet(
            JFrame parent, Path meetFolder, String name, boolean eventSheet) {
        Path target = meetFolder == null ? null : meetFolder.resolve(
                Main.fileNameFor(name) + (eventSheet ? ".xlsx" : "-AthleteEvents.xlsx"));
        if (target == null || !Files.isRegularFile(target)) {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle(eventSheet
                    ? "Open Event Sheet (.xlsx)"
                    : "Open AthleteEvent Sheet (.xlsx)");
            chooser.setFileFilter(new FileNameExtensionFilter(
                    "Excel Workbook (*.xlsx)", "xlsx"));
            if (meetFolder != null && Files.isDirectory(meetFolder)) {
                chooser.setCurrentDirectory(meetFolder.toFile());
            }
            if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            target = chooser.getSelectedFile().toPath();
        }
        if (!Files.isRegularFile(target)) {
            Main.showError("The selected spreadsheet does not exist.");
            return;
        }
        openSpreadsheetEditor(parent, target, meetFolder, name);
    }

    private static void openSpreadsheetEditor(
            JFrame parent, Path xlsxFile, Path meetFolder, String name) {
        Dimension size = parent == null
                ? new Dimension(MIN_WIDTH, MIN_HEIGHT)
                : parent.getSize();
        boolean fullscreen = parent != null && Main.isFullscreen(parent);
        if (parent != null) {
            parent.setVisible(false);
            parent.dispose();
        }
        SpreadsheetEditorGUI.open(xlsxFile, size, fullscreen,
                () -> showUI(meetFolder, name, size, fullscreen));
    }

    private static boolean hasAthletesAndEvents(Path meetFolder, String name) {
        try {
            Path swimFile = resolveSwimFile(meetFolder, name);
            if (!Files.isRegularFile(swimFile)) {
                return false;
            }
            SwimMeetData data = parseSwimFile(swimFile);
            return !data.rosterEntries.isEmpty()
                    && (!data.eventLines.isEmpty() || !data.eventDefs.isEmpty());
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean hasSavedResults(Path meetFolder, String name) {
        return meetFolder != null && Files.isRegularFile(meetFolder.resolve(
                Main.fileNameFor(name) + "-Results.csv"));
    }

    private static void showImportScreen(
            JFrame parent, Path meetFolder, String name, ImportMode mode,
            Runnable onMeetChanged) {

        boolean eventSheet = mode == ImportMode.EVENTS;
        String title = eventSheet ? "Import Event Sheet" : "Import AthleteEvent Sheet";

        JDialog dialog = new JDialog(parent, title, true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.insets = new Insets(0, 0, 10, 0);

        JLabel heading = new JLabel(title);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 20f));
        gbc.gridy = 0;
        panel.add(heading, gbc);

        String description;
        if (eventSheet) {
            description = "<html><div style='text-align:center;'>"
                    + "Select the filled-out <b>Event Sheet</b> (.xlsx).<br>"
                    + "Expected headers: Event #, Length, Stroke, Gender, Relay,<br>"
                    + "# of participants (if relay), and Age Group."
                    + "</div></html>";
        } else {
            description = "<html><div style='text-align:center;'>"
                    + "Select the filled-out <b>AthleteEvent Sheet</b> (.xlsx).<br>"
                    + "It should have Last Name, First Name, event columns with TRUE/FALSE<br>"
                    + "selections, Seed time columns, and optional Relay Swimmer #."
                    + "</div></html>";
        }
        JLabel descriptionLabel = new JLabel(description);
        descriptionLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
        gbc.gridy = 1;
        panel.add(descriptionLabel, gbc);

        JButton chooseButton = new JButton(eventSheet
                ? "Choose Event Sheet (.xlsx)"
                : "Choose AthleteEvent Sheet (.xlsx)");
        chooseButton.setPreferredSize(new Dimension(320, 55));
        chooseButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                ImportResult imported = chooseAndImportExcel(dialog, meetFolder, name, mode);
                if (imported == null) {
                    return;
                }
                dialog.dispose();
                if (onMeetChanged != null) {
                    onMeetChanged.run();
                }
                // Once both events and athletes are available, automatically
                // seed the heats, regenerate the heat sheet, and open results entry.
                if (hasAthletesAndEvents(meetFolder, name)) {
                    generateHeatSheetAndOpenResults(parent, meetFolder, name);
                }
            }
        });
        gbc.gridy = 2;
        gbc.insets = new Insets(12, 0, 10, 0);
        panel.add(chooseButton, gbc);

        JButton closeButton = new JButton("Close");
        closeButton.setPreferredSize(new Dimension(120, 35));
        closeButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });
        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 0, 0);
        panel.add(closeButton, gbc);

        dialog.setContentPane(panel);
        dialog.setMinimumSize(new Dimension(620, 300));
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    private static void generateHeatSheetAndOpenResults(JFrame parent, Path meetFolder, String name) {
        try {
            Path swimFile = resolveSwimFile(meetFolder, name);
            SwimMeetData data = parseSwimFile(swimFile);
            if (data.rosterEntries.isEmpty()
                    || (data.eventLines.isEmpty() && data.eventDefs.isEmpty())) {
                Main.showError(
                        "Import both an Event Sheet and an AthleteEvent Sheet before generating a heat sheet.");
                return;
            }
            Path heatSheet = generateHeatSheet(meetFolder, name, data);
            if (heatSheet == null) {
                Main.showInfo("No events were found in the .swim file, so no heat sheet was generated.");
                return;
            }
            Main.print("Heat sheet: " + heatSheet.toAbsolutePath() + "\n");
            openResultsEntry(parent, meetFolder, name, data);
        } catch (Exception e) {
            Main.showError("Could not generate heat sheet.\n\n" + describe(e));
        }
    }

    private static void generateResultsSheetFromMeet(JFrame parent, Path meetFolder, String name) {
        try {
            Path swimFile = resolveSwimFile(meetFolder, name);
            SwimMeetData data = parseSwimFile(swimFile);
            Map<String, ResultData> results = readResultsCsv(meetFolder, name);
            Path resultsSheet = generateResultsSheet(meetFolder, name, data, results);
            if (resultsSheet == null) {
                Main.showInfo(
                        "No events were found in the .swim file, so no results sheet was generated.");
                return;
            }
            Main.print("Results sheet: " + resultsSheet.toAbsolutePath() + "\n");
            Main.showInfo("Results sheet generated:\n" + resultsSheet.toAbsolutePath());
        } catch (Exception e) {
            Main.showError("Could not generate results sheet.\n\n" + describe(e));
        }
    }

    private static void openResultsEntryFromMeet(JFrame parent, Path meetFolder, String name) {
        try {
            Path swimFile = resolveSwimFile(meetFolder, name);
            SwimMeetData data = parseSwimFile(swimFile);
            if (data.rosterEntries.isEmpty()
                    || (data.eventLines.isEmpty() && data.eventDefs.isEmpty())) {
                Main.showError(
                        "Import both an Event Sheet and an AthleteEvent Sheet before entering results.");
                return;
            }
            openResultsEntry(parent, meetFolder, name, data);
        } catch (Exception e) {
            Main.showError("Could not open results entry.\n\n" + describe(e));
        }
    }

    private static void openResultsEntry(
            JFrame parent, Path meetFolder, String name, SwimMeetData data) {
        Dimension size = parent == null
                ? new Dimension(MIN_WIDTH, MIN_HEIGHT)
                : parent.getSize();
        boolean fullscreen = parent != null && Main.isFullscreen(parent);
        if (parent != null) {
            parent.setVisible(false);
            parent.dispose();
        }
        ResultsEntryGUI.open(meetFolder, name, data, size, fullscreen,
                () -> showUI(meetFolder, name, size, fullscreen));
    }

    private static void openMeetDataEditorFromMeet(JFrame parent, Path meetFolder, String name) {
        try {
            resolveSwimFile(meetFolder, name);
            Dimension size = parent == null
                    ? new Dimension(MIN_WIDTH, MIN_HEIGHT)
                    : parent.getSize();
            boolean fullscreen = parent != null && Main.isFullscreen(parent);
            if (parent != null) {
                parent.setVisible(false);
                parent.dispose();
            }
            MeetDataEditorGUI.open(meetFolder, name, size, fullscreen,
                    () -> showUI(meetFolder, name, size, fullscreen));
        } catch (Exception e) {
            Main.showError("Could not open the meet data editor.\n\n" + describe(e));
        }
    }

    static void openMeetDataEditorFromResults(Path meetFolder, String name,
                                              Dimension size, boolean fullscreen) {
        MeetDataEditorGUI.open(meetFolder, name, size, fullscreen,
                () -> reopenResultsAfterEdit(meetFolder, name, size, fullscreen));
    }

    private static void reopenResultsAfterEdit(Path meetFolder, String name,
                                               Dimension size, boolean fullscreen) {
        try {
            Path swimFile = resolveSwimFile(meetFolder, name);
            SwimMeetData data = parseSwimFile(swimFile);
            ResultsEntryGUI.open(meetFolder, name, data, size, fullscreen,
                    () -> showUI(meetFolder, name, size, fullscreen));
        } catch (Exception e) {
            Main.showError("Could not reopen results entry.\n\n" + describe(e));
            showUI(meetFolder, name, size, fullscreen);
        }
    }

    /**
     * Lets the user pick a filled-out .xlsx file and imports it into the
     * meet's .swim file. Returns null when the import was cancelled or failed.
     */
    private static ImportResult chooseAndImportExcel(
            Component parent, Path meetFolder, String name, ImportMode mode) {

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(mode == ImportMode.EVENTS
                ? "Select Event Sheet (.xlsx)"
                : "Select AthleteEvent Sheet (.xlsx)");
        chooser.setFileFilter(new FileNameExtensionFilter("Excel Workbook (*.xlsx)", "xlsx"));

        if (meetFolder != null && Files.isDirectory(meetFolder)) {
            chooser.setCurrentDirectory(meetFolder.toFile());
        }

        if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        Path xlsxFile = chooser.getSelectedFile().toPath();

        try {
            ImportResult result = importExcel(xlsxFile, meetFolder, name, mode);
            Path swimFile = resolveSwimFile(meetFolder, name);

            List<String> parts = new ArrayList<>();
            if (result.events > 0) {
                parts.add(result.events + " event(s)");
            }
            if (result.swimmers > 0) {
                parts.add(result.swimmers + " swimmer(s)");
            }

            String message = "Updated .swim file:\n"
                    + swimFile.toAbsolutePath()
                    + "\n\nImported " + String.join(" and ", parts) + ".";

            if (result.athleteEventSheet != null) {
                message += "\n\nAthlete-event sheet:\n"
                        + result.athleteEventSheet.toAbsolutePath();
            }

            Main.showInfo(message);
            return result;
        } catch (Exception e) {
            String type = mode == ImportMode.EVENTS ? "Event Sheet" : "AthleteEvent Sheet";
            Main.showError("Could not import the selected " + type + ".\n\n" + describe(e));
            return null;
        }
    }

    /**
     * Reads event and/or swimmer entries from an .xlsx workbook and rewrites
     * the meet's .swim file to contain those entries.
     *
     * Event format:
     * Event#/Length/Stroke/Gender/Relay/#ppl/AgeGroup
     *
     * Swimmer format:
     * Lastname/Firstname/Ev#/SeedTime/Ev#/SeedTime/(if relay)swimmer#
     * Seed time defaults to "NT" when none is available.
     */
    public static ImportResult importExcel(Path xlsxFile, Path meetFolder, String name) throws Exception {
        return importExcel(xlsxFile, meetFolder, name, ImportMode.ANY);
    }

    static ImportResult importEventSheet(Path xlsxFile, Path meetFolder, String name) throws Exception {
        return importExcel(xlsxFile, meetFolder, name, ImportMode.EVENTS);
    }

    static ImportResult importAthleteSheet(Path xlsxFile, Path meetFolder, String name) throws Exception {
        return importExcel(xlsxFile, meetFolder, name, ImportMode.ATHLETES);
    }

    private static ImportResult importExcel(
            Path xlsxFile, Path meetFolder, String name, ImportMode mode) throws Exception {
        if (xlsxFile == null || !Files.isRegularFile(xlsxFile)) {
            throw new IllegalArgumentException("The selected Excel file does not exist.");
        }

        if (meetFolder == null || !Files.isDirectory(meetFolder)) {
            throw new IllegalArgumentException("The meet folder does not exist.");
        }

        Path swimFile = resolveSwimFile(meetFolder, name);
        List<String> existing = Files.exists(swimFile)
                ? Files.readAllLines(swimFile, StandardCharsets.UTF_8)
                : new ArrayList<>();

        String poolLength = existing.size() > 1 ? existing.get(1) : "";
        String lengthUnit = lengthUnitFor(poolLength);

        WorkbookData data;

        try (InputStream input = Files.newInputStream(xlsxFile);
             Workbook workbook = WorkbookFactory.create(input)) {

            data = readWorkbook(workbook, lengthUnit, mode);
        }

        if (data.events.isEmpty() && data.swimmers.isEmpty()) {
            throw new IllegalArgumentException(
                    "No filled event or swimmer rows were found in the workbook.");
        }

        List<String> existingEvents = new ArrayList<>();
        List<String> existingSwimmers = new ArrayList<>();

        // Keep the four setup lines written when the meet was created. Any
        // later lines are either event definitions or swimmer entries.
        List<String> setup = new ArrayList<>();
        for (int i = 0; i < Math.min(4, existing.size()); i++) {
            setup.add(existing.get(i));
        }

        for (int i = 4; i < existing.size(); i++) {
            String line = existing.get(i);
            if (line.isBlank() || isSwimSeparator(line)) {
                continue;
            }
            if (isEventLine(line)) {
                existingEvents.add(line);
            } else {
                existingSwimmers.add(line);
            }
        }

        List<String> events = data.events.isEmpty() ? existingEvents : data.events;
        List<String> swimmers = data.swimmers.isEmpty() ? existingSwimmers : data.swimmers;

        List<String> output = new ArrayList<>(setup);
        output.addAll(events);
        if (!events.isEmpty() && !swimmers.isEmpty()) {
            output.add(SWIM_SECTION_SEPARATOR);
        }
        output.addAll(swimmers);

        Files.write(swimFile, output, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE);

        Map<String, EventDef> eventDefs = !data.eventDefs.isEmpty()
                ? data.eventDefs
                : parseEventDefsFromLines(events);
        List<RosterEntry> rosterEntries = !data.rosterEntries.isEmpty()
                ? data.rosterEntries
                : parseRosterEntriesFromLines(swimmers);

        Path athleteEventSheet = generateAthleteEventSheet(meetFolder, name, rosterEntries, eventDefs);

        ImportResult result = new ImportResult();
        result.events = data.events.size();
        result.swimmers = data.swimmers.size();
        result.athleteEventSheet = athleteEventSheet;
        return result;
    }

    /**
     * The pool length radiobuttons choose either metres ("Short Course",
     * "Long Course") or yards ("25 yards", "50 yards"). Event distances are
     * written with the matching unit.
     */
    static String lengthUnitFor(String poolLength) {
        String value = poolLength == null ? "" : poolLength.toLowerCase(Locale.ROOT);

        if (value.contains("yard") || value.contains("yd")) {
            return "yd";
        }

        return "m";
    }

    private static boolean isSwimSeparator(String line) {
        String trimmed = line == null ? "" : line.trim();
        return !trimmed.isEmpty() && trimmed.matches("=+");
    }

    private static boolean isEventLine(String line) {
        String[] parts = line.split("/", -1);

        if (parts.length < 2) {
            return false;
        }

        boolean numericEvent = parts[0].trim().matches("\\d+(?:\\.\\d+)?");
        boolean lengthWithUnit = parts[1].trim()
                .matches("\\d+(?:\\.\\d+)?\\s*(?:m|yd)");

        return numericEvent && lengthWithUnit;
    }

    private static WorkbookData readWorkbook(
            Workbook workbook, String lengthUnit, ImportMode mode) {
        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
        WorkbookData data = new WorkbookData();

        boolean foundEventHeader = false;
        boolean foundRosterHeader = false;

        for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
            Sheet sheet = workbook.getSheetAt(i);

            EventHeaderInfo eventHeader = findEventHeader(sheet, formatter, evaluator);
            if (eventHeader != null) {
                foundEventHeader = true;
                if (mode != ImportMode.ATHLETES) {
                    data.events.addAll(parseEvents(sheet, eventHeader, formatter, evaluator, lengthUnit, data.eventDefs));
                }
                continue;
            }

            HeaderInfo header = findHeader(sheet, formatter, evaluator);
            if (header != null) {
                foundRosterHeader = true;
                if (mode != ImportMode.EVENTS) {
                    data.rosterEntries.addAll(parseRosterEntries(sheet, header, formatter, evaluator));
                }
            }
        }

        // Build swimmer lines from roster entries (dedupe-safe: only from this read)
        // rosterEntries were appended per matching sheet; rebuild swimmers from them.
        data.swimmers.clear();
        for (RosterEntry entry : data.rosterEntries) {
            data.swimmers.add(formatRosterLine(entry));
        }

        if (mode == ImportMode.EVENTS) {
            if (!foundEventHeader) {
                if (foundRosterHeader) {
                    throw new IllegalArgumentException(
                            "This file looks like an AthleteEvent roster sheet, not an Event Sheet.\n\n"
                                    + "Please use the Import AthleteEvent Sheet option for this file.");
                }
                throw new IllegalArgumentException(
                        "No Event Sheet was found in the workbook.\n\n"
                                + "Expected headers: 'Event #', 'Length', 'Stroke', 'Gender', "
                                + "'Relay', '# of participants (if relay)' and 'Age Group'.");
            }
            if (data.events.isEmpty()) {
                throw new IllegalArgumentException(
                        "No filled event rows were found in the Event Sheet.");
            }
        } else if (mode == ImportMode.ATHLETES) {
            if (!foundRosterHeader) {
                if (foundEventHeader) {
                    throw new IllegalArgumentException(
                            "This file looks like an Event Sheet, not an AthleteEvent roster sheet.\n\n"
                                    + "Please use the Import Event Sheet option for this file.");
                }
                throw new IllegalArgumentException(
                        "No AthleteEvent roster sheet was found in the workbook.\n\n"
                                + "Expected headers: 'Last Name', 'First Name', event columns, "
                                + "and optional 'Seed time' / 'Relay Swimmer #' columns.");
            }
            if (data.swimmers.isEmpty()) {
                throw new IllegalArgumentException(
                        "No swimmer rows with selected events (TRUE/event numbers) were found in the AthleteEvent sheet.");
            }
        } else {
            if (!foundEventHeader && !foundRosterHeader) {
                throw new IllegalArgumentException(
                        "No event or roster sheet found.\n\n"
                                + "Expected an event sheet with 'Event #', 'Length', 'Stroke', "
                                + "'Gender', 'Relay', '# of participants (if relay)' and 'Age Group' "
                                + "headers, or a roster sheet with 'Last Name' and 'First Name' headers.");
            }

            if (foundEventHeader && data.events.isEmpty() && !foundRosterHeader) {
                throw new IllegalArgumentException(
                        "No filled event rows were found in the event sheet.");
            }

            if (foundRosterHeader && data.swimmers.isEmpty() && !foundEventHeader) {
                throw new IllegalArgumentException(
                        "No swimmer rows with selected events (TRUE/event numbers) were found in the roster sheet.");
            }
        }

        return data;
    }

    private static EventHeaderInfo findEventHeader(
            Sheet sheet,
            DataFormatter formatter,
            FormulaEvaluator evaluator) {

        for (Row row : sheet) {
            if (row.getRowNum() > 100) {
                break;
            }

            int eventCol = -1;
            int lengthCol = -1;
            int strokeCol = -1;
            int genderCol = -1;
            int relayCol = -1;
            int participantsCol = -1;
            int ageGroupCol = -1;

            for (int c = 0; c < row.getLastCellNum(); c++) {
                String header = normalizeHeader(cellText(row.getCell(c), formatter, evaluator));

                if (header.isEmpty()) {
                    continue;
                }

                if (eventCol < 0 && header.matches("event\\s*(#|number|no\\.?)?")) {
                    eventCol = c;
                } else if (lengthCol < 0 && header.startsWith("length")) {
                    lengthCol = c;
                } else if (strokeCol < 0 && header.startsWith("stroke")) {
                    strokeCol = c;
                } else if (genderCol < 0 && header.startsWith("gender")) {
                    genderCol = c;
                } else if (relayCol < 0 && header.contains("relay")
                        && !header.contains("swimmer")
                        && !header.contains("participant")) {
                    relayCol = c;
                } else if (participantsCol < 0 && (header.contains("participant")
                        || header.contains("# of"))) {
                    participantsCol = c;
                } else if (ageGroupCol < 0 && header.contains("age")) {
                    ageGroupCol = c;
                }
            }

            if (eventCol >= 0 && lengthCol >= 0 && strokeCol >= 0
                    && genderCol >= 0 && ageGroupCol >= 0) {
                return new EventHeaderInfo(
                        row.getRowNum(),
                        eventCol,
                        lengthCol,
                        strokeCol,
                        genderCol,
                        relayCol,
                        participantsCol,
                        ageGroupCol);
            }
        }

        return null;
    }

    private static List<String> parseEvents(
            Sheet sheet,
            EventHeaderInfo header,
            DataFormatter formatter,
            FormulaEvaluator evaluator,
            String lengthUnit,
            Map<String, EventDef> eventDefs) {

        List<String> events = new ArrayList<>();

        for (Row row : sheet) {
            if (row.getRowNum() <= header.headerRow) {
                continue;
            }

            String eventNumber = normalizeNumber(
                    cellText(row.getCell(header.eventCol), formatter, evaluator));
            String length = formatLength(
                    cellText(row.getCell(header.lengthCol), formatter, evaluator), lengthUnit);
            String stroke = sanitizeField(
                    cellText(row.getCell(header.strokeCol), formatter, evaluator));
            String gender = sanitizeField(
                    cellText(row.getCell(header.genderCol), formatter, evaluator));
            String relay = header.relayCol >= 0
                    ? normalizeRelay(cellText(row.getCell(header.relayCol), formatter, evaluator))
                    : "0";
            String participants = header.participantsCol >= 0
                    ? sanitizeField(cellText(row.getCell(header.participantsCol), formatter, evaluator))
                    : "";
            String ageGroup = sanitizeField(
                    cellText(row.getCell(header.ageGroupCol), formatter, evaluator));

            boolean isRelay = relay.equals("1") || relay.equalsIgnoreCase("true");

            if (!isRelay) {
                // Use "NA" (no slash) because "/" is the .swim field separator.
                participants = "NA";
            } else if (participants.isEmpty()
                    || participants.equalsIgnoreCase("N/A")
                    || participants.equalsIgnoreCase("NA")) {
                participants = "";
            }

            if (eventNumber.isEmpty()) {
                continue;
            }

            boolean filled = !length.isEmpty()
                    || !stroke.isEmpty()
                    || !gender.isEmpty()
                    || !ageGroup.isEmpty()
                    || (isRelay && !participants.isEmpty());

            if (!filled) {
                continue;
            }

            events.add(eventNumber + "/" + length + "/" + stroke + "/" + gender
                    + "/" + relay + "/" + participants + "/" + ageGroup);
            eventDefs.put(eventNumber, new EventDef(eventNumber, length, stroke,
                    gender, relay, participants, ageGroup));
        }

        return events;
    }

    static String formatLength(String value, String unit) {
        String trimmed = value == null ? "" : value.trim();

        if (trimmed.isEmpty()) {
            return "";
        }

        Matcher matcher = NUMBER.matcher(trimmed);
        if (matcher.find()) {
            String number = matcher.group();
            if (number.contains(".")) {
                number = number.substring(0, number.indexOf('.'));
            }
            return number + unit;
        }

        return sanitizeField(trimmed);
    }

    private static String normalizeNumber(String value) {
        String trimmed = value == null ? "" : value.trim();

        if (trimmed.matches("\\d+\\.0+")) {
            return trimmed.substring(0, trimmed.indexOf('.'));
        }

        return trimmed;
    }

    private static String normalizeRelay(String value) {
        String trimmed = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);

        if (trimmed.equals("1") || trimmed.equals("1.0")
                || trimmed.equals("true") || trimmed.equals("yes")
                || trimmed.equals("y") || trimmed.equals("x")) {
            return "1";
        }

        return "0";
    }

    static Path resolveSwimFile(Path meetFolder, String name) throws IOException {
        if (name != null && !name.isBlank()) {
            Path direct = meetFolder.resolve(name + ".swim");
            if (Files.exists(direct)) {
                return direct;
            }
        }

        try (java.nio.file.DirectoryStream<Path> files = Files.newDirectoryStream(meetFolder, "*.swim")) {
            for (Path file : files) {
                return file;
            }
        }

        if (name == null || name.isBlank()) {
            throw new IOException("No .swim file found in the meet folder.");
        }

        return meetFolder.resolve(name + ".swim");
    }

    private static HeaderInfo findHeader(Sheet sheet, DataFormatter formatter, FormulaEvaluator evaluator) {
        for (Row row : sheet) {
            if (row.getRowNum() > 100) {
                break;
            }

            int lastNameCol = -1;
            int firstNameCol = -1;
            int relayCol = -1;
            int lastEventCol = -1;
            List<Integer> eventCols = new ArrayList<>();
            Map<Integer, Integer> eventHeaderNumbers = new HashMap<>();
            Map<Integer, Integer> seedTimeCols = new HashMap<>();

            for (int c = 0; c < row.getLastCellNum(); c++) {
                String header = normalizeHeader(cellText(row.getCell(c), formatter, evaluator));

                if (header.isEmpty()) {
                    continue;
                }

                if (lastNameCol < 0 && isLastNameHeader(header)) {
                    lastNameCol = c;
                } else if (firstNameCol < 0 && isFirstNameHeader(header)) {
                    firstNameCol = c;
                } else if (relayCol < 0 && isRelaySwimmerHeader(header)) {
                    relayCol = c;
                } else if (isEventHeader(header)) {
                    eventCols.add(c);
                    lastEventCol = c;
                    Integer eventNumber = eventNumberForHeader(header);
                    if (eventNumber != null) {
                        eventHeaderNumbers.put(c, eventNumber);
                    }
                } else if (lastEventCol >= 0 && isSeedTimeHeader(header)) {
                    seedTimeCols.putIfAbsent(lastEventCol, c);
                }
            }

            if (lastNameCol >= 0 && firstNameCol >= 0) {
                return new HeaderInfo(
                        row.getRowNum(),
                        lastNameCol,
                        firstNameCol,
                        eventCols,
                        eventHeaderNumbers,
                        seedTimeCols,
                        relayCol);
            }
        }

        return null;
    }

    private static List<RosterEntry> parseRosterEntries(
            Sheet sheet,
            HeaderInfo header,
            DataFormatter formatter,
            FormulaEvaluator evaluator) {

        List<RosterEntry> entries = new ArrayList<>();

        for (Row row : sheet) {
            if (row.getRowNum() <= header.headerRow) {
                continue;
            }

            String lastName = sanitizeField(
                    cellText(row.getCell(header.lastNameCol), formatter, evaluator));
            String firstName = sanitizeField(
                    cellText(row.getCell(header.firstNameCol), formatter, evaluator));

            if (lastName.isEmpty() && firstName.isEmpty()) {
                continue;
            }

            if (lastName.isEmpty() || firstName.isEmpty()) {
                continue;
            }

            LinkedHashMap<String, String> eventSeedTimes = new LinkedHashMap<>();

            for (int col : header.eventCols) {
                String value = cellText(row.getCell(col), formatter, evaluator);
                List<String> selectedEvents =
                        parseEventSelection(value, header.eventHeaderNumbers.get(col));

                String seedTime = "NT";
                Integer seedCol = header.seedTimeCols.get(col);
                if (seedCol != null) {
                    seedTime = normalizeSeedTime(
                            cellText(row.getCell(seedCol), formatter, evaluator));
                }

                for (String eventNumber : selectedEvents) {
                    eventSeedTimes.putIfAbsent(eventNumber, seedTime);
                }
            }

            String relaySwimmer = "";
            if (header.relayCol >= 0) {
                relaySwimmer = parseRelaySwimmer(
                        cellText(row.getCell(header.relayCol), formatter, evaluator));
            }

            if (eventSeedTimes.isEmpty() && relaySwimmer.isEmpty()) {
                continue;
            }

            entries.add(new RosterEntry(lastName, firstName, eventSeedTimes, relaySwimmer));
        }

        return entries;
    }

    private static String formatRosterLine(RosterEntry entry) {
        StringBuilder line = new StringBuilder();
        line.append(entry.lastName).append('/').append(entry.firstName);

        for (Map.Entry<String, String> event : entry.eventSeedTimes.entrySet()) {
            line.append('/').append(event.getKey());
            line.append('/').append(normalizeSeedTime(event.getValue()));
        }

        if (entry.relaySwimmer != null && !entry.relaySwimmer.isEmpty()) {
            line.append('/').append(entry.relaySwimmer);
        }

        // Each event/seed-time pair is slash-terminated:
        // Lastname/Firstname/Ev#/SeedTime/Ev#/SeedTime/
        line.append('/');

        return line.toString();
    }

    static List<EventDef> orderedEventDefsForEditing(SwimMeetData data) {
        List<EventDef> list = new ArrayList<>();
        if (data == null) {
            return list;
        }
        for (String line : data.eventLines) {
            EventDef def = parseEventLineDef(line);
            if (def != null) {
                list.add(def);
            }
        }
        if (list.isEmpty()) {
            list.addAll(data.eventDefs.values());
        }
        sortEventDefs(list);
        return list;
    }

    static void sortEventDefs(List<EventDef> events) {
        events.sort((a, b) -> compareEventNumbers(a.eventNumber, b.eventNumber));
    }

    static List<RosterEntry> rosterForEditing(SwimMeetData data) {
        List<RosterEntry> result = new ArrayList<>();
        if (data == null) {
            return result;
        }
        for (RosterEntry entry : data.rosterEntries) {
            result.add(new RosterEntry(entry.lastName, entry.firstName,
                    new LinkedHashMap<>(entry.eventSeedTimes), entry.relaySwimmer));
        }
        return result;
    }

    static String eventSummary(EventDef def) {
        String formatted = formatEventName(def);
        String prefix = "Event " + (def == null || def.eventNumber == null
                ? "" : def.eventNumber.trim());
        if (formatted.startsWith(prefix + ":")) {
            return formatted.substring(prefix.length() + 1).trim();
        }
        return formatted.equals(prefix) ? "" : formatted;
    }

    private static String formatSwimEventLine(EventDef def) {
        String number = normalizeNumber(def.eventNumber);
        String length = sanitizeField(def.length);
        String stroke = sanitizeField(def.stroke);
        String gender = sanitizeField(def.gender);
        boolean relay = "1".equals(def.relay) || "true".equalsIgnoreCase(def.relay);
        String participants = relay
                ? (def.participants == null || def.participants.isBlank()
                ? "4" : sanitizeField(def.participants))
                : "NA";
        String ageGroup = sanitizeField(def.ageGroup);
        return number + "/" + length + "/" + stroke + "/" + gender + "/"
                + (relay ? "1" : "0") + "/" + participants + "/" + ageGroup;
    }

    static void saveMeetData(Path meetFolder, String name, SwimMeetData originalData,
                             List<EventDef> events, List<RosterEntry> roster) throws Exception {
        if (meetFolder == null || !Files.isDirectory(meetFolder)) {
            throw new IllegalArgumentException("The meet folder does not exist.");
        }
        Path swimFile = resolveSwimFile(meetFolder, name);
        List<String> existing = Files.exists(swimFile)
                ? Files.readAllLines(swimFile, StandardCharsets.UTF_8)
                : new ArrayList<>();
        List<String> setup = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            if (i < existing.size()) {
                setup.add(existing.get(i));
            } else if (i == 0) {
                setup.add(originalData != null && originalData.meetName != null
                        ? originalData.meetName : name);
            } else if (i == 1) {
                setup.add(originalData != null && originalData.poolLength != null
                        ? originalData.poolLength : "");
            } else if (i == 2) {
                setup.add((originalData != null && originalData.laneCount > 0
                        ? originalData.laneCount : 6) + " lanes");
            } else {
                setup.add(originalData != null && originalData.date != null
                        ? originalData.date : "");
            }
        }

        List<EventDef> sortedEvents = new ArrayList<>(events == null
                ? new ArrayList<>() : events);
        sortEventDefs(sortedEvents);
        List<RosterEntry> rosterList = roster == null ? new ArrayList<>() : new ArrayList<>(roster);

        List<String> output = new ArrayList<>(setup);
        Map<String, EventDef> defs = new LinkedHashMap<>();
        for (EventDef def : sortedEvents) {
            output.add(formatSwimEventLine(def));
            defs.put(normalizeNumber(def.eventNumber), def);
        }
        if (!sortedEvents.isEmpty() && !rosterList.isEmpty()) {
            output.add(SWIM_SECTION_SEPARATOR);
        }
        for (RosterEntry entry : rosterList) {
            output.add(formatRosterLine(entry));
        }

        Files.write(swimFile, output, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE);

        if (!sortedEvents.isEmpty() || !rosterList.isEmpty()) {
            generateAthleteEventSheet(meetFolder, name, rosterList, defs);
        }
        updateEventSheet(meetFolder, name, setup.get(3), sortedEvents);
    }

    private static void updateEventSheet(Path meetFolder, String name, String date,
                                         List<EventDef> events) throws Exception {
        Path out = meetFolder.resolve(Main.fileNameFor(name) + ".xlsx");
        if (!Files.isRegularFile(out)) {
            Main.genEventSheet(name, date, meetFolder.toString());
            if (!Files.isRegularFile(out)) {
                return;
            }
        }
        try (InputStream in = Files.newInputStream(out);
             Workbook workbook = WorkbookFactory.create(in)) {
            if (workbook.getNumberOfSheets() == 0) {
                return;
            }
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            EventHeaderInfo header = findEventHeader(sheet, formatter, evaluator);
            if (header == null) {
                return;
            }
            int start = header.headerRow + 1;
            for (int i = 0; i < events.size(); i++) {
                EventDef def = events.get(i);
                Row row = sheet.getRow(start + i);
                if (row == null) {
                    row = sheet.createRow(start + i);
                }
                boolean relay = "1".equals(def.relay) || "true".equalsIgnoreCase(def.relay);
                setEventSheetCell(row, header.eventCol, normalizeNumber(def.eventNumber));
                setEventSheetCell(row, header.lengthCol, sanitizeField(def.length));
                setEventSheetCell(row, header.strokeCol, sanitizeField(def.stroke));
                setEventSheetCell(row, header.genderCol, sanitizeField(def.gender));
                if (header.relayCol >= 0) {
                    Cell relayCell = row.getCell(header.relayCol);
                    if (relayCell == null) {
                        relayCell = row.createCell(header.relayCol);
                    }
                    relayCell.setCellValue(relay);
                }
                if (header.participantsCol >= 0) {
                    setEventSheetCell(row, header.participantsCol, relay
                            ? (def.participants == null || def.participants.isBlank()
                            ? "4" : sanitizeField(def.participants))
                            : "NA");
                }
                setEventSheetCell(row, header.ageGroupCol, sanitizeField(def.ageGroup));
            }
            int last = sheet.getLastRowNum();
            for (int r = start + events.size(); r <= last; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                clearEventSheetCell(row, header.eventCol);
                clearEventSheetCell(row, header.lengthCol);
                clearEventSheetCell(row, header.strokeCol);
                clearEventSheetCell(row, header.genderCol);
                if (header.relayCol >= 0) clearEventSheetCell(row, header.relayCol);
                if (header.participantsCol >= 0) clearEventSheetCell(row, header.participantsCol);
                clearEventSheetCell(row, header.ageGroupCol);
            }
            WorkbookCopier.saveWorkbook(workbook, out);
        }
    }

    private static void setEventSheetCell(Row row, int column, String value) {
        if (column < 0) {
            return;
        }
        Cell cell = row.getCell(column);
        if (cell == null) {
            cell = row.createCell(column);
        }
        cell.setCellValue(value == null ? "" : value);
    }

    private static void clearEventSheetCell(Row row, int column) {
        if (column < 0) {
            return;
        }
        Cell cell = row.getCell(column);
        if (cell != null) {
            cell.setBlank();
        }
    }

    static String formatEventName(EventDef def) {
        if (def == null) {
            return "";
        }

        String gender = formatGender(def.gender);
        String age = formatAgeGroup(def.ageGroup);
        String length = def.length == null ? "" : def.length.trim();
        boolean isRelay = "1".equals(def.relay) || "true".equalsIgnoreCase(def.relay);
        String stroke = formatStroke(def.stroke);
        if (stroke.equalsIgnoreCase("medley") || stroke.equalsIgnoreCase("med")) {
            stroke = isRelay ? "medley" : "IM";
        }

        StringBuilder details = new StringBuilder();
        appendDetail(details, gender);
        appendDetail(details, age);
        appendDetail(details, length);
        appendDetail(details, stroke);
        if (isRelay) {
            appendDetail(details, "relay");
        }

        String prefix = "Event " + (def.eventNumber == null ? "" : def.eventNumber.trim());
        if (details.length() == 0) {
            return prefix;
        }

        return prefix + ": " + details;
    }

    private static void appendDetail(StringBuilder sb, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        if (sb.length() > 0) {
            sb.append(' ');
        }
        sb.append(value.trim());
    }

    private static String formatGender(String gender) {
        if (gender == null) {
            return "";
        }

        String g = gender.trim().toUpperCase(Locale.ROOT);
        switch (g) {
            case "F":
            case "FEMALE":
                return "Female";
            case "M":
            case "MALE":
                return "Male";
            case "X":
            case "MIXED":
                return "Mixed";
            default:
                return gender.trim();
        }
    }

    private static String formatStroke(String stroke) {
        if (stroke == null) {
            return "";
        }

        String s = stroke.trim().toUpperCase(Locale.ROOT);
        switch (s) {
            case "FL":
            case "FLY":
            case "BUTTERFLY":
                return "butterfly";
            case "BK":
            case "BACK":
            case "BACKSTROKE":
                return "backstroke";
            case "BR":
            case "BREAST":
            case "BREASTSTROKE":
                return "breaststroke";
            case "FR":
            case "FREE":
            case "FREESTYLE":
                return "freestyle";
            case "IM":
                return "IM";
            case "MED":
            case "MEDLEY":
                return "medley";
            default:
                return stroke.trim();
        }
    }

    private static String formatAgeGroup(String ageGroup) {
        if (ageGroup == null) {
            return "";
        }

        String a = ageGroup.trim();
        if (a.isEmpty()) {
            return "";
        }

        // "2,10" -> "2-10" (as in the example). Leave existing ranges alone.
        if (a.contains(",") && !a.contains("-")) {
            a = a.replace(',', '-');
        }

        return a;
    }

    private static EventDef parseEventLineDef(String line) {
        if (line == null) {
            return null;
        }

        String[] parts = line.split("/", -1);
        if (parts.length < 7) {
            return null;
        }

        String eventNumber = parts[0].trim();
        if (!eventNumber.matches("\\d+(?:\\.0+)?")) {
            return null;
        }
        eventNumber = normalizeNumber(eventNumber);

        return new EventDef(
                eventNumber,
                parts[1].trim(),
                parts[2].trim(),
                parts[3].trim(),
                parts[4].trim(),
                parts[5].trim(),
                parts[6].trim());
    }

    private static Map<String, EventDef> parseEventDefsFromLines(List<String> lines) {
        Map<String, EventDef> defs = new HashMap<>();
        if (lines == null) {
            return defs;
        }

        for (String line : lines) {
            if (!isEventLine(line)) {
                continue;
            }
            EventDef def = parseEventLineDef(line);
            if (def != null) {
                defs.put(def.eventNumber, def);
            }
        }

        return defs;
    }

    private static List<RosterEntry> parseRosterEntriesFromLines(List<String> lines) {
        List<RosterEntry> entries = new ArrayList<>();
        if (lines == null) {
            return entries;
        }

        for (String line : lines) {
            if (line == null || line.isBlank() || isEventLine(line) || isSwimSeparator(line)) {
                continue;
            }

            String[] parts = line.split("/", -1);
            if (parts.length < 3) {
                continue;
            }

            String lastName = parts[0].trim();
            String firstName = parts[1].trim();
            if (lastName.isEmpty() || firstName.isEmpty()) {
                continue;
            }

            List<String> tail = new ArrayList<>();
            for (int i = 2; i < parts.length; i++) {
                String value = parts[i].trim();
                if (!value.isEmpty()) {
                    tail.add(value);
                }
            }

            if (tail.isEmpty()) {
                continue;
            }

            boolean allPlainIntegers = true;
            for (String value : tail) {
                if (!value.matches("\\d+")) {
                    allPlainIntegers = false;
                    break;
                }
            }

            LinkedHashMap<String, String> eventSeedTimes = new LinkedHashMap<>();
            String relaySwimmer = "";

            if (allPlainIntegers) {
                // Older .swim lines had only event numbers; default their seed times to NT.
                for (String value : tail) {
                    eventSeedTimes.putIfAbsent(normalizeNumber(value), "NT");
                }
            } else {
                int i = 0;
                while (i + 1 < tail.size()) {
                    String eventToken = tail.get(i);
                    if (!eventToken.matches("\\d+(?:\\.0+)?")) {
                        break;
                    }
                    String seedToken = tail.get(i + 1);
                    eventSeedTimes.putIfAbsent(
                            normalizeNumber(eventToken), normalizeSeedTime(seedToken));
                    i += 2;
                }
                if (i < tail.size()) {
                    String leftover = tail.get(i);
                    if (!eventSeedTimes.isEmpty()) {
                        relaySwimmer = leftover;
                    } else if (leftover.matches("\\d+(?:\\.0+)?")) {
                        eventSeedTimes.putIfAbsent(normalizeNumber(leftover), "NT");
                    }
                }
            }

            if (!eventSeedTimes.isEmpty() || !relaySwimmer.isEmpty()) {
                entries.add(new RosterEntry(lastName, firstName, eventSeedTimes, relaySwimmer));
            }
        }

        return entries;
    }

    private static Path generateAthleteEventSheet(
            Path meetFolder,
            String name,
            List<RosterEntry> rosterEntries,
            Map<String, EventDef> eventDefs) throws Exception {

        if (rosterEntries == null) {
            rosterEntries = new ArrayList<>();
        }
        if (eventDefs == null) {
            eventDefs = new HashMap<>();
        }

        // Nothing to build a sheet from.
        if (rosterEntries.isEmpty() && eventDefs.isEmpty()) {
            return null;
        }

        // Include all known event definitions, plus any event numbers found in
        // roster entries that don't have a definition.
        Map<String, EventDef> allDefs = new HashMap<>(eventDefs);
        for (RosterEntry entry : rosterEntries) {
            for (String evNumRaw : entry.eventSeedTimes.keySet()) {
                String evNum = normalizeNumber(evNumRaw);
                if (!evNum.matches("\\d+")) {
                    continue;
                }
                allDefs.putIfAbsent(evNum, new EventDef(evNum, "", "", "", "0", "NA", ""));
            }
        }

        List<EventDef> orderedEvents = new ArrayList<>(allDefs.values());
        orderedEvents.sort((a, b) -> {
            try {
                return Integer.compare(
                        Integer.parseInt(normalizeNumber(a.eventNumber)),
                        Integer.parseInt(normalizeNumber(b.eventNumber)));
            } catch (NumberFormatException e) {
                return a.eventNumber.compareToIgnoreCase(b.eventNumber);
            }
        });

        if (orderedEvents.isEmpty()) {
            return null;
        }

        Path out = meetFolder.resolve(Main.fileNameFor(name) + "-AthleteEvents.xlsx");

        try (Workbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Athlete Events");

            // Row 0: team name (entered once; applies to everyone on this sheet).
            Row teamRow = sheet.createRow(0);
            teamRow.createCell(0).setCellValue("Team Name:");

            // Row 1: headers.
            Row header = sheet.createRow(1);
            header.createCell(0).setCellValue("Last Name");
            header.createCell(1).setCellValue("First Name");
            for (int i = 0; i < orderedEvents.size(); i++) {
                int base = 2 + (i * 2);
                header.createCell(base).setCellValue(formatEventName(orderedEvents.get(i)));
                header.createCell(base + 1).setCellValue("Seed time");
            }

            int rowNum = 2;
            for (RosterEntry entry : rosterEntries) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(entry.lastName);
                row.createCell(1).setCellValue(entry.firstName);

                // Default every event to FALSE; leave seed time blank.
                for (int i = 0; i < orderedEvents.size(); i++) {
                    int base = 2 + (i * 2);
                    row.createCell(base).setCellValue(false);
                    row.createCell(base + 1).setCellValue("");
                }

                // Mark TRUE for events the athlete is entered in and fill the seed time.
                for (Map.Entry<String, String> selected : entry.eventSeedTimes.entrySet()) {
                    String evNum = normalizeNumber(selected.getKey());
                    for (int i = 0; i < orderedEvents.size(); i++) {
                        if (normalizeNumber(orderedEvents.get(i).eventNumber).equals(evNum)) {
                            row.getCell(2 + (i * 2)).setCellValue(true);
                            row.getCell(2 + (i * 2) + 1)
                                    .setCellValue(normalizeSeedTime(selected.getValue()));
                            break;
                        }
                    }
                }
            }

            // Pre-fill 50 data rows total with FALSE under each event so the
            // sheet is ready to edit.
            int minRows = 51; // header is row 1, so 50 data rows end at row 51
            while (rowNum <= minRows) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue("");
                row.createCell(1).setCellValue("");
                for (int i = 0; i < orderedEvents.size(); i++) {
                    int base = 2 + (i * 2);
                    row.createCell(base).setCellValue(false);
                    row.createCell(base + 1).setCellValue("");
                }
            }

            // Freeze header and name columns for easier editing.
            sheet.createFreezePane(2, 2);

            for (int c = 0; c < 2 + (orderedEvents.size() * 2); c++) {
                sheet.autoSizeColumn(c);
            }

            // Save into the meet folder without touching any master/template copy.
            WorkbookCopier.saveWorkbook(workbook, out);
        }

        return out;
    }

    private static List<String> parseEventSelection(String value, Integer headerNumber) {
        List<String> events = new ArrayList<>();
        String trimmed = value == null ? "" : value.trim();

        if (trimmed.isEmpty()) {
            return events;
        }

        if (headerNumber != null) {
            if (TRUTHY_MARKER.matcher(trimmed).matches()) {
                events.add(String.valueOf(headerNumber));
                return events;
            }

            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (lower.equals("false") || lower.equals("no") || lower.equals("n")
                    || lower.equals("off")) {
                return events;
            }

            if (trimmed.matches("\\d+(?:\\.0+)?")) {
                if (Double.parseDouble(trimmed) != 0) {
                    events.add(String.valueOf(headerNumber));
                }
                return events;
            }
        }

        return parseEventNumbers(trimmed, headerNumber);
    }

    static String normalizeSeedTime(String value) {
        String trimmed = value == null ? "" : value.trim();

        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("NT")) {
            return "NT";
        }

        return formatTiming(sanitizeField(trimmed));
    }

    /**
     * Converts a three-part dotted time (1.23.45) to 1:23.45 while leaving
     * two-part times (23.45) untouched.
     */
    static String formatTiming(String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        Matcher matcher = Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)$").matcher(trimmed);
        if (matcher.matches()) {
            return matcher.group(1) + ":" + matcher.group(2) + "." + matcher.group(3);
        }
        return trimmed;
    }

    /**
     * Converts a seed time string to seconds for sorting. Returns
     * Double.POSITIVE_INFINITY for NT/blank/unparseable values so they sort last.
     */
    static double seedTimeToSeconds(String value) {
        if (value == null) {
            return Double.POSITIVE_INFINITY;
        }
        String t = value.trim();
        if (t.isEmpty() || t.equalsIgnoreCase("NT") || t.equalsIgnoreCase("DQ")
                || t.equalsIgnoreCase("DNS") || t.equalsIgnoreCase("DNF")) {
            return Double.POSITIVE_INFINITY;
        }

        // Accept common separators.
        t = t.replace(',', '.');
        String[] colonParts = t.split(":");
        try {
            if (colonParts.length == 3) {
                // hh:mm:ss.xx
                double h = Double.parseDouble(colonParts[0]);
                double m = Double.parseDouble(colonParts[1]);
                double sec = Double.parseDouble(colonParts[2]);
                return h * 3600 + m * 60 + sec;
            }
            if (colonParts.length == 2) {
                // mm:ss.xx
                double m = Double.parseDouble(colonParts[0]);
                double sec = Double.parseDouble(colonParts[1]);
                return m * 60 + sec;
            }

            String[] dotParts = t.split("\\.");
            if (dotParts.length == 1) {
                return Double.parseDouble(dotParts[0]);
            }
            if (dotParts.length == 2) {
                // ss.hh
                return Double.parseDouble(dotParts[0]) + Double.parseDouble("0." + dotParts[1]);
            }
            if (dotParts.length == 3) {
                // Ambiguous: 1.30.24 is commonly mm.ss.hh, while 25.08.03 may be
                // ss.hh.xx in some sheets. Heuristic: small leading value => mm.ss.hh.
                int first = Integer.parseInt(dotParts[0]);
                int second = Integer.parseInt(dotParts[1]);
                double hundredths = Double.parseDouble("0." + dotParts[2]);
                if (first <= 10) {
                    return first * 60 + second + hundredths;
                }
                // Treat as seconds.hundredths.millis-ish; keep only seconds + hundredths.
                return first + Double.parseDouble("0." + dotParts[1]);
            }
        } catch (NumberFormatException ignored) {
            return Double.POSITIVE_INFINITY;
        }

        return Double.POSITIVE_INFINITY;
    }

    private static List<String> parseEventNumbers(String value, Integer headerNumber) {
        List<String> events = new ArrayList<>();
        String trimmed = value == null ? "" : value.trim();

        if (trimmed.isEmpty()) {
            return events;
        }

        if (TRUTHY_MARKER.matcher(trimmed).matches()) {
            if (headerNumber != null) {
                events.add(String.valueOf(headerNumber));
            }
            return events;
        }

        Matcher matcher = NUMBER.matcher(trimmed);
        while (matcher.find()) {
            String number = matcher.group();

            if (number.contains(".")) {
                number = number.substring(0, number.indexOf('.'));
            }

            if (!number.isEmpty()) {
                events.add(number);
            }
        }

        return events;
    }

    private static String parseRelaySwimmer(String value) {
        String trimmed = value == null ? "" : value.trim();

        if (trimmed.isEmpty()) {
            return "";
        }

        Matcher matcher = NUMBER.matcher(trimmed);
        if (matcher.find()) {
            String number = matcher.group();
            if (number.contains(".")) {
                number = number.substring(0, number.indexOf('.'));
            }
            return number;
        }

        return sanitizeField(trimmed);
    }

    private static String cellText(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
        if (cell == null) {
            return "";
        }

        try {
            CellType type = cell.getCellType();

            if (type == CellType.FORMULA) {
                CellValue value = evaluator.evaluate(cell);
                return cellValueText(value).trim();
            }

            if (type == CellType.NUMERIC) {
                return numberText(cell.getNumericCellValue());
            }

            if (type == CellType.STRING) {
                return cell.getStringCellValue().trim();
            }

            if (type == CellType.BOOLEAN) {
                return cell.getBooleanCellValue() ? "TRUE" : "FALSE";
            }

            if (type == CellType.BLANK) {
                return "";
            }

            return formatter.formatCellValue(cell).trim();
        } catch (RuntimeException e) {
            return formatter.formatCellValue(cell).trim();
        }
    }

    private static String cellValueText(CellValue value) {
        if (value == null) {
            return "";
        }

        switch (value.getCellType()) {
            case NUMERIC:
                return numberText(value.getNumberValue());
            case STRING:
                return value.getStringValue();
            case BOOLEAN:
                return value.getBooleanValue() ? "TRUE" : "FALSE";
            case BLANK:
                return "";
            default:
                return "";
        }
    }

    static String numberText(double value) {
        if (!Double.isFinite(value)) {
            return String.valueOf(value);
        }

        if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            return String.valueOf((long) value);
        }

        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private static String normalizeHeader(String header) {
        return header == null ? "" : header.toLowerCase(Locale.ROOT)
                .replace('_', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static boolean isLastNameHeader(String header) {
        return header.equals("last")
                || header.equals("last name")
                || header.equals("lastname")
                || header.equals("surname")
                || header.equals("family name")
                || header.contains("last name")
                || header.contains("lastname")
                || header.contains("surname");
    }

    private static boolean isFirstNameHeader(String header) {
        return header.equals("first")
                || header.equals("first name")
                || header.equals("firstname")
                || header.equals("given name")
                || header.contains("first name")
                || header.contains("firstname")
                || header.contains("given name");
    }

    private static boolean isRelaySwimmerHeader(String header) {
        if (header.contains("relay")
                && (header.contains("swimmer")
                || header.contains("leg")
                || header.contains("#")
                || header.contains("number")
                || header.contains("no"))) {
            return true;
        }

        return header.matches("swimmer\\s*(#|number|no\\.?)?\\s*\\d*");
    }

    private static boolean isEventHeader(String header) {
        return EVENT_HEADER.matcher(header).matches();
    }

    private static Integer eventNumberForHeader(String header) {
        Matcher matcher = EVENT_HEADER_NUMBER.matcher(header);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }

        matcher = HEADER_NUMBER.matcher(header);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }

        return null;
    }

    private static boolean isSeedTimeHeader(String header) {
        return header.equals("seed time")
                || header.equals("seed")
                || header.equals("entry time")
                || header.equals("time");
    }

    static String sanitizeField(String value) {
        if (value == null) {
            return "";
        }

        return value.replace('/', ' ')
                .replace('\r', ' ')
                .replace('\n', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String describe(Exception e) {
        String message = e.getMessage();
        return message == null || message.isBlank()
                ? e.getClass().getSimpleName()
                : message;
    }

    public static class ImportResult {
        public int events;
        public int swimmers;
        public Path athleteEventSheet;
    }

    private static class WorkbookData {
        final List<String> events = new ArrayList<>();
        final List<String> swimmers = new ArrayList<>();
        final List<RosterEntry> rosterEntries = new ArrayList<>();
        final Map<String, EventDef> eventDefs = new HashMap<>();
    }

    static class RosterEntry {
        final String lastName;
        final String firstName;
        final LinkedHashMap<String, String> eventSeedTimes;
        final String relaySwimmer;

        RosterEntry(String lastName, String firstName,
                    LinkedHashMap<String, String> eventSeedTimes, String relaySwimmer) {
            this.lastName = lastName;
            this.firstName = firstName;
            this.eventSeedTimes = eventSeedTimes;
            this.relaySwimmer = relaySwimmer;
        }
    }

    static class EventDef {
        final String eventNumber;
        final String length;
        final String stroke;
        final String gender;
        final String relay;
        final String participants;
        final String ageGroup;

        EventDef(String eventNumber, String length, String stroke, String gender,
                 String relay, String participants, String ageGroup) {
            this.eventNumber = eventNumber;
            this.length = length;
            this.stroke = stroke;
            this.gender = gender;
            this.relay = relay;
            this.participants = participants;
            this.ageGroup = ageGroup;
        }
    }

    private static class EventHeaderInfo {
        final int headerRow;
        final int eventCol;
        final int lengthCol;
        final int strokeCol;
        final int genderCol;
        final int relayCol;
        final int participantsCol;
        final int ageGroupCol;

        EventHeaderInfo(
                int headerRow,
                int eventCol,
                int lengthCol,
                int strokeCol,
                int genderCol,
                int relayCol,
                int participantsCol,
                int ageGroupCol) {
            this.headerRow = headerRow;
            this.eventCol = eventCol;
            this.lengthCol = lengthCol;
            this.strokeCol = strokeCol;
            this.genderCol = genderCol;
            this.relayCol = relayCol;
            this.participantsCol = participantsCol;
            this.ageGroupCol = ageGroupCol;
        }
    }

    private static class HeaderInfo {
        final int headerRow;
        final int lastNameCol;
        final int firstNameCol;
        final List<Integer> eventCols;
        final Map<Integer, Integer> eventHeaderNumbers;
        final Map<Integer, Integer> seedTimeCols;
        final int relayCol;

        HeaderInfo(
                int headerRow,
                int lastNameCol,
                int firstNameCol,
                List<Integer> eventCols,
                Map<Integer, Integer> eventHeaderNumbers,
                Map<Integer, Integer> seedTimeCols,
                int relayCol) {
            this.headerRow = headerRow;
            this.lastNameCol = lastNameCol;
            this.firstNameCol = firstNameCol;
            this.eventCols = eventCols;
            this.eventHeaderNumbers = eventHeaderNumbers;
            this.seedTimeCols = seedTimeCols;
            this.relayCol = relayCol;
        }
    }

    /* ============================================================
     * OPEN / HEAT SHEET
     * ============================================================ */

    static class SwimMeetData {
        final String meetName;
        final String poolLength;
        final int laneCount;
        final String date;
        final List<String> eventLines;
        final List<String> swimmerLines;
        final Map<String, EventDef> eventDefs;
        final List<RosterEntry> rosterEntries;

        SwimMeetData(String meetName, String poolLength, int laneCount, String date,
                     List<String> eventLines, List<String> swimmerLines,
                     Map<String, EventDef> eventDefs, List<RosterEntry> rosterEntries) {
            this.meetName = meetName;
            this.poolLength = poolLength;
            this.laneCount = laneCount;
            this.date = date;
            this.eventLines = eventLines;
            this.swimmerLines = swimmerLines;
            this.eventDefs = eventDefs;
            this.rosterEntries = rosterEntries;
        }
    }

    public static void openFromSwimFile(Path swimFile, Dimension frameSize, boolean fullscreen)
            throws Exception {
        if (swimFile == null || !Files.isRegularFile(swimFile)) {
            throw new IllegalArgumentException("The selected .swim file does not exist.");
        }

        SwimMeetData data = parseSwimFile(swimFile);
        Path meetFolder = swimFile.getParent();
        if (meetFolder == null) {
            meetFolder = swimFile.toAbsolutePath().getParent();
        }
        if (meetFolder == null) {
            throw new IllegalArgumentException("Could not determine the meet folder.");
        }

        // Regenerate the event spreadsheet from the .swim file.
        if (!data.eventLines.isEmpty()) {
            Main.genEventSheet(data.meetName, data.date, meetFolder.toString());
        }

        // Regenerate athlete-event sheet when roster/event data exists.
        if (!data.rosterEntries.isEmpty() || !data.eventDefs.isEmpty()) {
            generateAthleteEventSheet(meetFolder, data.meetName, data.rosterEntries, data.eventDefs);
        }

        // Generate heat sheet.
        Path heatSheet = generateHeatSheet(meetFolder, data.meetName, data);

        Main.print("Opened meet: " + data.meetName + "\n");
        if (heatSheet != null) {
            Main.print("Heat sheet: " + heatSheet.toAbsolutePath() + "\n");
        }

        showUI(meetFolder, data.meetName, frameSize, fullscreen);
    }

    static SwimMeetData parseSwimFile(Path swimFile) throws IOException {
        List<String> lines = Files.readAllLines(swimFile, StandardCharsets.UTF_8);
        String meetName = lines.size() > 0 ? lines.get(0).trim() : fileNameBase(swimFile);
        String poolLength = lines.size() > 1 ? lines.get(1).trim() : "";
        String lanesLine = lines.size() > 2 ? lines.get(2).trim() : "";
        String date = lines.size() > 3 ? lines.get(3).trim() : "";
        if (!Main.isValidMeetDate(date)) {
            throw new IOException("The meet date in the .swim file must be in DD/MM/YYYY format (found: "
                    + (date.isEmpty() ? "missing" : date) + ").");
        }

        int laneCount = parseLaneCount(lanesLine);

        List<String> eventLines = new ArrayList<>();
        List<String> swimmerLines = new ArrayList<>();
        for (int i = 4; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line == null || line.isBlank() || isSwimSeparator(line)) {
                continue;
            }
            if (isEventLine(line)) {
                eventLines.add(line);
            } else {
                swimmerLines.add(line);
            }
        }

        Map<String, EventDef> eventDefs = parseEventDefsFromLines(eventLines);
        List<RosterEntry> rosterEntries = parseRosterEntriesFromLines(swimmerLines);
        return new SwimMeetData(meetName, poolLength, laneCount, date,
                eventLines, swimmerLines, eventDefs, rosterEntries);
    }

    private static String fileNameBase(Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static int parseLaneCount(String lanesLine) {
        if (lanesLine == null) {
            return 0;
        }
        Matcher m = Pattern.compile("(\\d+)").matcher(lanesLine);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    private static boolean isLongCourseFifty(String poolLength) {
        if (poolLength == null) {
            return false;
        }
        String v = poolLength.toLowerCase(Locale.ROOT);
        // 50m/Long Course or 50 yards.
        return v.contains("long course")
                || v.contains("50m")
                || (v.contains("50") && v.contains("yard"));
    }

    static class HeatRow {
        final int lane;
        final HeatEntry entry;

        HeatRow(int lane, HeatEntry entry) {
            this.lane = lane;
            this.entry = entry;
        }
    }

    static class HeatPlan {
        final int heatNumber;
        final int totalHeats;
        final List<HeatRow> rows;

        HeatPlan(int heatNumber, int totalHeats, List<HeatRow> rows) {
            this.heatNumber = heatNumber;
            this.totalHeats = totalHeats;
            this.rows = rows;
        }
    }

    static class EventPlan {
        final EventDef def;
        final boolean relay;
        final String heading;
        final List<HeatPlan> heats;

        EventPlan(EventDef def, boolean relay, String heading, List<HeatPlan> heats) {
            this.def = def;
            this.relay = relay;
            this.heading = heading;
            this.heats = heats;
        }
    }

    static class MeetPlan {
        final List<EventPlan> events;
        final List<Integer> usableLanes;
        final List<Integer> laneOrder;

        MeetPlan(List<EventPlan> events, List<Integer> usableLanes, List<Integer> laneOrder) {
            this.events = events;
            this.usableLanes = usableLanes;
            this.laneOrder = laneOrder;
        }
    }

    static MeetPlan buildMeetPlan(SwimMeetData data) {
        List<EventPlan> eventPlans = new ArrayList<>();
        List<Integer> usableLanes = new ArrayList<>();
        List<Integer> laneOrder = new ArrayList<>();
        if (data == null) {
            return new MeetPlan(eventPlans, usableLanes, laneOrder);
        }

        Map<String, EventDef> defs = new LinkedHashMap<>(data.eventDefs);
        List<EventDef> ordered = new ArrayList<>();
        for (String line : data.eventLines) {
            EventDef def = parseEventLineDef(line);
            if (def != null) {
                defs.putIfAbsent(def.eventNumber, def);
                ordered.add(def);
            }
        }
        if (ordered.isEmpty()) {
            ordered.addAll(defs.values());
            ordered.sort((a, b) -> compareEventNumbers(a.eventNumber, b.eventNumber));
        }

        Map<String, List<HeatEntry>> byEvent = new LinkedHashMap<>();
        for (EventDef def : ordered) {
            byEvent.put(def.eventNumber, new ArrayList<>());
        }
        for (RosterEntry entry : data.rosterEntries) {
            for (Map.Entry<String, String> ev : entry.eventSeedTimes.entrySet()) {
                String evNum = normalizeNumber(ev.getKey());
                byEvent.computeIfAbsent(evNum, k -> new ArrayList<>())
                        .add(new HeatEntry(entry.lastName, entry.firstName, evNum,
                                normalizeSeedTime(ev.getValue()), entry.relaySwimmer));
            }
        }

        usableLanes = computeUsableLanes(data.laneCount, data.poolLength);
        if (usableLanes.isEmpty()) {
            // Fallback: assume 6 lanes.
            for (int i = 1; i <= 6; i++) {
                usableLanes.add(i);
            }
        }
        laneOrder = lanePreferenceOrder(usableLanes);
        int maxLane = maxLane(usableLanes);

        for (EventDef def : ordered) {
            List<HeatEntry> entries = byEvent.getOrDefault(def.eventNumber, new ArrayList<>());
            entries.sort((a, b) -> {
                int cmp = Double.compare(seedTimeToSeconds(a.seedTime), seedTimeToSeconds(b.seedTime));
                if (cmp != 0) return cmp;
                cmp = a.lastName.compareToIgnoreCase(b.lastName);
                if (cmp != 0) return cmp;
                return a.firstName.compareToIgnoreCase(b.firstName);
            });

            boolean isRelay = "1".equals(def.relay) || "true".equalsIgnoreCase(def.relay);
            String heading = formatHeatEventHeading(def, data.poolLength);
            int heatSize = Math.max(1, laneOrder.size());
            int totalHeats = entries.isEmpty() ? 0
                    : (int) Math.ceil(entries.size() / (double) heatSize);
            List<HeatPlan> heats = new ArrayList<>();
            for (int heat = 0; heat < totalHeats; heat++) {
                int start = heat * heatSize;
                int end = Math.min(start + heatSize, entries.size());
                List<HeatEntry> heatEntries = new ArrayList<>(entries.subList(start, end));
                HeatEntry[] laneAssignments = new HeatEntry[maxLane + 1];
                for (int i = 0; i < heatEntries.size() && i < laneOrder.size(); i++) {
                    laneAssignments[laneOrder.get(i)] = heatEntries.get(i);
                }
                List<HeatRow> rows = new ArrayList<>();
                for (int lane : usableLanes) {
                    rows.add(new HeatRow(lane, laneAssignments[lane]));
                }
                heats.add(new HeatPlan(heat + 1, totalHeats, rows));
            }
            eventPlans.add(new EventPlan(def, isRelay, heading, heats));
        }

        return new MeetPlan(eventPlans, usableLanes, laneOrder);
    }

    static Path generateHeatSheet(Path meetFolder, String name, SwimMeetData data) throws Exception {
        if (data == null) {
            return null;
        }
        MeetPlan plan = buildMeetPlan(data);
        if (plan.events.isEmpty()) {
            return null;
        }

        Path out = meetFolder.resolve(Main.fileNameFor(name) + "-HeatSheet.pdf");
        try (PDDocument document = new PDDocument()) {
            HeatSheetPdf pdf = new HeatSheetPdf(document);

            for (EventPlan eventPlan : plan.events) {
                int heatBlockHeight = 18 + (plan.usableLanes.size() * 16)
                        + (eventPlan.relay ? 20 : 0) + 10;
                int headerBlockHeight = 42;

                if (eventPlan.heats.isEmpty()) {
                    pdf.ensureSpace(headerBlockHeight + 22);
                    pdf.drawEventHeader(eventPlan.heading, eventPlan.relay);
                    pdf.drawText(pdf.bodyFont, 10.5f, 48, pdf.y, "(No swimmers)");
                    pdf.y -= 20;
                    continue;
                }

                for (int heatIndex = 0; heatIndex < eventPlan.heats.size(); heatIndex++) {
                    HeatPlan heatPlan = eventPlan.heats.get(heatIndex);
                    if (heatIndex == 0) {
                        if (pdf.remainingHeight() < headerBlockHeight + heatBlockHeight) {
                            pdf.newPage();
                        }
                        pdf.drawEventHeader(eventPlan.heading, eventPlan.relay);
                    } else if (pdf.remainingHeight() < heatBlockHeight) {
                        pdf.newPage();
                        pdf.drawEventHeader(eventPlan.heading, eventPlan.relay);
                    }

                    pdf.drawHeatHeading("Heat " + heatPlan.heatNumber + " of "
                            + heatPlan.totalHeats + "   Timed Finals");

                    for (HeatRow row : heatPlan.rows) {
                        pdf.drawLaneRow(row.lane, row.entry, eventPlan.relay);
                    }

                    if (eventPlan.relay) {
                        List<HeatEntry> legs = new ArrayList<>();
                        for (HeatRow row : heatPlan.rows) {
                            if (row.entry != null && row.entry.relaySwimmer != null
                                    && !row.entry.relaySwimmer.isBlank()) {
                                legs.add(row.entry);
                            }
                        }
                        if (!legs.isEmpty()) {
                            pdf.drawRelayLegs(legs);
                        }
                    }
                    pdf.y -= 8;
                }
                pdf.y -= 12;
            }

            pdf.close();
            document.save(out.toFile());
        }

        return out;
    }

    static class ResultData {
        String time = "";
        boolean dq = false;
    }

    static String resultKey(String eventNumber, int heatNumber, int lane) {
        return eventNumber + "|" + heatNumber + "|" + lane;
    }

    static Map<String, ResultData> readResultsCsv(Path meetFolder, String name) {
        Map<String, ResultData> loaded = new HashMap<>();
        if (meetFolder == null) {
            return loaded;
        }
        Path csv = meetFolder.resolve(Main.fileNameFor(name) + "-Results.csv");
        if (!Files.isRegularFile(csv)) {
            return loaded;
        }
        try {
            List<String> lines = Files.readAllLines(csv, StandardCharsets.UTF_8);
            for (int i = 1; i < lines.size(); i++) {
                List<String> fields = parseCsvLine(lines.get(i));
                if (fields.size() < 9) {
                    continue;
                }
                String eventNumber = fields.get(0).trim();
                int heatNumber;
                int lane;
                try {
                    heatNumber = Integer.parseInt(fields.get(2).trim());
                    lane = Integer.parseInt(fields.get(3).trim());
                } catch (NumberFormatException ignored) {
                    continue;
                }
                String time = formatTiming(fields.get(7).trim());
                boolean dq = "TRUE".equalsIgnoreCase(fields.get(8).trim())
                        || "1".equals(fields.get(8).trim())
                        || "YES".equalsIgnoreCase(fields.get(8).trim());
                if (time.isEmpty() && !dq) {
                    continue;
                }
                ResultData record = new ResultData();
                record.time = time;
                record.dq = dq;
                loaded.put(resultKey(eventNumber, heatNumber, lane), record);
            }
        } catch (IOException ignored) {
            return loaded;
        }
        return loaded;
    }

    static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(ch);
                }
            } else if (ch == '"') {
                inQuotes = true;
            } else if (ch == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    private static class ResultsSheetRow {
        final HeatEntry entry;
        final int heatNumber;
        final int lane;
        final String finalTime;
        final boolean dq;
        final double seconds;
        Integer place;

        ResultsSheetRow(HeatEntry entry, int heatNumber, int lane,
                        String finalTime, boolean dq, double seconds) {
            this.entry = entry;
            this.heatNumber = heatNumber;
            this.lane = lane;
            this.finalTime = finalTime;
            this.dq = dq;
            this.seconds = seconds;
        }
    }

    static Path generateResultsSheet(Path meetFolder, String name, SwimMeetData data,
                                     Map<String, ResultData> results) throws Exception {
        if (meetFolder == null || data == null) {
            return null;
        }
        MeetPlan plan = buildMeetPlan(data);
        if (plan.events.isEmpty()) {
            return null;
        }

        Path out = meetFolder.resolve(Main.fileNameFor(name) + "-ResultsSheet.pdf");
        try (PDDocument document = new PDDocument()) {
            ResultsSheetPdf pdf = new ResultsSheetPdf(document);

            for (EventPlan eventPlan : plan.events) {
                List<ResultsSheetRow> rows = buildResultsSheetRows(eventPlan, results);
                if (pdf.remainingHeight() < 70) {
                    pdf.newPage();
                }
                pdf.drawEventHeader(eventPlan.heading, eventPlan.relay);

                if (rows.isEmpty()) {
                    pdf.drawText(pdf.bodyFont, 10.5f, 48, pdf.y, "(No swimmers)");
                    pdf.y -= 20;
                    pdf.y -= 12;
                    continue;
                }

                for (ResultsSheetRow row : rows) {
                    if (pdf.remainingHeight() < 20) {
                        pdf.newPage();
                        pdf.drawEventHeader(eventPlan.heading, eventPlan.relay);
                    }
                    pdf.drawResultRow(row);
                }

                if (eventPlan.relay) {
                    List<HeatEntry> legs = new ArrayList<>();
                    for (ResultsSheetRow row : rows) {
                        if (row.entry != null && row.entry.relaySwimmer != null
                                && !row.entry.relaySwimmer.isBlank()) {
                            legs.add(row.entry);
                        }
                    }
                    if (!legs.isEmpty()) {
                        if (pdf.remainingHeight() < 24) {
                            pdf.newPage();
                            pdf.drawEventHeader(eventPlan.heading, eventPlan.relay);
                        }
                        pdf.drawRelayLegs(legs);
                    }
                }
                pdf.y -= 12;
            }

            pdf.close();
            document.save(out.toFile());
        }
        return out;
    }

    private static List<ResultsSheetRow> buildResultsSheetRows(
            EventPlan eventPlan, Map<String, ResultData> results) {
        List<ResultsSheetRow> rows = new ArrayList<>();
        for (HeatPlan heatPlan : eventPlan.heats) {
            for (HeatRow row : heatPlan.rows) {
                if (row.entry == null) {
                    continue;
                }
                String key = resultKey(eventPlan.def.eventNumber, heatPlan.heatNumber, row.lane);
                ResultData record = results == null ? null : results.get(key);
                String time = record == null || record.time == null
                        ? "" : formatTiming(record.time.trim());
                boolean dq = record != null && record.dq;
                double seconds = time.isEmpty() ? Double.NaN : seedTimeToSeconds(time);
                if (!Double.isFinite(seconds)) {
                    seconds = Double.NaN;
                }
                rows.add(new ResultsSheetRow(row.entry, heatPlan.heatNumber, row.lane,
                        time, dq, seconds));
            }
        }

        List<ResultsSheetRow> timed = new ArrayList<>();
        for (ResultsSheetRow row : rows) {
            if (!row.dq && !row.finalTime.isEmpty() && Double.isFinite(row.seconds)) {
                timed.add(row);
            }
        }
        timed.sort((a, b) -> {
            int cmp = Double.compare(a.seconds, b.seconds);
            if (cmp != 0) {
                return cmp;
            }
            cmp = a.entry.lastName.compareToIgnoreCase(b.entry.lastName);
            if (cmp != 0) {
                return cmp;
            }
            return a.entry.firstName.compareToIgnoreCase(b.entry.firstName);
        });
        double previous = Double.NaN;
        int place = 0;
        for (int i = 0; i < timed.size(); i++) {
            ResultsSheetRow row = timed.get(i);
            if (i == 0 || row.seconds > previous + 1e-9) {
                place = i + 1;
                previous = row.seconds;
            }
            row.place = place;
        }

        List<ResultsSheetRow> unplaced = new ArrayList<>();
        for (ResultsSheetRow row : rows) {
            if (row.place == null) {
                unplaced.add(row);
            }
        }
        unplaced.sort((a, b) -> {
            if (a.dq != b.dq) {
                return a.dq ? -1 : 1;
            }
            int cmp = Double.compare(seedTimeToSeconds(a.entry.seedTime),
                    seedTimeToSeconds(b.entry.seedTime));
            if (cmp != 0) {
                return cmp;
            }
            cmp = a.entry.lastName.compareToIgnoreCase(b.entry.lastName);
            if (cmp != 0) {
                return cmp;
            }
            return a.entry.firstName.compareToIgnoreCase(b.entry.firstName);
        });

        List<ResultsSheetRow> ordered = new ArrayList<>(timed);
        ordered.addAll(unplaced);
        return ordered;
    }

    static String formatHeatEventHeading(EventDef def, String poolLength) {
        StringBuilder sb = new StringBuilder();
        sb.append("Event ").append(normalizeNumber(def.eventNumber)).append("  ");
        appendDetail(sb, formatGender(def.gender));
        appendDetail(sb, formatAgeGroup(def.ageGroup));
        boolean isRelay = "1".equals(def.relay) || "true".equalsIgnoreCase(def.relay);
        appendDetail(sb, stripLengthUnit(def.length));
        appendDetail(sb, formatCourse(poolLength, def.length));
        appendDetail(sb, formatStrokeTitle(def.stroke, isRelay));
        if (isRelay) {
            appendDetail(sb, "Relay");
        }
        return sb.toString();
    }

    private static String stripLengthUnit(String length) {
        if (length == null) {
            return "";
        }
        String v = length.trim();
        Matcher m = Pattern.compile("^(\\d+(?:\\.\\d+)?)").matcher(v);
        return m.find() ? m.group(1) : v;
    }

    private static String formatCourse(String poolLength, String eventLength) {
        String p = poolLength == null ? "" : poolLength.toLowerCase(Locale.ROOT);
        String e = eventLength == null ? "" : eventLength.toLowerCase(Locale.ROOT);
        if (p.contains("long course")) {
            return "LC Meter";
        }
        if (p.contains("yard") || e.endsWith("yd")) {
            return "SC Yard";
        }
        return "SC Meter";
    }

    private static String formatStrokeTitle(String stroke, boolean isRelay) {
        if (stroke == null) {
            return "";
        }
        String s = stroke.trim().toUpperCase(Locale.ROOT);
        switch (s) {
            case "FL":
            case "FLY":
            case "BUTTERFLY":
                return "Butterfly";
            case "BK":
            case "BACK":
            case "BACKSTROKE":
                return "Backstroke";
            case "BR":
            case "BREAST":
            case "BREASTSTROKE":
                return "Breaststroke";
            case "FR":
            case "FREE":
            case "FREESTYLE":
                return "Freestyle";
            case "IM":
                return "IM";
            case "MED":
            case "MEDLEY":
                return isRelay ? "Medley" : "IM";
            default:
                if (s.isEmpty()) {
                    return "";
                }
                return s.substring(0, 1).toUpperCase(Locale.ROOT)
                        + s.substring(1).toLowerCase(Locale.ROOT);
        }
    }

    private static String pdfSafe(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '\t' || ch == '\r' || ch == '\n') {
                sb.append(' ');
            } else if (ch >= 32 && ch <= 126) {
                sb.append(ch);
            } else if (ch >= 160 && ch <= 255) {
                sb.append(ch);
            } else {
                sb.append('?');
            }
        }
        return sb.toString();
    }

    private static class HeatSheetPdf {
        static final float PAGE_W = 792; // Letter landscape (11 in)
        static final float PAGE_H = 612; // 8.5 in
        static final float MARGIN = 36;
        static final float LEFT = 42;
        static final float RIGHT = 750;
        static final float LANE_NUM_RIGHT = 68;
        static final float NAME_X = 96;
        static final float AGE_X = 330;
        static final float TEAM_X = 390;
        static final float RELAY_X = 360;
        static final float SEED_X = 620;

        final PDDocument doc;
        final PDFont boldFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        final PDFont bodyFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDPageContentStream content;
        float y;

        HeatSheetPdf(PDDocument doc) throws IOException {
            this.doc = doc;
            newPage();
        }

        void newPage() throws IOException {
            if (content != null) {
                content.close();
            }
            PDPage page = new PDPage(new PDRectangle(PAGE_W, PAGE_H));
            doc.addPage(page);
            content = new PDPageContentStream(doc, page);
            y = PAGE_H - MARGIN;
        }

        void close() throws IOException {
            if (content != null) {
                content.close();
                content = null;
            }
        }

        float remainingHeight() {
            return y - MARGIN;
        }

        void ensureSpace(float height) throws IOException {
            if (remainingHeight() < height) {
                newPage();
            }
        }

        void drawText(PDFont font, float size, float x, float yPos, String text) throws IOException {
            if (text == null || text.isEmpty()) {
                return;
            }
            content.beginText();
            content.setFont(font, size);
            content.newLineAtOffset(x, yPos);
            content.showText(pdfSafe(text));
            content.endText();
        }

        void drawRightAligned(PDFont font, float size, float rightX, float yPos, String text)
                throws IOException {
            if (text == null || text.isEmpty()) {
                return;
            }
            float width = font.getStringWidth(pdfSafe(text)) / 1000f * size;
            drawText(font, size, rightX - width, yPos, text);
        }

        void drawEventHeader(String heading, boolean relay) throws IOException {
            drawText(boldFont, 12, LEFT, y, heading);
            y -= 17;

            drawText(boldFont, 11, LEFT, y, "Lane");
            if (relay) {
                drawText(boldFont, 11, NAME_X, y, "Team");
                drawText(boldFont, 11, RELAY_X, y, "Relay");
            } else {
                drawText(boldFont, 11, NAME_X, y, "Name");
                drawText(boldFont, 11, AGE_X, y, "Age");
                drawText(boldFont, 11, TEAM_X, y, "Team");
            }
            drawText(boldFont, 11, SEED_X, y, "Seed Time");

            y -= 5;
            content.setLineWidth(1.1f);
            content.moveTo(LEFT, y);
            content.lineTo(RIGHT, y);
            content.stroke();
            y -= 17;
        }

        void drawHeatHeading(String heading) throws IOException {
            drawText(boldFont, 11, LEFT, y, heading);
            y -= 16;
        }

        void drawLaneRow(int lane, HeatEntry entry, boolean relay) throws IOException {
            drawRightAligned(bodyFont, 10.5f, LANE_NUM_RIGHT, y, String.valueOf(lane));
            if (entry != null) {
                String name = formatSwimmerName(entry);
                if (relay) {
                    drawText(bodyFont, 10.5f, NAME_X, y, name);
                    drawText(bodyFont, 10.5f, RELAY_X, y,
                            entry.relaySwimmer == null ? "" : entry.relaySwimmer);
                } else {
                    drawText(bodyFont, 10.5f, NAME_X, y, name);
                    drawText(bodyFont, 10.5f, SEED_X, y, entry.seedTime);
                }
                if (relay) {
                    drawText(bodyFont, 10.5f, SEED_X, y, entry.seedTime);
                }
            }
            y -= 16;
        }

        void drawRelayLegs(List<HeatEntry> legs) throws IOException {
            y -= 2;
            float x = LEFT + 20;
            for (int i = 0; i < legs.size(); i++) {
                HeatEntry e = legs.get(i);
                String leg = (i + 1) + ") " + formatSwimmerName(e);
                drawText(bodyFont, 9.5f, x, y, leg);
                x += Math.max(120, leg.length() * 5.6f + 20);
            }
            y -= 16;
        }
    }

    private static class ResultsSheetPdf {
        static final float PAGE_W = 792;
        static final float PAGE_H = 612;
        static final float MARGIN = 36;
        static final float LEFT = 42;
        static final float RIGHT = 750;
        static final float PLACE_X = LEFT;
        static final float NAME_X = 96;
        static final float AGE_X = 330;
        static final float TEAM_X = 390;
        static final float RELAY_X = 360;
        static final float SEED_X = 560;
        static final float FINALS_X = 680;

        final PDDocument doc;
        final PDFont boldFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        final PDFont bodyFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDPageContentStream content;
        float y;
        boolean relay;

        ResultsSheetPdf(PDDocument doc) throws IOException {
            this.doc = doc;
            newPage();
        }

        void newPage() throws IOException {
            if (content != null) {
                content.close();
            }
            PDPage page = new PDPage(new PDRectangle(PAGE_W, PAGE_H));
            doc.addPage(page);
            content = new PDPageContentStream(doc, page);
            y = PAGE_H - MARGIN;
        }

        void close() throws IOException {
            if (content != null) {
                content.close();
                content = null;
            }
        }

        float remainingHeight() {
            return y - MARGIN;
        }

        void drawText(PDFont font, float size, float x, float yPos, String text)
                throws IOException {
            if (text == null || text.isEmpty()) {
                return;
            }
            content.beginText();
            content.setFont(font, size);
            content.newLineAtOffset(x, yPos);
            content.showText(pdfSafe(text));
            content.endText();
        }

        void drawEventHeader(String heading, boolean isRelay) throws IOException {
            this.relay = isRelay;
            drawText(boldFont, 12, LEFT, y, heading);
            y -= 17;

            drawText(boldFont, 11, PLACE_X, y, "Place");
            if (relay) {
                drawText(boldFont, 11, NAME_X, y, "Team");
                drawText(boldFont, 11, RELAY_X, y, "Relay");
            } else {
                drawText(boldFont, 11, NAME_X, y, "Name");
                drawText(boldFont, 11, AGE_X, y, "Age");
                drawText(boldFont, 11, TEAM_X, y, "Team");
            }
            drawText(boldFont, 11, SEED_X, y, "Seed Time");
            drawText(boldFont, 11, FINALS_X, y, "Finals Time");

            y -= 5;
            content.setLineWidth(1.1f);
            content.moveTo(LEFT, y);
            content.lineTo(RIGHT, y);
            content.stroke();
            y -= 17;
        }

        void drawResultRow(ResultsSheetRow row) throws IOException {
            String placeText = row.dq || row.place == null
                    ? "--" : String.valueOf(row.place);
            drawText(bodyFont, 10.5f, PLACE_X, y, placeText);
            if (row.entry != null) {
                String name = formatSwimmerName(row.entry);
                drawText(bodyFont, 10.5f, NAME_X, y, name);
                if (relay) {
                    drawText(bodyFont, 10.5f, RELAY_X, y,
                            row.entry.relaySwimmer == null ? "" : row.entry.relaySwimmer);
                }
                drawText(bodyFont, 10.5f, SEED_X, y, row.entry.seedTime);
                String finalText;
                if (!row.finalTime.isEmpty()) {
                    finalText = row.finalTime;
                } else {
                    finalText = row.dq ? "DQ" : "--";
                }
                drawText(bodyFont, 10.5f, FINALS_X, y, finalText);
            }
            y -= 16;
        }

        void drawRelayLegs(List<HeatEntry> legs) throws IOException {
            y -= 2;
            float x = LEFT + 20;
            for (int i = 0; i < legs.size(); i++) {
                HeatEntry e = legs.get(i);
                String leg = (i + 1) + ") " + formatSwimmerName(e);
                drawText(bodyFont, 9.5f, x, y, leg);
                x += Math.max(120, leg.length() * 5.6f + 20);
            }
            y -= 16;
        }
    }

    static String formatSwimmerName(HeatEntry entry) {
        if (entry == null) {
            return "";
        }
        String last = entry.lastName == null ? "" : entry.lastName.trim();
        String first = entry.firstName == null ? "" : entry.firstName.trim();
        if (last.isEmpty()) {
            return first;
        }
        if (first.isEmpty()) {
            return last;
        }
        return last + ", " + first;
    }

    private static int maxLane(List<Integer> lanes) {
        int max = 0;
        for (int lane : lanes) {
            if (lane > max) max = lane;
        }
        return max;
    }

    private static int compareEventNumbers(String a, String b) {
        try {
            return Integer.compare(Integer.parseInt(normalizeNumber(a)), Integer.parseInt(normalizeNumber(b)));
        } catch (Exception e) {
            return String.valueOf(a).compareToIgnoreCase(String.valueOf(b));
        }
    }

    static List<Integer> computeUsableLanes(int laneCount, String poolLength) {
        List<Integer> lanes = new ArrayList<>();
        if (laneCount <= 0) {
            return lanes;
        }
        int start = 1;
        int end = laneCount;
        // Do not fill outermost lanes if it's a 10 lane 50m/50yd pool.
        if (laneCount == 10 && isLongCourseFifty(poolLength)) {
            start = 2;
            end = 9;
        }
        for (int i = start; i <= end; i++) {
            lanes.add(i);
        }
        return lanes;
    }

    /**
     * Returns lane numbers in seeding preference order: middle fastest, then
     * alternating outward (slower toward edges).
     */
    static List<Integer> lanePreferenceOrder(List<Integer> usableLanes) {
        List<Integer> ordered = new ArrayList<>();
        if (usableLanes == null || usableLanes.isEmpty()) {
            return ordered;
        }
        List<Integer> lanes = new ArrayList<>(usableLanes);
        lanes.sort(Integer::compareTo);
        int n = lanes.size();
        int leftCenter = (n - 1) / 2;
        int rightCenter = n / 2;

        // Prefer middle; for even counts, pick rightCenter first then leftCenter
        // gives a common pattern (e.g. 8 lanes -> 4,5,3,6,2,7,1,8).
        ordered.add(lanes.get(rightCenter));
        if (rightCenter != leftCenter) {
            ordered.add(lanes.get(leftCenter));
        }
        int left = leftCenter - 1;
        int right = rightCenter + 1;
        while (ordered.size() < n) {
            if (left >= 0) {
                ordered.add(lanes.get(left--));
            }
            if (right < n && ordered.size() < n) {
                ordered.add(lanes.get(right++));
            }
        }
        return ordered;
    }

    static class HeatEntry {
        final String lastName;
        final String firstName;
        final String eventNumber;
        final String seedTime;
        final String relaySwimmer;

        HeatEntry(String lastName, String firstName, String eventNumber,
                  String seedTime, String relaySwimmer) {
            this.lastName = lastName;
            this.firstName = firstName;
            this.eventNumber = eventNumber;
            this.seedTime = seedTime;
            this.relaySwimmer = relaySwimmer;
        }
    }
}
