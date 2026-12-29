import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Meet workspace / results entry screen. Uses a clean, beginner-friendly
 * layout inspired by traditional meet managers: events on the left, event
 * overview and progress on the right, and the selected heat's results table
 * across the bottom.
 */
public class ResultsEntryGUI {

    private static final int MIN_WIDTH = 1100;
    private static final int MIN_HEIGHT = 680;
    private static final String[] RESULT_COLUMNS = {
            "Lane", "Name", "Relay", "Seed Time", "Finals Time", "DQ", "Place"
    };

    private final Path meetFolder;
    private final String meetName;
    private final UI.SwimMeetData data;
    private final UI.MeetPlan plan;
    private final Runnable onBack;
    private final Path resultsFile;
    private final Map<String, UI.ResultData> results = new HashMap<>();

    private JFrame frame;
    private JTable eventTable;
    private EventListModel eventListModel;
    private TableRowSorter<EventListModel> eventSorter;
    private JTextField eventSearchField;

    private JComboBox<String> heatCombo;
    private JButton prevHeatButton;
    private JButton nextHeatButton;

    private JLabel eventTitleLabel;
    private JLabel statSwimmersValue;
    private JLabel statHeatsValue;
    private JLabel statCompletedValue;
    private JLabel statStatusValue;
    private JLabel meetProgressCaption;
    private JProgressBar meetProgressBar;
    private JLabel meetEventsValue;
    private JLabel meetAthletesValue;
    private JLabel meetResultsValue;
    private JLabel meetDqValue;
    private JLabel resultsSubtitleLabel;
    private JLabel statusLabel;

    private JTable table;
    private ResultsTableModel tableModel;
    private JSplitPane upperSplit;
    private JSplitPane mainSplit;
    private Dimension lastFrameSize;
    private boolean lastFullscreen;
    private final PropertyChangeListener lookAndFeelListener = new PropertyChangeListener() {
        @Override
        public void propertyChange(PropertyChangeEvent evt) {
            if ("lookAndFeel".equals(evt.getPropertyName())) {
                SwingUtilities.invokeLater(ResultsEntryGUI.this::rebuildForTheme);
            }
        }
    };

    private UI.EventPlan selectedEvent;
    private int selectedHeatIndex;
    private boolean updatingEventSelection;
    private boolean updatingHeatSelector;

    private ResultsEntryGUI(Path meetFolder, String meetName,
                            UI.SwimMeetData data, Runnable onBack) {
        this.meetFolder = meetFolder;
        this.meetName = meetName;
        this.data = data;
        this.plan = UI.buildMeetPlan(data);
        this.onBack = onBack;
        this.resultsFile = meetFolder.resolve(
                Main.fileNameFor(meetName) + "-Results.csv");
        this.selectedEvent = chooseInitialEvent(plan.events);
        loadResults();
    }

    private static UI.EventPlan chooseInitialEvent(List<UI.EventPlan> events) {
        if (events == null || events.isEmpty()) {
            return null;
        }
        for (UI.EventPlan event : events) {
            if (event != null && !event.heats.isEmpty()) {
                return event;
            }
        }
        return events.get(0);
    }

    public static void open(Path meetFolder, String meetName, UI.SwimMeetData data,
                            Dimension frameSize, boolean fullscreen, Runnable onBack) {
        ResultsEntryGUI screen = new ResultsEntryGUI(meetFolder, meetName, data, onBack);
        screen.show(frameSize, fullscreen);
    }

