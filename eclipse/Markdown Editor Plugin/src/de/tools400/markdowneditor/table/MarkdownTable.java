/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.table;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Moves between the cells of a table and formats the table at the same time. A
 * table has a header, a delimiter row and any number of data rows, and all of
 * its lines start with a pipe.
 */
public final class MarkdownTable {

    private static final int HEADER = 0;
    private static final int DELIMITER_ROW = 1;
    private static final int FIRST_DATA_ROW = 2;

    private static final int MIN_WIDTH = 3;
    /** A longer cell does not make the other cells of its column wider. */
    private static final int MAX_WIDTH = 80;

    private final int firstLine;
    private final List<TableRow> rows;
    private final int columnCount;

    private MarkdownTable(int aFirstLine, List<TableRow> someRows) {
        firstLine = aFirstLine;
        rows = someRows;
        columnCount = Math.max(someRows.get(HEADER).getCellCount(), someRows.get(DELIMITER_ROW).getCellCount());
    }

    /** Tells whether a line can be the row of a table. */
    public static boolean isRow(String aLine) {
        return TableRow.isRow(aLine);
    }

    /**
     * Moves to the next or previous cell. The delimiter row is skipped. After
     * the last cell a new row is added.
     *
     * @param someLines - successive lines, all of them rows
     * @param aLine - index of the line with the caret
     * @param anOffset - offset of the caret in the line
     * @param anIsForward - <code>true</code> for the next cell
     * @return the change, or <code>null</code>, if the caret is not in a table
     */
    public static TableChange move(List<String> someLines, int aLine, int anOffset, boolean anIsForward) {

        MarkdownTable table = find(someLines);
        if (table == null || aLine < table.firstLine) {
            return null;
        }

        int row = aLine - table.firstLine;
        int cell = table.rows.get(row).getCellAt(anOffset);

        return anIsForward ? table.moveForward(row, cell) : table.moveBackward(row, cell);
    }

    /** The line above the first delimiter row is the header. */
    private static MarkdownTable find(List<String> someLines) {

        List<TableRow> rows = new ArrayList<>();
        for (String line : someLines) {
            rows.add(new TableRow(line));
        }

        for (int i = 1; i < rows.size(); i++) {
            if (rows.get(i).isDelimiterRow()) {
                return new MarkdownTable(i - 1, new ArrayList<>(rows.subList(i - 1, rows.size())));
            }
        }

        return null;
    }

    private TableChange moveForward(int aRow, int aCell) {

        if (aRow != DELIMITER_ROW && aCell + 1 < getCellCount(aRow)) {
            return format(aRow, aCell + 1);
        }

        int row = Math.max(aRow + 1, FIRST_DATA_ROW);
        if (row == rows.size()) {
            rows.add(new TableRow(rows.get(row - 1).getIndentation() + "|")); //$NON-NLS-1$
        }

        return format(row, 0);
    }

    private TableChange moveBackward(int aRow, int aCell) {

        if (aRow != DELIMITER_ROW && aCell > 0) {
            return format(aRow, aCell - 1);
        }

        if (aRow == HEADER) {
            return TableChange.NONE;
        }

        int row = aRow <= FIRST_DATA_ROW ? HEADER : aRow - 1;
        return format(row, getCellCount(row) - 1);
    }

    /** Missing cells are added, additional ones are kept. */
    private int getCellCount(int aRow) {
        return Math.max(columnCount, rows.get(aRow).getCellCount());
    }

    private TableChange format(int aSelectedRow, int aSelectedCell) {

        int[] widths = getWidths();

        List<String> lines = new ArrayList<>();
        int selectionOffset = 0;
        for (int row = 0; row < rows.size(); row++) {
            StringBuilder line = new StringBuilder(rows.get(row).getIndentation()).append('|');
            for (int cell = 0; cell < getCellCount(row); cell++) {
                line.append(' ');
                int textOffset;
                if (row == DELIMITER_ROW) {
                    textOffset = line.length();
                    appendDelimiter(line, rows.get(row).getCell(cell), widths[cell]);
                } else {
                    textOffset = appendCell(line, rows.get(row).getCell(cell), rows.get(DELIMITER_ROW).getCell(cell), widths[cell]);
                }
                if (row == aSelectedRow && cell == aSelectedCell) {
                    selectionOffset = textOffset;
                }
                line.append(" |"); //$NON-NLS-1$
            }
            lines.add(line.toString());
        }

        return new TableChange(firstLine, lines, aSelectedRow, selectionOffset, rows.get(aSelectedRow).getCell(aSelectedCell).length());
    }

    private int[] getWidths() {

        int cellCount = 0;
        for (int row = 0; row < rows.size(); row++) {
            cellCount = Math.max(cellCount, getCellCount(row));
        }

        int[] widths = new int[cellCount];
        Arrays.fill(widths, MIN_WIDTH);
        for (int row = 0; row < rows.size(); row++) {
            for (int cell = 0; row != DELIMITER_ROW && cell < getCellCount(row); cell++) {
                widths[cell] = Math.max(widths[cell], Math.min(MAX_WIDTH, TextWidth.of(rows.get(row).getCell(cell))));
            }
        }

        return widths;
    }

    private void appendDelimiter(StringBuilder aLine, String aDelimiter, int aWidth) {
        boolean isStart = aDelimiter.startsWith(":"); //$NON-NLS-1$
        boolean isEnd = aDelimiter.endsWith(":"); //$NON-NLS-1$
        aLine.append(isStart ? ':' : '-');
        append(aLine, '-', aWidth - 2);
        aLine.append(isEnd ? ':' : '-');
    }

    /**
     * Appends the text of a cell with the alignment of its column.
     *
     * @return offset of the text in the line
     */
    private int appendCell(StringBuilder aLine, String aText, String aDelimiter, int aWidth) {

        int spaces = Math.max(0, aWidth - TextWidth.of(aText));
        int spacesInFront = 0;
        if (aDelimiter.endsWith(":") && !aText.isEmpty()) { //$NON-NLS-1$
            spacesInFront = aDelimiter.startsWith(":") ? spaces / 2 : spaces; //$NON-NLS-1$
        }

        append(aLine, ' ', spacesInFront);
        int offset = aLine.length();
        aLine.append(aText);
        append(aLine, ' ', spaces - spacesInFront);

        return offset;
    }

    private void append(StringBuilder aLine, char aCharacter, int aCount) {
        for (int i = 0; i < aCount; i++) {
            aLine.append(aCharacter);
        }
    }
}
