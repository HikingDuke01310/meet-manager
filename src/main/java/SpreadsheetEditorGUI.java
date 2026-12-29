import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * In-app spreadsheet editor for the meet's .xlsx files. Boolean values in
 * Relay / participation columns are shown as checkboxes instead of TRUE/FALSE
 * text, and edits are written back to the workbook file.
 */
public class SpreadsheetEditorGUI {

    private static final int MIN_WIDTH = 1024;
    private static final int MIN_HEIGHT = 576;
    private static final Pattern EVENT_SELECTION_HEADER =
            Pattern.compile("^(?:event|ev)\\s*#?\\s*(\\d+)\\b.*");

    private final Path xlsxFile;
    private final Runnable onBack;
    private final Workbook workbook;
    private final DataFormatter formatter = new DataFormatter(Locale.ROOT);
    private final FormulaEvaluator evaluator;
    private final List<JTable> tables = new ArrayList<>();

    private JFrame frame;
    private JLabel statusLabel;
    private boolean dirty;
    private final PropertyChangeListener lookAndFeelListener = new PropertyChangeListener() {
        @Override
        public void propertyChange(PropertyChangeEvent evt) {
            if ("lookAndFeel".equals(evt.getPropertyName())) {
                SwingUtilities.invokeLater(SpreadsheetEditorGUI.this::reopenForTheme);
            }
        }
    };

    private SpreadsheetEditorGUI(Path xlsxFile, Runnable onBack) throws Exception {
        this.xlsxFile = xlsxFile;
        this.onBack = onBack;
        try (InputStream input = Files.newInputStream(xlsxFile)) {
            this.workbook = WorkbookFactory.create(input);
        }
        this.evaluator = workbook.getCreationHelper().createFormulaEvaluator();
    }

    public static void open(Path xlsxFile, Dimension frameSize, boolean fullscreen,
                            Runnable onBack) {
        try {
            SpreadsheetEditorGUI screen = new SpreadsheetEditorGUI(xlsxFile, onBack);
            screen.show(frameSize, fullscreen);
        } catch (Exception e) {
            Main.showError("Could not open spreadsheet.\n\n" + Main.describe(e));
        }
    }

