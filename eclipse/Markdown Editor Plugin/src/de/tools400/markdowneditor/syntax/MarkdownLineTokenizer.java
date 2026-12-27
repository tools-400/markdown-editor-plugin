/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.syntax;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits a line of a Markdown document into the parts, that the source page
 * displays in a style of their own. The tokenizer sees one line only: it does
 * not know the lines of a code block, and an emphasis, that ends in another
 * line, is plain text.
 */
public final class MarkdownLineTokenizer {

    /**
     * A longer line has no colors: the search for pairs would take too long.
     */
    private static final int MAX_LINE_LENGTH = 10000;

    private static final int MAX_HEADING_LEVEL = 6;
    private static final int MAX_EMPHASIS_LENGTH = 3;
    private static final int MAX_LIST_NUMBER_LENGTH = 9;
    private static final int TASK_LENGTH = 3;

    private static final String[] AUTOLINK_SCHEMES = { "http://", "https://", "mailto:" }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

    private String line;
    private int end;
    private List<MarkdownToken> tokens;

    /**
     * Returns the tokens of a line.
     *
     * @param aLine - line without line delimiter
     * @return tokens sorted by offset, without the parts that are plain text
     */
    public List<MarkdownToken> tokenize(String aLine) {

        line = aLine;
        end = aLine.length();
        while (end > 0 && Character.isWhitespace(aLine.charAt(end - 1))) {
            end--;
        }
        tokens = new ArrayList<>();
        if (aLine.length() > MAX_LINE_LENGTH) {
            return tokens;
        }

        int start = addMarkers(skipWhitespace(0));
        if (start < end) {
            if (isHeading(start) || isHeadingUnderline(start)) {
                add(MarkdownTokenType.HEADING, start, end);
            } else if (isRule(start) || isTableDelimiterRow(start)) {
                add(MarkdownTokenType.TABLE, start, end);
            } else {
                addInlineTokens(start);
            }
        }

        return tokens;
    }

    /**
     * Adds the markers of quotes and list items at the start of the line.
     *
     * @return offset of the text after the markers
     */
    private int addMarkers(int aStart) {

        int offset = aStart;
        while (offset < end) {
            int markerEnd;
            if (line.charAt(offset) == '>') {
                markerEnd = offset + 1;
                add(MarkdownTokenType.QUOTE_MARKER, offset, markerEnd);
            } else {
                markerEnd = isRule(offset) ? offset : findListMarkerEnd(offset);
                if (markerEnd == offset) {
                    break;
                }
                add(MarkdownTokenType.LIST_MARKER, offset, markerEnd);
            }
            offset = skipWhitespace(markerEnd);
        }

        return offset;
    }

    /**
     * Returns the end of a list marker with the check box of a task.
     *
     * @return end of the marker, or <i>aStart</i>, if there is none
     */
    private int findListMarkerEnd(int aStart) {

        int offset = aStart;
        if ("-*+".indexOf(line.charAt(offset)) >= 0) { //$NON-NLS-1$
            offset++;
        } else {
            while (offset < end && offset - aStart < MAX_LIST_NUMBER_LENGTH && isDigit(line.charAt(offset))) {
                offset++;
            }
            if (offset == aStart || offset >= end || ".)".indexOf(line.charAt(offset)) < 0) { //$NON-NLS-1$
                return aStart;
            }
            offset++;
        }

        if (!isWhitespaceOrEnd(offset)) {
            return aStart;
        }

        int task = skipWhitespace(offset);
        if (task + TASK_LENGTH < end && line.charAt(task) == '[' && " xX".indexOf(line.charAt(task + 1)) >= 0 //$NON-NLS-1$
            && line.charAt(task + 2) == ']' && isWhitespaceOrEnd(task + TASK_LENGTH)) {
            return task + TASK_LENGTH;
        }

        return offset;
    }

