/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.test;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;

import org.junit.Test;

import de.tools400.markdowneditor.syntax.MarkdownLineTokenizer;
import de.tools400.markdowneditor.syntax.MarkdownToken;

public class MarkdownLineTokenizerTest {

    @Test
    public void testHeading() {
        assertTokens("# Title #1  ", "HEADING(# Title #1)");
        assertTokens("###### Level 6", "HEADING(###### Level 6)");
        assertTokens("#", "HEADING(#)");
        assertTokens("=====", "HEADING(=====)");
        assertTokens("####### Level 7");
        assertTokens("#hashtag");
        assertTokens("a = b");
    }

    @Test
    public void testMarkers() {
        assertTokens("- Item", "LIST_MARKER(-)");
        assertTokens("  12. Item", "LIST_MARKER(12.)");
        assertTokens("* [x] Done", "LIST_MARKER(* [x])");
        assertTokens("- [ ] Open", "LIST_MARKER(- [ ])");
        assertTokens("- [link](a.md)", "LIST_MARKER(-)", "LINK([link](a.md))");
        assertTokens("> > # Quote", "QUOTE_MARKER(>)", "QUOTE_MARKER(>)", "HEADING(# Quote)");
        assertTokens("> - Item", "QUOTE_MARKER(>)", "LIST_MARKER(-)");
        assertTokens("-Item");
        assertTokens("2026.Item");
        assertTokens("1234567890. Item");
    }

    @Test
    public void testRuleAndTable() {
        assertTokens("---", "TABLE(---)");
        assertTokens("* * *", "TABLE(* * *)");
        assertTokens("|---|:-:|", "TABLE(|---|:-:|)");
        assertTokens("| A | `b` |", "TABLE(|)", "TABLE(|)", "CODE(`b`)", "TABLE(|)");
        assertTokens("a | b");
    }

    @Test
    public void testEmphasis() {
        assertTokens("a *b* **c** ***d*** ~~e~~", "EMPHASIS(*b*)", "STRONG(**c**)", "STRONG_EMPHASIS(***d***)", "STRIKETHROUGH(~~e~~)");
        assertTokens("**a *b* c**", "STRONG(**a *b* c**)");
        assertTokens("_a_ __b__", "EMPHASIS(_a_)", "STRONG(__b__)");
        assertTokens("snake_case_name");
        assertTokens("2 * 3 * 4");
        assertTokens("*open");
        assertTokens("\\*no\\*");
        assertTokens("*a `*` b*", "EMPHASIS(*a `*` b*)");
    }

    @Test
    public void testCode() {
        assertTokens("a `b` c", "CODE(`b`)");
        assertTokens("``a ` b``", "CODE(``a ` b``)");
        assertTokens("`**a**`", "CODE(`**a**`)");
        assertTokens("`open");
    }

    @Test
    public void testLink() {
        assertTokens("[a](b.md \"c\") d", "LINK([a](b.md \"c\"))");
        assertTokens("![a](b.png)!", "LINK(![a](b.png))");
        assertTokens("[![a](b.svg)](https://c.de)", "LINK([![a](b.svg)](https://c.de))");
        assertTokens("[a](b_(c).md) d", "LINK([a](b_(c).md))");
        assertTokens("[a][b]", "LINK([a][b])");
        assertTokens("[a]: https://b.de", "LINK([a]: https://b.de)");
        assertTokens("<https://a.de>", "LINK(<https://a.de>)");
        assertTokens("[a] b");
        assertTokens("a[0]");
        assertTokens("<b>");
    }

    @Test
    public void testUnusualLines() {
        assertTokens("");
        assertTokens("   ");
        assertTokens("\\");
        assertTokens("a \\");
        assertTokens("![");
        assertTokens("!");
        assertTokens("1");
        assertTokens("-", "LIST_MARKER(-)");
        assertTokens(">", "QUOTE_MARKER(>)");
    }

    /** Must neither fail nor take a noticeable time. */
    @Test(timeout = 20000)
    public void testLongLines() {
        for (String part : new String[] { "[", "`", "*a", "* ", "<", "\\", "|-", "a", "![a](", "_a_ " }) {
            char[] line = new char[5000];
            Arrays.fill(line, 'x');
            new MarkdownLineTokenizer().tokenize(new String(line).replace("x", part));
        }

        char[] line = new char[1000000];
        Arrays.fill(line, '[');
        assertEquals("No colors in a very long line", 0, new MarkdownLineTokenizer().tokenize(new String(line)).size());
    }

    private void assertTokens(String aLine, String... anExpectation) {
        StringBuilder actual = new StringBuilder();
        for (MarkdownToken token : new MarkdownLineTokenizer().tokenize(aLine)) {
            actual.append(token.getType()).append('(').append(aLine.substring(token.getOffset(), token.getEnd())).append(")\n");
        }
        StringBuilder expected = new StringBuilder();
        for (String token : anExpectation) {
            expected.append(token).append('\n');
        }
        assertEquals(aLine, expected.toString(), actual.toString());
    }
}
