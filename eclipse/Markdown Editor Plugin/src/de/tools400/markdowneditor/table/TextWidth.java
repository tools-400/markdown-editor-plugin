/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.table;

/**
 * Width of a text in columns of a font with characters of the same width.
 */
final class TextWidth {

    /** First and last character of the wide ranges, sorted. */
    private static final int[][] WIDE_CHARACTERS = { { 0x1100, 0x115F }, { 0x231A, 0x231B }, { 0x23E9, 0x23EC }, { 0x23F0, 0x23F0 },
        { 0x23F3, 0x23F3 }, { 0x25FD, 0x25FE }, { 0x2614, 0x2615 }, { 0x2648, 0x2653 }, { 0x267F, 0x267F }, { 0x2693, 0x2693 }, { 0x26A1, 0x26A1 },
        { 0x26AA, 0x26AB }, { 0x26BD, 0x26BE }, { 0x26C4, 0x26C5 }, { 0x26CE, 0x26CE }, { 0x26D4, 0x26D4 }, { 0x26EA, 0x26EA }, { 0x26F2, 0x26F3 },
        { 0x26F5, 0x26F5 }, { 0x26FA, 0x26FA }, { 0x26FD, 0x26FD }, { 0x2705, 0x2705 }, { 0x270A, 0x270B }, { 0x2728, 0x2728 }, { 0x274C, 0x274C },
        { 0x274E, 0x274E }, { 0x2753, 0x2755 }, { 0x2757, 0x2757 }, { 0x2795, 0x2797 }, { 0x27B0, 0x27B0 }, { 0x27BF, 0x27BF }, { 0x2B1B, 0x2B1C },
        { 0x2B50, 0x2B50 }, { 0x2B55, 0x2B55 }, { 0x2E80, 0x303E }, { 0x3041, 0xA4CF }, { 0xA960, 0xA97F }, { 0xAC00, 0xD7A3 }, { 0xF900, 0xFAFF },
        { 0xFE30, 0xFE6F }, { 0xFF00, 0xFF60 }, { 0xFFE0, 0xFFE6 }, { 0x1F004, 0x1F004 }, { 0x1F0CF, 0x1F0CF }, { 0x1F18E, 0x1F18E },
        { 0x1F191, 0x1F19A }, { 0x1F1E6, 0x1F1FF }, { 0x1F200, 0x1F64F }, { 0x1F680, 0x1F6FF }, { 0x1F7E0, 0x1F7EB }, { 0x1F900, 0x1FAFF },
        { 0x20000, 0x3FFFD } };

    private TextWidth() {
    }

    static int of(String aText) {
        int width = 0;
        for (int i = 0; i < aText.length();) {
            int character = aText.codePointAt(i);
            width += getWidth(character);
            i += Character.charCount(character);
        }
        return width;
    }

    private static int getWidth(int aCharacter) {

        if (aCharacter < WIDE_CHARACTERS[0][0]) {
            return isCombining(aCharacter) ? 0 : 1;
        }

        for (int[] range : WIDE_CHARACTERS) {
            if (aCharacter < range[0]) {
                break;
            }
            if (aCharacter <= range[1]) {
                return 2;
            }
        }

        return isCombining(aCharacter) ? 0 : 1;
    }

    /** Accents and characters, that only change the one in front of them. */
    private static boolean isCombining(int aCharacter) {
        int type = Character.getType(aCharacter);
        return type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK || (type == Character.FORMAT && aCharacter != 0xAD);
    }
}
