/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.table;

import java.util.Collections;
import java.util.List;

/**
 * Result of a move from one cell of a table to another: the formatted lines of
 * the table and the text of the cell, that has to be selected.
 */
public final class TableChange {

    /** There is no cell to move to. */
    static final TableChange NONE = new TableChange(0, Collections.<String> emptyList(), 0, 0, 0);

    private final int firstLine;
    private final List<String> lines;
    private final int selectedLine;
    private final int selectionOffset;
    private final int selectionLength;

    TableChange(int aFirstLine, List<String> someLines, int aSelectedLine, int aSelectionOffset, int aSelectionLength) {
        firstLine = aFirstLine;
        lines = someLines;
        selectedLine = aSelectedLine;
        selectionOffset = aSelectionOffset;
        selectionLength = aSelectionLength;
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    /** Returns the index of the header in the lines, that were examined. */
    public int getFirstLine() {
        return firstLine;
    }

    /**
     * Returns the lines of the table, starting with the header. A line at the
     * end can be new.
     */
    public List<String> getLines() {
        return lines;
    }

    /** Returns the index of the line with the selected cell in the lines. */
    public int getSelectedLine() {
        return selectedLine;
    }

    public int getSelectionOffset() {
        return selectionOffset;
    }

    public int getSelectionLength() {
        return selectionLength;
    }
}