    private void show(Dimension frameSize, boolean fullscreen) {
        frame = new JFrame("Spreadsheet: " + xlsxFile.getFileName());
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));
        frame.setSize(
                Math.max(frameSize == null ? MIN_WIDTH : frameSize.width, MIN_WIDTH),
                Math.max(frameSize == null ? MIN_HEIGHT : frameSize.height, MIN_HEIGHT));
        if (fullscreen) {
            frame.setExtendedState(frame.getExtendedState() | Frame.MAXIMIZED_BOTH);
        }

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 14, 10, 14));

        root.add(buildHeaderPanel(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
            Sheet sheet = workbook.getSheetAt(i);
            SheetTableModel model = new SheetTableModel(sheet);
            JTable table = createTable(model);
            tables.add(table);
            JScrollPane scroll = new JScrollPane(table);
            scroll.setRowHeaderView(buildRowHeader(table));
            tabs.addTab(sheet.getSheetName(), scroll);
        }
        root.add(tabs, BorderLayout.CENTER);

        statusLabel = new JLabel("Editing " + xlsxFile.toAbsolutePath());
        statusLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
        root.add(statusLabel, BorderLayout.SOUTH);

        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                saveWorkbook(false);
            }

            @Override
            public void windowClosed(WindowEvent e) {
                UIManager.removePropertyChangeListener(lookAndFeelListener);
            }
        });
        UIManager.removePropertyChangeListener(lookAndFeelListener);
        UIManager.addPropertyChangeListener(lookAndFeelListener);

        frame.add(root);
        frame.setVisible(true);
        SwingUtilities.invokeLater(() -> {
            frame.toFront();
            frame.requestFocus();
        });
    }

    private void reopenForTheme() {
        if (frame == null || !frame.isDisplayable()) {
            return;
        }
        commitEdits();
        saveWorkbook(false);
        Dimension size = frame.getSize();
        boolean fullscreen = Main.isFullscreen(frame);
        UIManager.removePropertyChangeListener(lookAndFeelListener);
        JFrame old = frame;
        frame = null;
        old.dispose();
        open(xlsxFile, size, fullscreen, onBack);
    }

    private JPanel buildHeaderPanel() {
        JPanel header = new JPanel(new BorderLayout(8, 6));

        JPanel titles = new JPanel(new BorderLayout(0, 2));
        JLabel title = new JLabel("Spreadsheet - " + xlsxFile.getFileName());
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel subtitle = new JLabel(
                "Relay and participation values are shown as checkboxes. Save writes changes back to the .xlsx file.");
        subtitle.setForeground(UIManager.getColor("Label.disabledForeground"));
        titles.add(title, BorderLayout.NORTH);
        titles.add(subtitle, BorderLayout.SOUTH);

        JPanel topRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        topRight.add(Main.createThemeToggleButton());
        topRight.add(createButton("Save", e -> {
            commitEdits();
            saveWorkbook(true);
        }));
        topRight.add(createButton("Back to Meet Menu", e -> goBack()));

        JPanel top = new JPanel(new BorderLayout());
        top.add(titles, BorderLayout.WEST);
        top.add(topRight, BorderLayout.EAST);
        header.add(top, BorderLayout.NORTH);
        return header;
    }

    private JButton createButton(String text, java.awt.event.ActionListener listener) {
        JButton button = new JButton(text);
        button.addActionListener(listener);
        return button;
    }

    private JTable createTable(SheetTableModel model) {
        final TableCellRenderer checkBoxRenderer = new CheckBoxRenderer();
        JTable table = new JTable(model) {
            @Override
            public TableCellRenderer getCellRenderer(int row, int column) {
                if (column < model.getColumnCount() && model.isCheckboxCell(row, column)) {
                    return checkBoxRenderer;
                }
                return super.getCellRenderer(row, column);
            }
        };
        table.setRowHeight(26);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                int row = table.rowAtPoint(e.getPoint());
                int column = table.columnAtPoint(e.getPoint());
                if (row < 0 || column < 0) {
                    return;
                }
                if (column < model.getColumnCount()
                        && model.isCheckboxCell(row, column)) {
                    Object current = model.getValueAt(row, column);
                    model.setValueAt(!Boolean.TRUE.equals(current), row, column);
                    e.consume();
                }
            }
        });
        for (int c = 0; c < table.getColumnModel().getColumnCount(); c++) {
            TableColumn column = table.getColumnModel().getColumn(c);
            column.setPreferredWidth(model.preferredColumnWidth(c));
        }
        return table;
    }

    private JList<String> buildRowHeader(JTable table) {
        JList<String> rowHeader = new JList<>(new AbstractListModel<>() {
            @Override
            public int getSize() {
                return table.getRowCount();
            }

            @Override
            public String getElementAt(int index) {
                return String.valueOf(index + 1);
            }
        });
        rowHeader.setFixedCellWidth(48);
        rowHeader.setFixedCellHeight(table.getRowHeight());
        rowHeader.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                                                          int index, boolean isSelected,
                                                          boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(
                        list, value, index, isSelected, cellHasFocus);
                label.setHorizontalAlignment(SwingConstants.CENTER);
                label.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
                return label;
            }
        });
        return rowHeader;
    }

    private void commitEdits() {
        for (JTable table : tables) {
            if (table != null && table.isEditing()) {
                javax.swing.CellEditor editor = table.getCellEditor();
                if (editor != null) {
                    editor.stopCellEditing();
                }
            }
        }
    }

    private void goBack() {
        commitEdits();
        saveWorkbook(false);
        UIManager.removePropertyChangeListener(lookAndFeelListener);
        if (frame != null) {
            frame.dispose();
        }
        if (onBack != null) {
            onBack.run();
        }
    }

    private void saveWorkbook(boolean notifyOnError) {
        try {
            WorkbookCopier.saveWorkbook(workbook, xlsxFile);
            dirty = false;
            if (statusLabel != null) {
                statusLabel.setText("Saved " + xlsxFile.getFileName()
                        + " (" + xlsxFile.toAbsolutePath() + ")");
            }
        } catch (Exception e) {
            if (statusLabel != null) {
                statusLabel.setText("Could not save spreadsheet: " + e.getMessage());
            }
            if (notifyOnError) {
                Main.showError("Could not save spreadsheet.\n\n" + Main.describe(e));
            }
        }
    }

    private class SheetTableModel extends AbstractTableModel {
        private final Sheet sheet;
        private final int headerRow;
        private final int rowCount;
        private final int columnCount;
        private final boolean[] checkboxColumns;
        private final boolean[] timingColumns;
        private final String[] columnNames;

        SheetTableModel(Sheet sheet) {
            this.sheet = sheet;
            this.headerRow = findHeaderRow(sheet);

            int rows = sheet.getLastRowNum() + 1;
            int cols = 1;
            for (Row row : sheet) {
                cols = Math.max(cols, row.getLastCellNum());
            }
            this.rowCount = Math.max(rows, 1);
            this.columnCount = Math.max(cols, 1);
            this.checkboxColumns = new boolean[columnCount];
            this.timingColumns = new boolean[columnCount];
            this.columnNames = new String[columnCount];

            for (int c = 0; c < columnCount; c++) {
                String header = headerText(c);
                columnNames[c] = header.isEmpty() ? columnLetter(c) : header;
                checkboxColumns[c] = isCheckboxHeader(header) || columnHasBooleanCells(c);
                String lowerHeader = header.toLowerCase(Locale.ROOT).trim();
                timingColumns[c] = lowerHeader.contains("seed time")
                        || lowerHeader.equals("time");
            }
        }

        private String headerText(int column) {
            if (headerRow < 0) {
                return "";
            }
            Row row = sheet.getRow(headerRow);
            if (row == null) {
                return "";
            }
            return cellDisplayText(row.getCell(column)).trim();
        }

        private boolean columnHasBooleanCells(int column) {
            for (Row row : sheet) {
                if (row.getRowNum() <= headerRow) {
                    continue;
                }
                Cell cell = row.getCell(column);
                if (cell != null && cell.getCellType() == CellType.BOOLEAN) {
                    return true;
                }
            }
            return false;
        }

        boolean isCheckboxCell(int rowIndex, int columnIndex) {
            if (!checkboxColumns[columnIndex]) {
                return false;
            }
            return headerRow < 0 || rowIndex > headerRow;
        }

        int preferredColumnWidth(int column) {
            int max = columnNames.length > column ? columnNames[column].length() : 8;
            int limit = Math.min(rowCount, 120);
            for (int r = 0; r < limit; r++) {
                Object value = getValueAt(r, column);
                String text = value == null ? "" : value.toString();
                max = Math.max(max, text.length());
            }
            return Math.min(360, Math.max(70, max * 7 + 16));
        }

        @Override
        public int getRowCount() {
            return rowCount;
        }

        @Override
        public int getColumnCount() {
            return columnCount;
        }

        @Override
        public String getColumnName(int column) {
            return column < columnNames.length ? columnNames[column] : columnLetter(column);
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return String.class;
        }

        @Override
        public boolean isCellEditable(int rowIndex, int columnIndex) {
            // Checkbox cells are toggled by the table mouse listener so a
            // single click changes the value without opening a text editor.
            return !isCheckboxCell(rowIndex, columnIndex);
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            Row row = sheet.getRow(rowIndex);
            Cell cell = row == null ? null : row.getCell(columnIndex);
            if (isCheckboxCell(rowIndex, columnIndex)) {
                return cellToBoolean(cell);
            }
            String text = cellDisplayText(cell);
            if (columnIndex < timingColumns.length && timingColumns[columnIndex]) {
                return UI.formatTiming(text);
            }
            return text;
        }

        @Override
        public void setValueAt(Object aValue, int rowIndex, int columnIndex) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) {
                row = sheet.createRow(rowIndex);
            }
            Cell cell = row.getCell(columnIndex);
            CellType previousType = cell == null ? CellType.BLANK : cell.getCellType();
            if (cell == null) {
                cell = row.createCell(columnIndex);
            }
            if (isCheckboxCell(rowIndex, columnIndex)) {
                boolean checked = aValue instanceof Boolean
                        ? (Boolean) aValue
                        : parseBoolean(aValue == null ? "" : aValue.toString());
                cell.setCellValue(checked);
            } else {
                String text = aValue == null ? "" : aValue.toString().trim();
                if (columnIndex < timingColumns.length && timingColumns[columnIndex]) {
                    text = UI.formatTiming(text);
                }
                if (previousType == CellType.NUMERIC) {
                    try {
                        cell.setCellValue(Double.parseDouble(text));
                    } catch (NumberFormatException ignored) {
                        cell.setCellValue(text);
                    }
                } else {
                    cell.setCellValue(text);
                }
            }
            dirty = true;
            if (statusLabel != null) {
                statusLabel.setText("Modified " + sheet.getSheetName()
                        + " - click Save to write changes.");
            }
            fireTableRowsUpdated(rowIndex, rowIndex);
        }

        private String cellDisplayText(Cell cell) {
            if (cell == null) {
                return "";
            }
            try {
                CellType type = cell.getCellType();
                if (type == CellType.BOOLEAN) {
                    return cell.getBooleanCellValue() ? "TRUE" : "FALSE";
                }
                if (type == CellType.FORMULA) {
                    return formatter.formatCellValue(cell, evaluator);
                }
                if (type == CellType.NUMERIC) {
                    return UI.numberText(cell.getNumericCellValue());
                }
                if (type == CellType.STRING) {
                    return cell.getStringCellValue();
                }
                return formatter.formatCellValue(cell);
            } catch (RuntimeException e) {
                return "";
            }
        }
    }

    private static int findHeaderRow(Sheet sheet) {
        int bestRow = -1;
        int bestScore = 0;
        for (int r = 0; r <= Math.min(sheet.getLastRowNum(), 100); r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            int score = 0;
            for (Cell cell : row) {
                String text = rawCellText(cell).toLowerCase(Locale.ROOT).trim();
                if (text.isEmpty()) {
                    continue;
                }
                if (text.contains("last name") || text.contains("first name")) {
                    score += 2;
                } else if (text.equals("event #") || text.startsWith("stroke")
                        || text.startsWith("gender") || text.startsWith("length")
                        || text.contains("age group") || text.contains("participant")
                        || text.contains("seed time") || text.equals("relay")
                        || text.equals("isrelay") || text.contains("isrelay")
                        || text.contains("isparticipating")
                        || EVENT_SELECTION_HEADER.matcher(text).matches()) {
                    score++;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                bestRow = r;
            }
        }
        return bestRow;
    }

    private static String rawCellText(Cell cell) {
        if (cell == null) {
            return "";
        }
        try {
            if (cell.getCellType() == CellType.STRING) {
                return cell.getStringCellValue();
            }
            return new DataFormatter(Locale.ROOT).formatCellValue(cell);
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static boolean isCheckboxHeader(String header) {
        String text = header == null ? "" : header.toLowerCase(Locale.ROOT)
                .replace('_', ' ').replaceAll("\\s+", " ").trim();
        if (text.isEmpty()) {
            return false;
        }
        boolean relayColumn = text.contains("relay")
                && !text.contains("participant")
                && !text.contains("swimmer")
                && !text.contains("#");
        boolean participatingColumn = text.contains("participat")
                || text.contains("is participating")
                || text.contains("isparticipating");
        boolean eventSelectionColumn = EVENT_SELECTION_HEADER.matcher(text).matches();
        return relayColumn || participatingColumn || eventSelectionColumn;
    }

    private static boolean cellToBoolean(Cell cell) {
        if (cell == null) {
            return false;
        }
        try {
            CellType type = cell.getCellType();
            if (type == CellType.BOOLEAN) {
                return cell.getBooleanCellValue();
            }
            if (type == CellType.NUMERIC) {
                return cell.getNumericCellValue() != 0;
            }
            if (type == CellType.STRING) {
                return parseBoolean(cell.getStringCellValue());
            }
            if (type == CellType.FORMULA) {
                CellType cached = cell.getCachedFormulaResultType();
                if (cached == CellType.BOOLEAN) {
                    return cell.getBooleanCellValue();
                }
                if (cached == CellType.NUMERIC) {
                    return cell.getNumericCellValue() != 0;
                }
                return parseBoolean(cell.getStringCellValue());
            }
        } catch (RuntimeException ignored) {
            return false;
        }
        return false;
    }

    private static boolean parseBoolean(String value) {
        String text = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        return text.equals("true") || text.equals("1") || text.equals("yes")
                || text.equals("y") || text.equals("x") || text.equals("checked");
    }

    private static String columnLetter(int column) {
        StringBuilder sb = new StringBuilder();
        int c = column;
        while (c >= 0) {
            sb.insert(0, (char) ('A' + (c % 26)));
            c = c / 26 - 1;
        }
        return sb.toString();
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
