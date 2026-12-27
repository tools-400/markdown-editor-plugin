/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.syntax;

import java.util.EnumMap;
import java.util.Map;

import org.eclipse.jface.resource.ColorRegistry;
import org.eclipse.jface.text.TextAttribute;
import org.eclipse.jface.text.rules.Token;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;

/**
 * The styles of the source page. The colors are those of the preference page
 * <i>Colors and Fonts</i>.
 */
public class MarkdownStyles {

    /** First part of the IDs of the colors in <i>plugin.xml</i>. */
    public static final String COLOR_PREFIX = "de.tools400.markdowneditor.color."; //$NON-NLS-1$

    private static final String COLOR_HEADING = COLOR_PREFIX + "heading"; //$NON-NLS-1$
    private static final String COLOR_CODE = COLOR_PREFIX + "code"; //$NON-NLS-1$
    private static final String COLOR_LINK = COLOR_PREFIX + "link"; //$NON-NLS-1$
    private static final String COLOR_LIST = COLOR_PREFIX + "list"; //$NON-NLS-1$
    private static final String COLOR_QUOTE = COLOR_PREFIX + "quote"; //$NON-NLS-1$
    private static final String COLOR_TABLE = COLOR_PREFIX + "table"; //$NON-NLS-1$

    private final Map<MarkdownTokenType, Token> tokens = new EnumMap<>(MarkdownTokenType.class);

    public MarkdownStyles(ColorRegistry aColorRegistry) {
        for (MarkdownTokenType type : MarkdownTokenType.values()) {
            tokens.put(type, new Token(null));
        }
        update(aColorRegistry);
    }

    /**
     * Returns the tokens, whose data is the text attribute of the type. They
     * stay the same, when the colors change.
     */
    public Map<MarkdownTokenType, Token> getTokens() {
        return tokens;
    }

    /**
     * Reads the colors again.
     *
     * @param aColorRegistry - colors of the current theme
     */
    public final void update(ColorRegistry aColorRegistry) {
        set(MarkdownTokenType.TEXT, null, SWT.NORMAL);
        set(MarkdownTokenType.HEADING, aColorRegistry.get(COLOR_HEADING), SWT.BOLD);
        set(MarkdownTokenType.STRONG, null, SWT.BOLD);
        set(MarkdownTokenType.EMPHASIS, null, SWT.ITALIC);
        set(MarkdownTokenType.STRONG_EMPHASIS, null, SWT.BOLD | SWT.ITALIC);
        set(MarkdownTokenType.STRIKETHROUGH, null, TextAttribute.STRIKETHROUGH);
        set(MarkdownTokenType.CODE, aColorRegistry.get(COLOR_CODE), SWT.NORMAL);
        set(MarkdownTokenType.LINK, aColorRegistry.get(COLOR_LINK), SWT.NORMAL);
        set(MarkdownTokenType.LIST_MARKER, aColorRegistry.get(COLOR_LIST), SWT.BOLD);
        set(MarkdownTokenType.QUOTE_MARKER, aColorRegistry.get(COLOR_QUOTE), SWT.BOLD);
        set(MarkdownTokenType.TABLE, aColorRegistry.get(COLOR_TABLE), SWT.NORMAL);
    }

    private void set(MarkdownTokenType aType, Color aColor, int aStyle) {
        tokens.get(aType).setData(new TextAttribute(aColor, null, aStyle));
    }
}
