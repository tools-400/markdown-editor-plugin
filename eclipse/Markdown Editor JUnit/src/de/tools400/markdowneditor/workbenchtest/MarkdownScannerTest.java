/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.workbenchtest;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

import org.eclipse.jface.text.Document;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.ITypedRegion;
import org.eclipse.jface.text.rules.FastPartitioner;
import org.eclipse.jface.text.rules.IToken;
import org.eclipse.jface.text.rules.Token;
import org.junit.Test;

import de.tools400.markdowneditor.syntax.MarkdownPartitionScanner;
import de.tools400.markdowneditor.syntax.MarkdownTokenScanner;
import de.tools400.markdowneditor.syntax.MarkdownTokenType;

/**
 * Tests the scanners, that split a document into code blocks and tokens. Runs
 * as JUnit Plug-in Test, because the documents of Eclipse need the Java of RDi.
 */
public class MarkdownScannerTest {

    @Test
    public void testCodeBlocks() throws Exception {
        assertCodeBlocks("a\n```java\n# b\n```\nc", "```java\n# b\n```\n");
        assertCodeBlocks("~~~\n```\n~~~\n````\n```\n````", "~~~\n```\n~~~\n", "````\n```\n````");
        assertCodeBlocks("1. a\n    ```\n    b\n    ```\n", "    ```\n    b\n    ```\n");
        assertCodeBlocks("a\r\n```\r\nb", "```\r\nb");
        assertCodeBlocks("```inline``` text\n``\n");
        assertCodeBlocks("");
    }

    @Test
    public void testCodeBlocksAfterChanges() throws Exception {
        assertCodeBlocksAfterChanges("\n");
        assertCodeBlocksAfterChanges("\r\n");
    }

    /**
     * Changes a document at random: the partitions must always be those of a
     * new document with the same text. As in the editor, no change splits a
     * line delimiter. The lines of an Eclipse document can be wrong then.
     */
    private void assertCodeBlocksAfterChanges(String aDelimiter) throws Exception {
        String[] parts = { "```\n", "```", "`", "~~~\n", "\n", "a", "text\n", "```java\n", "    " };
        for (int seed = 0; seed < 300; seed++) {
            Random random = new Random(seed);
            IDocument document = createDocument("a\n```\nb\n```\nc\n~~~\nd\n~~~\n".replace("\n", aDelimiter));
            for (int i = 0; i < 60; i++) {
                int offset = random.nextInt(document.getLength() + 1);
                int length = random.nextInt(3) == 0 ? Math.min(random.nextInt(8), document.getLength() - offset) : 0;
                if (isInDelimiter(document.get(), offset) || isInDelimiter(document.get(), offset + length)) {
                    continue;
                }
                String text = random.nextInt(4) == 0 ? "" : parts[random.nextInt(parts.length)].replace("\n", aDelimiter);
                document.replace(offset, length, text);
                assertArrayEquals("Seed " + seed + ", change " + i + ": " + document.get(), getPartitions(createDocument(document.get())),
                    getPartitions(document));
            }
        }
    }

    private boolean isInDelimiter(String aText, int anOffset) {
        return anOffset > 0 && anOffset < aText.length() && aText.charAt(anOffset - 1) == '\r' && aText.charAt(anOffset) == '\n';
    }

    @Test
    public void testTokensHaveNoGaps() throws Exception {

        Map<MarkdownTokenType, IToken> styles = new EnumMap<>(MarkdownTokenType.class);
        for (MarkdownTokenType type : MarkdownTokenType.values()) {
            styles.put(type, new Token(type));
        }

        String text = "# Title\r\n\r\nText **bold** `code`\r\n- Item\n\n| a | b |\nEnd *it*";
        IDocument document = new Document(text);
        MarkdownTokenScanner scanner = new MarkdownTokenScanner(styles);
        for (int start = 0; start <= text.length(); start++) {
            for (int end = start; end <= text.length(); end++) {
                scanner.setRange(document, start, end - start);
                int offset = start;
                while (!scanner.nextToken().isEOF()) {
                    assertEquals(offset, scanner.getTokenOffset());
                    assertTrue(scanner.getTokenLength() > 0);
                    offset += scanner.getTokenLength();
                }
                assertEquals(end, offset);
            }
        }

        scanner.setRange(document, 0, text.length());
        StringBuilder tokens = new StringBuilder();
        for (IToken token = scanner.nextToken(); !token.isEOF(); token = scanner.nextToken()) {
            if (token.getData() != MarkdownTokenType.TEXT) {
                tokens.append(token.getData()).append('(').append(document.get(scanner.getTokenOffset(), scanner.getTokenLength())).append(')');
            }
        }
        assertEquals("HEADING(# Title)STRONG(**bold**)CODE(`code`)LIST_MARKER(-)TABLE(|)TABLE(|)TABLE(|)EMPHASIS(*it*)", tokens.toString());
    }

    private void assertCodeBlocks(String aText, String... anExpectation) throws Exception {
        IDocument document = createDocument(aText);
        StringBuilder actual = new StringBuilder();
        for (ITypedRegion region : document.computePartitioning(0, document.getLength())) {
            if (MarkdownPartitionScanner.CODE_BLOCK.equals(region.getType())) {
                actual.append('<').append(document.get(region.getOffset(), region.getLength())).append('>');
            }
        }
        StringBuilder expected = new StringBuilder();
        for (String block : anExpectation) {
            expected.append('<').append(block).append('>');
        }
        assertEquals(expected.toString(), actual.toString());
    }

    private String[] getPartitions(IDocument aDocument) throws Exception {
        ITypedRegion[] regions = aDocument.computePartitioning(0, aDocument.getLength());
        String[] partitions = new String[regions.length];
        for (int i = 0; i < regions.length; i++) {
            partitions[i] = regions[i].toString();
        }
        return partitions;
    }

    private IDocument createDocument(String aText) {
        IDocument document = new Document(aText);
        FastPartitioner partitioner = new FastPartitioner(new MarkdownPartitionScanner(), new String[] { MarkdownPartitionScanner.CODE_BLOCK });
        document.setDocumentPartitioner(partitioner);
        partitioner.connect(document);
        return document;
    }
}