    private void show(Dimension frameSize, boolean fullscreen) {
        this.lastFrameSize = frameSize;
        this.lastFullscreen = fullscreen;
        frame = new JFrame("Meet Workspace: " + meetName);
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));
        frame.setSize(
                Math.max(frameSize == null ? MIN_WIDTH : frameSize.width, MIN_WIDTH),
                Math.max(frameSize == null ? MIN_HEIGHT : frameSize.height, MIN_HEIGHT));
        if (fullscreen) {
            frame.setExtendedState(frame.getExtendedState() | Frame.MAXIMIZED_BOTH);
        }

        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(panelBackground());
        root.add(buildTopBar(), BorderLayout.NORTH);
        root.add(buildWorkspace(), BorderLayout.CENTER);

        frame.add(root);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                saveResults(false);
            }

            @Override
            public void windowClosed(WindowEvent e) {
                UIManager.removePropertyChangeListener(lookAndFeelListener);
            }
        });
        UIManager.removePropertyChangeListener(lookAndFeelListener);
        UIManager.addPropertyChangeListener(lookAndFeelListener);

        refreshEventList();
        selectEventInTable(selectedEvent);
        refreshAll();

        frame.setVisible(true);
        SwingUtilities.invokeLater(() -> {
            if (upperSplit != null) {
                upperSplit.setDividerLocation(0.37);
            }
            if (mainSplit != null) {
                mainSplit.setDividerLocation(0.42);
            }
            frame.toFront();
            frame.requestFocus();
        });
    }

    private void rebuildForTheme() {
        if (frame == null || !frame.isDisplayable()) {
            return;
        }
        commitTableEdit();
        saveResults(false);
        Dimension size = frame.getSize();
        boolean fullscreen = Main.isFullscreen(frame);
        UIManager.removePropertyChangeListener(lookAndFeelListener);
        JFrame old = frame;
        frame = null;
        old.dispose();
        show(size, fullscreen);
    }

    // ========================================================
    // Layout building
    // ========================================================

    private JPanel buildTopBar() {
        JPanel top = new JPanel(new BorderLayout(16, 0));
        top.setBackground(panelBackground());
        top.setBorder(new EmptyBorder(16, 20, 14, 20));

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));

        JLabel title = new JLabel(meetName);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        title.setForeground(primaryText());
        titles.add(title);
        titles.add(Box.createVerticalStrut(3));

        int laneCount = data.laneCount > 0 ? data.laneCount : plan.usableLanes.size();
        String details = data.date + "   |   " + data.poolLength
                + "   |   " + laneCount + " lanes   |   "
                + plan.events.size() + " events   |   "
                + data.rosterEntries.size() + " athletes";
        JLabel subtitle = new JLabel(details);
        subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, 12f));
        subtitle.setForeground(secondaryText());
        titles.add(subtitle);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);

        JButton pdfButton = secondaryButton("Heat Sheet PDF");
        pdfButton.setToolTipText("Regenerate the PDF heat sheet for this meet.");
        pdfButton.addActionListener(e -> {
            commitTableEdit();
            regenerateHeatSheet();
        });

        JButton resultsPdfButton = secondaryButton("Results Sheet PDF");
        resultsPdfButton.setToolTipText(
                "Generate a PDF results sheet sorted by place (DQ shown as --).");
        resultsPdfButton.addActionListener(e -> {
            commitTableEdit();
            regenerateResultsSheet();
        });

        JButton editDataButton = secondaryButton("Edit Names & Events");
        editDataButton.setToolTipText("Add or edit events and athlete names directly in the app.");
        editDataButton.addActionListener(e -> openMeetDataEditor());

        JButton saveButton = primaryButton("Save");
        saveButton.setToolTipText("Save results now (changes are also saved automatically).");
        saveButton.addActionListener(e -> {
            commitTableEdit();
            saveResults(true);
        });

        JButton backButton = secondaryButton("Back to Meet Menu");
        backButton.addActionListener(e -> goBack());

        actions.add(pdfButton);
        actions.add(resultsPdfButton);
        actions.add(editDataButton);
        actions.add(saveButton);
        actions.add(backButton);
        actions.add(Main.createThemeToggleButton());

        top.add(titles, BorderLayout.WEST);
        top.add(actions, BorderLayout.EAST);
        top.add(bottomSeparator(), BorderLayout.SOUTH);
        return top;
    }

    private Component bottomSeparator() {
        JPanel line = new JPanel();
        line.setPreferredSize(new Dimension(1, 1));
        line.setBackground(borderColor());
        return line;
    }

    private JComponent buildWorkspace() {
        JPanel workspace = new JPanel(new BorderLayout());
        workspace.setBackground(panelBackground());
        workspace.setBorder(new EmptyBorder(14, 20, 16, 20));

        upperSplit = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                buildEventsCard(),
                buildOverviewCards());
        upperSplit.setBorder(null);
        upperSplit.setDividerSize(12);
        upperSplit.setResizeWeight(0.37);
        upperSplit.setContinuousLayout(true);

        mainSplit = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                upperSplit,
                buildResultsCard());
        mainSplit.setBorder(null);
        mainSplit.setDividerSize(12);
        mainSplit.setResizeWeight(0.42);
        mainSplit.setContinuousLayout(true);

        workspace.add(mainSplit, BorderLayout.CENTER);
        return workspace;
    }

    private JPanel buildEventsCard() {
        JPanel card = cardPanel(new BorderLayout(0, 10));

        JPanel header = new JPanel(new BorderLayout(0, 8));
        header.setOpaque(false);
        JLabel title = sectionTitle("Events");
        JLabel hint = new JLabel("Pick an event to enter or review results.");
        hint.setForeground(secondaryText());
        hint.setFont(hint.getFont().deriveFont(Font.PLAIN, 12f));
        header.add(title, BorderLayout.NORTH);
        header.add(hint, BorderLayout.CENTER);

        eventSearchField = new JTextField();
        eventSearchField.putClientProperty("JTextField.placeholderText", "Search events...");
        eventSearchField.putClientProperty("JTextField.showClearButton", true);
        eventSearchField.setPreferredSize(new Dimension(100, 32));
        eventSearchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                applyEventFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                applyEventFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                applyEventFilter();
            }
        });
        header.add(eventSearchField, BorderLayout.SOUTH);
        card.add(header, BorderLayout.NORTH);

        eventListModel = new EventListModel();
        eventTable = new JTable(eventListModel);
        eventTable.setRowHeight(34);
        eventTable.setShowGrid(false);
        eventTable.setIntercellSpacing(new Dimension(0, 0));
        eventTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        eventTable.setFillsViewportHeight(true);
        eventTable.setFont(eventTable.getFont().deriveFont(Font.PLAIN, 13f));
        eventTable.getTableHeader().setReorderingAllowed(false);
        eventTable.getColumnModel().getColumn(0).setPreferredWidth(48);
        eventTable.getColumnModel().getColumn(0).setMaxWidth(58);
        eventTable.getColumnModel().getColumn(1).setPreferredWidth(92);
        eventTable.getColumnModel().getColumn(1).setMaxWidth(108);
        eventTable.getColumnModel().getColumn(2).setPreferredWidth(310);
        eventTable.setDefaultRenderer(Object.class, new EventListRenderer());
        eventTable.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || updatingEventSelection) {
                return;
            }
            int viewRow = eventTable.getSelectedRow();
            if (viewRow < 0) {
                return;
            }
            int modelRow = eventTable.convertRowIndexToModel(viewRow);
            UI.EventPlan picked = eventListModel.getEvent(modelRow);
            if (picked != null && picked != selectedEvent) {
                selectedEvent = picked;
                selectedHeatIndex = 0;
                refreshAll();
            }
        });

        eventSorter = new TableRowSorter<>(eventListModel);
        eventTable.setRowSorter(eventSorter);

        JScrollPane scroll = new JScrollPane(eventTable);
        scroll.setBorder(BorderFactory.createLineBorder(borderColor()));
        scroll.getViewport().setBackground(cardBackground());
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildOverviewCards() {
        JPanel holder = new JPanel(new GridLayout(1, 2, 12, 0));
        holder.setOpaque(false);
        holder.add(buildEventOverviewCard());
        holder.add(buildMeetProgressCard());
        return holder;
    }

    private JPanel buildEventOverviewCard() {
        JPanel card = cardPanel(new BorderLayout(0, 12));

        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.setOpaque(false);
        header.add(sectionTitle("Selected Event"), BorderLayout.NORTH);

        eventTitleLabel = new JLabel(" ");
        eventTitleLabel.setFont(eventTitleLabel.getFont().deriveFont(Font.BOLD, 16f));
        eventTitleLabel.setForeground(primaryText());
        header.add(eventTitleLabel, BorderLayout.CENTER);
        card.add(header, BorderLayout.NORTH);

        JPanel stats = new JPanel(new GridLayout(1, 4, 10, 0));
        stats.setOpaque(false);
        statSwimmersValue = new JLabel("0");
        statHeatsValue = new JLabel("0");
        statCompletedValue = new JLabel("0");
        statStatusValue = new JLabel("Open");
        stats.add(statTile("Swimmers", statSwimmersValue));
        stats.add(statTile("Heats", statHeatsValue));
        stats.add(statTile("Entered", statCompletedValue));
        stats.add(statTile("Status", statStatusValue));
        stats.setPreferredSize(new Dimension(100, 64));
        JPanel statsHolder = new JPanel(new BorderLayout());
        statsHolder.setOpaque(false);
        statsHolder.add(stats, BorderLayout.NORTH);
        card.add(statsHolder, BorderLayout.CENTER);

        JLabel tip = new JLabel(
                "<html>Use the heat controls above the results table to move between heats.</html>");
        tip.setForeground(secondaryText());
        tip.setFont(tip.getFont().deriveFont(Font.PLAIN, 12f));
        card.add(tip, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildMeetProgressCard() {
        JPanel card = cardPanel(new BorderLayout(0, 12));

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(sectionTitle("Meet Progress"), BorderLayout.NORTH);

        meetProgressCaption = new JLabel("0 of 0 events complete");
        meetProgressCaption.setForeground(secondaryText());
        meetProgressCaption.setFont(meetProgressCaption.getFont().deriveFont(Font.PLAIN, 12f));
        top.add(meetProgressCaption, BorderLayout.SOUTH);
        card.add(top, BorderLayout.NORTH);

        JPanel middle = new JPanel(new BorderLayout(0, 12));
        middle.setOpaque(false);

        meetProgressBar = new JProgressBar(0, 100);
        meetProgressBar.setStringPainted(true);
        meetProgressBar.setPreferredSize(new Dimension(100, 20));
        meetProgressBar.setForeground(accentColor());
        middle.add(meetProgressBar, BorderLayout.NORTH);

        JPanel stats = new JPanel(new GridLayout(1, 4, 10, 0));
        stats.setOpaque(false);
        meetEventsValue = new JLabel("0");
        meetAthletesValue = new JLabel("0");
        meetResultsValue = new JLabel("0");
        meetDqValue = new JLabel("0");
        stats.add(statTile("Events", meetEventsValue));
        stats.add(statTile("Athletes", meetAthletesValue));
        stats.add(statTile("Results", meetResultsValue));
        stats.add(statTile("DQs", meetDqValue));
        stats.setPreferredSize(new Dimension(100, 64));
        JPanel statsHolder = new JPanel(new BorderLayout());
        statsHolder.setOpaque(false);
        statsHolder.add(stats, BorderLayout.NORTH);
        middle.add(statsHolder, BorderLayout.CENTER);
        card.add(middle, BorderLayout.CENTER);

        JLabel tip = new JLabel(
                "<html><b>Quick start:</b> 1. Pick an event. 2. Choose a heat. "
                        + "3. Type a Finals Time or tick DQ.</html>");
        tip.setForeground(secondaryText());
        tip.setFont(tip.getFont().deriveFont(Font.PLAIN, 12f));
        card.add(tip, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildResultsCard() {
        JPanel card = cardPanel(new BorderLayout(0, 10));

        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);

        JPanel titles = new JPanel(new BorderLayout(0, 2));
        titles.setOpaque(false);
        titles.add(sectionTitle("Heat Results"), BorderLayout.NORTH);
        resultsSubtitleLabel = new JLabel("Select an event and heat.");
        resultsSubtitleLabel.setForeground(secondaryText());
        resultsSubtitleLabel.setFont(resultsSubtitleLabel.getFont().deriveFont(Font.PLAIN, 12f));
        titles.add(resultsSubtitleLabel, BorderLayout.SOUTH);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controls.setOpaque(false);
        controls.add(new JLabel("Heat:"));
        heatCombo = new JComboBox<>();
        heatCombo.setPreferredSize(new Dimension(150, 32));
        controls.add(heatCombo);

        prevHeatButton = secondaryButton("Previous");
        prevHeatButton.addActionListener(e -> moveHeat(-1));
        controls.add(prevHeatButton);

        nextHeatButton = secondaryButton("Next");
        nextHeatButton.addActionListener(e -> moveHeat(1));
        controls.add(nextHeatButton);

        heatCombo.addActionListener(e -> {
            if (updatingHeatSelector) {
                return;
            }
            commitTableEdit();
            selectedHeatIndex = Math.max(0, heatCombo.getSelectedIndex());
            refreshResultsTable();
            refreshSelectedHeatLabels();
        });

        header.add(titles, BorderLayout.WEST);
        header.add(controls, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);

        final TableCellRenderer checkRenderer = new CheckBoxRenderer();
        final TableCellRenderer paddedRenderer = new PaddedCellRenderer();
        tableModel = new ResultsTableModel();
        table = new JTable(tableModel) {
            @Override
            public TableCellRenderer getCellRenderer(int row, int column) {
                if (column == 5 && tableModel.hasEntry(row)) {
                    return checkRenderer;
                }
                return paddedRenderer;
            }
        };
        table.setRowHeight(34);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(borderColor());
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setFont(table.getFont().deriveFont(Font.PLAIN, 13f));
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD, 12f));
        table.getColumnModel().getColumn(0).setPreferredWidth(58);
        table.getColumnModel().getColumn(0).setMaxWidth(70);
        table.getColumnModel().getColumn(1).setPreferredWidth(290);
        table.getColumnModel().getColumn(2).setPreferredWidth(80);
        table.getColumnModel().getColumn(2).setMaxWidth(110);
        table.getColumnModel().getColumn(3).setPreferredWidth(110);
        table.getColumnModel().getColumn(3).setMaxWidth(140);
        table.getColumnModel().getColumn(4).setPreferredWidth(130);
        table.getColumnModel().getColumn(4).setMaxWidth(160);
        table.getColumnModel().getColumn(5).setPreferredWidth(60);
        table.getColumnModel().getColumn(5).setMaxWidth(74);
        table.getColumnModel().getColumn(6).setPreferredWidth(70);
        table.getColumnModel().getColumn(6).setMaxWidth(88);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                int viewRow = table.rowAtPoint(e.getPoint());
                int column = table.columnAtPoint(e.getPoint());
                if (viewRow < 0 || column != 5) {
                    return;
                }
                int modelRow = table.convertRowIndexToModel(viewRow);
                if (modelRow < 0 || modelRow >= tableModel.getRowCount()) {
                    return;
                }
                Object current = tableModel.getValueAt(modelRow, 5);
                if (tableModel.isCellEditable(modelRow, 4)
                        || tableModel.hasEntry(modelRow)) {
                    tableModel.setValueAt(!Boolean.TRUE.equals(current), modelRow, 5);
                    e.consume();
                }
            }
        });

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(borderColor()));
        scroll.getViewport().setBackground(cardBackground());
        card.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setOpaque(false);
        statusLabel = new JLabel("Changes save automatically.");
        statusLabel.setForeground(secondaryText());
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.PLAIN, 12f));
        JLabel editHint = new JLabel("Tip: click a Finals Time cell to type; click DQ to toggle.");
        editHint.setForeground(secondaryText());
        editHint.setFont(editHint.getFont().deriveFont(Font.PLAIN, 12f));
        footer.add(statusLabel, BorderLayout.WEST);
        footer.add(editHint, BorderLayout.EAST);
        card.add(footer, BorderLayout.SOUTH);
        return card;
    }

    private JPanel cardPanel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(cardBackground());
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderColor()),
                new EmptyBorder(14, 16, 14, 16)));
        return panel;
    }

    private JLabel sectionTitle(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 15f));
        label.setForeground(primaryText());
        return label;
    }

    private JPanel statTile(String caption, JLabel valueLabel) {
        JPanel tile = new JPanel(new BorderLayout(0, 2));
        tile.setBackground(subtleBackground());
        tile.setBorder(new EmptyBorder(8, 10, 8, 10));

        JLabel captionLabel = new JLabel(caption.toUpperCase(Locale.ROOT));
        captionLabel.setFont(captionLabel.getFont().deriveFont(Font.BOLD, 10f));
        captionLabel.setForeground(secondaryText());

        valueLabel.setFont(valueLabel.getFont().deriveFont(Font.BOLD, 18f));
        valueLabel.setForeground(primaryText());

        tile.add(captionLabel, BorderLayout.NORTH);
        tile.add(valueLabel, BorderLayout.CENTER);
        return tile;
    }

    private JButton primaryButton(String text) {
        JButton button = new JButton(text);
        button.setFont(button.getFont().deriveFont(Font.BOLD, 13f));
        button.setBackground(accentColor());
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setPreferredSize(new Dimension(96, 34));
        return button;
    }

    private JButton secondaryButton(String text) {
        JButton button = new JButton(text);
        button.setFont(button.getFont().deriveFont(Font.PLAIN, 13f));
        button.setFocusPainted(false);
        return button;
    }

    // ========================================================
    // Event list and selection
    // ========================================================

    private void refreshEventList() {
        updatingEventSelection = true;
        eventListModel.setEvents(plan.events);
        updatingEventSelection = false;
        applyEventFilter();
    }

    private void applyEventFilter() {
        if (eventSorter == null) {
            return;
        }
        String query = eventSearchField == null ? ""
                : eventSearchField.getText().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            eventSorter.setRowFilter(null);
        } else {
            eventSorter.setRowFilter(new javax.swing.RowFilter<EventListModel, Integer>() {
                @Override
                public boolean include(Entry<? extends EventListModel, ? extends Integer> entry) {
                    UI.EventPlan event = eventListModel.getEvent(entry.getIdentifier());
                    if (event == null) {
                        return false;
                    }
                    return event.def.eventNumber.toLowerCase(Locale.ROOT).contains(query)
                            || event.heading.toLowerCase(Locale.ROOT).contains(query);
                }
            });
        }
        if (eventTable.getSelectedRow() < 0 && eventTable.getRowCount() > 0) {
            selectEventInTable(selectedEvent != null ? selectedEvent : null);
            if (eventTable.getSelectedRow() < 0) {
                eventTable.setRowSelectionInterval(0, 0);
                int modelRow = eventTable.convertRowIndexToModel(0);
                selectedEvent = eventListModel.getEvent(modelRow);
                selectedHeatIndex = 0;
                refreshAll();
            }
        }
    }

    private void selectEventInTable(UI.EventPlan target) {
        if (eventTable == null || target == null) {
            return;
        }
        updatingEventSelection = true;
        try {
            for (int viewRow = 0; viewRow < eventTable.getRowCount(); viewRow++) {
                int modelRow = eventTable.convertRowIndexToModel(viewRow);
                UI.EventPlan event = eventListModel.getEvent(modelRow);
                if (event == target) {
                    eventTable.setRowSelectionInterval(viewRow, viewRow);
                    eventTable.scrollRectToVisible(eventTable.getCellRect(viewRow, 0, true));
                    return;
                }
            }
            if (eventTable.getRowCount() > 0 && eventTable.getSelectedRow() < 0) {
                eventTable.setRowSelectionInterval(0, 0);
            }
        } finally {
            updatingEventSelection = false;
        }
    }

    private String eventStatus(UI.EventPlan event) {
        if (event == null) {
            return "";
        }
        if (event.heats.isEmpty()) {
            return "Open";
        }
        int total = 0;
        int complete = 0;
        int entered = 0;
        for (UI.HeatPlan heat : event.heats) {
            for (UI.HeatRow row : heat.rows) {
                if (row.entry == null) {
                    continue;
                }
                total++;
                UI.ResultData record = results.get(
                        resultKey(event.def.eventNumber, heat.heatNumber, row.lane));
                if (record == null) {
                    continue;
                }
                if (record.dq || !record.time.isBlank()) {
                    complete++;
                    entered++;
                }
            }
        }
        if (total == 0) {
            return "Open";
        }
        if (complete >= total) {
            return "Done";
        }
        return entered > 0 ? "In Progress" : "Open";
    }

    private Color statusColor(String status) {
        boolean dark = Main.isDarkMode();
        if ("Done".equals(status)) {
            return dark ? new Color(0x4ADE80) : new Color(0x15803D);
        }
        if ("In Progress".equals(status)) {
            return dark ? new Color(0xFBBF24) : new Color(0xB45309);
        }
        return secondaryText();
    }

    private UI.HeatPlan currentHeatPlan() {
        if (selectedEvent == null || selectedEvent.heats.isEmpty()) {
            return null;
        }
        if (selectedHeatIndex < 0 || selectedHeatIndex >= selectedEvent.heats.size()) {
            selectedHeatIndex = 0;
        }
        return selectedEvent.heats.get(selectedHeatIndex);
    }

    // ========================================================
    // Refreshing the workspace
    // ========================================================

    private void refreshAll() {
        if (eventListModel != null) {
            updatingEventSelection = true;
            eventListModel.fireTableDataChanged();
            if (selectedEvent != null) {
                selectEventInTable(selectedEvent);
            }
            updatingEventSelection = false;
        }
        refreshHeatSelector();
        refreshSelectedHeatLabels();
        refreshResultsTable();
        refreshSelectedEventOverview();
        refreshMeetProgress();
    }

    private void refreshHeatSelector() {
        updatingHeatSelector = true;
        heatCombo.removeAllItems();
        if (selectedEvent == null || selectedEvent.heats.isEmpty()) {
            heatCombo.setEnabled(false);
            prevHeatButton.setEnabled(false);
            nextHeatButton.setEnabled(false);
            selectedHeatIndex = 0;
        } else {
            for (UI.HeatPlan heat : selectedEvent.heats) {
                heatCombo.addItem("Heat " + heat.heatNumber + " of " + heat.totalHeats);
            }
            if (selectedHeatIndex < 0 || selectedHeatIndex >= selectedEvent.heats.size()) {
                selectedHeatIndex = 0;
            }
            heatCombo.setSelectedIndex(selectedHeatIndex);
            heatCombo.setEnabled(true);
            updateHeatButtons();
        }
        updatingHeatSelector = false;
    }

    private void refreshSelectedHeatLabels() {
        if (selectedEvent == null) {
            if (eventTitleLabel != null) {
                eventTitleLabel.setText("No event selected");
            }
            if (resultsSubtitleLabel != null) {
                resultsSubtitleLabel.setText("Select an event and heat.");
            }
            return;
        }
        eventTitleLabel.setText(selectedEvent.heading);
        UI.HeatPlan heat = currentHeatPlan();
        if (resultsSubtitleLabel != null) {
            if (heat == null) {
                resultsSubtitleLabel.setText(selectedEvent.heading + "  |  No heats");
            } else {
                resultsSubtitleLabel.setText(selectedEvent.heading + "  |  Heat "
                        + heat.heatNumber + " of " + heat.totalHeats);
            }
        }
        updateHeatButtons();
    }

    private void refreshSelectedEventOverview() {
        if (selectedEvent == null) {
            statSwimmersValue.setText("0");
            statHeatsValue.setText("0");
            statCompletedValue.setText("0");
            statStatusValue.setText("-");
            statStatusValue.setForeground(secondaryText());
            return;
        }
        int total = 0;
        int complete = 0;
        for (UI.HeatPlan heat : selectedEvent.heats) {
            for (UI.HeatRow row : heat.rows) {
                if (row.entry == null) {
                    continue;
                }
                total++;
                UI.ResultData record = results.get(
                        resultKey(selectedEvent.def.eventNumber, heat.heatNumber, row.lane));
                if (record != null && (record.dq || !record.time.isBlank())) {
                    complete++;
                }
            }
        }
        String status = eventStatus(selectedEvent);
        statSwimmersValue.setText(String.valueOf(total));
        statHeatsValue.setText(String.valueOf(selectedEvent.heats.size()));
        statCompletedValue.setText(complete + "/" + total);
        statStatusValue.setText(status);
        statStatusValue.setForeground(statusColor(status));
    }

    private void refreshMeetProgress() {
        int totalEvents = plan.events.size();
        int completedEvents = 0;
        for (UI.EventPlan event : plan.events) {
            if ("Done".equals(eventStatus(event))) {
                completedEvents++;
            }
        }
        int percent = totalEvents == 0 ? 0
                : (int) Math.round(100.0 * completedEvents / totalEvents);
        meetProgressBar.setValue(percent);
        meetProgressBar.setString(percent + "%");
        meetProgressCaption.setText(completedEvents + " of " + totalEvents + " events complete");

        int resultCount = 0;
        int dqCount = 0;
        for (UI.ResultData record : results.values()) {
            if (record.dq || !record.time.isBlank()) {
                resultCount++;
            }
            if (record.dq) {
                dqCount++;
            }
        }
        meetEventsValue.setText(String.valueOf(totalEvents));
        meetAthletesValue.setText(String.valueOf(data.rosterEntries.size()));
        meetResultsValue.setText(String.valueOf(resultCount));
        meetDqValue.setText(String.valueOf(dqCount));
    }

    private void refreshResultsTable() {
        UI.HeatPlan heat = currentHeatPlan();
        if (selectedEvent == null || heat == null) {
            tableModel.setData(selectedEvent, null, new HashMap<>());
            return;
        }
        tableModel.setData(selectedEvent, heat, computePlaces(selectedEvent));
    }

    private void refreshAfterResultChange() {
        if (selectedEvent == null) {
            return;
        }
        UI.HeatPlan heat = currentHeatPlan();
        if (heat != null) {
            tableModel.setPlaces(computePlaces(selectedEvent));
        }
        refreshSelectedEventOverview();
        refreshMeetProgress();
        updatingEventSelection = true;
        eventListModel.fireTableDataChanged();
        selectEventInTable(selectedEvent);
        updatingEventSelection = false;
    }

    private void refreshPlaces() {
        if (selectedEvent == null) {
            return;
        }
        UI.HeatPlan heat = currentHeatPlan();
        if (heat == null) {
            return;
        }
        tableModel.setPlaces(computePlaces(selectedEvent));
    }

    private void moveHeat(int delta) {
        if (heatCombo == null || heatCombo.getItemCount() == 0) {
            return;
        }
        int next = heatCombo.getSelectedIndex() + delta;
        if (next >= 0 && next < heatCombo.getItemCount()) {
            commitTableEdit();
            heatCombo.setSelectedIndex(next);
        }
    }

    private void updateHeatButtons() {
        if (prevHeatButton == null || nextHeatButton == null || heatCombo == null) {
            return;
        }
        if (selectedEvent == null || selectedEvent.heats.isEmpty()) {
            prevHeatButton.setEnabled(false);
            nextHeatButton.setEnabled(false);
            return;
        }
        boolean hasHeatItems = heatCombo.getItemCount() > 0;
        int index = hasHeatItems ? heatCombo.getSelectedIndex() : -1;
        prevHeatButton.setEnabled(hasHeatItems && index > 0);
        nextHeatButton.setEnabled(hasHeatItems && index >= 0
                && index < heatCombo.getItemCount() - 1);
    }

    // ========================================================
    // Results logic and persistence
    // ========================================================

    private Map<String, Integer> computePlaces(UI.EventPlan eventPlan) {
        Map<String, Integer> places = new HashMap<>();
        if (eventPlan == null) {
            return places;
        }
        List<PlacedTime> timed = new ArrayList<>();
        for (UI.HeatPlan heatPlan : eventPlan.heats) {
            for (UI.HeatRow row : heatPlan.rows) {
                if (row.entry == null) {
                    continue;
                }
                String key = resultKey(eventPlan.def.eventNumber, heatPlan.heatNumber, row.lane);
                UI.ResultData record = results.get(key);
                if (record == null || record.dq || record.time.isBlank()) {
                    continue;
                }
                double seconds = UI.seedTimeToSeconds(record.time);
                if (!Double.isFinite(seconds)) {
                    continue;
                }
                timed.add(new PlacedTime(key, seconds));
            }
        }
        timed.sort((a, b) -> {
            int cmp = Double.compare(a.seconds, b.seconds);
            return cmp != 0 ? cmp : a.key.compareTo(b.key);
        });
        double previous = Double.NaN;
        int place = 0;
        for (int i = 0; i < timed.size(); i++) {
            PlacedTime item = timed.get(i);
            if (i == 0 || item.seconds > previous + 1e-9) {
                place = i + 1;
                previous = item.seconds;
            }
            places.put(item.key, place);
        }
        return places;
    }

    private void updateResult(UI.EventPlan eventPlan, UI.HeatPlan heatPlan,
                              UI.HeatRow row, int columnIndex, Object value) {
        if (eventPlan == null || heatPlan == null || row == null || row.entry == null) {
            return;
        }
        String key = resultKey(eventPlan.def.eventNumber, heatPlan.heatNumber, row.lane);
        UI.ResultData record = results.get(key);
        if (record == null) {
            record = new UI.ResultData();
            results.put(key, record);
        }
        if (columnIndex == 4) {
            record.time = UI.formatTiming(value == null ? "" : value.toString());
        } else if (columnIndex == 5) {
            record.dq = Boolean.TRUE.equals(value);
        }
        saveResults(false);
    }

    private void commitTableEdit() {
        if (table != null && table.isEditing()) {
            javax.swing.CellEditor editor = table.getCellEditor();
            if (editor != null) {
                editor.stopCellEditing();
            }
        }
    }

    private void regenerateHeatSheet() {
        try {
            Path pdf = UI.generateHeatSheet(meetFolder, meetName, data);
            if (pdf == null) {
                Main.showError("No events were found, so no heat sheet could be generated.");
                return;
            }
            statusLabel.setText("Heat sheet updated: " + pdf.getFileName());
            Main.print("Heat sheet: " + pdf.toAbsolutePath() + "\n");
        } catch (Exception e) {
            Main.showError("Could not generate heat sheet.\n\n" + Main.describe(e));
        }
    }

    private void openMeetDataEditor() {
        commitTableEdit();
        saveResults(false);
        Dimension size = frame == null ? lastFrameSize : frame.getSize();
        boolean fullscreen = frame != null ? Main.isFullscreen(frame) : lastFullscreen;
        UIManager.removePropertyChangeListener(lookAndFeelListener);
        if (frame != null) {
            frame.dispose();
        }
        UI.openMeetDataEditorFromResults(meetFolder, meetName, size, fullscreen);
    }

    private void regenerateResultsSheet() {
        try {
            saveResults(false);
            Path pdf = UI.generateResultsSheet(meetFolder, meetName, data, results);
            if (pdf == null) {
                Main.showError("No events were found, so no results sheet could be generated.");
                return;
            }
            statusLabel.setText("Results sheet updated: " + pdf.getFileName());
            Main.print("Results sheet: " + pdf.toAbsolutePath() + "\n");
        } catch (Exception e) {
            Main.showError("Could not generate results sheet.\n\n" + Main.describe(e));
        }
    }

    private void goBack() {
        commitTableEdit();
        saveResults(false);
        UIManager.removePropertyChangeListener(lookAndFeelListener);
        if (frame != null) {
            frame.dispose();
        }
        if (onBack != null) {
            onBack.run();
        }
    }

    private static String resultKey(String eventNumber, int heatNumber, int lane) {
        return eventNumber + "|" + heatNumber + "|" + lane;
    }

    private void loadResults() {
        if (!Files.isRegularFile(resultsFile)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(resultsFile, StandardCharsets.UTF_8);
            for (int i = 1; i < lines.size(); i++) {
                List<String> fields = UI.parseCsvLine(lines.get(i));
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
                String time = fields.get(7).trim();
                boolean dq = "TRUE".equalsIgnoreCase(fields.get(8).trim())
                        || "1".equals(fields.get(8).trim())
                        || "YES".equalsIgnoreCase(fields.get(8).trim());
                if (time.isEmpty() && !dq) {
                    continue;
                }
                UI.ResultData record = new UI.ResultData();
                record.time = UI.formatTiming(time);
                record.dq = dq;
                results.put(resultKey(eventNumber, heatNumber, lane), record);
            }
        } catch (IOException e) {
            if (statusLabel != null) {
                statusLabel.setText("Could not load saved results: " + e.getMessage());
            }
        }
    }

    private void saveResults(boolean notifyOnError) {
        StringBuilder out = new StringBuilder();
        out.append("Event,Event Name,Heat,Lane,Last Name,First Name,Seed Time,Finals Time,DQ\n");
        for (UI.EventPlan eventPlan : plan.events) {
            for (UI.HeatPlan heatPlan : eventPlan.heats) {
                for (UI.HeatRow row : heatPlan.rows) {
                    if (row.entry == null) {
                        continue;
                    }
                    String key = resultKey(eventPlan.def.eventNumber,
                            heatPlan.heatNumber, row.lane);
                    UI.ResultData record = results.get(key);
                    if (record == null || (record.time.isBlank() && !record.dq)) {
                        continue;
                    }
                    appendCsvRow(out,
                            eventPlan.def.eventNumber,
                            eventPlan.heading,
                            String.valueOf(heatPlan.heatNumber),
                            String.valueOf(row.lane),
                            row.entry.lastName,
                            row.entry.firstName,
                            row.entry.seedTime,
                            UI.formatTiming(record.time),
                            record.dq ? "TRUE" : "FALSE");
                }
            }
        }
        try {
            Files.writeString(resultsFile, out.toString(), StandardCharsets.UTF_8);
            if (statusLabel != null) {
                statusLabel.setText("Saved results to " + resultsFile.getFileName());
            }
        } catch (IOException e) {
            if (statusLabel != null) {
                statusLabel.setText("Could not save results: " + e.getMessage());
            }
            if (notifyOnError) {
                Main.showError("Could not save results.\n\n" + Main.describe(e));
            }
        }
    }

    private static void appendCsvRow(StringBuilder out, String... fields) {
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append(csvField(fields[i]));
        }
        out.append('\n');
    }

    private static String csvField(String value) {
        String text = value == null ? "" : value;
        if (text.contains(",") || text.contains("\"")
                || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    // ========================================================
    // Theme-aware colours
    // ========================================================

    private static Color panelBackground() {
        Color color = UIManager.getColor("Panel.background");
        return color == null ? new Color(0xF3F5F9) : color;
    }

    private static Color cardBackground() {
        Color color = UIManager.getColor("Table.background");
        return color == null ? Color.WHITE : color;
    }

    private static Color subtleBackground() {
        if (Main.isDarkMode()) {
            Color panel = UIManager.getColor("Panel.background");
            return panel == null ? cardBackground() : panel;
        }
        Color color = UIManager.getColor("TextField.background");
        if (color == null) {
            color = cardBackground();
        }
        Color base = cardBackground();
        return new Color(
                (base.getRed() + color.getRed()) / 2,
                (base.getGreen() + color.getGreen()) / 2,
                (base.getBlue() + color.getBlue()) / 2);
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

    // ========================================================
    // Table models and renderers
    // ========================================================

    private static class PlacedTime {
        final String key;
        final double seconds;

        PlacedTime(String key, double seconds) {
            this.key = key;
            this.seconds = seconds;
        }
    }

    private class EventListModel extends AbstractTableModel {
        private final String[] columns = {"#", "Status", "Event"};
        private final List<UI.EventPlan> events = new ArrayList<>();

        void setEvents(List<UI.EventPlan> newEvents) {
            events.clear();
            if (newEvents != null) {
                events.addAll(newEvents);
            }
            fireTableDataChanged();
        }

        UI.EventPlan getEvent(int row) {
            return row >= 0 && row < events.size() ? events.get(row) : null;
        }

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
            UI.EventPlan event = events.get(rowIndex);
            switch (columnIndex) {
                case 0:
                    return event.def.eventNumber;
                case 1:
                    return eventStatus(event);
                default:
                    return eventListName(event);
            }
        }
    }

    private static String eventListName(UI.EventPlan event) {
        String heading = event.heading == null ? "" : event.heading.trim();
        String prefix = "Event " + event.def.eventNumber;
        if (heading.startsWith(prefix)) {
            heading = heading.substring(prefix.length()).trim();
        }
        return heading;
    }

    private class EventListRenderer extends DefaultTableCellRenderer {
        EventListRenderer() {
            setBorder(new EmptyBorder(0, 10, 0, 10));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus,
                                                       int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, false, row, column);
            if (!isSelected) {
                setBackground(table.getBackground());
            }
            setForeground(table.getForeground());
            setFont(table.getFont());
            if (column == 0) {
                setHorizontalAlignment(CENTER);
                setFont(getFont().deriveFont(Font.BOLD, 12f));
            } else if (column == 1) {
                setHorizontalAlignment(CENTER);
                setFont(getFont().deriveFont(Font.BOLD, 12f));
                if (!isSelected) {
                    setForeground(statusColor(value == null ? "" : value.toString()));
                }
            } else {
                setHorizontalAlignment(LEFT);
            }
            return this;
        }
    }

    private class ResultsTableModel extends AbstractTableModel {
        private UI.EventPlan eventPlan;
        private UI.HeatPlan heatPlan;
        private Map<String, Integer> places = new HashMap<>();

        void setData(UI.EventPlan eventPlan, UI.HeatPlan heatPlan,
                     Map<String, Integer> places) {
            this.eventPlan = eventPlan;
            this.heatPlan = heatPlan;
            this.places = places == null ? new HashMap<>() : places;
            fireTableDataChanged();
        }

        void setPlaces(Map<String, Integer> places) {
            this.places = places == null ? new HashMap<>() : places;
            fireTableDataChanged();
        }

        boolean hasEntry(int rowIndex) {
            if (heatPlan == null || rowIndex < 0 || rowIndex >= heatPlan.rows.size()) {
                return false;
            }
            return heatPlan.rows.get(rowIndex).entry != null;
        }

        @Override
        public int getRowCount() {
            return heatPlan == null ? 0 : heatPlan.rows.size();
        }

        @Override
        public int getColumnCount() {
            return RESULT_COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return RESULT_COLUMNS[column];
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return String.class;
        }

        @Override
        public boolean isCellEditable(int rowIndex, int columnIndex) {
            if (heatPlan == null || rowIndex < 0 || rowIndex >= heatPlan.rows.size()) {
                return false;
            }
            UI.HeatRow row = heatPlan.rows.get(rowIndex);
            return row.entry != null && columnIndex == 4;
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            if (heatPlan == null || rowIndex < 0 || rowIndex >= heatPlan.rows.size()) {
                return "";
            }
            UI.HeatRow row = heatPlan.rows.get(rowIndex);
            if (columnIndex == 0) {
                return String.valueOf(row.lane);
            }
            if (row.entry == null) {
                return "";
            }
            String key = eventPlan == null ? ""
                    : resultKey(eventPlan.def.eventNumber, heatPlan.heatNumber, row.lane);
            UI.ResultData record = results.get(key);
            switch (columnIndex) {
                case 1:
                    return UI.formatSwimmerName(row.entry);
                case 2:
                    return row.entry.relaySwimmer == null ? "" : row.entry.relaySwimmer;
                case 3:
                    return row.entry.seedTime;
                case 4:
                    return record == null ? "" : record.time;
                case 5:
                    return record != null && record.dq;
                case 6:
                    Integer place = places.get(key);
                    return place == null ? "" : String.valueOf(place);
                default:
                    return "";
            }
        }

        @Override
        public void setValueAt(Object aValue, int rowIndex, int columnIndex) {
            if (heatPlan == null || rowIndex < 0 || rowIndex >= heatPlan.rows.size()) {
                return;
            }
            UI.HeatRow row = heatPlan.rows.get(rowIndex);
            if (row.entry == null || (columnIndex != 4 && columnIndex != 5)) {
                return;
            }
            updateResult(eventPlan, heatPlan, row, columnIndex, aValue);
            fireTableRowsUpdated(rowIndex, rowIndex);
            SwingUtilities.invokeLater(ResultsEntryGUI.this::refreshAfterResultChange);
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
            if (column == 0 || column == 2 || column == 3 || column == 4 || column == 5 || column == 6) {
                setHorizontalAlignment(CENTER);
            } else {
                setHorizontalAlignment(LEFT);
            }
            if (!isSelected) {
                setBackground(table.getBackground());
                setForeground(table.getForeground());
            }
            if (column == 6 && value != null && !value.toString().isBlank()) {
                setFont(getFont().deriveFont(Font.BOLD, 13f));
            } else {
                setFont(table.getFont());
            }
            return this;
        }
    }

    private static class CheckBoxRenderer extends JCheckBox implements TableCellRenderer {
        CheckBoxRenderer() {
            setHorizontalAlignment(SwingConstants.CENTER);
            setOpaque(true);
            setBorderPainted(false);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus,
                                                       int row, int column) {
            setSelected(Boolean.TRUE.equals(value));
            if (isSelected) {
                setBackground(table.getSelectionBackground());
                setForeground(table.getSelectionForeground());
            } else {
                setBackground(table.getBackground());
                setForeground(table.getForeground());
            }
            return this;
        }
    }
}
