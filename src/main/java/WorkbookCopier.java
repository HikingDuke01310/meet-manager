
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// ============================================================
// WORKBOOK COPIER
// ============================================================

public class WorkbookCopier {

    // ========================================================
    // ANALYSE WORKBOOK
    // ========================================================

    WorkbookBlueprint analyse(Path source) throws Exception {

        try (InputStream input = Files.newInputStream(source)) {

            return analyse(input);
        }
    }

    WorkbookBlueprint analyse(InputStream input) throws Exception {

        WorkbookBlueprint blueprint = new WorkbookBlueprint();

        try (Workbook workbook = WorkbookFactory.create(input)) {

            for (int i = 0; i < workbook.getNumCellStyles(); i++) {

                CellStyle originalStyle =
                        workbook.getCellStyleAt(i);

                Font originalFont =
                        workbook.getFontAt(originalStyle.getFontIndex());

                blueprint.styles.add(
                        new StyleBlueprint(originalStyle, originalFont)
                );
            }

            for (int s = 0; s < workbook.getNumberOfSheets(); s++) {

                Sheet sheet = workbook.getSheetAt(s);

                SheetBlueprint sheetBlueprint = new SheetBlueprint();

                sheetBlueprint.name = sheet.getSheetName();

                sheetBlueprint.hidden = workbook.isSheetHidden(s);

                sheetBlueprint.veryHidden =
                        workbook.isSheetVeryHidden(s);

                sheetBlueprint.defaultColumnWidth =
                        sheet.getDefaultColumnWidth();

                sheetBlueprint.defaultRowHeight =
                        sheet.getDefaultRowHeight();

                for (int c = 0; c < 16384; c++) {

                    int width = sheet.getColumnWidth(c);

                    boolean hidden = sheet.isColumnHidden(c);

                    if (width != sheet.getDefaultColumnWidth() * 256
                            || hidden) {

                        sheetBlueprint.columnWidths.put(c, width);
                        sheetBlueprint.hiddenColumns.put(c, hidden);
                    }
                }

                for (Row row : sheet) {

                    RowBlueprint rowBlueprint = new RowBlueprint();

                    rowBlueprint.index = row.getRowNum();
                    rowBlueprint.height = row.getHeight();
                    rowBlueprint.hidden = row.getZeroHeight();

                    for (Cell cell : row) {

                        CellBlueprint cb = new CellBlueprint();

                        cb.column = cell.getColumnIndex();
                        cb.type = cell.getCellType();
                        cb.styleIndex = cell.getCellStyle().getIndex();

                        switch (cell.getCellType()) {

                            case STRING:
                                cb.stringValue = cell.getStringCellValue();
                                break;

                            case NUMERIC:
                                cb.numericValue = cell.getNumericCellValue();
                                break;

                            case BOOLEAN:
                                cb.booleanValue = cell.getBooleanCellValue();
                                break;

                            case FORMULA:
                                cb.formula = cell.getCellFormula();
                                break;

                            case ERROR:
                                cb.errorValue = cell.getErrorCellValue();
                                break;

                            default:
                                break;
                        }

                        rowBlueprint.cells.add(cb);
                    }

                    sheetBlueprint.rows.add(rowBlueprint);
                }

                for (int m = 0; m < sheet.getNumMergedRegions(); m++) {
                    sheetBlueprint.mergedRegions.add(
                            sheet.getMergedRegion(m).copy()
                    );
                }

                blueprint.sheets.add(sheetBlueprint);
            }
        }

        return blueprint;
    }

    // ========================================================
    // SET CELL VALUE
    // ========================================================

    void setCellValue(
            WorkbookBlueprint blueprint,
            String sheetName,
            String cellReference,
            String value
    ) {

        SheetBlueprint targetSheet = null;

        for (SheetBlueprint sheet : blueprint.sheets) {

            if (sheet.name.equalsIgnoreCase(sheetName)) {
                targetSheet = sheet;
                break;
            }
        }

        if (targetSheet == null) {
            throw new IllegalArgumentException(
                    "Worksheet not found: " + sheetName
            );
        }

        int[] coordinates = parseCellReference(cellReference);

        int rowIndex = coordinates[0];
        int columnIndex = coordinates[1];

        RowBlueprint targetRow = null;

        for (RowBlueprint row : targetSheet.rows) {

            if (row.index == rowIndex) {
                targetRow = row;
                break;
            }
        }

        if (targetRow == null) {

            targetRow = new RowBlueprint();

            targetRow.index = rowIndex;

            targetSheet.rows.add(targetRow);
        }

        CellBlueprint targetCell = null;

        for (CellBlueprint cell : targetRow.cells) {

            if (cell.column == columnIndex) {
                targetCell = cell;
                break;
            }
        }

        if (targetCell == null) {

            targetCell = new CellBlueprint();

            targetCell.column = columnIndex;

            targetRow.cells.add(targetCell);
        }

        targetCell.type = CellType.STRING;

        targetCell.stringValue = value;

        targetCell.formula = null;
    }

