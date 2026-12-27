/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.syntax;

import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.rules.IPartitionTokenScanner;
import org.eclipse.jface.text.rules.IToken;
import org.eclipse.jface.text.rules.Token;

/**
 * Finds the code blocks of a Markdown document, that are enclosed in lines of
 * three or more backticks or tildes. A partition has whole lines only. A code
 * block without an end reaches to the end of the document.
 */
public class MarkdownPartitionScanner implements IPartitionTokenScanner {

    /** Name of the partitioning of a Markdown document. */
    public static final String PARTITIONING = "de.tools400.markdowneditor.partitioning"; //$NON-NLS-1$

    /** Type of the partitions with a code block. */
    public static final String CODE_BLOCK = "de.tools400.markdowneditor.codeblock"; //$NON-NLS-1$

    private static final int MIN_FENCE_LENGTH = 3;

    private static final IToken CODE_BLOCK_TOKEN = new Token(CODE_BLOCK);
    private static final IToken TEXT_TOKEN = new Token(null);

    private IDocument document;
    private int position;
    private int rangeEnd;
    private int tokenOffset;

    @Override
    public void setRange(IDocument aDocument, int anOffset, int aLength) {
        document = aDocument;
        position = anOffset;
        rangeEnd = anOffset + aLength;
        tokenOffset = anOffset;
    }

    /**
     * Starts at the beginning of the partition, because only its first line
     * tells how the code block ends.
     */
    @Override
    public void setPartialRange(IDocument aDocument, int anOffset, int aLength, String aContentType, int aPartitionOffset) {
        int start = aPartitionOffset < 0 ? anOffset : Math.min(aPartitionOffset, anOffset);
        setRange(aDocument, start, anOffset + aLength - start);
    }

    @Override
    public IToken nextToken() {

        tokenOffset = position;
        if (position >= rangeEnd) {
            return Token.EOF;
        }

        try {
            String fence = getOpeningFence(getLine());
            if (fence != null) {
                do {
                    nextLine();
                } while (position < rangeEnd && !isClosingFence(getLine(), fence));
                if (position < rangeEnd) {
                    nextLine();
                }
                return CODE_BLOCK_TOKEN;
            }

            do {
                nextLine();
            } while (position < rangeEnd && getOpeningFence(getLine()) == null);
            return TEXT_TOKEN;

        } catch (BadLocationException e) {
            // the document changed while it was scanned
            position = rangeEnd;
            return Token.EOF;
        }
    }

    @Override
    public int getTokenOffset() {
        return tokenOffset;
    }

    @Override
    public int getTokenLength() {
        return position - tokenOffset;
    }

    private void nextLine() throws BadLocationException {
        int line = document.getLineOfOffset(position);
        int lineEnd = document.getLineOffset(line) + document.getLineLength(line);
        // The last line of a document can be empty
        position = lineEnd > position ? Math.min(lineEnd, rangeEnd) : rangeEnd;
    }

    private String getLine() throws BadLocationException {
        IRegion line = document.getLineInformationOfOffset(position);
        return document.get(position, line.getOffset() + line.getLength() - position);
    }

    /**
     * Returns the characters, that open a code block.
     *
     * @param aLine - line of the document
     * @return backticks or tildes, or <code>null</code>, if the line does not
     *         open a code block
     */
    static String getOpeningFence(String aLine) {

        String line = aLine.trim();
        if (line.isEmpty() || (line.charAt(0) != '`' && line.charAt(0) != '~')) {
            return null;
        }

        char character = line.charAt(0);
        int length = 0;
        while (length < line.length() && line.charAt(length) == character) {
            length++;
        }

        // Backticks after the opening ones make it inline code
        if (length < MIN_FENCE_LENGTH || (character == '`' && line.indexOf('`', length) >= 0)) {
            return null;
        }

        return line.substring(0, length);
    }

    private boolean isClosingFence(String aLine, String anOpeningFence) {

        String line = aLine.trim();
        if (line.length() < anOpeningFence.length()) {
            return false;
        }

        for (int i = 0; i < line.length(); i++) {
            if (line.charAt(i) != anOpeningFence.charAt(0)) {
                return false;
            }
        }

        return true;
    }
}
