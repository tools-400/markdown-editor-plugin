/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import de.tools400.markdowneditor.table.MarkdownTable;
import de.tools400.markdowneditor.table.TableChange;

/**
 * Tests the moves in tables. The caret is a <code>^</code>, the selected cell
 * is enclosed in <code>«»</code>.
 */
public class MarkdownTableTest {

    @Test
    public void testNextCell() {
        assertNext("|A|Name|\n|---|:-:|\n|1^|xyzzy|", "| A   | Name  |\n| --- | :---: |\n| 1   | «xyzzy» |");
        assertNext("|A|B|\n|-|-|\n|1|2^|\n|3|4|", "| A   | B   |\n| --- | --- |\n| 1   | 2   |\n| «3»   | 4   |");
        assertNext("^| A | B |\n|---|---|", "| A   | «B»   |\n| --- | --- |");
        assertNext("| A | B |\n|---|---|\n| 1^ |  |", "| A   | B   |\n| --- | --- |\n| 1   | «»    |");
    }

    @Test
    public void testNextCellSkipsDelimiterRow() {
        assertNext("| A | B^ |\n|---|---|\n| 1 | 2 |", "| A   | B   |\n| --- | --- |\n| «1»   | 2   |");
        assertNext("| A | B |\n|--^-|--:|\n| 1 | 2 |", "| A   |   B |\n| --- | --: |\n| «1»   |   2 |");
    }

    @Test
    public void testNewRow() {
        assertNext("| A | B |\n|---|---|\n| 1 | 2^ |", "| A   | B   |\n| --- | --- |\n| 1   | 2   |\n| «»    |     |");
        assertNext("| A | B |\n|---|---|\n| 1 | 2 |^", "| A   | B   |\n| --- | --- |\n| 1   | 2   |\n| «»    |     |");
        assertNext("| A | B^ |\n|---|---|", "| A   | B   |\n| --- | --- |\n| «»    |     |");
        assertNext("  | A |\n  |---|\n  | 1^ |", "  | A   |\n  | --- |\n  | 1   |\n  | «»    |");
    }

    @Test
    public void testPreviousCell() {
        assertPrevious("| A | B |\n|---|---|\n| 1 | 2^ |", "| A   | B   |\n| --- | --- |\n| «1»   | 2   |");
        assertPrevious("| A | B |\n|---|---|\n| ^1 | 2 |", "| A   | «B»   |\n| --- | --- |\n| 1   | 2   |");
        assertPrevious("| A | B |\n|-^--|---|\n| 1 | 2 |", "| A   | «B»   |\n| --- | --- |\n| 1   | 2   |");
        assertPrevious("| A |\n|---|\n| 1 |\n| 2^ |", "| A   |\n| --- |\n| «1»   |\n| 2   |");
        TableChange change = move("| ^A | B |\n|---|---|", false);
        assertNotNull(change);
        assertTrue("Nothing before the first cell", change.isEmpty());
    }

    @Test
    public void testAlignment() {
        assertNext("| L | C | R |\n|:--|:-:|--:|\n| abc | abcdef | 12345^ |\n| a | b | 1 |",
            "| L   |   C    |     R |\n| :-- | :----: | ----: |\n| abc | abcdef | 12345 |\n| «a»   |   b    |     1 |");
    }

    @Test
    public void testPipes() {
        // Escaped pipe, also at the end of a row without the last pipe
        assertNext("| A | B |\n|---|---|\n| a \\| b^ | c |", "| A      | B   |\n| ------ | --- |\n| a \\| b | «c»   |");
        assertNext("| A | B\n|---|---\n| x^ | y \\|", "| A   | B    |\n| --- | ---- |\n| x   | «y \\|» |");
        // As on GitHub a pipe in inline code separates cells
        assertNext("| A | B |\n|---|---|\n| `a^|b` |", "| A   | B   |\n| --- | --- |\n| `a  | «b`»  |");
        assertNext("| A | B |\n|---|---|\n| a`^ | y |", "| A   | B   |\n| --- | --- |\n| a`  | «y»   |");
    }