    // ========================================================
    // PARSE EXCEL CELL REFERENCE
    // ========================================================

    private int[] parseCellReference(String reference) {

        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException(
                    "Cell reference cannot be empty."
            );
        }

        String normalized = reference.trim().toUpperCase();

        int position = 0;

        int column = 0;

        while (position < normalized.length()
                && Character.isLetter(normalized.charAt(position))) {

            column = column * 26
                    + normalized.charAt(position) - 'A' + 1;

            position++;
        }

        if (position == 0 || position == normalized.length()) {
            throw new IllegalArgumentException(
                    "Invalid cell reference: " + reference
            );
        }

        String rowPart = normalized.substring(position);

        if (!rowPart.matches("[0-9]+")) {
            throw new IllegalArgumentException(
                    "Invalid cell reference: " + reference
            );
        }

        int row = Integer.parseInt(rowPart) - 1;

        column--;

        if (row < 0 || row > 1048575
                || column < 0 || column > 16383) {

            throw new IllegalArgumentException(
                    "Cell reference outside Excel limits: " + reference
            );
        }

        return new int[]{row, column};
    }

    // ========================================================
    // SAVE WORKBOOK
    // ========================================================

    static void saveWorkbook(Workbook workbook, Path destination) throws Exception {

        Path parent = destination.getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        try (OutputStream output = Files.newOutputStream(destination)) {
            workbook.write(output);
        }
    }

    // ========================================================
    // GENERATE WORKBOOK
    // ========================================================

    void generate(
            WorkbookBlueprint blueprint,
            Path destination
    ) throws Exception {

        Path parent = destination.getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        try (Workbook workbook = new XSSFWorkbook()) {

            CellStyle[] styles =
                    new CellStyle[blueprint.styles.size()];

            for (int i = 0; i < blueprint.styles.size(); i++) {
                styles[i] = blueprint.styles.get(i).create(workbook);
            }

            for (SheetBlueprint sb : blueprint.sheets) {

                Sheet sheet = workbook.createSheet(sb.name);

                sheet.setDefaultColumnWidth(sb.defaultColumnWidth);
                sheet.setDefaultRowHeight(sb.defaultRowHeight);

                for (Map.Entry<Integer, Integer> entry :
                        sb.columnWidths.entrySet()) {

                    sheet.setColumnWidth(
                            entry.getKey(),
                            entry.getValue()
                    );
                }

                for (Map.Entry<Integer, Boolean> entry :
                        sb.hiddenColumns.entrySet()) {

                    sheet.setColumnHidden(
                            entry.getKey(),
                            entry.getValue()
                    );
                }

                for (RowBlueprint rb : sb.rows) {

                    Row row = sheet.createRow(rb.index);

                    row.setHeight(rb.height);
                    row.setZeroHeight(rb.hidden);

                    for (CellBlueprint cb : rb.cells) {

                        Cell cell = row.createCell(cb.column);

                        if (cb.styleIndex >= 0
                                && cb.styleIndex < styles.length) {

                            cell.setCellStyle(styles[cb.styleIndex]);
                        }

                        switch (cb.type) {

                            case STRING:
                                cell.setCellValue(cb.stringValue);
                                break;

                            case NUMERIC:
                                cell.setCellValue(cb.numericValue);
                                break;

                            case BOOLEAN:
                                cell.setCellValue(cb.booleanValue);
                                break;

                            case FORMULA:
                                cell.setCellFormula(cb.formula);
                                break;

                            case ERROR:
                                cell.setCellErrorValue(cb.errorValue);
                                break;

                            case BLANK:
                                cell.setBlank();
                                break;

                            default:
                                break;
                        }
                    }
                }

                for (CellRangeAddress region : sb.mergedRegions) {
                    sheet.addMergedRegion(region.copy());
                }
            }

            for (int i = 0; i < blueprint.sheets.size(); i++) {

                SheetBlueprint sb = blueprint.sheets.get(i);

                if (sb.veryHidden) {
                    workbook.setSheetVisibility(
                            i, SheetVisibility.VERY_HIDDEN
                    );
                } else if (sb.hidden) {
                    workbook.setSheetVisibility(
                            i, SheetVisibility.HIDDEN
                    );
                }
            }

            workbook.setForceFormulaRecalculation(true);

            try (OutputStream output =
                         Files.newOutputStream(destination)) {

                workbook.write(output);
            }
        }
    }
}

// ============================================================
// WORKBOOK BLUEPRINT
// ============================================================

class WorkbookBlueprint {

    List<SheetBlueprint> sheets = new ArrayList<>();

    List<StyleBlueprint> styles = new ArrayList<>();
}

// ============================================================
// SHEET BLUEPRINT
// ============================================================