    private boolean isHeading(int aStart) {
        int length = getRunLength(aStart, '#');
        return length > 0 && length <= MAX_HEADING_LEVEL && isWhitespaceOrEnd(aStart + length);
    }

    /** Checks for the line of <code>=</code> below a heading. */
    private boolean isHeadingUnderline(int aStart) {
        return aStart + getRunLength(aStart, '=') == end;
    }

    private boolean isRule(int aStart) {

        char character = line.charAt(aStart);
        if ("-*_".indexOf(character) < 0) { //$NON-NLS-1$
            return false;
        }

        int count = 0;
        for (int i = aStart; i < end; i++) {
            if (line.charAt(i) == character) {
                count++;
            } else if (!Character.isWhitespace(line.charAt(i))) {
                return false;
            }
        }

        return count >= 3;
    }

    private boolean isTableDelimiterRow(int aStart) {

        boolean hasColumn = false;
        boolean hasLine = false;
        for (int i = aStart; i < end; i++) {
            char character = line.charAt(i);
            if (character == '|') {
                hasColumn = true;
            } else if (character == '-') {
                hasLine = true;
            } else if (character != ':' && !Character.isWhitespace(character)) {
                return false;
            }
        }

        return hasColumn && hasLine;
    }

    private void addInlineTokens(int aStart) {

        boolean isTableRow = line.charAt(aStart) == '|';

        int offset = aStart;
        while (offset < end) {
            char character = line.charAt(offset);
            int next = offset + 1;
            switch (character) {
            case '\\':
                next = offset + 2;
                break;
            case '`':
                next = addInlineToken(MarkdownTokenType.CODE, offset, findCodeEnd(offset), offset + getRunLength(offset, '`'));
                break;
            case '!':
                if (next < end && line.charAt(next) == '[') {
                    next = addInlineToken(MarkdownTokenType.LINK, offset, findLinkEnd(next, false), next);
                }
                break;
            case '[':
                next = addInlineToken(MarkdownTokenType.LINK, offset, findLinkEnd(offset, offset == aStart), next);
                break;
            case '<':
                next = addInlineToken(MarkdownTokenType.LINK, offset, findAutolinkEnd(offset), next);
                break;
            case '*':
            case '_':
            case '~':
                next = addEmphasis(offset, character);
                break;
            case '|':
                if (isTableRow) {
                    add(MarkdownTokenType.TABLE, offset, next);
                }
                break;
            default:
                break;
            }
            offset = next;
        }
    }

    /**
     * Adds a token, if its end was found.
     *
     * @return offset, where the search for the next token starts
     */
    private int addInlineToken(MarkdownTokenType aType, int anOffset, int aTokenEnd, int anAlternative) {
        if (aTokenEnd < 0) {
            return anAlternative;
        }
        add(aType, anOffset, aTokenEnd);
        return aTokenEnd;
    }

    private int addEmphasis(int anOffset, char aCharacter) {

        int length = getRunLength(anOffset, aCharacter);
        int textStart = anOffset + length;

        MarkdownTokenType type = getEmphasisType(aCharacter, length);
        if (type == null || isWhitespaceOrEnd(textStart) || (aCharacter == '_' && isWordCharacter(anOffset - 1))) {
            return textStart;
        }

        return addInlineToken(type, anOffset, findEmphasisEnd(textStart, aCharacter, length), textStart);
    }

    private MarkdownTokenType getEmphasisType(char aCharacter, int aLength) {

        if (aCharacter == '~') {
            return aLength == 2 ? MarkdownTokenType.STRIKETHROUGH : null;
        }

        switch (aLength) {
        case 1:
            return MarkdownTokenType.EMPHASIS;
        case 2:
            return MarkdownTokenType.STRONG;
        case MAX_EMPHASIS_LENGTH:
            return MarkdownTokenType.STRONG_EMPHASIS;
        default:
            return null;
        }
    }

