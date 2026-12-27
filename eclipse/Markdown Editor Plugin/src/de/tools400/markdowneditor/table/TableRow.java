/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.table;

import java.util.ArrayList;
import java.util.List;

/**
 * Row of a table, that starts with a pipe. As on GitHub each pipe without a
 * backslash in front of it separates two cells, even in inline code.
 */
final class TableRow {

    private final String indentation;
    private final List<String> cells = new ArrayList<>();
    /** Offset of the pipe behind each cell, or the end of the text. */
    private final List<Integer> cellEnds = new ArrayList<>();

    TableRow(String aLine) {

        int start = getIndentation(aLine);
        int end = aLine.length();
        while (end > start && Character.isWhitespace(aLine.charAt(end - 1))) {
            end--;
        }
        indentation = aLine.substring(0, start);

        int cellStart = start + 1;
        for (int i = cellStart; i < end; i++) {
            char character = aLine.charAt(i);
            if (character == '\\' && i + 1 < end && aLine.charAt(i + 1) == '|') {
                i++;
            } else if (character == '|') {
                addCell(aLine, cellStart, i);
                cellStart = i + 1;
            }
        }
        if (cellStart < end || cells.isEmpty()) {
            addCell(aLine, cellStart, end);
        }
    }

    /** Tells whether a line can be the row of a table. */
    static boolean isRow(String aLine) {
        int start = getIndentation(aLine);
        return start < aLine.length() && aLine.charAt(start) == '|';
    }

    String getIndentation() {
        return indentation;
    }

    int getCellCount() {
        return cells.size();
    }

    /**
     * Returns the text of a cell without the spaces around it, or an empty
     * text, if the row has fewer cells.
     */
    String getCell(int anIndex) {
        return anIndex < cells.size() ? cells.get(anIndex) : ""; //$NON-NLS-1$
    }

    /** Returns the cell at an offset of the line. */
    int getCellAt(int anOffset) {
        for (int i = 0; i < cellEnds.size(); i++) {
            if (anOffset <= cellEnds.get(i)) {
                return i;
            }
        }
        return cells.size() - 1;
    }

    /** Tells whether the row separates the header from the data. */
    boolean isDelimiterRow() {
        for (String cell : cells) {
            if (!cell.matches(":?-+:?")) { //$NON-NLS-1$
                return false;
            }
        }
        return true;
    }

    private void addCell(String aLine, int aStart, int anEnd) {
        cells.add(aLine.substring(aStart, anEnd).trim());
        cellEnds.add(anEnd);
    }

    private static int getIndentation(String aLine) {
        int offset = 0;
        while (offset < aLine.length() && Character.isWhitespace(aLine.charAt(offset))) {
            offset++;
        }
        return offset;
    }
}