class SheetBlueprint {

    String name;

    boolean hidden;
    boolean veryHidden;

    int defaultColumnWidth;
    short defaultRowHeight;

    List<RowBlueprint> rows = new ArrayList<>();

    List<CellRangeAddress> mergedRegions = new ArrayList<>();

    Map<Integer, Integer> columnWidths = new HashMap<>();

    Map<Integer, Boolean> hiddenColumns = new HashMap<>();
}

// ============================================================
// ROW BLUEPRINT
// ============================================================

class RowBlueprint {

    int index;

    short height;

    boolean hidden;

    List<CellBlueprint> cells = new ArrayList<>();
}

// ============================================================
// CELL BLUEPRINT
// ============================================================

class CellBlueprint {

    int column;

    CellType type;

    int styleIndex;

    String stringValue;

    String formula;

    double numericValue;

    boolean booleanValue;

    byte errorValue;
}

// ============================================================
// STYLE BLUEPRINT
// ============================================================

class StyleBlueprint {

    private final String dataFormat;

    private final FontBlueprint font;

    private final HorizontalAlignment horizontal;
    private final VerticalAlignment vertical;

    private final boolean wrapText;
    private final boolean shrinkToFit;

    private final short rotation;
    private final short indentation;

    private final BorderStyle borderTop;
    private final BorderStyle borderBottom;
    private final BorderStyle borderLeft;
    private final BorderStyle borderRight;

    private final short borderTopColor;
    private final short borderBottomColor;
    private final short borderLeftColor;
    private final short borderRightColor;

    private final FillPatternType fillPattern;

    private final short fillForegroundColor;
    private final short fillBackgroundColor;

    private final boolean locked;
    private final boolean hidden;

    StyleBlueprint(CellStyle source, Font originalFont) {

        dataFormat = source.getDataFormatString();

        font = new FontBlueprint(originalFont);

        horizontal = source.getAlignment();
        vertical = source.getVerticalAlignment();

        wrapText = source.getWrapText();
        shrinkToFit = source.getShrinkToFit();

        rotation = source.getRotation();
        indentation = source.getIndention();

        borderTop = source.getBorderTop();
        borderBottom = source.getBorderBottom();
        borderLeft = source.getBorderLeft();
        borderRight = source.getBorderRight();

        borderTopColor = source.getTopBorderColor();
        borderBottomColor = source.getBottomBorderColor();
        borderLeftColor = source.getLeftBorderColor();
        borderRightColor = source.getRightBorderColor();

        fillPattern = source.getFillPattern();

        fillForegroundColor = source.getFillForegroundColor();
        fillBackgroundColor = source.getFillBackgroundColor();

        locked = source.getLocked();
        hidden = source.getHidden();
    }

    CellStyle create(Workbook workbook) {

        CellStyle style = workbook.createCellStyle();

        style.setFont(font.create(workbook));

        style.setDataFormat(
                workbook.createDataFormat().getFormat(dataFormat)
        );

        style.setAlignment(horizontal);
        style.setVerticalAlignment(vertical);

        style.setWrapText(wrapText);
        style.setShrinkToFit(shrinkToFit);

        style.setRotation(rotation);
        style.setIndention(indentation);

        style.setBorderTop(borderTop);
        style.setBorderBottom(borderBottom);
        style.setBorderLeft(borderLeft);
        style.setBorderRight(borderRight);

        style.setTopBorderColor(borderTopColor);
        style.setBottomBorderColor(borderBottomColor);
        style.setLeftBorderColor(borderLeftColor);
        style.setRightBorderColor(borderRightColor);

        style.setFillPattern(fillPattern);

        style.setFillForegroundColor(fillForegroundColor);
        style.setFillBackgroundColor(fillBackgroundColor);

        style.setLocked(locked);
        style.setHidden(hidden);

        return style;
    }
}

// ============================================================
// FONT BLUEPRINT
// ============================================================

class FontBlueprint {

    private final String name;

    private final short height;

    private final boolean bold;
    private final boolean italic;
    private final boolean strikeout;

    private final byte underline;

    private final short color;

    private final short typeOffset;

    private final int charset;

    FontBlueprint(Font source) {

        name = source.getFontName();

        height = source.getFontHeight();

        bold = source.getBold();
        italic = source.getItalic();
        strikeout = source.getStrikeout();

        underline = source.getUnderline();

        color = source.getColor();

        typeOffset = source.getTypeOffset();

        charset = source.getCharSet();
    }

    Font create(Workbook workbook) {

        Font font = workbook.createFont();

        font.setFontName(name);
        font.setFontHeight(height);

        font.setBold(bold);
        font.setItalic(italic);
        font.setStrikeout(strikeout);

        font.setUnderline(underline);

        font.setColor(color);

        font.setTypeOffset(typeOffset);

        font.setCharSet(charset);

        return font;
    }
}