    @Test
    public void testDifferentNumberOfCells() {
        assertNext("| A | B | New^\n|---|---|\n| 1 |", "| A   | B   | New |\n| --- | --- | --- |\n| «1»   |     |     |");
        assertNext("| A |\n|---|\n| 1 | 2^ | 3 |\n| 4 |", "| A   |\n| --- |\n| 1   | 2   | «3»   |\n| 4   |");
    }

    @Test
    public void testLongCells() {
        String text = String.join("", Collections.nCopies(100, "x"));
        String spaces = String.join("", Collections.nCopies(77, " "));
        String line = String.join("", Collections.nCopies(80, "-"));
        assertNext("| A | B |\n|---|---|\n| " + text + "^ | 1 |\n| abc | 2 |",
            "| A" + spaces + "   | B   |\n| " + line + " | --- |\n| " + text + " | «1»   |\n| abc" + spaces + " | 2   |");
    }

    @Test
    public void testWideCharacters() {
        assertNext("| A | B |\n|---|---|\n| \u6F22\u5B57\u6F22^ | y |\n| \uD83E\uDDEA | \u2713 |\n| a\u0308 | \u20AC |",
            "| A      | B   |\n| ------ | --- |\n| \u6F22\u5B57\u6F22 | «y»   |\n| \uD83E\uDDEA     | \u2713   |\n| a\u0308      | \u20AC   |");
    }

    /** The key keeps its meaning. */
    @Test
    public void testNoTable() {
        assertNull(move("| A^ | B |", true));
        assertNull(move("| A^ | B |\n| foo | bar |\n| x | y |", true));
        assertNull(move("| A^ | B |\n|---|   |\n| x | y |", true));
        assertNull(move("|^", true));
        assertNull(move("| text^\n| A | B |\n|---|---|", true));
        assertNext("| text\n| A^ | B |\n|---|---|", "| A   | «B»   |\n| --- | --- |");
    }

    /** A formatted table does not change any more. */
    @Test
    public void testFormattedTable() {
        String[] lines = "| L   |   C    |     R |\n| :-- | :----: | ----: |\n| abc | abcdef | 12345 |\n| a   |   b    |     1 |".split("\n");
        for (int line = 0; line < lines.length; line++) {
            for (int offset = 0; offset < lines[line].length() - 1; offset++) {
                TableChange change = MarkdownTable.move(Arrays.asList(lines), line, offset, true);
                assertEquals(Arrays.asList(lines), change.getLines().subList(0, lines.length));
            }
        }
    }

    private void assertNext(String aText, String anExpectation) {
        assertChange(aText, anExpectation, true);
    }

    private void assertPrevious(String aText, String anExpectation) {
        assertChange(aText, anExpectation, false);
    }

    private void assertChange(String aText, String anExpectation, boolean anIsForward) {
        TableChange change = move(aText, anIsForward);
        assertNotNull("No table: " + aText, change);
        List<String> lines = new ArrayList<>(change.getLines());
        StringBuilder line = new StringBuilder(lines.get(change.getSelectedLine()));
        line.insert(change.getSelectionOffset() + change.getSelectionLength(), '»').insert(change.getSelectionOffset(), '«');
        lines.set(change.getSelectedLine(), line.toString());
        assertEquals(anExpectation, String.join("\n", lines));
    }

    private TableChange move(String aText, boolean anIsForward) {
        List<String> lines = new ArrayList<>(Arrays.asList(aText.split("\n")));
        for (int i = 0; i < lines.size(); i++) {
            int offset = lines.get(i).indexOf('^');
            if (offset >= 0) {
                lines.set(i, lines.get(i).replace("^", ""));
                return MarkdownTable.move(lines, i, offset, anIsForward);
            }
        }
        throw new IllegalArgumentException("No caret: " + aText);
    }
}
