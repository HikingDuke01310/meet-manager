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

        JLabel hintLabel = new JLabel("What would you like to import?");
        hintLabel.setForeground(new Color(90, 90, 90));
        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 16, 0);
        mainUIPanel.add(hintLabel, gbc);

        JButton eventSheetButton = new JButton("Import Event Sheet (.xlsx)");
        eventSheetButton.setPreferredSize(new Dimension(320, 55));
        eventSheetButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showImportScreen(mainUIFrame, dir, name, ImportMode.EVENTS);
            }
        });
        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 10, 0);
        mainUIPanel.add(eventSheetButton, gbc);

        JButton athleteSheetButton = new JButton("Import AthleteEvent Sheet (.xlsx)");
        athleteSheetButton.setPreferredSize(new Dimension(320, 55));
        athleteSheetButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showImportScreen(mainUIFrame, dir, name, ImportMode.ATHLETES);
            }
        });
        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 0, 0);
        mainUIPanel.add(athleteSheetButton, gbc);

        JToggleButton themeButton = Main.createThemeToggleButton();
        gbc.gridy = 4;
        gbc.insets = new Insets(18, 0, 0, 0);
        mainUIPanel.add(themeButton, gbc);
        mainUIFrame.add(mainUIPanel);

        mainUIFrame.setVisible(true);

        // Bring the new window to the front so its controls receive clicks
        // when the previous window was fullscreen.
        SwingUtilities.invokeLater(() -> {
            mainUIFrame.toFront();
            mainUIFrame.requestFocus();
        });
    }

    private static void showImportScreen(
            JFrame parent, Path meetFolder, String name, ImportMode mode) {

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
        descriptionLabel.setForeground(new Color(90, 90, 90));
        gbc.gridy = 1;
        panel.add(descriptionLabel, gbc);

        JButton chooseButton = new JButton(eventSheet
                ? "Choose Event Sheet (.xlsx)"
                : "Choose AthleteEvent Sheet (.xlsx)");
        chooseButton.setPreferredSize(new Dimension(320, 55));
        chooseButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (chooseAndImportExcel(dialog, meetFolder, name, mode)) {
                    dialog.dispose();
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

    /**
     * Lets the user pick a filled-out .xlsx file and imports it into the
     * meet's .swim file. Returns true when the import succeeded.
     */
    private static boolean chooseAndImportExcel(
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
            return false;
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
            return true;
        } catch (Exception e) {
            String type = mode == ImportMode.EVENTS ? "Event Sheet" : "AthleteEvent Sheet";
            Main.showError("Could not import the selected " + type + ".\n\n" + describe(e));
            return false;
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
    private static String lengthUnitFor(String poolLength) {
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

    private static String formatLength(String value, String unit) {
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

    private static Path resolveSwimFile(Path meetFolder, String name) throws IOException {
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

    private static String formatEventName(EventDef def) {
        if (def == null) {
            return "";
        }

        String gender = formatGender(def.gender);
        String age = formatAgeGroup(def.ageGroup);
        String length = def.length == null ? "" : def.length.trim();
        String stroke = formatStroke(def.stroke);
        boolean isRelay = "1".equals(def.relay) || "true".equalsIgnoreCase(def.relay);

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

            boolean allIntegers = true;
            for (String value : tail) {
                if (!value.matches("\\d+(?:\\.0+)?")) {
                    allIntegers = false;
                    break;
                }
            }

            LinkedHashMap<String, String> eventSeedTimes = new LinkedHashMap<>();
            String relaySwimmer = "";

            if (allIntegers) {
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

    private static String normalizeSeedTime(String value) {
        String trimmed = value == null ? "" : value.trim();

        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("NT")) {
            return "NT";
        }

        return sanitizeField(trimmed);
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

    private static String numberText(double value) {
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

    private static String sanitizeField(String value) {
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

    private static class RosterEntry {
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

    private static class EventDef {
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

}
