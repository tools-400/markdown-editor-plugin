/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.editor;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.IRewriteTarget;
import org.eclipse.jface.text.ITextViewerExtension;
import org.eclipse.jface.text.TextUtilities;
import org.eclipse.jface.text.source.ISourceViewer;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.custom.VerifyKeyListener;
import org.eclipse.swt.events.VerifyEvent;
import org.eclipse.swt.graphics.Point;

import de.tools400.markdowneditor.MarkdownEditorPlugin;
import de.tools400.markdowneditor.syntax.MarkdownPartitionScanner;
import de.tools400.markdowneditor.table.MarkdownTable;
import de.tools400.markdowneditor.table.TableChange;

/**
 * Moves from cell to cell of a table with Tab and Shift+Tab and formats the
 * table. Everywhere else the keys keep their meaning.
 */
class TableKeyListener implements VerifyKeyListener {

    private final MarkdownSourceEditor editor;
    private final ISourceViewer viewer;

    TableKeyListener(MarkdownSourceEditor anEditor, ISourceViewer aViewer) {
        editor = anEditor;
        viewer = aViewer;
    }

    @Override
    public void verifyKey(VerifyEvent anEvent) {

        int modifiers = anEvent.stateMask & SWT.MODIFIER_MASK;
        if (!anEvent.doit || anEvent.character != SWT.TAB || (modifiers != SWT.NONE && modifiers != SWT.SHIFT)) {
            return;
        }

        try {
            if (move(modifiers == SWT.NONE)) {
                anEvent.doit = false;
            }
        } catch (BadLocationException e) {
            MarkdownEditorPlugin.getDefault().logError("Could not format the table.", e); //$NON-NLS-1$
        }
    }

    /**
     * Moves to the next or previous cell.
     *
     * @return <code>false</code>, if the caret is not in a table
     */
    private boolean move(boolean anIsForward) throws BadLocationException {

        if (!isOneCaret() || !editor.isEditorInputModifiable() || findChange(anIsForward) == null) {
            return false;
        }

        // Can change the document, e.g. when the file is checked out
        if (editor.validateEditorInputState()) {
            Change change = findChange(anIsForward);
            if (change != null && !change.table.isEmpty()) {
                apply(change);
            }
        }

        return true;
    }

    private boolean isOneCaret() {
        StyledText text = viewer.getTextWidget();
        // Two values for each selection
        return !text.getBlockSelection() && text.getSelectionRanges().length <= 2;
    }

    private Change findChange(boolean anIsForward) throws BadLocationException {

        IDocument document = viewer.getDocument();
        Point selection = viewer.getSelectedRange();
        int line = document.getLineOfOffset(selection.x);
        IRegion region = document.getLineInformation(line);
        boolean isWholeLine = selection.y > 0 && selection.x == region.getOffset() && selection.y >= region.getLength();
        if (isWholeLine || selection.x + selection.y > region.getOffset() + region.getLength() || !isRow(document, line)) {
            return null;
        }

        int firstLine = line;
        while (firstLine > 0 && isRow(document, firstLine - 1)) {
            firstLine--;
        }
        List<String> lines = new ArrayList<>();
        for (int i = firstLine; i < document.getNumberOfLines() && isRow(document, i); i++) {
            lines.add(getLine(document, i));
        }

        TableChange table = MarkdownTable.move(lines, line - firstLine, selection.x - region.getOffset(), anIsForward);
        return table == null ? null : new Change(firstLine + table.getFirstLine(), firstLine + lines.size() - 1, table);
    }

    /** Applies a change as one step for undo. */
    private void apply(Change aChange) throws BadLocationException {

        IDocument document = viewer.getDocument();
        List<String> lines = aChange.table.getLines();

        IRewriteTarget target = ((ITextViewerExtension)viewer).getRewriteTarget();
        target.beginCompoundChange();
        try {
            for (int i = 0; i < lines.size(); i++) {
                int line = aChange.firstLine + i;
                if (line <= aChange.lastLine) {
                    replaceLine(document, line, lines.get(i));
                } else {
                    IRegion lastLine = document.getLineInformation(line - 1);
                    // The last line of a document has no delimiter
                    document.replace(lastLine.getOffset() + lastLine.getLength(), 0, document.getLineDelimiter(line - 2) + lines.get(i));
                }
            }
        } finally {
            target.endCompoundChange();
        }

        int offset = document.getLineOffset(aChange.firstLine + aChange.table.getSelectedLine()) + aChange.table.getSelectionOffset();
        int length = aChange.table.getSelectionLength();
        // The caret is at the start of the cell
        viewer.setSelectedRange(offset + length, -length);
        viewer.revealRange(offset, length);
    }

    /**
     * Replaces the part of a line, that is different. Bookmarks and other
     * positions in the rest of the table are kept.
     */
    private void replaceLine(IDocument aDocument, int aLine, String aText) throws BadLocationException {

        String oldText = getLine(aDocument, aLine);
        int maxLength = Math.min(oldText.length(), aText.length());
        int start = 0;
        while (start < maxLength && oldText.charAt(start) == aText.charAt(start)) {
            start++;
        }
        int end = 0;
        while (end < maxLength - start && oldText.charAt(oldText.length() - 1 - end) == aText.charAt(aText.length() - 1 - end)) {
            end++;
        }

        if (start < oldText.length() || start < aText.length()) {
            aDocument.replace(aDocument.getLineOffset(aLine) + start, oldText.length() - start - end, aText.substring(start, aText.length() - end));
        }
    }

    private boolean isRow(IDocument aDocument, int aLine) throws BadLocationException {
        return MarkdownTable.isRow(getLine(aDocument, aLine)) && !MarkdownPartitionScanner.CODE_BLOCK
            .equals(TextUtilities.getContentType(aDocument, MarkdownPartitionScanner.PARTITIONING, aDocument.getLineOffset(aLine), false));
    }

    private String getLine(IDocument aDocument, int aLine) throws BadLocationException {
        IRegion line = aDocument.getLineInformation(aLine);
        return aDocument.get(line.getOffset(), line.getLength());
    }

    /** Change of a table with its lines in the document. */
    private static class Change {

        private final int firstLine;
        private final int lastLine;
        private final TableChange table;

        Change(int aFirstLine, int aLastLine, TableChange aTable) {
            firstLine = aFirstLine;
            lastLine = aLastLine;
            table = aTable;
        }
    }
}
