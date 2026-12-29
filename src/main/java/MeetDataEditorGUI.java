import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Direct in-app editor for meet events and athlete names/entries. Changes are
 * written back to the meet's .swim file and regenerated spreadsheets.
 */
public class MeetDataEditorGUI {

    private static final int MIN_WIDTH = 1040;
    private static final int MIN_HEIGHT = 620;

    private final Path meetFolder;
    private final String meetName;
    private final UI.SwimMeetData originalData;
    private final Runnable onDone;
    private final List<UI.EventDef> events;
    private final List<UI.RosterEntry> roster;

    private JFrame frame;
    private JTable eventsTable;
    private EventsTableModel eventsModel;
    private JTable athletesTable;
    private AthletesTableModel athletesModel;
    private JLabel subtitleLabel;
    private JLabel statusLabel;
    private boolean dirty;
    private Dimension lastFrameSize;
    private boolean lastFullscreen;

    private final PropertyChangeListener lookAndFeelListener = new PropertyChangeListener() {
        @Override
        public void propertyChange(PropertyChangeEvent evt) {
            if ("lookAndFeel".equals(evt.getPropertyName())) {
                SwingUtilities.invokeLater(MeetDataEditorGUI.this::rebuildForTheme);
            }
        }
    };

    private MeetDataEditorGUI(Path meetFolder, String meetName,
                              UI.SwimMeetData data, Runnable onDone) {
        this.meetFolder = meetFolder;
        this.meetName = meetName;
        this.originalData = data;
        this.onDone = onDone;
        this.events = UI.orderedEventDefsForEditing(data);
        this.roster = UI.rosterForEditing(data);
    }

    public static void open(Path meetFolder, String name, Dimension frameSize,
                            boolean fullscreen, Runnable onDone) {
        try {
            Path swimFile = UI.resolveSwimFile(meetFolder, name);
            UI.SwimMeetData data = UI.parseSwimFile(swimFile);
            MeetDataEditorGUI screen = new MeetDataEditorGUI(meetFolder, name, data, onDone);
            screen.show(frameSize, fullscreen);
        } catch (Exception e) {
            Main.showError("Could not open the meet data editor.\n\n" + Main.describe(e));
        }
    }

