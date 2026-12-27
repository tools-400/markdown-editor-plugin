/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.syntax;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.rules.IToken;
import org.eclipse.jface.text.rules.ITokenScanner;
import org.eclipse.jface.text.rules.Token;

/**
 * Returns the tokens of the text outside of code blocks for the syntax
 * coloring. The tokens cover the range without gaps.
 */
public class MarkdownTokenScanner implements ITokenScanner {

    private final Map<MarkdownTokenType, ? extends IToken> styles;
    private final MarkdownLineTokenizer tokenizer = new MarkdownLineTokenizer();

    private IDocument document;
    private int position;
    private int rangeEnd;
    private int tokenOffset;

    private int lineOffset;
    private int lineEnd;
    private List<MarkdownToken> lineTokens;
    private int lineTokenIndex;

    /**
     * @param someStyles - token with the text attribute for each type
     */
    public MarkdownTokenScanner(Map<MarkdownTokenType, ? extends IToken> someStyles) {
        styles = someStyles;
    }

    @Override
    public void setRange(IDocument aDocument, int anOffset, int aLength) {
        document = aDocument;
        position = anOffset;
        rangeEnd = anOffset + aLength;
        tokenOffset = anOffset;
        lineEnd = -1;
        lineTokens = Collections.emptyList();
    }

    @Override
    public IToken nextToken() {

        tokenOffset = position;
        if (position >= rangeEnd) {
            return Token.EOF;
        }

        if (position >= lineEnd) {
            try {
                readLine();
            } catch (BadLocationException e) {
                // the document changed while it was scanned
                position = rangeEnd;
                return Token.EOF;
            }
        }

        while (lineTokenIndex < lineTokens.size() && lineOffset + lineTokens.get(lineTokenIndex).getEnd() <= position) {
            lineTokenIndex++;
        }

        MarkdownTokenType type = MarkdownTokenType.TEXT;
        int end = lineEnd;
        if (lineTokenIndex < lineTokens.size()) {
            MarkdownToken token = lineTokens.get(lineTokenIndex);
            if (lineOffset + token.getOffset() <= position) {
                type = token.getType();
                end = lineOffset + token.getEnd();
            } else {
                end = lineOffset + token.getOffset();
            }
        }
        position = Math.min(end, rangeEnd);

        return styles.get(type);
    }

    @Override
    public int getTokenOffset() {
        return tokenOffset;
    }

    @Override
    public int getTokenLength() {
        return position - tokenOffset;
    }

    private void readLine() throws BadLocationException {

        int line = document.getLineOfOffset(position);
        IRegion region = document.getLineInformation(line);

        lineOffset = region.getOffset();
        // The last line has no line delimiter
        lineEnd = Math.max(lineOffset + document.getLineLength(line), position + 1);
        lineTokens = tokenizer.tokenize(document.get(region.getOffset(), region.getLength()));
        lineTokenIndex = 0;
    }
}