    private int findEmphasisEnd(int aStart, char aCharacter, int aLength) {

        int offset = aStart;
        while (offset < end) {
            char character = line.charAt(offset);
            if (character == '\\') {
                offset += 2;
            } else if (character == '`') {
                offset = skipCode(offset);
            } else if (character == aCharacter) {
                int length = getRunLength(offset, aCharacter);
                int next = offset + length;
                if (length == aLength && !Character.isWhitespace(line.charAt(offset - 1)) && !(aCharacter == '_' && isWordCharacter(next))) {
                    return next;
                }
                offset = next;
            } else {
                offset++;
            }
        }

        return -1;
    }

    /** Returns the end of a code span: as many backticks as at its start. */
    private int findCodeEnd(int aStart) {

        int length = getRunLength(aStart, '`');
        int offset = aStart + length;
        while (offset < end) {
            if (line.charAt(offset) == '`') {
                int closingLength = getRunLength(offset, '`');
                if (closingLength == length) {
                    return offset + length;
                }
                offset += closingLength;
            } else {
                offset++;
            }
        }

        return -1;
    }

    private int skipCode(int aStart) {
        int codeEnd = findCodeEnd(aStart);
        return codeEnd < 0 ? aStart + getRunLength(aStart, '`') : codeEnd;
    }

    /**
     * Returns the end of a link <code>[text](target)</code> or
     * <code>[text][reference]</code>, or of the definition of a reference
     * <code>[reference]: target</code>.
     */
    private int findLinkEnd(int aStart, boolean aCanBeDefinition) {

        int textEnd = findClosing(aStart, '[', ']');
        if (textEnd < 0 || textEnd >= end) {
            return -1;
        }

        switch (line.charAt(textEnd)) {
        case '(':
            return findClosing(textEnd, '(', ')');
        case '[':
            return findClosing(textEnd, '[', ']');
        case ':':
            return aCanBeDefinition ? end : -1;
        default:
            return -1;
        }
    }

    /**
     * Returns the offset after the bracket, that closes the one at a given
     * offset.
     */
    private int findClosing(int aStart, char anOpening, char aClosing) {

        int depth = 0;
        int offset = aStart;
        while (offset < end) {
            char character = line.charAt(offset);
            if (character == '\\') {
                offset++;
            } else if (character == '`') {
                offset = skipCode(offset) - 1;
            } else if (character == anOpening) {
                depth++;
            } else if (character == aClosing) {
                depth--;
                if (depth == 0) {
                    return offset + 1;
                }
            }
            offset++;
        }

        return -1;
    }

    /** Returns the end of a link <code>&lt;https://...&gt;</code>. */
    private int findAutolinkEnd(int aStart) {

        for (String scheme : AUTOLINK_SCHEMES) {
            if (line.startsWith(scheme, aStart + 1)) {
                for (int i = aStart + 1; i < end; i++) {
                    if (line.charAt(i) == '>') {
                        return i + 1;
                    }
                    if (Character.isWhitespace(line.charAt(i))) {
                        return -1;
                    }
                }
            }
        }

        return -1;
    }

    private void add(MarkdownTokenType aType, int anOffset, int anEnd) {
        tokens.add(new MarkdownToken(aType, anOffset, anEnd));
    }

    private int getRunLength(int aStart, char aCharacter) {
        int offset = aStart;
        while (offset < end && line.charAt(offset) == aCharacter) {
            offset++;
        }
        return offset - aStart;
    }

    private int skipWhitespace(int aStart) {
        int offset = aStart;
        while (offset < end && Character.isWhitespace(line.charAt(offset))) {
            offset++;
        }
        return offset;
    }

    private boolean isWhitespaceOrEnd(int anOffset) {
        return anOffset >= end || Character.isWhitespace(line.charAt(anOffset));
    }

    private boolean isWordCharacter(int anOffset) {
        return anOffset >= 0 && anOffset < end && Character.isLetterOrDigit(line.charAt(anOffset));
    }

    private boolean isDigit(char aCharacter) {
        return aCharacter >= '0' && aCharacter <= '9';
    }
}
