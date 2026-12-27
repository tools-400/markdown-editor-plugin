/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.syntax;

/**
 * Part of a line, which is displayed in a style of its own.
 */
public final class MarkdownToken {

    private final MarkdownTokenType type;
    private final int offset;
    private final int end;

    /**
     * @param aType - type of the token
     * @param anOffset - offset of the first character in the line
     * @param anEnd - offset after the last character in the line
     */
    public MarkdownToken(MarkdownTokenType aType, int anOffset, int anEnd) {
        type = aType;
        offset = anOffset;
        end = anEnd;
    }

    public MarkdownTokenType getType() {
        return type;
    }

    public int getOffset() {
        return offset;
    }

    public int getEnd() {
        return end;
    }

    @Override
    public String toString() {
        return type + "[" + offset + "," + end + "]"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }
}