    private void show(Dimension frameSize, boolean fullscreen) {
        this.lastFrameSize = frameSize;
        this.lastFullscreen = fullscreen;
        frame = new JFrame("Edit Names & Events: " + meetName);
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));
        frame.setSize(
                Math.max(frameSize == null ? MIN_WIDTH : frameSize.width, MIN_WIDTH),
                Math.max(frameSize == null ? MIN_HEIGHT : frameSize.height, MIN_HEIGHT));
        if (fullscreen) {
            frame.setExtendedState(frame.getExtendedState() | Frame.MAXIMIZED_BOTH);
        }

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(panelBackground());
        root.add(buildTopBar(), BorderLayout.NORTH);
        root.add(buildWorkspace(), BorderLayout.CENTER);

        frame.add(root);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                saveChanges(false);
            }

            @Override
            public void windowClosed(WindowEvent e) {
                UIManager.removePropertyChangeListener(lookAndFeelListener);
            }
        });
        UIManager.removePropertyChangeListener(lookAndFeelListener);
        UIManager.addPropertyChangeListener(lookAndFeelListener);

        refreshData();
        frame.setVisible(true);
        SwingUtilities.invokeLater(() -> {
            frame.toFront();
            frame.requestFocus();
        });
    }

    private void rebuildForTheme() {
        if (frame == null || !frame.isDisplayable()) {
            return;
        }
        saveChanges(false);
        Dimension size = frame.getSize();
        boolean fullscreen = Main.isFullscreen(frame);
        UIManager.removePropertyChangeListener(lookAndFeelListener);
        JFrame old = frame;
        frame = null;
        old.dispose();
        open(meetFolder, meetName, size, fullscreen, onDone);
    }

    private JPanel buildTopBar() {
        JPanel top = new JPanel(new BorderLayout(16, 0));
        top.setBackground(panelBackground());
        top.setBorder(new EmptyBorder(16, 20, 14, 20));

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Edit Names & Events");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        title.setForeground(primaryText());
        titles.add(title);
        titles.add(Box.createVerticalStrut(3));

        subtitleLabel = new JLabel(" ");
        subtitleLabel.setFont(subtitleLabel.getFont().deriveFont(Font.PLAIN, 12f));
        subtitleLabel.setForeground(secondaryText());
        titles.add(subtitleLabel);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);

        JButton saveButton = primaryButton("Save");
        saveButton.setToolTipText("Save events and athletes to the meet files.");
        saveButton.addActionListener(e -> saveChanges(true));

        JButton backButton = secondaryButton("Back to Meet Menu");
        backButton.addActionListener(e -> goBack());

        actions.add(saveButton);
        actions.add(backButton);
        actions.add(Main.createThemeToggleButton());

        top.add(titles, BorderLayout.WEST);
        top.add(actions, BorderLayout.EAST);

        JPanel line = new JPanel();
        line.setPreferredSize(new Dimension(1, 1));
        line.setBackground(borderColor());
        top.add(line, BorderLayout.SOUTH);
        return top;
    }

    private JComponent buildWorkspace() {
        JPanel workspace = new JPanel(new BorderLayout());
        workspace.setBackground(panelBackground());
        workspace.setBorder(new EmptyBorder(14, 20, 16, 20));

        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(cardBackground());
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderColor()),
                new EmptyBorder(10, 12, 12, 12)));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Events", buildEventsTab());
        tabs.addTab("Athletes & Names", buildAthletesTab());
        card.add(tabs, BorderLayout.CENTER);
        workspace.add(card, BorderLayout.CENTER);

        statusLabel = new JLabel("Changes are saved to the .swim file and both spreadsheets.");
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.PLAIN, 12f));
        statusLabel.setForeground(secondaryText());
        statusLabel.setBorder(new EmptyBorder(8, 2, 0, 0));
        workspace.add(statusLabel, BorderLayout.SOUTH);
        return workspace;
    }

    private JPanel buildEventsTab() {
        JPanel tab = new JPanel(new BorderLayout(0, 10));
        tab.setOpaque(false);
        tab.setBorder(new EmptyBorder(10, 8, 8, 8));

        JPanel header = new JPanel(new BorderLayout(0, 8));
        header.setOpaque(false);
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toolbar.setOpaque(false);
        JButton addButton = primaryButton("+ Add Event");
        addButton.addActionListener(e -> showEventDialog(null, -1));
        JButton editButton = secondaryButton("Edit Selected");
        editButton.addActionListener(e -> editSelectedEvent());
        JButton deleteButton = secondaryButton("Delete Selected");
        deleteButton.addActionListener(e -> deleteSelectedEvent());
        toolbar.add(addButton);
        toolbar.add(editButton);
        toolbar.add(deleteButton);
        header.add(toolbar, BorderLayout.NORTH);

        JLabel hint = new JLabel(
                "Events define the distance, stroke, age group, and whether the event is a relay.");
        hint.setForeground(secondaryText());
        hint.setFont(hint.getFont().deriveFont(Font.PLAIN, 12f));
        header.add(hint, BorderLayout.SOUTH);
        tab.add(header, BorderLayout.NORTH);

        eventsModel = new EventsTableModel();
        eventsTable = createTable(eventsModel);
        eventsTable.getColumnModel().getColumn(0).setPreferredWidth(60);
        eventsTable.getColumnModel().getColumn(0).setMaxWidth(72);
        eventsTable.getColumnModel().getColumn(1).setPreferredWidth(520);
        eventsTable.getColumnModel().getColumn(2).setPreferredWidth(80);
        eventsTable.getColumnModel().getColumn(2).setMaxWidth(100);
        eventsTable.getColumnModel().getColumn(3).setPreferredWidth(110);
        eventsTable.getColumnModel().getColumn(3).setMaxWidth(140);
        eventsTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && eventsTable.getSelectedRow() >= 0) {
                    editSelectedEvent();
                }
            }
        });

        JScrollPane scroll = new JScrollPane(eventsTable);
        scroll.setBorder(BorderFactory.createLineBorder(borderColor()));
        scroll.getViewport().setBackground(cardBackground());
        tab.add(scroll, BorderLayout.CENTER);
        return tab;
    }

    private JPanel buildAthletesTab() {
        JPanel tab = new JPanel(new BorderLayout(0, 10));
        tab.setOpaque(false);
        tab.setBorder(new EmptyBorder(10, 8, 8, 8));

        JPanel header = new JPanel(new BorderLayout(0, 8));
        header.setOpaque(false);
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toolbar.setOpaque(false);
        JButton addButton = primaryButton("+ Add Athlete");
        addButton.addActionListener(e -> showAthleteDialog(null, -1));
        JButton editButton = secondaryButton("Edit Selected");
        editButton.addActionListener(e -> editSelectedAthlete());
        JButton deleteButton = secondaryButton("Delete Selected");
        deleteButton.addActionListener(e -> deleteSelectedAthlete());
        toolbar.add(addButton);
        toolbar.add(editButton);
        toolbar.add(deleteButton);
        header.add(toolbar, BorderLayout.NORTH);

        JLabel hint = new JLabel(
                "Add names, pick the events they swim, and enter seed times (leave blank for NT).");
        hint.setForeground(secondaryText());
        hint.setFont(hint.getFont().deriveFont(Font.PLAIN, 12f));
        header.add(hint, BorderLayout.SOUTH);
        tab.add(header, BorderLayout.NORTH);

        athletesModel = new AthletesTableModel();
        athletesTable = createTable(athletesModel);
        athletesTable.getColumnModel().getColumn(0).setPreferredWidth(150);
        athletesTable.getColumnModel().getColumn(1).setPreferredWidth(140);
        athletesTable.getColumnModel().getColumn(2).setPreferredWidth(520);
        athletesTable.getColumnModel().getColumn(3).setPreferredWidth(120);
        athletesTable.getColumnModel().getColumn(3).setMaxWidth(160);
        athletesTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && athletesTable.getSelectedRow() >= 0) {
                    editSelectedAthlete();
                }
            }
        });

        JScrollPane scroll = new JScrollPane(athletesTable);
        scroll.setBorder(BorderFactory.createLineBorder(borderColor()));
        scroll.getViewport().setBackground(cardBackground());
        tab.add(scroll, BorderLayout.CENTER);
        return tab;
    }

    private JTable createTable(AbstractTableModel model) {
        JTable table = new JTable(model);
        table.setRowHeight(34);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(borderColor());
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFont(table.getFont().deriveFont(Font.PLAIN, 13f));
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setFont(
                table.getTableHeader().getFont().deriveFont(Font.BOLD, 12f));
        table.setDefaultRenderer(Object.class, new PaddedCellRenderer());
        return table;
    }

    // ========================================================
    // Event actions
    // ========================================================

    private void editSelectedEvent() {
        int row = eventsTable == null ? -1 : eventsTable.getSelectedRow();
        if (row < 0 || row >= events.size()) {
            Main.showInfo("Select an event to edit first.");
            return;
        }
        showEventDialog(events.get(row), row);
    }

    private void deleteSelectedEvent() {
        int row = eventsTable == null ? -1 : eventsTable.getSelectedRow();
        if (row < 0 || row >= events.size()) {
            Main.showInfo("Select an event to delete first.");
            return;
        }
        UI.EventDef def = events.get(row);
        String number = normalizeEventNumber(def.eventNumber);
        int affected = 0;
        for (UI.RosterEntry entry : new ArrayList<>(roster)) {
            if (entry.eventSeedTimes.containsKey(number)) {
                affected++;
            }
        }
        String question = "Delete " + UI.formatEventName(def) + "?"
                + (affected > 0
                ? "\n\nThis will also remove the event from " + affected + " athlete(s)."
                : "");
        int choice = JOptionPane.showConfirmDialog(frame, question, "Delete Event",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        events.remove(row);
        for (int i = 0; i < roster.size(); i++) {
            UI.RosterEntry entry = roster.get(i);
            if (!entry.eventSeedTimes.containsKey(number)) {
                continue;
            }
            LinkedHashMap<String, String> updated = new LinkedHashMap<>();
            for (Map.Entry<String, String> ev : entry.eventSeedTimes.entrySet()) {
                if (!normalizeEventNumber(ev.getKey()).equals(number)) {
                    updated.put(ev.getKey(), ev.getValue());
                }
            }
            roster.set(i, new UI.RosterEntry(entry.lastName, entry.firstName,
                    updated, entry.relaySwimmer));
        }
        dirty = true;
        refreshData();
    }

    private void showEventDialog(UI.EventDef existing, int rowIndex) {
        boolean editing = existing != null;
        JDialog dialog = new JDialog(frame, editing ? "Edit Event" : "Add Event", true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBackground(panelBackground());
        content.setBorder(new EmptyBorder(18, 20, 14, 20));

        JLabel heading = new JLabel(editing ? "Edit Event" : "Add Event");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 18f));
        heading.setForeground(primaryText());
        content.add(heading, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(0, 0, 10, 12);

        JTextField numberField = new JTextField(editing ? existing.eventNumber
                : String.valueOf(nextEventNumber()), 12);
        JTextField lengthField = new JTextField(editing ? existing.length
                : "50" + UI.lengthUnitFor(originalData == null ? "" : originalData.poolLength), 12);
        JComboBox<Choice> strokeCombo = new JComboBox<>(new Choice[]{
                new Choice("Freestyle", "Fr"),
                new Choice("Backstroke", "Bk"),
                new Choice("Breaststroke", "Br"),
                new Choice("Butterfly", "Fl"),
                new Choice("IM", "IM"),
                new Choice("Medley", "Med")
        });
        selectChoice(strokeCombo, editing ? existing.stroke : "Fr", true);
        JComboBox<Choice> genderCombo = new JComboBox<>(new Choice[]{
                new Choice("Female", "F"),
                new Choice("Male", "M"),
                new Choice("Mixed", "X")
        });
        selectChoice(genderCombo, editing ? existing.gender : "F", false);
        JCheckBox relayCheck = new JCheckBox("Relay event");
        relayCheck.setOpaque(false);
        boolean relay = editing && ("1".equals(existing.relay)
                || "true".equalsIgnoreCase(existing.relay));
        relayCheck.setSelected(relay);
        JTextField participantsField = new JTextField(
                editing && relay && existing.participants != null
                        && !existing.participants.isBlank()
                        ? existing.participants : "4", 12);
        participantsField.setEnabled(relay);
        participantsField.setToolTipText("Number of swimmers per relay team.");
        relayCheck.addActionListener(e -> {
            participantsField.setEnabled(relayCheck.isSelected());
            if (relayCheck.isSelected() && participantsField.getText().isBlank()) {
                participantsField.setText("4");
            }
        });
        JTextField ageField = new JTextField(editing ? existing.ageGroup : "", 12);
        ageField.putClientProperty("JTextField.placeholderText", "e.g. 12-14");

        addFormRow(form, gbc, 0, "Event #:", numberField);
        addFormRow(form, gbc, 1, "Length:", lengthField);
        addFormRow(form, gbc, 2, "Stroke:", strokeCombo);
        addFormRow(form, gbc, 3, "Gender:", genderCombo);
        addFormRow(form, gbc, 4, "Relay:", relayCheck);
        addFormRow(form, gbc, 5, "Participants:", participantsField);
        addFormRow(form, gbc, 6, "Age Group:", ageField);
        content.add(form, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        JButton cancel = secondaryButton("Cancel");
        cancel.addActionListener(e -> dialog.dispose());
        JButton save = primaryButton("Save Event");
        save.addActionListener(e -> {
            String number = normalizeEventNumber(UI.sanitizeField(numberField.getText()));
            if (!number.matches("\\d+") || Integer.parseInt(number) <= 0) {
                Main.showError("Enter a positive whole number for the event #.");
                return;
            }
            for (int i = 0; i < events.size(); i++) {
                if (i != rowIndex && normalizeEventNumber(events.get(i).eventNumber)
                        .equals(number)) {
                    Main.showError("Event " + number + " already exists.");
                    return;
                }
            }
            String length = UI.formatLength(lengthField.getText(),
                    UI.lengthUnitFor(originalData == null ? "" : originalData.poolLength));
            if (length.isBlank()) {
                Main.showError("Enter an event length, for example 50m or 100yd.");
                return;
            }
            Choice stroke = (Choice) strokeCombo.getSelectedItem();
            Choice gender = (Choice) genderCombo.getSelectedItem();
            if (stroke == null || gender == null) {
                Main.showError("Choose a stroke and gender.");
                return;
            }
            boolean isRelay = relayCheck.isSelected();
            String participants = "NA";
            if (isRelay) {
                participants = UI.sanitizeField(participantsField.getText());
                if (participants.isBlank()) {
                    participants = "4";
                }
                if (!participants.matches("\\d+") || Integer.parseInt(participants) <= 0) {
                    Main.showError("Enter a positive number of relay participants (for example 4).");
                    return;
                }
            }
            String age = UI.sanitizeField(ageField.getText());
            if (age.isBlank()) {
                Main.showError("Enter an age group, for example 12-14.");
                return;
            }

            UI.EventDef updated = new UI.EventDef(number, length, stroke.value, gender.value,
                    isRelay ? "1" : "0", participants, age);
            if (editing) {
                String oldNumber = normalizeEventNumber(existing.eventNumber);
                events.set(rowIndex, updated);
                if (!oldNumber.equals(number)) {
                    for (int i = 0; i < roster.size(); i++) {
                        UI.RosterEntry entry = roster.get(i);
                        if (!entry.eventSeedTimes.containsKey(oldNumber)) {
                            continue;
                        }
                        LinkedHashMap<String, String> migrated = new LinkedHashMap<>();
                        for (Map.Entry<String, String> ev : entry.eventSeedTimes.entrySet()) {
                            String key = normalizeEventNumber(ev.getKey());
                            migrated.put(key.equals(oldNumber) ? number : ev.getKey(),
                                    ev.getValue());
                        }
                        roster.set(i, new UI.RosterEntry(entry.lastName, entry.firstName,
                                migrated, entry.relaySwimmer));
                    }
                }
            } else {
                events.add(updated);
            }
            UI.sortEventDefs(events);
            dirty = true;
            refreshData();
            dialog.dispose();
        });
        buttons.add(cancel);
        buttons.add(save);
        content.add(buttons, BorderLayout.SOUTH);

        dialog.setContentPane(content);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(480, dialog.getHeight()));
        dialog.setLocationRelativeTo(frame);
        dialog.setVisible(true);
    }

    private int nextEventNumber() {
        int max = 0;
        for (UI.EventDef def : events) {
            try {
                max = Math.max(max, Integer.parseInt(normalizeEventNumber(def.eventNumber)));
            } catch (NumberFormatException ignored) {
            }
        }
        return max + 1;
    }

    // ========================================================
    // Athlete actions
    // ========================================================

    private void editSelectedAthlete() {
        int row = athletesTable == null ? -1 : athletesTable.getSelectedRow();
        if (row < 0 || row >= roster.size()) {
            Main.showInfo("Select an athlete to edit first.");
            return;
        }
        showAthleteDialog(roster.get(row), row);
    }

    private void deleteSelectedAthlete() {
        int row = athletesTable == null ? -1 : athletesTable.getSelectedRow();
        if (row < 0 || row >= roster.size()) {
            Main.showInfo("Select an athlete to delete first.");
            return;
        }
        UI.RosterEntry entry = roster.get(row);
        int choice = JOptionPane.showConfirmDialog(frame,
                "Delete " + UI.formatSwimmerName(new UI.HeatEntry(entry.lastName,
                        entry.firstName, "", "", entry.relaySwimmer)) + "?",
                "Delete Athlete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        roster.remove(row);
        dirty = true;
        refreshData();
    }

    private void showAthleteDialog(UI.RosterEntry existing, int rowIndex) {
        if (events.isEmpty()) {
            Main.showInfo("Add at least one event on the Events tab before adding athletes.");
            return;
        }
        boolean editing = existing != null;
        JDialog dialog = new JDialog(frame, editing ? "Edit Athlete" : "Add Athlete", true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBackground(panelBackground());
        content.setBorder(new EmptyBorder(18, 20, 14, 20));

        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);
        JLabel heading = new JLabel(editing ? "Edit Athlete" : "Add Athlete");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 18f));
        heading.setForeground(primaryText());
        top.add(heading, BorderLayout.NORTH);

        JPanel nameForm = new JPanel(new GridBagLayout());
        nameForm.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(0, 0, 10, 12);

        JTextField lastField = new JTextField(editing ? existing.lastName : "", 16);
        JTextField firstField = new JTextField(editing ? existing.firstName : "", 16);
        JTextField relayField = new JTextField(
                editing && existing.relaySwimmer != null ? existing.relaySwimmer : "", 16);
        relayField.putClientProperty("JTextField.placeholderText", "Optional (relay leg #)");
        addFormRow(nameForm, gbc, 0, "Last Name:", lastField, null);
        addFormRow(nameForm, gbc, 1, "First Name:", firstField, null);
        addFormRow(nameForm, gbc, 2, "Relay Swimmer #:", relayField, null);
        // Small two-column layout: put first name beside last name to keep dialog compact.
        nameForm.removeAll();
        gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(0, 0, 10, 10);
        gbc.gridx = 0;
        nameForm.add(formLabel("Last Name:"), gbc);
        gbc.gridx = 1;
        nameForm.add(lastField, gbc);
        gbc.gridx = 2;
        nameForm.add(formLabel("First Name:"), gbc);
        gbc.gridx = 3;
        nameForm.add(firstField, gbc);
        gbc.gridy = 1;
        gbc.gridx = 0;
        nameForm.add(formLabel("Relay Swimmer #:"), gbc);
        gbc.gridx = 1;
        gbc.gridwidth = 3;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        nameForm.add(relayField, gbc);
        top.add(nameForm, BorderLayout.CENTER);
        content.add(top, BorderLayout.NORTH);

        JPanel eventSection = new JPanel(new BorderLayout(0, 6));
        eventSection.setOpaque(false);
        JLabel eventsLabel = new JLabel("Events and Seed Times");
        eventsLabel.setFont(eventsLabel.getFont().deriveFont(Font.BOLD, 14f));
        eventsLabel.setForeground(primaryText());
        eventSection.add(eventsLabel, BorderLayout.NORTH);

        JPanel eventRows = new JPanel();
        eventRows.setLayout(new BoxLayout(eventRows, BoxLayout.Y_AXIS));
        eventRows.setBackground(cardBackground());
        List<EventOption> options = new ArrayList<>();
        for (UI.EventDef def : events) {
            String number = normalizeEventNumber(def.eventNumber);
            JCheckBox check = new JCheckBox("Event " + number + " - " + UI.eventSummary(def));
            check.setOpaque(false);
            check.setForeground(primaryText());
            JTextField seedField = new JTextField(
                    editing ? existing.eventSeedTimes.getOrDefault(number, "NT") : "NT", 8);
            boolean selected = editing && existing.eventSeedTimes.containsKey(number);
            check.setSelected(selected);
            seedField.setEnabled(selected);
            check.addActionListener(e -> {
                seedField.setEnabled(check.isSelected());
                if (check.isSelected() && seedField.getText().isBlank()) {
                    seedField.setText("NT");
                }
            });

            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setOpaque(false);
            row.setBorder(new EmptyBorder(4, 6, 4, 6));
            row.add(check, BorderLayout.CENTER);
            JPanel seedPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            seedPanel.setOpaque(false);
            JLabel seedLabel = new JLabel("Seed:");
            seedLabel.setForeground(secondaryText());
            seedPanel.add(seedLabel);
            seedPanel.add(seedField);
            row.add(seedPanel, BorderLayout.EAST);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            eventRows.add(row);
            options.add(new EventOption(number, check, seedField));
        }
        eventRows.add(Box.createVerticalGlue());

        JScrollPane eventScroll = new JScrollPane(eventRows);
        eventScroll.setBorder(BorderFactory.createLineBorder(borderColor()));
        eventScroll.getViewport().setBackground(cardBackground());
        eventScroll.setPreferredSize(new Dimension(580, 280));
        eventSection.add(eventScroll, BorderLayout.CENTER);
        content.add(eventSection, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        JButton cancel = secondaryButton("Cancel");
        cancel.addActionListener(e -> dialog.dispose());
        JButton save = primaryButton("Save Athlete");
        save.addActionListener(e -> {
            String last = UI.sanitizeField(lastField.getText());
            String first = UI.sanitizeField(firstField.getText());
            if (last.isBlank() || first.isBlank()) {
                Main.showError("Enter both a last name and a first name.");
                return;
            }
            String relay = UI.sanitizeField(relayField.getText());
            LinkedHashMap<String, String> eventSeedTimes = new LinkedHashMap<>();
            for (EventOption option : options) {
                if (!option.check.isSelected()) {
                    continue;
                }
                eventSeedTimes.put(option.eventNumber,
                        UI.normalizeSeedTime(option.seedField.getText()));
            }
            if (eventSeedTimes.isEmpty()) {
                Main.showError("Select at least one event for this athlete.");
                return;
            }
            UI.RosterEntry updated = new UI.RosterEntry(last, first, eventSeedTimes, relay);
            if (editing) {
                roster.set(rowIndex, updated);
            } else {
                roster.add(updated);
            }
            dirty = true;
            refreshData();
            dialog.dispose();
        });
        buttons.add(cancel);
        buttons.add(save);
        content.add(buttons, BorderLayout.SOUTH);

        dialog.setContentPane(content);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(640, dialog.getHeight()));
        dialog.setLocationRelativeTo(frame);
        dialog.setVisible(true);
    }

    // ========================================================
    // Saving and helpers
    // ========================================================

    private void refreshData() {
        if (eventsModel != null) {
            eventsModel.fireTableDataChanged();
        }
        if (athletesModel != null) {
            athletesModel.fireTableDataChanged();
        }
        if (subtitleLabel != null) {
            String date = originalData == null ? "" : originalData.date;
            subtitleLabel.setText(meetName + "   |   " + date + "   |   "
                    + events.size() + " events   |   " + roster.size() + " athletes");
        }
    }

    private boolean saveChanges(boolean notifyOnError) {
        try {
            UI.saveMeetData(meetFolder, meetName, originalData, events, roster);
            dirty = false;
            if (statusLabel != null) {
                statusLabel.setText("Saved changes to the meet files.");
            }
            return true;
        } catch (Exception e) {
            if (statusLabel != null) {
                statusLabel.setText("Could not save: " + e.getMessage());
            }
            if (notifyOnError) {
                Main.showError("Could not save meet data.\n\n" + Main.describe(e));
            }
            return false;
        }
    }

    private void goBack() {
        if (!saveChanges(true)) {
            return;
        }
        UIManager.removePropertyChangeListener(lookAndFeelListener);
        if (frame != null) {
            frame.dispose();
        }
        if (onDone != null) {
            onDone.run();
        }
    }

    private static String normalizeEventNumber(String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.matches("\\d+\\.0+")) {
            return trimmed.substring(0, trimmed.indexOf('.'));
        }
        return trimmed;
    }

    private static void selectChoice(JComboBox<Choice> combo, String raw, boolean stroke) {
        String value = raw == null ? "" : raw.trim();
        String lower = value.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < combo.getItemCount(); i++) {
            Choice choice = combo.getItemAt(i);
            if (choice.value.equalsIgnoreCase(value) || choice.label.equalsIgnoreCase(value)) {
                combo.setSelectedIndex(i);
                return;
            }
            if (stroke) {
                if ((choice.value.equals("Fr") && (lower.equals("freestyle") || lower.equals("free")))
                        || (choice.value.equals("Bk") && (lower.equals("backstroke") || lower.equals("back")))
                        || (choice.value.equals("Br") && (lower.equals("breaststroke") || lower.equals("breast")))
                        || (choice.value.equals("Fl") && (lower.equals("butterfly") || lower.equals("fly")))
                        || (choice.value.equals("IM") && lower.equals("im"))
                        || (choice.value.equals("Med") && (lower.equals("medley") || lower.equals("med")))) {
                    combo.setSelectedIndex(i);
                    return;
                }
            } else {
                if ((choice.value.equals("F") && (lower.equals("f") || lower.equals("female")))
                        || (choice.value.equals("M") && (lower.equals("m") || lower.equals("male")))
                        || (choice.value.equals("X") && (lower.equals("x") || lower.equals("mixed")
                        || lower.equals("mixed")))) {
                    combo.setSelectedIndex(i);
                    return;
                }
            }
        }
        if (stroke && !value.isEmpty()) {
            combo.addItem(new Choice(value, value));
            combo.setSelectedIndex(combo.getItemCount() - 1);
        }
    }

    private static void addFormRow(JPanel panel, GridBagConstraints gbc, int row,
                                   String label, JComponent field) {
        addFormRow(panel, gbc, row, label, field, null);
    }

    private static void addFormRow(JPanel panel, GridBagConstraints gbc, int row,
                                   String label, JComponent field, String placeholder) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        panel.add(formLabel(label), gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        panel.add(field, gbc);
    }

    private static JLabel formLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(primaryText());
        return label;
    }

    private JButton primaryButton(String text) {
        JButton button = new JButton(text);
        button.setFont(button.getFont().deriveFont(Font.BOLD, 13f));
        button.setBackground(accentColor());
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        return button;
    }

    private JButton secondaryButton(String text) {
        JButton button = new JButton(text);
        button.setFont(button.getFont().deriveFont(Font.PLAIN, 13f));
        button.setFocusPainted(false);
        return button;
    }

    private static Color panelBackground() {
        Color color = UIManager.getColor("Panel.background");
        return color == null ? new Color(0xF3F5F9) : color;
    }

    private static Color cardBackground() {
        Color color = UIManager.getColor("Table.background");
        return color == null ? Color.WHITE : color;
    }

    private static Color borderColor() {
        Color color = UIManager.getColor("Component.borderColor");
        return color == null ? new Color(0xD6DCE5) : color;
    }

    private static Color primaryText() {
        Color color = UIManager.getColor("Label.foreground");
        return color == null ? new Color(0x111827) : color;
    }

    private static Color secondaryText() {
        Color color = UIManager.getColor("Label.disabledForeground");
        return color == null ? new Color(0x6B7280) : color;
    }

    private static Color accentColor() {
        return new Color(0x2563EB);
    }

    private static class Choice {
        final String label;
        final String value;

        Choice(String label, String value) {
            this.label = label;
            this.value = value;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static class EventOption {
        final String eventNumber;
        final JCheckBox check;
        final JTextField seedField;

        EventOption(String eventNumber, JCheckBox check, JTextField seedField) {
            this.eventNumber = eventNumber;
            this.check = check;
            this.seedField = seedField;
        }
    }

    private class EventsTableModel extends AbstractTableModel {
        private final String[] columns = {"#", "Event", "Relay", "Participants"};

        @Override
        public int getRowCount() {
            return events.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int column) {
            return columns[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            UI.EventDef def = events.get(rowIndex);
            boolean relay = "1".equals(def.relay) || "true".equalsIgnoreCase(def.relay);
            switch (columnIndex) {
                case 0:
                    return def.eventNumber;
                case 1:
                    return UI.eventSummary(def);
                case 2:
                    return relay ? "Yes" : "";
                default:
                    return relay ? def.participants : "-";
            }
        }
    }

    private class AthletesTableModel extends AbstractTableModel {
        private final String[] columns = {
                "Last Name", "First Name", "Events (Seed Time)", "Relay Swimmer"
        };

        @Override
        public int getRowCount() {
            return roster.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int column) {
            return columns[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            UI.RosterEntry entry = roster.get(rowIndex);
            switch (columnIndex) {
                case 0:
                    return entry.lastName;
                case 1:
                    return entry.firstName;
                case 2: {
                    StringBuilder sb = new StringBuilder();
                    for (Map.Entry<String, String> ev : entry.eventSeedTimes.entrySet()) {
                        if (sb.length() > 0) {
                            sb.append(", ");
                        }
                        sb.append(ev.getKey()).append(": ").append(ev.getValue());
                    }
                    return sb.toString();
                }
                default:
                    return entry.relaySwimmer == null ? "" : entry.relaySwimmer;
            }
        }
    }

    private class PaddedCellRenderer extends DefaultTableCellRenderer {
        PaddedCellRenderer() {
            setBorder(new EmptyBorder(0, 10, 0, 10));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus,
                                                       int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected) {
                setBackground(table.getBackground());
                setForeground(table.getForeground());
            }
            if (column == 0) {
                setHorizontalAlignment(CENTER);
                setFont(table.getFont().deriveFont(Font.BOLD, 12f));
            } else {
                setHorizontalAlignment(LEFT);
                setFont(table.getFont());
            }
            return this;
        }
    }
}
